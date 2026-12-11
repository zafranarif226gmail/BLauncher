#!/usr/bin/env python3
"""Build the Rust-only NativeActivity shell using SDK/NDK tools, not old Gradle modules.
A debug-signed preview, separate package, with no game launch/network permission.
"""
import hashlib
import json
import os
from pathlib import Path
import shutil
import subprocess
import zipfile

ROOT=Path(__file__).resolve().parents[1]
APP=ROOT/'independent-launcher'
OUT=ROOT/'artifacts/independent-android'
ABIS={
    'arm64-v8a':('aarch64-linux-android','aarch64-linux-android26-clang'),
    'armeabi-v7a':('armv7-linux-androideabi','armv7a-linux-androideabi26-clang'),
    'x86_64':('x86_64-linux-android','x86_64-linux-android26-clang'),
    'x86':('i686-linux-android','i686-linux-android26-clang'),
}

def run(args,**kw):
    return subprocess.run(list(map(str,args)),check=True,**kw)


def main():
    sdk=Path(os.environ['ANDROID_HOME'])
    ndk=Path(os.environ['ANDROID_NDK_HOME'])
    toolchain=ndk/'toolchains/llvm/prebuilt/linux-x86_64/bin'
    tools=sdk/'build-tools/35.0.0'
    jar=sdk/'platforms/android-35/android.jar'
    OUT.mkdir(parents=True,exist_ok=True)
    stage=OUT/'stage'
    if stage.exists():shutil.rmtree(stage)
    stage.mkdir()
    for abi,(target,clang) in ABIS.items():
        run([toolchain/clang,'-std=c11','-fsyntax-only',APP/'android/check_ndk_abi.c'])
        env=os.environ.copy();env[f'CARGO_TARGET_{target.upper().replace("-","_")}_LINKER']=str(toolchain/clang)
        run(['cargo','build','--manifest-path',APP/'Cargo.toml','--locked','--offline','--release','--lib','--target',target],env=env)
        lib=APP/f'target/{target}/release/libblauncher_next.so'
        symbols=subprocess.check_output([str(toolchain/'llvm-readelf'),'--dyn-syms','--wide',str(lib)],text=True)
        assert 'ANativeActivity_onCreate' in symbols,(abi,'missing entry point')
        dest=stage/'lib'/abi;dest.mkdir(parents=True)
        shutil.copy2(lib,dest/lib.name)
    run([tools/'aapt2','compile','--dir',APP/'android/res','-o',OUT/'resources.zip'])
    unsigned=OUT/'unsigned.apk'
    run([tools/'aapt2','link','-I',jar,'--manifest',APP/'android/AndroidManifest.xml','-o',unsigned,OUT/'resources.zip'])
    with zipfile.ZipFile(unsigned,'a') as z:
        for lib in sorted(stage.rglob('*.so')):z.write(lib,lib.relative_to(stage),compress_type=zipfile.ZIP_STORED)
    aligned=OUT/'aligned.apk'
    run([tools/'zipalign','-f','-p','4',unsigned,aligned])
    keystore=Path.home()/'.android/blauncher-rust-preview.jks'
    keystore.parent.mkdir(parents=True,exist_ok=True)
    if not keystore.exists():
        run(['keytool','-genkeypair','-keystore',keystore,'-storepass','android','-keypass','android','-alias','rust-preview','-keyalg','RSA','-keysize','2048','-validity','3650','-dname','CN=BLauncher Rust Development Preview'])
    apk=OUT/'BLauncher-Rust-shell-preview.apk'
    run([tools/'apksigner','sign','--ks',keystore,'--ks-key-alias','rust-preview','--ks-pass','pass:android','--key-pass','pass:android','--out',apk,aligned])
    run([tools/'apksigner','verify','--verbose',apk])
    badging=subprocess.check_output([str(tools/'aapt'),'dump','badging',str(apk)],text=True)
    assert "package: name='com.blauncher.rust.preview'" in badging
    assert 'android.permission.INTERNET' not in badging
    with zipfile.ZipFile(apk) as z:
        assert z.testzip() is None
        assert 'classes.dex' not in z.namelist(),'unexpected Java/Kotlin code'
        for abi in ABIS:assert f'lib/{abi}/libblauncher_next.so' in z.namelist()
    digest=hashlib.sha256(apk.read_bytes()).hexdigest()
    (OUT/(apk.name+'.sha256')).write_text(f'{digest}  {apk.name}\n')
    evidence={'file':apk.name,'package':'com.blauncher.rust.preview','bytes':apk.stat().st_size,'sha256':digest,'abis':list(ABIS),'nativeActivityExport':True,'dexIncluded':False,'internetPermission':False,'existingLauncherChanged':False,'gameLaunchImplemented':False,'signing':'development only; cached separate preview key, not a production signing key'}
    (OUT/'verification.json').write_text(json.dumps(evidence,indent=2)+'\n')
    print(json.dumps(evidence,indent=2))

if __name__=='__main__':main()

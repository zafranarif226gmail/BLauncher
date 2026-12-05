"""Read pinned public addon sources; inventory interfaces, never build or execute mods."""
import argparse,hashlib,io,json,re,tarfile,urllib.request
from pathlib import Path
ROOT=Path(__file__).resolve().parents[2]
parser=argparse.ArgumentParser(description=__doc__)
parser.add_argument('--output', type=Path, required=True)
args=parser.parse_args()
if args.output.exists() or args.output.suffix != '.json':
 parser.error('Choose a NEW .json output; existing files are not overwritten')
manifest=json.loads((ROOT/'third_party/mods/source-builds.json').read_text())
results={}
for name,spec in manifest['mods'].items():
 url=f"https://codeload.github.com/{spec['repository']}/tar.gz/{spec['commit']}"
 with urllib.request.urlopen(url,timeout=60) as stream:
  blob=stream.read(100*1024*1024+1)
 if len(blob)>100*1024*1024:raise ValueError('Source archive too large')
 out={'repository':spec['repository'],'commit':spec['commit'],'url':url,'archive_sha256':hashlib.sha256(blob).hexdigest(),'jvm_sources':0,'vs_imports':set(),'desktop_findings':[],'integration_files':[],'build_files':[],'native_candidates':[]}
 with tarfile.open(fileobj=io.BytesIO(blob),mode='r:gz') as archive:
  for member in archive:
   if not member.isfile():continue
   path=member.name.split('/',1)[-1]
   if path.endswith(('.c','.cc','.cpp','.cxx','.h','.hpp','.rs','.cmake')) or Path(path).name in ['CMakeLists.txt','Cargo.toml']:out['native_candidates'].append(path)
   if not path.endswith(('.java','.kt','.gradle','.kts','.properties','.toml')):continue
   if member.size>2*1024*1024:raise ValueError('Oversized source entry')
   data=archive.extractfile(member).read();text=data.decode(errors='replace');lines=text.splitlines()
   jvm=path.endswith(('.java','.kt'))
   if jvm:out['jvm_sources']+=1
   for i,line in enumerate(lines,1):
    if jvm and re.search(r'^import .*valkyrienskies\.(core|physics)',line):out['vs_imports'].add(line.strip())
    if jvm and re.search(r'java\.awt|javax\.swing|javafx\.|System\.load|os\.name|os\.arch|org\.lwjgl|sun\.misc\.Unsafe',line):out['desktop_findings'].append({'path':path,'line':i,'text':line.strip()[:260]})
   if jvm and re.search(r'implements .*ShipForcesInducer|:.*ShipForcesInducer|applyForces|VS.*Constraint|PhysShip|ShipControl|ServerShip|PhysEntity',text):
    findings=[{'line':i,'text':line.strip()[:220]} for i,line in enumerate(lines,1) if re.search(r'import .*valkyrienskies\.(core|physics)|applyForces|apply.*(?:Force|Torque)|VS.*Constraint|onShip|attach|detach|synchronized|Concurrent|read[A-Z]|write[A-Z]',line)]
    if findings:out['integration_files'].append({'path':path,'sha256':hashlib.sha256(data).hexdigest(),'findings':findings[:35]})
   if Path(path).name in ['gradle.properties','mods.toml'] and not path.startswith('gradle/'):
    findings=[{'line':i,'text':line.strip()[:250]} for i,line in enumerate(lines,1) if re.search(r'vs2_version|vs_core_version|vscore_version|create.*version|forge.*version|kelvin|modId|mandatory|versionRange|loaderVersion|modLoader|kotlin',line)]
    out['build_files'].append({'path':path,'sha256':hashlib.sha256(data).hexdigest(),'findings':findings})
 out['vs_imports']=sorted(out['vs_imports']);results[name]=out
 print(name,'sources',out['jvm_sources'],'integration files',len(out['integration_files']),'desktop findings',len(out['desktop_findings']),'native',out['native_candidates'])
args.output.parent.mkdir(parents=True,exist_ok=True)
with args.output.open('x') as file: file.write(json.dumps(results,indent=2)+'\n')

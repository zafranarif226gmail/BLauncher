//! Thin, panic-contained JNI adapter. Domain code above is independent of Android.
use jni::objects::{JClass, JIntArray, JString};
use jni::sys::{jboolean, jint, jintArray, jstring};
use jni::JNIEnv;
use std::panic::{catch_unwind, AssertUnwindSafe};
use std::ptr;

fn string(env: &mut JNIEnv<'_>, value: &JString<'_>) -> Result<String, &'static str> {
    if value.is_null() {
        return Err("Null Rust core string argument");
    }
    env.get_string(value)
        .map(Into::into)
        .map_err(|_| "Could not read native core string argument")
}
fn optional_string(
    env: &mut JNIEnv<'_>,
    value: &JString<'_>,
) -> Result<Option<String>, &'static str> {
    if value.is_null() {
        Ok(None)
    } else {
        string(env, value).map(Some)
    }
}
fn guard<T>(
    env: &mut JNIEnv<'_>,
    fallback: T,
    work: impl FnOnce(&mut JNIEnv<'_>) -> Result<T, String>,
) -> T {
    let result = catch_unwind(AssertUnwindSafe(|| work(env)));
    match result {
        Ok(Ok(value)) => value,
        failure => {
            let message = match failure {
                Ok(Err(message)) => message,
                _ => "Rust launcher core operation failed".to_owned(),
            };
            // Preserve any original pending JVM exception. Never log option contents.
            if !env.exception_check().unwrap_or(true) {
                let _ = env.throw_new("java/lang/IllegalStateException", message);
            }
            fallback
        }
    }
}

#[no_mangle]
pub extern "system" fn Java_com_blauncher_core_RustLauncherCore_abiVersion(
    _env: JNIEnv<'_>,
    _class: JClass<'_>,
) -> jint {
    crate::ABI_VERSION
}

#[no_mangle]
pub extern "system" fn Java_com_blauncher_core_RustLauncherCore_readFpsOption(
    mut env: JNIEnv<'_>,
    _class: JClass<'_>,
    text: JString<'_>,
    key: JString<'_>,
) -> jstring {
    guard(&mut env, ptr::null_mut(), |env| {
        let text = string(env, &text)?;
        let key = string(env, &key)?;
        match crate::fps::read_option(&text, &key).map_err(|e| e.to_string())? {
            Some(value) => env
                .new_string(value)
                .map(|s| s.into_raw())
                .map_err(|_| "Could not return Rust options value".to_owned()),
            None => Ok(ptr::null_mut()),
        }
    })
}

#[allow(clippy::too_many_arguments)] // JNI signature mirrors the Android boundary.
#[no_mangle]
pub extern "system" fn Java_com_blauncher_core_RustLauncherCore_transformFpsOptions(
    mut env: JNIEnv<'_>,
    _class: JClass<'_>,
    text: JString<'_>,
    original_fps: JString<'_>,
    original_vsync: JString<'_>,
    enabled: jboolean,
    target: jint,
    disable_vsync: jboolean,
) -> jstring {
    guard(&mut env, ptr::null_mut(), |env| {
        let text = string(env, &text)?;
        let fps = optional_string(env, &original_fps)?;
        let vsync = optional_string(env, &original_vsync)?;
        let result = crate::fps::transform_options(
            &text,
            fps.as_deref(),
            vsync.as_deref(),
            enabled != 0,
            target,
            disable_vsync != 0,
        )
        .map_err(|e| e.to_string())?;
        env.new_string(result)
            .map(|s| s.into_raw())
            .map_err(|_| "Could not return Rust options plan".to_owned())
    })
}

#[no_mangle]
pub extern "system" fn Java_com_blauncher_core_RustLauncherCore_appendMeasuredFps(
    mut env: JNIEnv<'_>,
    _class: JClass<'_>,
    history: JIntArray<'_>,
    sample: jint,
    capacity: jint,
) -> jintArray {
    guard(&mut env, ptr::null_mut(), |env| {
        if history.is_null() {
            return Err("Null FPS history argument".to_owned());
        }
        let length = env
            .get_array_length(&history)
            .map_err(|_| "Could not read FPS history length")?;
        if length < 0 || length as usize > crate::fps::MAX_HISTORY_CAPACITY || capacity <= 0 {
            return Err("Invalid measured-history capacity".to_owned());
        }
        let mut values = vec![0; length as usize];
        env.get_int_array_region(&history, 0, &mut values)
            .map_err(|_| "Could not read FPS history")?;
        let next = crate::fps::append_measured_sample(&values, sample, capacity as usize)
            .map_err(|e| e.to_string())?;
        let array = env
            .new_int_array(next.len() as jint)
            .map_err(|_| "Could not allocate FPS history result")?;
        env.set_int_array_region(&array, 0, &next)
            .map_err(|_| "Could not return FPS history")?;
        Ok(array.into_raw())
    })
}

#[no_mangle]
pub extern "system" fn Java_com_blauncher_core_RustLauncherCore_planHeavyHeap(
    mut env: JNIEnv<'_>,
    _class: JClass<'_>,
    requested: jint,
    total: jint,
    available: jint,
    is_64_bit: jboolean,
) -> jintArray {
    guard(&mut env, ptr::null_mut(), |env| {
        let plan = crate::heavy::heap_plan(requested, total, available, is_64_bit != 0)
            .map_err(str::to_owned)?;
        let array = env
            .new_int_array(2)
            .map_err(|_| "Could not allocate heap plan")?;
        env.set_int_array_region(&array, 0, &plan)
            .map_err(|_| "Could not return heap plan")?;
        Ok(array.into_raw())
    })
}

#[no_mangle]
pub extern "system" fn Java_com_blauncher_core_RustLauncherCore_transformHeavyOptions(
    mut env: JNIEnv<'_>,
    _class: JClass<'_>,
    text: JString<'_>,
    baseline: JString<'_>,
    enabled: jboolean,
) -> jstring {
    guard(&mut env, ptr::null_mut(), |env| {
        let text = string(env, &text)?;
        let baseline = string(env, &baseline)?;
        let result = crate::heavy::transform_options(&text, &baseline, enabled != 0)
            .map_err(str::to_owned)?;
        env.new_string(result)
            .map(|s| s.into_raw())
            .map_err(|_| "Could not return heavy options".to_owned())
    })
}

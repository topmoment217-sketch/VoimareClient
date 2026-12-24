use jni::objects::JClass;
use jni::sys::jint;
use jni::JNIEnv;

#[no_mangle]
pub extern "system" fn Java_com_voimare_client_MainActivity_nativeTest(
    _env: JNIEnv,
    _class: JClass,
) -> jint {
    2026
}

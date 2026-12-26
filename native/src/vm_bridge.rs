use jni::objects::{JClass, JObject, JString};
use jni::JNIEnv;
use jni::sys::jint;

#[no_mangle]
pub extern "system" fn Java_com_voimare_client_VmNativeBridge_nativeProtocolVersion(
    _env: JNIEnv,
    _object: JObject,
) -> jint {
    1
}

#[no_mangle]
pub extern "system" fn Java_com_voimare_client_VmNativeBridge_nativeBridgeStatus(
    mut env: JNIEnv,
    _object: JObject,
) -> JString {
    env.new_string(
        "VM native integration core online"
    )
    .expect("Could not create native status string")
}

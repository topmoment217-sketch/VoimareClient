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

#[no_mangle]
pub extern "system" fn Java_com_voimare_client_MainActivity_nativeGpuCheck(
    _env: JNIEnv,
    _class: JClass,
) -> jint {
    let instance = wgpu::Instance::new(&wgpu::InstanceDescriptor::default());

    match pollster::block_on(instance.request_adapter(
        &wgpu::RequestAdapterOptions {
            power_preference: wgpu::PowerPreference::LowPower,
            force_fallback_adapter: false,
            compatible_surface: None,
        },
    )) {
        Ok(_adapter) => 1,
        Err(_error) => 0,
    }
}

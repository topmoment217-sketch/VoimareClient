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
    let instance = wgpu::Instance::new(
        &wgpu::InstanceDescriptor::default()
    );

    let adapter_result = pollster::block_on(
        instance.request_adapter(
            &wgpu::RequestAdapterOptions {
                power_preference: wgpu::PowerPreference::LowPower,
                force_fallback_adapter: false,
                compatible_surface: None,
            }
        )
    );

    match adapter_result {
        Some(_adapter) => 1,
        None => 0,
    }
}

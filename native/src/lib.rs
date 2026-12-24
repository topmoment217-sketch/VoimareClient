use jni::objects::{JClass, JObject};
use jni::sys::jint;
use jni::JNIEnv;
use ndk::native_window::NativeWindow;
use raw_window_handle::{
    AndroidDisplayHandle,
    AndroidNdkWindowHandle,
    RawDisplayHandle,
    RawWindowHandle,
};
use std::sync::{Mutex, OnceLock};
use std::thread;
use std::time::Duration;

struct RendererState {
    surface: wgpu::Surface<'static>,
    device: wgpu::Device,
    queue: wgpu::Queue,
    config: wgpu::SurfaceConfiguration,
    _instance: wgpu::Instance,
    _native_window: NativeWindow,
}

static RENDERER: OnceLock<Mutex<Option<RendererState>>> = OnceLock::new();

fn renderer_slot() -> &'static Mutex<Option<RendererState>> {
    RENDERER.get_or_init(|| Mutex::new(None))
}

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

    match pollster::block_on(
        instance.request_adapter(
            &wgpu::RequestAdapterOptions {
                power_preference: wgpu::PowerPreference::LowPower,
                force_fallback_adapter: false,
                compatible_surface: None,
            }
        )
    ) {
        Some(_) => 1,
        None => 0,
    }
}

#[no_mangle]
pub extern "system" fn Java_com_voimare_client_MainActivity_nativeSurfaceCreated(
    env: JNIEnv,
    _class: JClass,
    java_surface: JObject,
) -> jint {
    let native_window = unsafe {
        NativeWindow::from_surface(
            env.get_native_interface(),
            java_surface.as_raw(),
        )
    };

    let native_window = match native_window {
        Some(window) => window,
        None => return -1,
    };

    let width = native_window.width().max(1) as u32;
    let height = native_window.height().max(1) as u32;

    let instance = wgpu::Instance::new(
        &wgpu::InstanceDescriptor::default()
    );

    let raw_window = RawWindowHandle::AndroidNdk(
        AndroidNdkWindowHandle::new(
            native_window.ptr().cast()
        )
    );

    let raw_display = RawDisplayHandle::Android(
        AndroidDisplayHandle::new()
    );

    let surface_target = wgpu::SurfaceTargetUnsafe::RawHandle {
        raw_display_handle: raw_display,
        raw_window_handle: raw_window,
    };

    let surface = match unsafe {
        instance.create_surface_unsafe(surface_target)
    } {
        Ok(surface) => surface,
        Err(_) => return -2,
    };

    let adapter = match pollster::block_on(
        instance.request_adapter(
            &wgpu::RequestAdapterOptions {
                power_preference: wgpu::PowerPreference::LowPower,
                force_fallback_adapter: false,
                compatible_surface: Some(&surface),
            }
        )
    ) {
        Some(adapter) => adapter,
        None => return -3,
    };

    let (device, queue) = match pollster::block_on(
        adapter.request_device(
            &wgpu::DeviceDescriptor::default(),
            None,
        )
    ) {
        Ok(result) => result,
        Err(_) => return -4,
    };

    let capabilities = surface.get_capabilities(&adapter);

    let format = match capabilities.formats.first() {
        Some(format) => *format,
        None => return -5,
    };

    let alpha_mode = match capabilities.alpha_modes.first() {
        Some(mode) => *mode,
        None => return -5,
    };

    let config = wgpu::SurfaceConfiguration {
        usage: wgpu::TextureUsages::RENDER_ATTACHMENT,
        format,
        width,
        height,
        present_mode: wgpu::PresentMode::Fifo,
        desired_maximum_frame_latency: 2,
        alpha_mode,
        view_formats: vec![],
    };

    surface.configure(&device, &config);

    let state = RendererState {
        surface,
        device,
        queue,
        config,
        _instance: instance,
        _native_window: native_window,
    };

    let mut renderer = match renderer_slot().lock() {
        Ok(renderer) => renderer,
        Err(_) => return -7,
    };

    *renderer = Some(state);

    1
}

fn draw_frame(state: &RendererState) -> bool {
    let frame = match state.surface.get_current_texture() {
        Ok(frame) => frame,
        Err(_) => return false,
    };

    let view = frame.texture.create_view(
        &wgpu::TextureViewDescriptor::default()
    );

    let mut encoder = state.device.create_command_encoder(
        &wgpu::CommandEncoderDescriptor {
            label: Some("Voimare Frame"),
        }
    );

    {
        let _render_pass = encoder.begin_render_pass(
            &wgpu::RenderPassDescriptor {
                label: Some("Voimare Clear Pass"),
                color_attachments: &[
                    Some(wgpu::RenderPassColorAttachment {
                        view: &view,
                        resolve_target: None,
                        ops: wgpu::Operations {
                            load: wgpu::LoadOp::Clear(
                                wgpu::Color {
                                    r: 0.015,
                                    g: 0.025,
                                    b: 0.09,
                                    a: 1.0,
                                }
                            ),
                            store: wgpu::StoreOp::Store,
                        },
                    })
                ],
                depth_stencil_attachment: None,
                timestamp_writes: None,
                occlusion_query_set: None,
            }
        );
    }

    state.queue.submit(
        std::iter::once(encoder.finish())
    );

    frame.present();

    true
}

#[no_mangle]
pub extern "system" fn Java_com_voimare_client_MainActivity_nativeRenderFrame(
    _env: JNIEnv,
    _class: JClass,
) -> jint {
    let renderer = match renderer_slot().lock() {
        Ok(renderer) => renderer,
        Err(_) => return -1,
    };

    match renderer.as_ref() {
        Some(state) => {
            if draw_frame(state) {
                1
            } else {
                0
            }
        }
        None => -2,
    }
}

#[no_mangle]
pub extern "system" fn Java_com_voimare_client_MainActivity_nativeSurfaceDestroyed(
    _env: JNIEnv,
    _class: JClass,
) {
    if let Ok(mut renderer) = renderer_slot().lock() {
        *renderer = None;
    }
}

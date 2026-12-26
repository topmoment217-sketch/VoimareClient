use bytemuck::{Pod, Zeroable};
use glam::{Mat4, Vec3};
use jni::objects::{JClass, JObject, JString};
use jni::sys::{jint, jstring};
use jni::JNIEnv;
use ndk::native_window::NativeWindow;
use raw_window_handle::{
    AndroidDisplayHandle,
    AndroidNdkWindowHandle,
    RawDisplayHandle,
    RawWindowHandle,
};
use std::sync::{Mutex, OnceLock};
use std::time::Instant;
use wgpu::util::DeviceExt;

use bedrock_world::{
    BedrockWorld,
    OpenOptions,
    WorldScanOptions,
    WorldThreadingOptions,
};

const DEPTH_FORMAT: wgpu::TextureFormat =
    wgpu::TextureFormat::Depth24Plus;

const SHADER: &str = r#"
struct Uniforms {
    transform: mat4x4<f32>,
};

@group(0) @binding(0)
var<uniform> uniforms: Uniforms;

@group(1) @binding(0)
var block_texture: texture_2d<f32>;

@group(1) @binding(1)
var block_sampler: sampler;

struct VertexInput {
    @location(0) position: vec3<f32>,
    @location(1) color: vec3<f32>,
    @location(2) uv: vec2<f32>,
};

struct VertexOutput {
    @builtin(position) position: vec4<f32>,
    @location(0) color: vec3<f32>,
    @location(1) uv: vec2<f32>,
};

@vertex
fn vs_main(input: VertexInput) -> VertexOutput {
    var output: VertexOutput;
    output.position = uniforms.transform *
        vec4<f32>(input.position, 1.0);
    output.color = input.color;
    output.uv = input.uv;
    return output;
}

@fragment
fn fs_main(input: VertexOutput) -> @location(0) vec4<f32> {
    let texel = textureSample(
        block_texture,
        block_sampler,
        input.uv
    );
    return vec4<f32>(texel.rgb * input.color, texel.a);
}
"#;

#[repr(C)]
#[derive(Clone, Copy, Pod, Zeroable)]
struct Vertex {
    position: [f32; 3],
    color: [f32; 3],
    uv: [f32; 2],
}

#[repr(C)]
#[derive(Clone, Copy, Pod, Zeroable)]
struct Uniforms {
    transform: [[f32; 4]; 4],
}

struct RendererState {
    surface: wgpu::Surface<'static>,
    device: wgpu::Device,
    queue: wgpu::Queue,
    config: wgpu::SurfaceConfiguration,
    pipeline: wgpu::RenderPipeline,
    vertex_buffer: wgpu::Buffer,
    index_buffer: wgpu::Buffer,
    uniform_buffer: wgpu::Buffer,
    uniform_bind_group: wgpu::BindGroup,
    texture_bind_group: wgpu::BindGroup,
    depth_view: wgpu::TextureView,
    index_count: u32,
    _instance: wgpu::Instance,
    _native_window: NativeWindow,
}

static RENDERER: OnceLock<Mutex<Option<RendererState>>> =
    OnceLock::new();

static START_TIME: OnceLock<Instant> = OnceLock::new();

fn renderer_slot() -> &'static Mutex<Option<RendererState>> {
    RENDERER.get_or_init(|| Mutex::new(None))
}

fn create_depth_view(
    device: &wgpu::Device,
    width: u32,
    height: u32,
) -> wgpu::TextureView {
    let texture = device.create_texture(
        &wgpu::TextureDescriptor {
            label: Some("Voimare Depth Texture"),
            size: wgpu::Extent3d {
                width,
                height,
                depth_or_array_layers: 1,
            },
            mip_level_count: 1,
            sample_count: 1,
            dimension: wgpu::TextureDimension::D2,
            format: DEPTH_FORMAT,
            usage: wgpu::TextureUsages::RENDER_ATTACHMENT,
            view_formats: &[],
        },
    );

    texture.create_view(
        &wgpu::TextureViewDescriptor::default()
    )
}

fn create_grass_texture(
    device: &wgpu::Device,
    queue: &wgpu::Queue,
) -> (wgpu::TextureView, wgpu::Sampler) {
    let image_data = include_bytes!("../assets/grass.png");

    let decoded = image::load_from_memory(image_data)
        .expect("Failed to load grass.png");

    let rgba = decoded.to_rgba8();
    let (width, height) = rgba.dimensions();

    let texture = device.create_texture(
        &wgpu::TextureDescriptor {
            label: Some("Voimare Grass PNG Texture"),
            size: wgpu::Extent3d {
                width,
                height,
                depth_or_array_layers: 1,
            },
            mip_level_count: 1,
            sample_count: 1,
            dimension: wgpu::TextureDimension::D2,
            format: wgpu::TextureFormat::Rgba8UnormSrgb,
            usage: wgpu::TextureUsages::TEXTURE_BINDING
                | wgpu::TextureUsages::COPY_DST,
            view_formats: &[],
        },
    );

    queue.write_texture(
        wgpu::TexelCopyTextureInfo {
            texture: &texture,
            mip_level: 0,
            origin: wgpu::Origin3d::ZERO,
            aspect: wgpu::TextureAspect::All,
        },
        rgba.as_raw(),
        wgpu::TexelCopyBufferLayout {
            offset: 0,
            bytes_per_row: Some(width * 4),
            rows_per_image: Some(height),
        },
        wgpu::Extent3d {
            width,
            height,
            depth_or_array_layers: 1,
        },
    );

    let view = texture.create_view(
        &wgpu::TextureViewDescriptor::default()
    );

    let sampler = device.create_sampler(
        &wgpu::SamplerDescriptor {
            label: Some("Voimare Block Sampler"),
            address_mode_u: wgpu::AddressMode::Repeat,
            address_mode_v: wgpu::AddressMode::Repeat,
            mag_filter: wgpu::FilterMode::Nearest,
            min_filter: wgpu::FilterMode::Nearest,
            mipmap_filter: wgpu::FilterMode::Nearest,
            ..Default::default()
        },
    );

    (view, sampler)
}

fn create_cube_vertices() -> (Vec<Vertex>, Vec<u16>) {
    let white = [1.0, 1.0, 1.0];

    let vertices = vec![
        // Front
        Vertex { position: [-1.0, -1.0, 1.0], color: white, uv: [0.0, 1.0] },
        Vertex { position: [1.0, -1.0, 1.0], color: white, uv: [1.0, 1.0] },
        Vertex { position: [1.0, 1.0, 1.0], color: white, uv: [1.0, 0.0] },
        Vertex { position: [-1.0, 1.0, 1.0], color: white, uv: [0.0, 0.0] },

        // Back
        Vertex { position: [-1.0, -1.0, -1.0], color: white, uv: [1.0, 1.0] },
        Vertex { position: [1.0, -1.0, -1.0], color: white, uv: [0.0, 1.0] },
        Vertex { position: [1.0, 1.0, -1.0], color: white, uv: [0.0, 0.0] },
        Vertex { position: [-1.0, 1.0, -1.0], color: white, uv: [1.0, 0.0] },

        // Right
        Vertex { position: [1.0, -1.0, -1.0], color: white, uv: [0.0, 1.0] },
        Vertex { position: [1.0, -1.0, 1.0], color: white, uv: [1.0, 1.0] },
        Vertex { position: [1.0, 1.0, 1.0], color: white, uv: [1.0, 0.0] },
        Vertex { position: [1.0, 1.0, -1.0], color: white, uv: [0.0, 0.0] },

        // Left
        Vertex { position: [-1.0, -1.0, -1.0], color: white, uv: [1.0, 1.0] },
        Vertex { position: [-1.0, -1.0, 1.0], color: white, uv: [0.0, 1.0] },
        Vertex { position: [-1.0, 1.0, 1.0], color: white, uv: [0.0, 0.0] },
        Vertex { position: [-1.0, 1.0, -1.0], color: white, uv: [1.0, 0.0] },

        // Top
        Vertex { position: [-1.0, 1.0, -1.0], color: white, uv: [0.0, 1.0] },
        Vertex { position: [-1.0, 1.0, 1.0], color: white, uv: [1.0, 1.0] },
        Vertex { position: [1.0, 1.0, 1.0], color: white, uv: [1.0, 0.0] },
        Vertex { position: [1.0, 1.0, -1.0], color: white, uv: [0.0, 0.0] },

        // Bottom
        Vertex { position: [-1.0, -1.0, -1.0], color: white, uv: [0.0, 1.0] },
        Vertex { position: [-1.0, -1.0, 1.0], color: white, uv: [1.0, 1.0] },
        Vertex { position: [1.0, -1.0, 1.0], color: white, uv: [1.0, 0.0] },
        Vertex { position: [1.0, -1.0, -1.0], color: white, uv: [0.0, 0.0] },
    ];

    let mut indices = Vec::new();

    for face in 0..6u16 {
        let base = face * 4;
        indices.extend_from_slice(&[
            base, base + 1, base + 2,
            base, base + 2, base + 3,
        ]);
    }

    (vertices, indices)
}

fn create_cube_pipeline(
    device: &wgpu::Device,
    queue: &wgpu::Queue,
    format: wgpu::TextureFormat,
) -> (
    wgpu::RenderPipeline,
    wgpu::Buffer,
    wgpu::Buffer,
    wgpu::Buffer,
    wgpu::BindGroup,
    wgpu::BindGroup,
    u32,
) {
    let shader = device.create_shader_module(
        wgpu::ShaderModuleDescriptor {
            label: Some("Voimare Textured Cube Shader"),
            source: wgpu::ShaderSource::Wgsl(SHADER.into()),
        },
    );

    let uniform_buffer = device.create_buffer_init(
        &wgpu::util::BufferInitDescriptor {
            label: Some("Voimare Camera Uniform"),
            contents: bytemuck::bytes_of(
                &Uniforms {
                    transform: Mat4::IDENTITY.to_cols_array_2d(),
                }
            ),
            usage: wgpu::BufferUsages::UNIFORM
                | wgpu::BufferUsages::COPY_DST,
        },
    );

    let uniform_layout = device.create_bind_group_layout(
        &wgpu::BindGroupLayoutDescriptor {
            label: Some("Voimare Uniform Layout"),
            entries: &[
                wgpu::BindGroupLayoutEntry {
                    binding: 0,
                    visibility: wgpu::ShaderStages::VERTEX,
                    ty: wgpu::BindingType::Buffer {
                        ty: wgpu::BufferBindingType::Uniform,
                        has_dynamic_offset: false,
                        min_binding_size: None,
                    },
                    count: None,
                }
            ],
        },
    );

    let uniform_bind_group = device.create_bind_group(
        &wgpu::BindGroupDescriptor {
            label: Some("Voimare Uniform Bind Group"),
            layout: &uniform_layout,
            entries: &[
                wgpu::BindGroupEntry {
                    binding: 0,
                    resource: uniform_buffer.as_entire_binding(),
                }
            ],
        },
    );

    let (texture_view, sampler) =
        create_grass_texture(device, queue);

    let texture_layout = device.create_bind_group_layout(
        &wgpu::BindGroupLayoutDescriptor {
            label: Some("Voimare Texture Layout"),
            entries: &[
                wgpu::BindGroupLayoutEntry {
                    binding: 0,
                    visibility: wgpu::ShaderStages::FRAGMENT,
                    ty: wgpu::BindingType::Texture {
                        sample_type: wgpu::TextureSampleType::Float {
                            filterable: true,
                        },
                        view_dimension: wgpu::TextureViewDimension::D2,
                        multisampled: false,
                    },
                    count: None,
                },
                wgpu::BindGroupLayoutEntry {
                    binding: 1,
                    visibility: wgpu::ShaderStages::FRAGMENT,
                    ty: wgpu::BindingType::Sampler(
                        wgpu::SamplerBindingType::Filtering
                    ),
                    count: None,
                },
            ],
        },
    );

    let texture_bind_group = device.create_bind_group(
        &wgpu::BindGroupDescriptor {
            label: Some("Voimare Texture Bind Group"),
            layout: &texture_layout,
            entries: &[
                wgpu::BindGroupEntry {
                    binding: 0,
                    resource: wgpu::BindingResource::TextureView(
                        &texture_view
                    ),
                },
                wgpu::BindGroupEntry {
                    binding: 1,
                    resource: wgpu::BindingResource::Sampler(
                        &sampler
                    ),
                },
            ],
        },
    );

    let pipeline_layout = device.create_pipeline_layout(
        &wgpu::PipelineLayoutDescriptor {
            label: Some("Voimare Textured Pipeline Layout"),
            bind_group_layouts: &[
                &uniform_layout,
                &texture_layout,
            ],
            push_constant_ranges: &[],
        },
    );

    let attributes = wgpu::vertex_attr_array![
        0 => Float32x3,
        1 => Float32x3,
        2 => Float32x2
    ];

    let vertex_layout = wgpu::VertexBufferLayout {
        array_stride: std::mem::size_of::<Vertex>()
            as wgpu::BufferAddress,
        step_mode: wgpu::VertexStepMode::Vertex,
        attributes: &attributes,
    };

    let pipeline = device.create_render_pipeline(
        &wgpu::RenderPipelineDescriptor {
            label: Some("Voimare Textured Cube Pipeline"),
            layout: Some(&pipeline_layout),

            vertex: wgpu::VertexState {
                module: &shader,
                entry_point: Some("vs_main"),
                compilation_options: Default::default(),
                buffers: &[vertex_layout],
            },

            primitive: wgpu::PrimitiveState {
                topology: wgpu::PrimitiveTopology::TriangleList,
                cull_mode: None,
                ..Default::default()
            },

            depth_stencil: Some(wgpu::DepthStencilState {
                format: DEPTH_FORMAT,
                depth_write_enabled: true,
                depth_compare: wgpu::CompareFunction::Less,
                stencil: Default::default(),
                bias: Default::default(),
            }),

            multisample: Default::default(),

            fragment: Some(wgpu::FragmentState {
                module: &shader,
                entry_point: Some("fs_main"),
                compilation_options: Default::default(),
                targets: &[
                    Some(wgpu::ColorTargetState {
                        format,
                        blend: Some(wgpu::BlendState::REPLACE),
                        write_mask: wgpu::ColorWrites::ALL,
                    })
                ],
            }),

            multiview: None,
            cache: None,
        },
    );

    let (vertices, indices) = create_cube_vertices();

    let vertex_buffer = device.create_buffer_init(
        &wgpu::util::BufferInitDescriptor {
            label: Some("Voimare Cube Vertices"),
            contents: bytemuck::cast_slice(&vertices),
            usage: wgpu::BufferUsages::VERTEX,
        },
    );

    let index_buffer = device.create_buffer_init(
        &wgpu::util::BufferInitDescriptor {
            label: Some("Voimare Cube Indices"),
            contents: bytemuck::cast_slice(&indices),
            usage: wgpu::BufferUsages::INDEX,
        },
    );

    (
        pipeline,
        vertex_buffer,
        index_buffer,
        uniform_buffer,
        uniform_bind_group,
        texture_bind_group,
        indices.len() as u32,
    )
}

fn draw_frame(state: &RendererState) -> bool {
    let elapsed = START_TIME
        .get_or_init(Instant::now)
        .elapsed()
        .as_secs_f32();

    let aspect = state.config.width as f32
        / state.config.height.max(1) as f32;

    let model =
        Mat4::from_rotation_y(elapsed)
        * Mat4::from_rotation_x(elapsed * 0.65);

    let camera_view = Mat4::look_at_rh(
        Vec3::new(3.0, 2.5, 4.0),
        Vec3::ZERO,
        Vec3::Y,
    );

    let projection = Mat4::perspective_rh(
        45.0_f32.to_radians(),
        aspect,
        0.1,
        100.0,
    );

    let uniforms = Uniforms {
        transform: (
            projection * camera_view * model
        ).to_cols_array_2d(),
    };

    state.queue.write_buffer(
        &state.uniform_buffer,
        0,
        bytemuck::bytes_of(&uniforms),
    );

    let frame = match state.surface.get_current_texture() {
        Ok(frame) => frame,
        Err(_) => {
            state.surface.configure(
                &state.device,
                &state.config,
            );
            return false;
        }
    };

    let view = frame.texture.create_view(
        &wgpu::TextureViewDescriptor::default()
    );

    let mut encoder = state.device.create_command_encoder(
        &wgpu::CommandEncoderDescriptor {
            label: Some("Voimare Textured Cube Encoder"),
        }
    );

    {
        let mut pass = encoder.begin_render_pass(
            &wgpu::RenderPassDescriptor {
                label: Some("Voimare Textured Render Pass"),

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

                depth_stencil_attachment: Some(
                    wgpu::RenderPassDepthStencilAttachment {
                        view: &state.depth_view,
                        depth_ops: Some(wgpu::Operations {
                            load: wgpu::LoadOp::Clear(1.0),
                            store: wgpu::StoreOp::Store,
                        }),
                        stencil_ops: None,
                    }
                ),

                timestamp_writes: None,
                occlusion_query_set: None,
            }
        );

        pass.set_pipeline(&state.pipeline);
        pass.set_bind_group(0, &state.uniform_bind_group, &[]);
        pass.set_bind_group(1, &state.texture_bind_group, &[]);
        pass.set_vertex_buffer(0, state.vertex_buffer.slice(..));
        pass.set_index_buffer(
            state.index_buffer.slice(..),
            wgpu::IndexFormat::Uint16,
        );

        pass.draw_indexed(
            0..state.index_count,
            0,
            0..1,
        );
    }

    state.queue.submit(
        std::iter::once(encoder.finish())
    );

    frame.present();
    true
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

    let (
        pipeline,
        vertex_buffer,
        index_buffer,
        uniform_buffer,
        uniform_bind_group,
        texture_bind_group,
        index_count,
    ) = create_cube_pipeline(
        &device,
        &queue,
        format,
    );

    let depth_view = create_depth_view(
        &device,
        width,
        height,
    );

    let state = RendererState {
        surface,
        device,
        queue,
        config,
        pipeline,
        vertex_buffer,
        index_buffer,
        uniform_buffer,
        uniform_bind_group,
        texture_bind_group,
        depth_view,
        index_count,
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

// Opens the copied Bedrock world read-only and counts real render chunks.
#[no_mangle]
pub extern "system" fn Java_com_voimare_client_MainActivity_nativeInspectWorld(
    mut env: JNIEnv,
    _class: JClass,
    java_path: JString,
) -> jint {
    let world_path = match env.get_string(&java_path) {
        Ok(value) => value.to_string_lossy().into_owned(),
        Err(_) => return -10,
    };

    let world = match BedrockWorld::open_blocking(
        &world_path,
        OpenOptions::default(),
    ) {
        Ok(world) => world,
        Err(_) => return -11,
    };

    let chunks = match world.list_render_chunk_positions_blocking(
        WorldScanOptions {
            threading: WorldThreadingOptions::Single,
            ..WorldScanOptions::default()
        },
    ) {
        Ok(chunks) => chunks,
        Err(_) => return -12,
    };

    chunks.len().min(i32::MAX as usize) as jint
}

// VM Client Kotlin-to-Rust bridge.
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
) -> jstring {
    env.new_string("VM native integration core online")
        .expect("Could not create native status string")
        .into_raw()
}

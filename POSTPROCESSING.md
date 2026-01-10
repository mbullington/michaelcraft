# Post-Processing Pipeline

This document describes how Michaelcraft's post-processing system hooks into Minecraft's rendering pipeline and the effects it applies.

## Minecraft 1.12.2 Rendering Overview

Minecraft's rendering is orchestrated by `EntityRenderer`. The key method is `updateCameraAndRender()` which calls `renderWorldPass()` for each render pass:

```
updateCameraAndRender(partialTicks)
└── renderWorld(partialTicks)
    └── renderWorldPass(pass, partialTicks, finishTimeNano)
        ├── GlStateManager.clear(16640)  // Clear color + depth
        ├── [Render terrain, entities, particles]
        ├── GlStateManager.clear(256)    // Clear depth ONLY ← Our hook point
        └── [Render hand/held items]
```

**Key constants:**
- Near plane: `0.05`
- Far plane: `renderDistance * 16 * sqrt(2)` (~22.6 blocks per chunk of render distance)
- Default FOV: 70° (35° half-angle)

## Mixin Injection Point

**File:** `src/main/java/net/mbullington/michaelcraft/mixin/client/MixinEntityRenderer.java`

We inject into `renderWorldPass` at the second `GlStateManager.clear()` call (ordinal 1), which clears only the depth buffer. This is the perfect moment because:

1. The world has finished rendering (terrain, entities, particles)
2. The depth buffer contains complete scene geometry
3. The hand hasn't rendered yet (won't be affected by post-processing)

```java
@Inject(method = "renderWorldPass",
        at = @At(value = "INVOKE",
                 target = "Lnet/minecraft/client/renderer/GlStateManager;clear(I)V",
                 ordinal = 1,
                 shift = At.Shift.BEFORE))
private void michaelcraft$captureDepthAndApplyPostProcess(...)
```

The injection:
1. Copies the depth texture before Minecraft clears it
2. Runs the full post-processing pipeline
3. Returns control to Minecraft, which then renders the hand on top

## Pipeline Order

**File:** `src/main/java/net/mbullington/michaelcraft/client/postprocess/PostProcessPipeline.java`

```
┌─────────────────────────────────────────────────────────────────┐
│                    Minecraft Main Framebuffer                    │
│                      (gamma-encoded sRGB)                        │
└─────────────────────────────────────────────────────────────────┘
                              │
                              ▼
┌─────────────────────────────────────────────────────────────────┐
│                    1. Copy to Work Buffer                        │
└─────────────────────────────────────────────────────────────────┘
                              │
                              ▼
┌─────────────────────────────────────────────────────────────────┐
│                    2. Sun Shafts (if enabled)                    │
│  ┌────────────────────────────────────────────────────────────┐ │
│  │ Pass 1: Occlusion Mask (half-res)                          │ │
│  │   Sky pixels = white, geometry = black                      │ │
│  │   Uses smoothstep for soft edges at depth boundaries        │ │
│  └────────────────────────────────────────────────────────────┘ │
│  ┌────────────────────────────────────────────────────────────┐ │
│  │ Pass 2: Radial Blur (half-res)                             │ │
│  │   64-sample ray march toward sun position                   │ │
│  │   Interleaved gradient noise dithering                      │ │
│  │   Distance-based falloff for smooth transitions             │ │
│  └────────────────────────────────────────────────────────────┘ │
└─────────────────────────────────────────────────────────────────┘
                              │
                              ▼
┌─────────────────────────────────────────────────────────────────┐
│                    3. Bloom Passes (if enabled)                  │
│  ┌────────────────────────────────────────────────────────────┐ │
│  │ Phase 1: Downsample Pyramid                                 │ │
│  │   Mip 0: sRGB→Linear decode, threshold extract, sky atten  │ │
│  │   Mip 1-5: Progressive 2x downsamples (13-tap filter)      │ │
│  └────────────────────────────────────────────────────────────┘ │
│  ┌────────────────────────────────────────────────────────────┐ │
│  │ Phase 2: Upsample Pyramid                                   │ │
│  │   Mip 5→0: Progressive upsamples (tent filter)             │ │
│  │   Additive blending accumulates glow across levels          │ │
│  └────────────────────────────────────────────────────────────┘ │
└─────────────────────────────────────────────────────────────────┘
                              │
                              ▼
┌─────────────────────────────────────────────────────────────────┐
│                    4. Composite Pass                             │
│  ┌────────────────────────────────────────────────────────────┐ │
│  │ a. Convert input sRGB → Linear                              │ │
│  │ b. Apply SSAO (darken corners/crevices)                     │ │
│  │ c. Apply Contact Shadows (screen-space sun shadows)         │ │
│  │ d. Apply edge highlighting (subtle outlines)                │ │
│  │ e. Add bloom (in linear space)                              │ │
│  │ f. Tonemap HDR → SDR (Reinhard-Jodie)                       │ │
│  │ g. Add sun shafts (screen blend for natural mixing)         │ │
│  │ h. Convert Linear → sRGB                                    │ │
│  └────────────────────────────────────────────────────────────┘ │
└─────────────────────────────────────────────────────────────────┘
                              │
                              ▼
┌─────────────────────────────────────────────────────────────────┐
│                    5. CMAA Anti-Aliasing (if enabled)           │
│  ┌────────────────────────────────────────────────────────────┐ │
│  │ Pass 1: Edge Detection                                      │ │
│  │   Luma-based with adaptive threshold                        │ │
│  │   Output: edge flags (4-bit) + luma per pixel               │ │
│  └────────────────────────────────────────────────────────────┘ │
│  ┌────────────────────────────────────────────────────────────┐ │
│  │ Pass 2: Morphological Blending                              │ │
│  │   Shape classification (L-shapes, lines, Z-shapes)          │ │
│  │   Intelligent blend weights per edge type                   │ │
│  └────────────────────────────────────────────────────────────┘ │
└─────────────────────────────────────────────────────────────────┘
                              │
                              ▼
┌─────────────────────────────────────────────────────────────────┐
│                    6. Copy Back to Main Buffer                   │
└─────────────────────────────────────────────────────────────────┘
                              │
                              ▼
┌─────────────────────────────────────────────────────────────────┐
│                    Minecraft Renders Hand                        │
│                    (unaffected by post-processing)               │
└─────────────────────────────────────────────────────────────────┘
```

## Shader Files

All shaders are in `src/main/resources/assets/michaelcraft/shaders/post/`:

| File | Purpose |
|------|---------|
| `fullscreen.vsh` | Universal fullscreen quad vertex shader |
| `composite.fsh` | Main composite pass (SSAO, contact shadows, edge highlight, bloom blend, sun shafts, tonemap) |
| `bloom_downsample.fsh` | Threshold extraction + 13-tap box filter downsample |
| `bloom_upsample.fsh` | Tent filter upsample with additive blending |
| `sunshaft_occlusion.fsh` | Render sky/geometry occlusion mask for sun shafts |
| `sunshaft_blur.fsh` | Radial blur toward sun with dithering and falloff |
| `cmaa_edge.fsh` | Edge detection with local contrast adaptation |
| `cmaa_blend.fsh` | Morphological blending based on edge shapes |

## Effects

### Bloom

COD:AW-style bloom pyramid with threshold extraction:

- **Threshold:** Extracts pixels above brightness threshold (default 0.85 in linear space)
- **Soft knee:** Smooth transition around threshold (default 0.25)
- **Color space:** Entire bloom chain operates in linear space

The 13-tap box filter provides 36 effective samples via bilinear filtering, reducing temporal flickering.

### Sun Shafts (God Rays)

GPU Gems 3 style implementation based on "Volumetric Light Scattering as a Post-Process":

**Pass 1 - Occlusion Mask:**
- Renders to half-resolution buffer
- Sky pixels = white (depth ≥ 0.9999), geometry = black
- Uses `smoothstep(0.9990, 0.9999, depth)` for soft edges at boundaries

**Pass 2 - Radial Blur:**
- 64-sample ray march from each pixel toward the sun
- Exponential decay along ray (density 0.96, decay 0.97)
- Interleaved gradient noise dithering reduces banding
- Distance-based falloff for smooth transition when looking away from sun
- Screen blend compositing for natural light mixing

**Parameters (in sunshaft_blur.fsh):**
| Parameter | Value | Description |
|-----------|-------|-------------|
| `NUM_SAMPLES` | 64 | Ray march steps |
| `DENSITY` | 0.96 | Step size multiplier |
| `DECAY` | 0.97 | Light falloff per step |
| `WEIGHT` | 0.08 | Sample contribution |
| `EXPOSURE` | 0.18 | Final brightness |

**Sun position calculation:** Captured from `RenderGlobal` during sky rendering via mixin. The celestial modelview matrix transforms the sun position (0, 100, 0) to view space, then projected to screen coordinates.

### SSAO (Screen-Space Ambient Occlusion)

Intel ASSAO-style implementation:

- 16 Poisson-disc samples per pixel
- World-space radius with screen-space projection
- Depth-aware falloff
- Darkens corners and crevices naturally

### Contact Shadows

Screen-space ray marching toward the sun to create short-range shadows:

- Ray marches in view space, projecting each step to screen space
- 16 steps with interleaved gradient noise dithering
- Coordinate system conversion (OpenGL view space → depth-based system)
- Multiple fade mechanisms to reduce screen-space artifacts:
  - Screen edge fade (15% from edges)
  - Ray sample edge fade
  - Surface angle fade (grazing angles)
  - Distance fade (2-15 blocks from camera)
- Disabled underground via sky light level check

**Parameters (in composite.fsh):**
| Parameter | Value | Description |
|-----------|-------|-------------|
| `CONTACT_SHADOW_STEPS` | 16 | Ray march steps |
| `CONTACT_SHADOW_MAX_DIST` | 10.0 | Max shadow distance (blocks) |
| `CONTACT_SHADOW_THICKNESS` | 1.0 | Occluder depth tolerance |
| `CONTACT_SHADOW_INTENSITY` | 0.5 | Shadow darkness |
| `CONTACT_SHADOW_FADE_START` | 2.0 | Distance fade start |
| `CONTACT_SHADOW_FADE_END` | 15.0 | Distance fade end |

**Limitations:** Only shadows from on-screen geometry (inherent to screen-space techniques).

### Auto-Exposure

Filmic temporal auto-exposure that smoothly adapts to scene brightness changes (e.g., walking from bright outdoors into a dark cave):

- **Luminance sampling:** Reads average luminance from lowest bloom mip via GPU readback
- **Temporal smoothing:** Exponential decay with ~0.25s adaptation time
- **Exposure range:** Clamped between 0.5 and 8.0
- **Target middle gray:** 0.18 (standard photographic middle gray)

Algorithm:
```
targetLuminance = sampleLowestBloomMip()
targetExposure = clamp(targetMiddleGray / targetLuminance, minExposure, maxExposure)
currentExposure = lerp(currentExposure, targetExposure, 1 - exp(-deltaTime * adaptationSpeed))
```

The 1-2 frame latency from GPU readback is acceptable since we're smoothing over 0.25s anyway.

### Tonemapping

Reinhard-Jodie variant that preserves color saturation better than standard Reinhard:

```glsl
vec3 tv = v / (1.0 + v);           // Per-channel Reinhard
float l = luminance(v);
return mix(v / (1.0 + l), tv, tv); // Blend for saturation preservation
```

Exposure is applied before tonemapping, controlled either by auto-exposure or a fixed default value (1.8).

### Edge Highlighting

Sobel-based depth edge detection:

- Brightens depth discontinuities for subtle outline effect
- Distance-faded (stronger near camera)
- Threshold-based with smooth falloff

### CMAA (Conservative Morphological Anti-Aliasing)

Intel CMAA2-style implementation:

**Pass 1 - Edge Detection:**
- Luma-based comparison (Rec. 601)
- Local contrast adaptation (raises threshold in complex areas)
- 4-direction edge flags packed into texture

**Pass 2 - Morphological Blending:**
- Shape classification: L-shapes, lines, Z-shapes
- Intelligent blend weights:
  - L-corners: 1.3x (needs more blending)
  - Lines: 0.25x (preserve thin features)
  - Complex junctions: dampened
- Conservative by default (preserves detail)

## Depth Buffer Access

The mod adds a `michaelcraft$depthTexture` field to Minecraft's `Framebuffer` class via coremod. The depth is:

1. Captured before Minecraft clears it (via mixin)
2. Copied to a separate texture (`depthTextureCopy`)
3. Used by SSAO, edge detection, bloom sky masking, and normal reconstruction

**Normal Reconstruction:** 5-tap method by atyuwen - reconstructs surface normals from depth gradients at discontinuities.

## Configuration

### Runtime Toggles (Java)

Feature toggles in `PostProcessPipeline.java`:

| Toggle | Default | Description |
|--------|---------|-------------|
| `enableBloom` | true | Enable bloom effect |
| `enableTonemapping` | true | Enable HDR→SDR tonemapping |
| `enableSSAO` | true | Enable ambient occlusion |
| `enableContactShadows` | true | Enable screen-space contact shadows |
| `enableEdgeHighlight` | true | Enable edge brightening |
| `enableCMAA` | true | Enable anti-aliasing |
| `enableSunShafts` | true | Enable volumetric sun shafts |
| `enableAutoExposure` | true | Enable temporal auto-exposure adaptation |
| `debugView` | 0 | Debug visualization (0=off, 1=depth, 2=normals, 3=SSAO) |

### Shader Constants (#define)

All intensity/threshold values are now `#define` constants in shaders for easier tuning:

**composite.fsh:**
| Constant | Value | Description |
|----------|-------|-------------|
| `BLOOM_INTENSITY` | 0.4 | Bloom contribution strength |
| `SSAO_INTENSITY` | 0.7 | AO darkening strength |
| `SSAO_RADIUS` | 1.5 | World-space sample radius |
| `SSAO_BIAS` | 0.025 | Depth bias |
| `EDGE_INTENSITY` | 0.5 | Edge brightness boost |
| `EDGE_THRESHOLD` | 0.3 | Edge detection threshold |

**Auto-exposure parameters (Java):**
| Parameter | Value | Description |
|-----------|-------|-------------|
| `adaptationSpeed` | 4.0 | 1/time for ~0.25s adaptation |
| `minExposure` | 0.5 | Minimum exposure clamp |
| `maxExposure` | 8.0 | Maximum exposure clamp |
| `targetMiddleGray` | 0.18 | Target average luminance |
| `defaultExposure` | 1.8 | Exposure when auto-exposure disabled |

**bloom_downsample.fsh:**
| Constant | Value | Description |
|----------|-------|-------------|
| `BLOOM_THRESHOLD` | 0.85 | Brightness threshold (linear space) |
| `BLOOM_KNEE` | 0.25 | Soft transition zone |
| `SKY_BLOOM_ATTENUATION` | 0.10 | Sky bloom reduction |

**bloom_upsample.fsh:**
| Constant | Value | Description |
|----------|-------|-------------|
| `FILTER_RADIUS` | 1.5 | Blur radius multiplier |

**cmaa_edge.fsh:**
| Constant | Value | Description |
|----------|-------|-------------|
| `EDGE_THRESHOLD` | 0.10 | Luma edge threshold |
| `LOCAL_CONTRAST_ADAPTATION` | 0.10 | Adaptive threshold factor |

**cmaa_blend.fsh:**
| Constant | Value | Description |
|----------|-------|-------------|
| `BLEND_STRENGTH` | 0.10 | Base blend amount |
| `L_SHAPE_BOOST` | 1.3 | Corner enhancement |
| `LINE_DAMPEN` | 0.25 | Thin feature preservation |

## Debug Views

Set `debugView` to visualize intermediate buffers:

| Mode | View | Description |
|------|------|-------------|
| 0 | Normal | Full post-processing |
| 1 | Depth | Linearized depth (white = far) |
| 2 | Normals | Reconstructed surface normals (RGB = XYZ) |
| 3 | SSAO | Ambient occlusion only (white = no occlusion) |

Use `PostProcessPipeline.getInstance().cycleDebugView()` to cycle through modes.

## Texture Formats

| Texture | Format | Purpose |
|---------|--------|---------|
| Bloom mips | RGBA16F | HDR precision across pyramid |
| CMAA edge | RGBA8 | Edge flags + luma storage |
| Depth copy | DEPTH_COMPONENT24 | Standard depth precision |
| Work buffers | RGBA8 | Intermediate rendering |

## Acknowledgements

### Papers & Techniques

- **"Volumetric Light Scattering as a Post-Process"**
  Kenny Mitchell, GPU Gems 3 Chapter 13, NVIDIA Corporation
  https://developer.nvidia.com/gpugems/gpugems3/part-ii-light-and-shadows/chapter-13-volumetric-light-scattering-post-process
  *Sun shafts implementation (occlusion mask + radial blur toward light source)*

- **"Next Generation Post Processing in Call of Duty: Advanced Warfare"**
  Jorge Jimenez, SIGGRAPH 2014, Sledgehammer Games
  https://www.iryoku.com/next-generation-post-processing-in-call-of-duty-advanced-warfare/
  *Bloom downsample/upsample pyramid technique (13-tap filter, tent upsample)*

- **"Accurate Normal Reconstruction from Depth Buffer"**
  atyuwen
  https://atyuwen.github.io/posts/normal-reconstruction/
  *5-tap method for perspective-correct normal reconstruction at depth discontinuities*

- **Intel ASSAO (Adaptive Screen Space Ambient Occlusion)**
  Copyright (c) 2016, Intel Corporation (MIT License)
  *The `calculatePixelObscurance` function is adapted from Intel's ASSAO implementation*

- **Intel CMAA2 (Conservative Morphological Anti-Aliasing 2)**
  Intel Corporation
  *Luma-based edge detection, local contrast adaptation, shape classification, blend weight computation*

- **Reinhard-Jodie Tonemapping**
  Variant of Reinhard tonemapping with improved saturation preservation

- **"Screen Space Shadows"**
  Panos Karabelas
  https://panoskarabelas.com/posts/screen_space_shadows/
  *Contact shadow ray marching approach, depth comparison techniques*

- **"Depth Buffer Raymarching for Contact Shadows, SSGI, SSR"**
  Tomasz Stachowiak (h3r2tic)
  https://gist.github.com/h3r2tic/9c8356bdaefbe80b1a22ae0aaee192db
  *Nonlinear depth comparison, texel-aligned stepping, self-intersection avoidance*

### Reference Implementations

- **Extended Shaders** by FirEmerald
  https://github.com/FirEmerald/Extended-Shaders
  *Reference for shader integration in Minecraft 1.12.2 modding*

### Standard Algorithms

- **Sobel Edge Detection** - Classical image processing technique for gradient detection
- **Perceptual Luminance** - Rec. 709 (bloom) and Rec. 601 (CMAA) standards

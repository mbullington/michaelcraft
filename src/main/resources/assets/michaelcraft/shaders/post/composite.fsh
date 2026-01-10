#version 130

// Composite post-processing shader
// Combines: SSAO, Bloom, Reinhard Tonemapping

in vec2 texCoord;
out vec4 fragColor;

uniform sampler2D colorTex;
uniform sampler2D depthTex;
uniform sampler2D bloomTex;
uniform sampler2D sunShaftTex;
uniform int hasDepth;
uniform int hasBloom;
uniform int hasSunShafts;

uniform float near;
uniform float far;
uniform float fov;
uniform vec2 texelSize;
uniform vec2 resolution;

// Feature toggles (controlled from Java)
uniform int enableBloom;
uniform int enableTonemapping;
uniform int enableSSAO;
uniform int enableEdgeHighlight;
uniform int enableContactShadows;

// Sun direction for contact shadows (view space, normalized)
uniform vec3 sunDirection;
uniform int hasSunDirection;

// Debug view mode: 0 = off, 1 = depth, 2 = normals, 3 = SSAO only
uniform int debugView;

// Auto-exposure (controlled from Java)
uniform float exposure;

// Sky light level at player position (0.0 = underground, 1.0 = full sky)
uniform float skyLightLevel;

// ============================================================================
// Shader Constants (tunable via #define)
// ============================================================================

// Bloom
#define BLOOM_INTENSITY 0.4

// SSAO
#define SSAO_INTENSITY 0.7
#define SSAO_RADIUS 1.5
#define SSAO_BIAS 0.025
#define SSAO_SAMPLES 16

// Edge highlighting
#define EDGE_INTENSITY 0.5
#define EDGE_THRESHOLD 0.3
#define EDGE_FADE_START 3.0
#define EDGE_FADE_END 20.0

// Contact Shadows
#define CONTACT_SHADOW_STEPS 16
#define CONTACT_SHADOW_MAX_DIST 10.0    // Max shadow cast distance in blocks
#define CONTACT_SHADOW_THICKNESS 0.5    // Depth tolerance for detecting occluders (tighter = less floating)
#define CONTACT_SHADOW_INTENSITY 0.5    // Shadow darkness (0=none, 1=black)
#define CONTACT_SHADOW_FADE_START 2.0   // Start fading shadows at this distance
#define CONTACT_SHADOW_FADE_END 15.0    // Fully fade shadows at this distance

const float PI = 3.14159265359;

// ============================================================================
// Reinhard-Jodie Tonemapping
// ============================================================================

float luminance(vec3 color) {
    return dot(color, vec3(0.2126, 0.7152, 0.0722));
}

vec3 tonemapReinhardJodie(vec3 color) {
    vec3 v = color * exposure;
    float l = luminance(v);
    vec3 tv = v / (1.0 + v);
    return mix(v / (1.0 + l), tv, tv);
}

vec3 sdrToLinearHDR(vec3 sdr) {
    // Fast sRGB to linear approximation using x^2
    // Accurate gamma is 2.2, x^2 gives ~3% max error but is much faster
    return sdr * sdr;
}

vec3 linearToSdr(vec3 linear) {
    // Fast linear to sRGB approximation using sqrt
    // Accurate is pow(x, 1/2.2), sqrt gives ~3% max error but is much faster
    return sqrt(linear);
}

// ============================================================================
// Depth utilities
// ============================================================================

// Precomputed depth linearization constants (set once per frame in main())
// These avoid recalculating the same values for every linearizeDepth call
float depthA;  // 2.0 * near * far
float depthB;  // far + near
float depthC;  // far - near

float linearizeDepth(float depth) {
    // Original: (2.0 * near * far) / (far + near - depth * (far - near))
    // Using precomputed constants: depthA / (depthB - depth * depthC)
    return depthA / (depthB - depth * depthC);
}

// Batch linearize 4 depth values at once using vec4
vec4 linearizeDepth4(vec4 depths) {
    return depthA / (depthB - depths * depthC);
}

float linearizeDepthNormalized(float depth) {
    float lin = linearizeDepth(depth);
    return lin / far;
}

vec3 getViewPos(vec2 uv) {
    float depth = texture(depthTex, uv).r;
    if (depth >= 0.9999) return vec3(0.0, 0.0, far);

    float linearDepth = linearizeDepth(depth);
    float aspect = resolution.x / resolution.y;
    float tanHalfFov = tan(radians(fov * 0.5));

    vec2 ndc = uv * 2.0 - 1.0;
    vec3 viewPos;
    viewPos.x = ndc.x * linearDepth * tanHalfFov * aspect;
    viewPos.y = ndc.y * linearDepth * tanHalfFov;
    viewPos.z = linearDepth;

    return viewPos;
}

// ============================================================================
// Normal reconstruction (5-tap method by atyuwen)
// ============================================================================

vec3 reconstructNormal(vec2 uv, vec3 viewPos) {
    float depth = linearizeDepth(texture(depthTex, uv).r);

    // Sample raw depths first, then batch linearize
    vec4 rawH = vec4(
        texture(depthTex, uv - vec2(texelSize.x, 0.0)).r,
        texture(depthTex, uv + vec2(texelSize.x, 0.0)).r,
        texture(depthTex, uv - vec2(2.0 * texelSize.x, 0.0)).r,
        texture(depthTex, uv + vec2(2.0 * texelSize.x, 0.0)).r
    );
    vec4 H = linearizeDepth4(rawH);

    vec4 rawV = vec4(
        texture(depthTex, uv - vec2(0.0, texelSize.y)).r,
        texture(depthTex, uv + vec2(0.0, texelSize.y)).r,
        texture(depthTex, uv - vec2(0.0, 2.0 * texelSize.y)).r,
        texture(depthTex, uv + vec2(0.0, 2.0 * texelSize.y)).r
    );
    vec4 V = linearizeDepth4(rawV);

    vec2 he = abs((H.xy * H.zw) / (2.0 * H.zw - H.xy) - depth);
    vec2 ve = abs((V.xy * V.zw) / (2.0 * V.zw - V.xy) - depth);

    vec3 hDeriv, vDeriv;

    if (he.x > he.y) {
        vec3 posRight = getViewPos(uv + vec2(texelSize.x, 0.0));
        hDeriv = posRight - viewPos;
    } else {
        vec3 posLeft = getViewPos(uv - vec2(texelSize.x, 0.0));
        hDeriv = viewPos - posLeft;
    }

    if (ve.x > ve.y) {
        vec3 posUp = getViewPos(uv + vec2(0.0, texelSize.y));
        vDeriv = posUp - viewPos;
    } else {
        vec3 posDown = getViewPos(uv - vec2(0.0, texelSize.y));
        vDeriv = viewPos - posDown;
    }

    return normalize(cross(vDeriv, hDeriv));
}

// ============================================================================
// SSAO (Intel ASSAO style)
// ============================================================================

float calculatePixelObscurance(vec3 pixelNormal, vec3 hitDelta, float falloffSq) {
    float lengthSq = dot(hitDelta, hitDelta);
    float NdotD = dot(pixelNormal, hitDelta) / sqrt(lengthSq);
    float falloffMult = max(0.0, lengthSq * falloffSq + 1.0);
    return max(0.0, NdotD - SSAO_BIAS) * falloffMult;
}

float calculateAO(vec2 uv) {
    float depth = texture(depthTex, uv).r;
    if (depth >= 0.9999) return 1.0;

    vec3 viewPos = getViewPos(uv);
    vec3 normal = reconstructNormal(uv, viewPos);

    float worldRadius = SSAO_RADIUS;
    float screenRadius = (worldRadius / viewPos.z) * resolution.y * 0.5;
    screenRadius = clamp(screenRadius, 3.0, 100.0);

    float falloffSq = -1.0 / (worldRadius * worldRadius);

    float obscuranceSum = 0.0;
    float weightSum = 0.0;

    vec2 samplePattern[16] = vec2[](
        vec2(0.53812504, 0.18565957), vec2(0.13790712, 0.24864247),
        vec2(0.33715037, 0.56794053), vec2(-0.6999805, -0.04511441),
        vec2(0.06896307, -0.15983082), vec2(0.056099437, 0.006954967),
        vec2(-0.014653638, 0.14027752), vec2(0.010019933, -0.1924225),
        vec2(-0.35775623, -0.5301969), vec2(-0.3169221, 0.106360726),
        vec2(0.010350345, -0.58698344), vec2(-0.08972908, -0.49408212),
        vec2(0.43046576, 0.22931166), vec2(-0.17089668, 0.13485276),
        vec2(0.07571262, 0.0039258245), vec2(-0.032950122, -0.09508706)
    );

    // Use interleaved gradient noise for sample dithering (faster than full sin/cos rotation)
    // This produces high-quality noise that varies smoothly across pixels
    vec3 magic = vec3(0.06711056, 0.00583715, 52.9829189);
    float noise = fract(magic.z * fract(dot(gl_FragCoord.xy, magic.xy)));

    // Compute rotation matrix once per pixel using noise (not per sample)
    float rotAngle = noise * PI * 2.0;
    float cosRot = cos(rotAngle);
    float sinRot = sin(rotAngle);

    for (int i = 0; i < SSAO_SAMPLES; i++) {
        // Apply the pre-computed rotation to each sample
        vec2 rotatedSample = vec2(
            samplePattern[i].x * cosRot - samplePattern[i].y * sinRot,
            samplePattern[i].x * sinRot + samplePattern[i].y * cosRot
        );
        vec2 sampleOffset = rotatedSample * screenRadius * texelSize;
        vec2 sampleUV = clamp(uv + sampleOffset, vec2(0.001), vec2(0.999));

        vec3 samplePos = getViewPos(sampleUV);
        vec3 hitDelta = samplePos - viewPos;

        float obscurance = calculatePixelObscurance(normal, hitDelta, falloffSq);
        obscuranceSum += obscurance;
        weightSum += 1.0;
    }

    float ao = obscuranceSum / weightSum;
    ao *= SSAO_INTENSITY;

    return clamp(1.0 - ao, 0.0, 1.0);
}

// ============================================================================
// Edge Highlighting (Sobel-based depth edge detection)
// ============================================================================

float detectEdge(vec2 uv, float centerLinearDepth) {
    // Sample raw depths in batches for efficient linearization
    vec4 rawCorners = vec4(
        texture(depthTex, uv + texelSize * vec2(-1.0, -1.0)).r,  // d00
        texture(depthTex, uv + texelSize * vec2( 1.0, -1.0)).r,  // d20
        texture(depthTex, uv + texelSize * vec2(-1.0,  1.0)).r,  // d02
        texture(depthTex, uv + texelSize * vec2( 1.0,  1.0)).r   // d22
    );
    vec4 rawEdges = vec4(
        texture(depthTex, uv + texelSize * vec2( 0.0, -1.0)).r,  // d10
        texture(depthTex, uv + texelSize * vec2(-1.0,  0.0)).r,  // d01
        texture(depthTex, uv + texelSize * vec2( 1.0,  0.0)).r,  // d21
        texture(depthTex, uv + texelSize * vec2( 0.0,  1.0)).r   // d12
    );

    // Batch linearize
    vec4 corners = linearizeDepth4(rawCorners);
    vec4 edges = linearizeDepth4(rawEdges);

    // Unpack for Sobel calculation
    float d00 = corners.x, d20 = corners.y, d02 = corners.z, d22 = corners.w;
    float d10 = edges.x, d01 = edges.y, d21 = edges.z, d12 = edges.w;

    float sobelX = d00 + 2.0*d01 + d02 - d20 - 2.0*d21 - d22;
    float sobelY = d00 + 2.0*d10 + d20 - d02 - 2.0*d12 - d22;

    // Use passed-in center depth to avoid redundant sample
    float edge = sqrt(sobelX*sobelX + sobelY*sobelY) / max(centerLinearDepth * 0.1, 0.1);

    return edge;
}

// ============================================================================
// Contact Shadows (Screen-space ray marching toward sun)
// ============================================================================

// Project view-space position to screen UV
// viewPos uses positive Z = distance from camera (same as getViewPos)
vec2 viewToScreen(vec3 viewPos) {
    float aspect = resolution.x / resolution.y;
    float tanHalfFov = tan(radians(fov * 0.5));
    vec2 ndc;
    ndc.x = viewPos.x / (viewPos.z * tanHalfFov * aspect);
    ndc.y = viewPos.y / (viewPos.z * tanHalfFov);
    return ndc * 0.5 + 0.5;
}

// Convert linear depth back to nonlinear (hyperbolic) depth buffer value
float delinearizeDepth(float linearZ) {
    // Inverse of linearizeDepth: z = (2*near*far) / (far+near - depth*(far-near))
    // Solving for depth: depth = (far+near - 2*near*far/z) / (far-near)
    return (far + near - 2.0 * near * far / linearZ) / (far - near);
}

float calculateContactShadow(vec2 uv, vec3 viewPos, vec3 normal) {
    // Early out if no sun direction
    if (hasSunDirection == 0) return 0.0;

    // Disable contact shadows underground (no sky light)
    if (skyLightLevel < 0.5) return 0.0;

    // Convert sun direction to our coordinate system
    // sunDirection is in OpenGL view space (-Z forward)
    // viewPos from getViewPos uses +Z = depth (distance from camera)
    // So we need to flip Z for the light direction
    vec3 lightDir = vec3(sunDirection.x, sunDirection.y, -sunDirection.z);

    // Check if surface faces the sun
    vec3 adjustedNormal = vec3(normal.x, normal.y, -normal.z);
    float NdotL = dot(adjustedNormal, sunDirection);
    if (NdotL <= 0.0) return 0.0;

    // Calculate texel size in screen space for stepping
    vec2 texelSize = 1.0 / resolution;

    // Offset starting position along normal to avoid self-shadowing
    vec3 rayStart = viewPos + normal * 0.2;

    // Calculate step size in view space
    float stepSize = CONTACT_SHADOW_MAX_DIST / float(CONTACT_SHADOW_STEPS);

    // Add jitter to reduce banding (interleaved gradient noise)
    vec3 magic = vec3(0.06711056, 0.00583715, 52.9829189);
    float jitter = fract(magic.z * fract(dot(gl_FragCoord.xy, magic.xy)));

    float shadow = 0.0;

    // Calculate end position to determine ray direction in screen space
    vec3 rayEnd = rayStart + lightDir * CONTACT_SHADOW_MAX_DIST;
    vec2 startUV = viewToScreen(rayStart);
    vec2 endUV = viewToScreen(rayEnd);
    vec2 rayDirScreen = endUV - startUV;

    // Calculate minimum step to move at least one texel (avoid self-intersection)
    float minStepTexels = max(abs(rayDirScreen.x) / texelSize.x, abs(rayDirScreen.y) / texelSize.y);
    float texelStep = (minStepTexels > 0.001) ? (1.0 / minStepTexels) * float(CONTACT_SHADOW_STEPS) : 1.0;
    int startStep = max(2, int(ceil(texelStep))); // Start from at least step 2

    // March toward the sun
    for (int i = startStep; i <= CONTACT_SHADOW_STEPS; i++) {
        float t = float(i) + jitter;

        // Current position along ray
        vec3 rayPos = rayStart + lightDir * stepSize * t;

        // Skip if ray goes behind camera
        if (rayPos.z <= near) break;

        // Project to screen space
        vec2 sampleUV = viewToScreen(rayPos);

        // Hard bounds check
        if (sampleUV.x < 0.0 || sampleUV.x > 1.0 ||
            sampleUV.y < 0.0 || sampleUV.y > 1.0) break;

        // Sample depth at this screen position (nonlinear)
        float sampleDepthNonlinear = texture(depthTex, sampleUV).r;
        if (sampleDepthNonlinear >= 0.9999) continue; // Skip sky pixels

        // Convert ray position to nonlinear depth for comparison
        // This gives better precision at larger distances
        float rayDepthNonlinear = delinearizeDepth(rayPos.z);

        // Compare in nonlinear space - smaller epsilon works better here
        float depthDiff = rayDepthNonlinear - sampleDepthNonlinear;

        // Thickness scales with distance (nonlinear depth has less precision far away)
        float distanceScale = 1.0 + viewPos.z * 0.02;
        float thickness = CONTACT_SHADOW_THICKNESS * 0.01 * distanceScale;

        // If ray is behind the surface (positive diff) but within thickness
        if (depthDiff > 0.0005 && depthDiff < thickness) {
            float rayProgress = float(i) / float(CONTACT_SHADOW_STEPS);

            // Soft edge fade
            float edgeFade = 1.0;
            edgeFade *= smoothstep(0.0, 0.1, sampleUV.x) * smoothstep(1.0, 0.9, sampleUV.x);
            edgeFade *= smoothstep(0.0, 0.1, sampleUV.y) * smoothstep(1.0, 0.9, sampleUV.y);

            shadow = (1.0 - rayProgress * 0.5) * edgeFade;
            break;
        }
    }

    // Fade shadows for pixels near screen edges
    float screenEdgeFade = 1.0;
    screenEdgeFade *= smoothstep(0.0, 0.15, uv.x) * smoothstep(1.0, 0.85, uv.x);
    screenEdgeFade *= smoothstep(0.0, 0.15, uv.y) * smoothstep(1.0, 0.85, uv.y);
    shadow *= screenEdgeFade;

    // Fade based on surface angle to sun
    shadow *= smoothstep(0.0, 0.3, NdotL);

    // Distance-based fade
    float distanceFade = 1.0 - smoothstep(CONTACT_SHADOW_FADE_START, CONTACT_SHADOW_FADE_END, viewPos.z);

    return shadow * CONTACT_SHADOW_INTENSITY * distanceFade;
}

// ============================================================================
// Main
// ============================================================================

void main() {
    // Initialize depth linearization constants (precomputed once per pixel)
    depthA = 2.0 * near * far;
    depthB = far + near;
    depthC = far - near;

    // Sample depth first for debug views and sky detection
    float depth = hasDepth == 1 ? texture(depthTex, texCoord).r : 1.0;
    bool isSky = depth >= 0.9999;

    // Get view position and normal (needed for debug views and effects)
    vec3 viewPos = vec3(0.0);
    vec3 normal = vec3(0.0, 0.0, 1.0);
    float linearDepth = 0.0;

    if (hasDepth == 1 && !isSky) {
        viewPos = getViewPos(texCoord);
        normal = reconstructNormal(texCoord, viewPos);
        linearDepth = linearizeDepth(depth);
    }

    // Debug views - early out with visualization
    if (debugView == 1) {
        // Depth visualization (normalized linear depth)
        float normalizedDepth = linearizeDepthNormalized(depth);
        fragColor = vec4(vec3(normalizedDepth), 1.0);
        return;
    } else if (debugView == 2) {
        // Normal visualization (remap -1..1 to 0..1)
        if (isSky) {
            fragColor = vec4(0.5, 0.5, 1.0, 1.0); // Sky = flat blue (facing camera)
        } else {
            fragColor = vec4(normal * 0.5 + 0.5, 1.0);
        }
        return;
    } else if (debugView == 3) {
        // SSAO only visualization
        if (isSky) {
            fragColor = vec4(1.0, 1.0, 1.0, 1.0); // Sky = white (no occlusion)
        } else {
            float ao = calculateAO(texCoord);
            fragColor = vec4(vec3(ao), 1.0);
        }
        return;
    }

    // Normal rendering path
    vec3 color = texture(colorTex, texCoord).rgb;
    vec3 linearColor = sdrToLinearHDR(color);

    // Apply SSAO
    if (enableSSAO == 1 && hasDepth == 1 && !isSky) {
        float ao = calculateAO(texCoord);
        linearColor *= ao;
    }

    // Apply contact shadows
    if (enableContactShadows == 1 && hasDepth == 1 && !isSky) {
        float contactShadow = calculateContactShadow(texCoord, viewPos, normal);
        linearColor *= (1.0 - contactShadow);
    }

    // Apply edge highlighting
    if (enableEdgeHighlight == 1 && hasDepth == 1 && !isSky) {
        float edge = detectEdge(texCoord, linearDepth);
        float edgeFactor = smoothstep(EDGE_THRESHOLD, EDGE_THRESHOLD + 0.5, edge);
        float distanceFade = 1.0 - smoothstep(EDGE_FADE_START, EDGE_FADE_END, linearDepth);
        edgeFactor *= distanceFade;
        linearColor *= mix(1.0, 1.0 + EDGE_INTENSITY, edgeFactor);
    }

    // Add bloom
    if (enableBloom == 1 && hasBloom == 1) {
        vec3 bloom = texture(bloomTex, texCoord).rgb;
        linearColor += bloom * BLOOM_INTENSITY;
    }

    // Tonemapping
    if (enableTonemapping == 1) {
        vec3 tonemapped = tonemapReinhardJodie(linearColor);
        color = linearToSdr(tonemapped);
    } else {
        color = linearToSdr(linearColor);
    }

    // Add sun shafts (after tonemapping, using screen blend for natural mixing)
    if (hasSunShafts == 1) {
        vec3 shafts = texture(sunShaftTex, texCoord).rgb;
        // Screen blend: result = 1 - (1 - base) * (1 - blend)
        // This prevents over-brightening and looks more natural than additive
        color = 1.0 - (1.0 - color) * (1.0 - shafts);
    }

    color = clamp(color, 0.0, 1.0);
    fragColor = vec4(color, 1.0);
}

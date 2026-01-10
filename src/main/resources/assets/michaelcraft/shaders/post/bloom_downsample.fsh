#version 130

// COD:AW Bloom Downsample Shader
// Based on: "Next Generation Post Processing in Call of Duty: Advanced Warfare"
// by Jorge Jimenez, SIGGRAPH 2014

in vec2 texCoord;
out vec4 fragColor;

uniform sampler2D sourceTex;
uniform vec2 texelSize;
uniform int mipLevel; // 0 = first downsample (includes threshold), 1+ = subsequent

// ============================================================================
// Shader Constants (tunable via #define)
// ============================================================================

// Threshold for bloom extraction (in linear space)
#define BLOOM_THRESHOLD 0.85
#define BLOOM_KNEE 0.25

// Convert sRGB gamma-encoded color to linear
// Fast approximation using x^2 (~3% max error vs exact 2.2 gamma)
vec3 srgbToLinear(vec3 c) {
    return c * c;
}

// 13-tap downsample filter
// Uses bilinear filtering for 36 effective taps
// This filter reduces temporal flickering and aliasing
vec3 downsampleBox13Tap(vec2 uv) {
    // Sample pattern (using bilinear filtering at half-texel offsets):
    //   a . b . c
    //   . j . k .
    //   d . e . f
    //   . l . m .
    //   g . h . i

    vec3 a = texture(sourceTex, uv + texelSize * vec2(-2.0, -2.0)).rgb;
    vec3 b = texture(sourceTex, uv + texelSize * vec2( 0.0, -2.0)).rgb;
    vec3 c = texture(sourceTex, uv + texelSize * vec2( 2.0, -2.0)).rgb;

    vec3 d = texture(sourceTex, uv + texelSize * vec2(-2.0,  0.0)).rgb;
    vec3 e = texture(sourceTex, uv).rgb;
    vec3 f = texture(sourceTex, uv + texelSize * vec2( 2.0,  0.0)).rgb;

    vec3 g = texture(sourceTex, uv + texelSize * vec2(-2.0,  2.0)).rgb;
    vec3 h = texture(sourceTex, uv + texelSize * vec2( 0.0,  2.0)).rgb;
    vec3 i = texture(sourceTex, uv + texelSize * vec2( 2.0,  2.0)).rgb;

    // Inner quad samples (at half-texel offsets for bilinear interpolation)
    vec3 j = texture(sourceTex, uv + texelSize * vec2(-1.0, -1.0)).rgb;
    vec3 k = texture(sourceTex, uv + texelSize * vec2( 1.0, -1.0)).rgb;
    vec3 l = texture(sourceTex, uv + texelSize * vec2(-1.0,  1.0)).rgb;
    vec3 m = texture(sourceTex, uv + texelSize * vec2( 1.0,  1.0)).rgb;

    // Weighted sum based on area coverage
    // Center region contributes most, corners least
    vec3 result = vec3(0.0);

    // Center sample (highest weight)
    result += e * 0.125;

    // Corner samples (lowest weight) - 4 samples at 1/32 each
    result += (a + c + g + i) * 0.03125;

    // Edge samples - 4 samples at 1/16 each
    result += (b + d + f + h) * 0.0625;

    // Inner quad samples - 4 samples at 1/8 each
    result += (j + k + l + m) * 0.125;

    return result;
}

// Compute perceptual luminance (Rec. 709)
float getLuminance(vec3 color) {
    return dot(color, vec3(0.2126, 0.7152, 0.0722));
}

// Soft threshold function with knee
// Uses a hybrid of luminance and max RGB:
// - Luminance suppresses blue-heavy surfaces (water reflecting sky)
// - Max RGB ensures warm emissive sources (lava, fire) still bloom
vec3 softThreshold(vec3 color) {
    float luma = getLuminance(color);
    float maxRGB = max(max(color.r, color.g), color.b);

    // Red boost: if red is dominant, use more of maxRGB
    float redDominance = max(0.0, color.r - max(color.g, color.b));
    float brightness = mix(luma, maxRGB, redDominance * 0.7);

    // Soft knee curve
    float soft = brightness - BLOOM_THRESHOLD + BLOOM_KNEE;
    soft = clamp(soft, 0.0, 2.0 * BLOOM_KNEE);
    soft = soft * soft / (4.0 * BLOOM_KNEE + 0.00001);

    float contribution = max(soft, brightness - BLOOM_THRESHOLD);
    contribution /= max(brightness, 0.00001);

    return color * max(contribution, 0.0);
}

void main() {
    vec3 color = downsampleBox13Tap(texCoord);

    // Apply threshold only on first downsample (mip 0)
    if (mipLevel == 0) {
        // Convert from gamma/sRGB to linear BEFORE thresholding
        color = srgbToLinear(color);
        color = softThreshold(color);
    }

    fragColor = vec4(color, 1.0);
}

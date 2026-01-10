#version 130

// COD:AW Bloom Upsample Shader
// Based on: "Next Generation Post Processing in Call of Duty: Advanced Warfare"
// by Jorge Jimenez, SIGGRAPH 2014

in vec2 texCoord;
out vec4 fragColor;

uniform sampler2D sourceTex;      // Lower resolution mip (being upsampled)
uniform sampler2D destTex;        // Current resolution mip (being blended into)
uniform vec2 texelSize;           // Texel size of source texture

// ============================================================================
// Shader Constants (tunable via #define)
// ============================================================================

// Blur radius multiplier for softer/sharper bloom
#define FILTER_RADIUS 1.5

// 3x3 tent filter for smooth upsampling
vec3 upsampleTent9Tap(vec2 uv) {
    // 3x3 tent filter pattern:
    //   1 2 1
    //   2 4 2   / 16
    //   1 2 1

    vec3 a = texture(sourceTex, uv + texelSize * vec2(-1.0, -1.0) * FILTER_RADIUS).rgb;
    vec3 b = texture(sourceTex, uv + texelSize * vec2( 0.0, -1.0) * FILTER_RADIUS).rgb;
    vec3 c = texture(sourceTex, uv + texelSize * vec2( 1.0, -1.0) * FILTER_RADIUS).rgb;

    vec3 d = texture(sourceTex, uv + texelSize * vec2(-1.0,  0.0) * FILTER_RADIUS).rgb;
    vec3 e = texture(sourceTex, uv).rgb;
    vec3 f = texture(sourceTex, uv + texelSize * vec2( 1.0,  0.0) * FILTER_RADIUS).rgb;

    vec3 g = texture(sourceTex, uv + texelSize * vec2(-1.0,  1.0) * FILTER_RADIUS).rgb;
    vec3 h = texture(sourceTex, uv + texelSize * vec2( 0.0,  1.0) * FILTER_RADIUS).rgb;
    vec3 i = texture(sourceTex, uv + texelSize * vec2( 1.0,  1.0) * FILTER_RADIUS).rgb;

    // Apply tent filter weights
    vec3 result = vec3(0.0);

    // Corners (weight = 1/16)
    result += (a + c + g + i) * (1.0 / 16.0);

    // Edges (weight = 2/16)
    result += (b + d + f + h) * (2.0 / 16.0);

    // Center (weight = 4/16)
    result += e * (4.0 / 16.0);

    return result;
}

void main() {
    // Upsample the lower resolution mip
    vec3 upsampled = upsampleTent9Tap(texCoord);

    // Read the current mip level (what we're blending into)
    vec3 current = texture(destTex, texCoord).rgb;

    // Additive blend: accumulate bloom across all mip levels
    vec3 result = current + upsampled;

    fragColor = vec4(result, 1.0);
}

#version 130

// Sun Shaft Radial Blur Pass
// Based on GPU Gems 3 "Volumetric Light Scattering as a Post-Process"
// https://developer.nvidia.com/gpugems/gpugems3/part-ii-light-and-shadows/chapter-13-volumetric-light-scattering-post-process

in vec2 texCoord;
out vec4 fragColor;

uniform sampler2D occlusionTex;
uniform vec2 sunScreenPos;

// ============================================================================
// Shader Constants
// ============================================================================

#define NUM_SAMPLES 64
#define DENSITY 0.96
#define DECAY 0.97
#define WEIGHT 0.08
#define EXPOSURE 0.18

// ============================================================================
// Dithering - reduces banding artifacts
// ============================================================================

// Interleaved gradient noise - better than white noise for temporal stability
float interleavedGradientNoise(vec2 coord) {
    vec3 magic = vec3(0.06711056, 0.00583715, 52.9829189);
    return fract(magic.z * fract(dot(coord, magic.xy)));
}

void main() {
    // Calculate distance from sun for falloff
    vec2 toSun = sunScreenPos - texCoord;
    float distToSun = length(toSun);

    // Smooth falloff based on distance from sun center
    // Rays fade out as we look away from sun
    float falloff = 1.0 - smoothstep(0.0, 1.2, distToSun);

    // Early out if too far from sun (no visible rays)
    if (falloff < 0.001) {
        fragColor = vec4(0.0);
        return;
    }

    // Calculate ray from this pixel toward the sun
    vec2 deltaTexCoord = toSun;

    // Scale by density and divide into steps
    deltaTexCoord *= DENSITY / float(NUM_SAMPLES);

    // Add dithering to starting position to reduce banding
    float dither = interleavedGradientNoise(gl_FragCoord.xy);
    vec2 tc = texCoord + deltaTexCoord * dither;

    float illuminationDecay = 1.0;
    float result = 0.0;

    // March toward the sun, accumulating light
    for (int i = 0; i < NUM_SAMPLES; i++) {
        // Step toward sun
        tc += deltaTexCoord;

        // Sample occlusion texture (sky = 1, geometry = 0)
        // Clamp to valid range to avoid edge artifacts
        vec2 sampleCoord = clamp(tc, vec2(0.001), vec2(0.999));
        float sampleValue = texture(occlusionTex, sampleCoord).r;

        // Accumulate weighted sample
        sampleValue *= illuminationDecay * WEIGHT;
        result += sampleValue;

        // Decay for next iteration
        illuminationDecay *= DECAY;
    }

    // Apply distance falloff for smooth transition when looking away
    result *= falloff;

    // Apply warm sun color and exposure
    vec3 sunColor = vec3(1.0, 0.95, 0.8);
    fragColor = vec4(sunColor * result * EXPOSURE, 1.0);
}

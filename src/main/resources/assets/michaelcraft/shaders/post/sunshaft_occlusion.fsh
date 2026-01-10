#version 130

// Sun Shaft Occlusion Pass
// Renders a mask: white for sky pixels, black for geometry
// This mask is then radially blurred toward the sun

in vec2 texCoord;
out vec4 fragColor;

uniform sampler2D depthTex;

void main() {
    float depth = texture(depthTex, texCoord).r;

    // Use smoothstep for softer edges between sky and geometry
    // This reduces harsh artifacts at object boundaries
    // Sky pixels have depth very close to 1.0 (far plane)
    float occlusion = smoothstep(0.9990, 0.9999, depth);

    fragColor = vec4(vec3(occlusion), 1.0);
}

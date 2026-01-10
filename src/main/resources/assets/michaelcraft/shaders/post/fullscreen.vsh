#version 130

// Fullscreen quad vertex shader for post-processing

out vec2 texCoord;

void main() {
    // Generate fullscreen quad from gl_Vertex (0-1 range)
    texCoord = gl_Vertex.xy;

    // Transform to clip space (-1 to 1)
    gl_Position = gl_ModelViewProjectionMatrix * gl_Vertex;
}

#version 130

// ============================================================================
// CMAA-Style Edge Detection Shader (Pass 1 of 2)
// ============================================================================
//
// This shader is inspired by Intel's CMAA2 (Conservative Morphological Anti-Aliasing).
// CMAA2 is a compute-shader-based AA, but we adapt its concepts for fragment shaders.
//
// ## What This Pass Does:
//
// 1. Computes the "luma" (perceived brightness) of each pixel
// 2. Compares luma with neighboring pixels to detect edges
// 3. Encodes edge information into the output texture
//
// ## Edge Encoding:
//
// We store 4 edge flags per pixel, one for each direction:
//
//                    TOP (0x08 = bit 3)
//                         |
//              LEFT ------+------ RIGHT
//             (0x04)      |      (0x01)
//                         |
//                   BOTTOM (0x02)
//
// An edge flag is set when there's a significant luma difference between
// this pixel and its neighbor in that direction.
//
// We pack all 4 flags into the red channel: R = (top*8 + left*4 + bottom*2 + right)
// The green channel stores the pixel's luma for use in Pass 2.
//
// ## Why Luma-Based Edge Detection?
//
// - Human vision is most sensitive to brightness changes, not color changes
// - Luma-based detection catches most visually important edges
// - It's cheaper than full RGB comparison
// - CMAA2 and FXAA both use this approach
//
// ============================================================================

in vec2 texCoord;
out vec4 fragColor;

uniform sampler2D colorTex;  // Input color image
uniform vec2 texelSize;      // 1.0 / resolution

// ============================================================================
// Shader Constants (tunable via #define)
// ============================================================================

// Edge detection threshold - lower = more edges detected, more AA applied
// CMAA2 uses ~0.07 for "HIGH" quality, ~0.10 for "MEDIUM"
#define EDGE_THRESHOLD 0.10

// Local contrast adaptation amount (CMAA2 default: 0.10)
#define LOCAL_CONTRAST_ADAPTATION 0.10

// ============================================================================
// Luma Calculation
// ============================================================================
//
// Luma represents perceived brightness. We use Rec. 601 coefficients here,
// which is what FXAA and CMAA2 traditionally use.
//
// The formula: luma = 0.299*R + 0.587*G + 0.114*B
//
// Note: We apply sqrt() to the luma. This serves two purposes:
// 1. Approximates gamma correction (makes comparison more perceptually uniform)
// 2. CMAA2 calls this "RGBToLumaForEdges" - it's slightly different from
//    standard luma to improve edge detection in dark areas
//
float rgbToLuma(vec3 color) {
    // Rec. 601 luma coefficients (same as FXAA/CMAA2)
    // Optimized: compute luma first, then single sqrt for perceptual uniformity
    // This is faster than sqrt on each RGB channel (3 sqrts -> 1 sqrt)
    float luma = dot(color, vec3(0.299, 0.587, 0.114));
    return sqrt(luma);
}

// ============================================================================
// Local Contrast Adaptation
// ============================================================================
//
// This is a key CMAA2 innovation. Instead of using a fixed threshold everywhere,
// we adapt the threshold based on local contrast.
//
// Why? In high-contrast areas (like a white line on black), even small edges
// within that area are less noticeable. In low-contrast areas (like subtle
// gradients), even small edges are very noticeable.
//
// The idea: Compare the edge strength against neighboring edges. If neighbors
// have stronger edges, raise the threshold (be more conservative).
//
// This prevents over-blurring in complex areas while still catching isolated edges.
//
float computeLocalContrast(float edgeStrength, vec2 uv, vec2 perpDirection) {
    // Sample luma in the perpendicular direction to this edge
    // For a horizontal edge, sample vertically; for vertical edge, sample horizontally
    float lumaM1 = rgbToLuma(texture(colorTex, uv - perpDirection * texelSize).rgb);
    float lumaP1 = rgbToLuma(texture(colorTex, uv + perpDirection * texelSize).rgb);
    float lumaCenter = rgbToLuma(texture(colorTex, uv).rgb);

    // Compute contrast in perpendicular direction
    float contrast = max(abs(lumaCenter - lumaM1), abs(lumaCenter - lumaP1));

    // Return adaptive threshold boost
    return contrast * LOCAL_CONTRAST_ADAPTATION;
}

// ============================================================================
// Main Edge Detection
// ============================================================================

void main() {
    // ========================================================================
    // Step 1: Sample the 3x3 neighborhood of luma values
    // ========================================================================
    //
    // We need luma values in a cross pattern around the center pixel:
    //
    //       [TL] [T ] [TR]
    //       [L ] [C ] [R ]
    //       [BL] [B ] [BR]
    //
    // For basic edge detection we only need the cross (T, L, C, R, B),
    // but we sample corners too for local contrast adaptation.
    //

    // Center pixel
    vec3 colorC = texture(colorTex, texCoord).rgb;
    float lumaC = rgbToLuma(colorC);

    // Cardinal neighbors (the 4 directions we check for edges)
    float lumaT = rgbToLuma(texture(colorTex, texCoord + vec2(0.0, -texelSize.y)).rgb);
    float lumaB = rgbToLuma(texture(colorTex, texCoord + vec2(0.0,  texelSize.y)).rgb);
    float lumaL = rgbToLuma(texture(colorTex, texCoord + vec2(-texelSize.x, 0.0)).rgb);
    float lumaR = rgbToLuma(texture(colorTex, texCoord + vec2( texelSize.x, 0.0)).rgb);

    // Diagonal neighbors (for local contrast adaptation)
    float lumaTL = rgbToLuma(texture(colorTex, texCoord + vec2(-texelSize.x, -texelSize.y)).rgb);
    float lumaTR = rgbToLuma(texture(colorTex, texCoord + vec2( texelSize.x, -texelSize.y)).rgb);
    float lumaBL = rgbToLuma(texture(colorTex, texCoord + vec2(-texelSize.x,  texelSize.y)).rgb);
    float lumaBR = rgbToLuma(texture(colorTex, texCoord + vec2( texelSize.x,  texelSize.y)).rgb);

    // ========================================================================
    // Step 2: Compute edge strengths (raw luma differences)
    // ========================================================================
    //
    // An "edge" exists between two pixels when their luma difference exceeds
    // a threshold. We compute the difference in each direction.
    //

    float edgeRight  = abs(lumaC - lumaR);  // Edge to the right
    float edgeBottom = abs(lumaC - lumaB);  // Edge below
    float edgeLeft   = abs(lumaC - lumaL);  // Edge to the left (same as neighbor's edgeRight)
    float edgeTop    = abs(lumaC - lumaT);  // Edge above (same as neighbor's edgeBottom)

    // ========================================================================
    // Step 3: Local Contrast Adaptation
    // ========================================================================
    //
    // CMAA2's key insight: Don't use a fixed threshold. Adapt based on local
    // contrast. In high-contrast areas, raise the threshold to avoid over-AA.
    //
    // We compute the maximum luma range in the local neighborhood, then use
    // that to boost the threshold adaptively.
    //

    // Find the min and max luma in the 3x3 neighborhood
    float lumaMin = min(lumaC, min(min(lumaT, lumaB), min(lumaL, lumaR)));
    float lumaMax = max(lumaC, max(max(lumaT, lumaB), max(lumaL, lumaR)));

    // Also include diagonals for a more robust estimate
    lumaMin = min(lumaMin, min(min(lumaTL, lumaTR), min(lumaBL, lumaBR)));
    lumaMax = max(lumaMax, max(max(lumaTL, lumaTR), max(lumaBL, lumaBR)));

    // Local contrast range
    float localContrast = lumaMax - lumaMin;

    // Adaptive threshold: base threshold + portion of local contrast
    float adaptiveThreshold = EDGE_THRESHOLD + localContrast * LOCAL_CONTRAST_ADAPTATION;

    // ========================================================================
    // Step 4: Threshold edges and pack into output
    // ========================================================================
    //
    // Compare each edge strength against the adaptive threshold.
    // If above threshold, set the corresponding bit flag.
    //
    // Edge encoding (same as CMAA2):
    //   bit 0 (0x01) = right edge
    //   bit 1 (0x02) = bottom edge
    //   bit 2 (0x04) = left edge
    //   bit 3 (0x08) = top edge
    //

    float edges = 0.0;

    // Right edge (bit 0)
    if (edgeRight > adaptiveThreshold) {
        edges += 1.0;
    }

    // Bottom edge (bit 1)
    if (edgeBottom > adaptiveThreshold) {
        edges += 2.0;
    }

    // Left edge (bit 2)
    if (edgeLeft > adaptiveThreshold) {
        edges += 4.0;
    }

    // Top edge (bit 3)
    if (edgeTop > adaptiveThreshold) {
        edges += 8.0;
    }

    // ========================================================================
    // Step 5: Output
    // ========================================================================
    //
    // R channel: packed edge flags (0-15, normalized to 0-1)
    // G channel: luma value (used in pass 2 for blend weight calculation)
    // B channel: unused (could store additional info)
    // A channel: unused
    //
    // We normalize edges from 0-15 to 0-1 range for storage in texture.
    //

    fragColor = vec4(
        edges / 15.0,  // Packed edge flags (4 bits = 0-15)
        lumaC,         // Luma for blend calculations
        0.0,           // Reserved
        1.0
    );
}

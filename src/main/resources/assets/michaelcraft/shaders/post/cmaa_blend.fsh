#version 130

// ============================================================================
// CMAA-Style Morphological Blend Shader (Pass 2 of 2)
// ============================================================================
//
// This is where the "morphological" magic happens. Instead of just blurring
// edges (like FXAA), we detect the SHAPE of edges and blend intelligently
// along them.
//
// ## What This Pass Does:
//
// 1. Reads the edge texture from Pass 1
// 2. Classifies edges into shapes (L-shapes, Z-shapes, simple edges)
// 3. Blends pixels differently based on shape type
// 4. Applies conservative blending to preserve detail
//
// ## Why Morphological AA?
//
// Traditional AA (MSAA, SSAA) samples at sub-pixel positions.
// Post-process AA like FXAA just blurs edges uniformly.
//
// Morphological AA is smarter:
// - An "L" corner should blend diagonally
// - A "Z" step (staircase) should blend along the step
// - A simple edge should blend perpendicular to it
//
// By detecting these shapes, we can apply the RIGHT kind of blur for each case,
// resulting in smoother lines without losing sharpness.
//
// ## CMAA2's Key Concepts Used Here:
//
// 1. **Shape Detection**: Look at 3x3 edge neighborhood to classify shapes
// 2. **Simple Shapes**: 2-edge corners (L-shapes) - blend diagonally
// 3. **Complex Shapes**: Z-shapes (staircases) - blend along the line
// 4. **Conservative Blending**: Never blend too much, preserve detail
//
// ============================================================================

in vec2 texCoord;
out vec4 fragColor;

uniform sampler2D colorTex;  // Original color image
uniform sampler2D edgeTex;   // Edge texture from Pass 1
uniform vec2 texelSize;      // 1.0 / resolution

// ============================================================================
// Shader Constants (tunable via #define)
// ============================================================================

// Blend strength - how much AA to apply (0 = none, 1 = maximum)
// CMAA2 uses ~0.10 for "SimpleShapeBlurrinessAmount"
#define BLEND_STRENGTH 0.10

// L-shape corner enhancement multiplier
#define L_SHAPE_BOOST 1.3

// Line dampening (for thin features)
#define LINE_DAMPEN 0.25

// Complex junction dampening (3+ edges)
#define COMPLEX_DAMPEN 0.5

// Diagonal blend amount for Z-shapes
#define DIAG_BLEND_FACTOR 0.5

// ============================================================================
// Edge Unpacking
// ============================================================================
//
// Pass 1 packed 4 edge flags into a single value 0-15.
// Here we unpack them back into individual boolean flags.
//
// Edge layout (same as CMAA2):
//   bit 0 (0x01) = right edge
//   bit 1 (0x02) = bottom edge
//   bit 2 (0x04) = left edge
//   bit 3 (0x08) = top edge
//

struct Edges {
    bool right;   // There's an edge between us and pixel to the right
    bool bottom;  // There's an edge between us and pixel below
    bool left;    // There's an edge between us and pixel to the left
    bool top;     // There's an edge between us and pixel above
    int count;    // Total number of edges (0-4)
};

Edges unpackEdges(float packedValue) {
    // Convert from 0-1 range back to 0-15
    int packedInt = int(packedValue * 15.0 + 0.5);

    Edges e;
    e.right  = (packedInt & 1) != 0;
    e.bottom = (packedInt & 2) != 0;
    e.left   = (packedInt & 4) != 0;
    e.top    = (packedInt & 8) != 0;
    e.count  = int(e.right) + int(e.bottom) + int(e.left) + int(e.top);

    return e;
}

// Helper to load edges at an offset
Edges loadEdges(vec2 uv) {
    float edgeVal = texture(edgeTex, uv).r;
    return unpackEdges(edgeVal);
}

// ============================================================================
// Shape Classification
// ============================================================================
//
// CMAA2 classifies edges into categories for different blending:
//
// ## No edges (count == 0):
//    No AA needed, return original color.
//
// ## Single edge (count == 1):
//    Simple case - there's an edge on one side. Blend slightly toward
//    the other side of the edge to smooth it.
//
// ## Two edges - L-shape (count == 2, edges are adjacent):
//    This is a corner! Example:
//
//        |---     <- top edge
//        |        <- left edge
//
//    We should blend diagonally toward the corner.
//
// ## Two edges - line (count == 2, edges are opposite):
//    This is a thin line or stripe passing through. Example:
//
//        |---|    <- top and bottom edges
//
//    Be careful here - blending could destroy the line.
//    CMAA2 reduces blending for this case.
//
// ## Three or four edges (count >= 3):
//    Complex area - probably a corner of a small feature.
//    Reduce blending to preserve detail.
//
// ============================================================================

// Check if two edges form an L-shape (adjacent corners)
bool isLShape(Edges e) {
    if (e.count != 2) return false;

    // L-shapes have adjacent edges (not opposite)
    // Opposite pairs: (top, bottom) and (left, right)
    bool oppositeVertical   = e.top && e.bottom;
    bool oppositeHorizontal = e.left && e.right;

    return !oppositeVertical && !oppositeHorizontal;
}

// Check if edges form a line (opposite edges)
bool isLine(Edges e) {
    if (e.count != 2) return false;
    return (e.top && e.bottom) || (e.left && e.right);
}

// ============================================================================
// Blend Weight Calculation
// ============================================================================
//
// This is where CMAA2's "simple shape" blending logic lives.
// We compute how much to blend from each neighboring pixel.
//
// The key insight: If there's an edge to the RIGHT, we might want to blend
// in some color from the RIGHT to smooth that edge. But how much?
//
// CMAA2 uses a clever approach:
// 1. Base blend amount is small (preserves sharpness)
// 2. Increase blend for L-shapes (corners need more smoothing)
// 3. Decrease blend when many edges nearby (complex = be conservative)
//
vec4 computeSimpleShapeBlendWeights(Edges e, Edges eLeft, Edges eRight, Edges eTop, Edges eBottom) {
    // ========================================================================
    // Simple Shape Blend Values
    // ========================================================================
    //
    // For each direction where we have an edge, we compute a blend weight.
    // The blend weight determines how much color to pull from that direction.
    //
    // CMAA2's formula (simplified):
    //   blendWeight = baseAmount * (1 - oppositeEdgeFactor) * (1 - neighborEdgeDampening)
    //

    float baseBlend = BLEND_STRENGTH;

    // Start with edge presence as blend indicators
    vec4 blend = vec4(0.0);

    // Left blend (if there's an edge to the left, blend from left)
    if (e.left) blend.x = baseBlend;

    // Top blend
    if (e.top) blend.y = baseBlend;

    // Right blend
    if (e.right) blend.z = baseBlend;

    // Bottom blend
    if (e.bottom) blend.w = baseBlend;

    // ========================================================================
    // L-Shape Enhancement
    // ========================================================================
    //
    // CMAA2 gives extra weight to L-shaped corners because they need more
    // smoothing to look good. When two adjacent edges meet, we blend more.
    //
    // For example, if we have top+left edges (corner), we increase the
    // blend weights for both directions.
    //

    if (isLShape(e)) {
        // Corners get enhanced blending
        blend *= L_SHAPE_BOOST;
    }

    // ========================================================================
    // Opposite Edge Dampening
    // ========================================================================
    //
    // If there are edges on OPPOSITE sides (like top AND bottom), we're
    // probably on a thin line feature. Blurring would destroy it.
    // Reduce blend weights in this case.
    //
    // CMAA2: "(1.0 - fromBelow * fromAbove) * (1.0 - fromRight * fromLeft)"
    //

    if (isLine(e)) {
        // Thin line - reduce blending to preserve it
        blend *= LINE_DAMPEN;
    }

    // ========================================================================
    // Neighbor Edge Dampening
    // ========================================================================
    //
    // If there are lots of edges in the neighborhood (complex area), we
    // should be more conservative to preserve texture/detail.
    //
    // CMAA2: "saturate(1.30 - numberOfEdgesAllAround / 10.0)"
    //

    // Count edges in neighboring pixels
    float neighborEdges = float(eLeft.count + eRight.count + eTop.count + eBottom.count);

    // More neighbors with edges = dampen our blending
    // With 0 neighbor edges: factor = 1.0 (full blend)
    // With 16 neighbor edges (max): factor = ~0.0 (no blend)
    float dampenFactor = clamp(1.3 - neighborEdges / 12.0, 0.0, 1.0);
    blend *= dampenFactor;

    // ========================================================================
    // Three+ Edge Dampening
    // ========================================================================
    //
    // If this pixel has 3 or 4 edges, it's a complex junction.
    // Be very conservative to avoid destroying detail.
    //

    if (e.count >= 3) {
        blend *= COMPLEX_DAMPEN;
    }

    return blend;
}

// ============================================================================
// Main Blending Logic
// ============================================================================

void main() {
    // Load original color
    vec3 colorCenter = texture(colorTex, texCoord).rgb;

    // Load edges for this pixel and neighbors
    Edges e = loadEdges(texCoord);

    // ========================================================================
    // Early out: No edges = no AA needed
    // ========================================================================
    //
    // This is an important optimization. Most pixels have no edges nearby,
    // so we can skip all the blending work for them.
    //

    if (e.count == 0) {
        fragColor = vec4(colorCenter, 1.0);
        return;
    }

    // ========================================================================
    // Load neighbor edges for shape analysis
    // ========================================================================
    //
    // To determine what shape we're dealing with (L, Z, etc.), we need to
    // look at edges in neighboring pixels too.
    //

    Edges eLeft   = loadEdges(texCoord + vec2(-texelSize.x, 0.0));
    Edges eRight  = loadEdges(texCoord + vec2( texelSize.x, 0.0));
    Edges eTop    = loadEdges(texCoord + vec2(0.0, -texelSize.y));
    Edges eBottom = loadEdges(texCoord + vec2(0.0,  texelSize.y));

    // ========================================================================
    // Compute blend weights
    // ========================================================================
    //
    // This tells us how much color to pull from each direction.
    // vec4 = (left, top, right, bottom)
    //

    vec4 blendWeights = computeSimpleShapeBlendWeights(e, eLeft, eRight, eTop, eBottom);

    // Total blend weight (how much of the center vs neighbors)
    float totalBlend = blendWeights.x + blendWeights.y + blendWeights.z + blendWeights.w;

    // ========================================================================
    // Sample neighbor colors
    // ========================================================================
    //
    // Only sample neighbors we're actually going to blend with.
    // This is a minor optimization - could just always sample all 4.
    //

    vec3 colorLeft   = texture(colorTex, texCoord + vec2(-texelSize.x, 0.0)).rgb;
    vec3 colorTop    = texture(colorTex, texCoord + vec2(0.0, -texelSize.y)).rgb;
    vec3 colorRight  = texture(colorTex, texCoord + vec2( texelSize.x, 0.0)).rgb;
    vec3 colorBottom = texture(colorTex, texCoord + vec2(0.0,  texelSize.y)).rgb;

    // ========================================================================
    // Blend colors
    // ========================================================================
    //
    // Final color = weighted average of center and neighbors.
    //
    // centerWeight + leftWeight + topWeight + rightWeight + bottomWeight = 1.0
    //

    float centerWeight = 1.0 - totalBlend;

    vec3 blendedColor = colorCenter * centerWeight
                      + colorLeft   * blendWeights.x
                      + colorTop    * blendWeights.y
                      + colorRight  * blendWeights.z
                      + colorBottom * blendWeights.w;

    // ========================================================================
    // Z-Shape Detection (Complex Shapes)
    // ========================================================================
    //
    // CMAA2's more sophisticated Z-shape detection follows edges along
    // diagonal staircases. This requires tracing edges across multiple
    // pixels, which is expensive in fragment shaders.
    //
    // For a simpler implementation, we detect Z-patterns locally and
    // add diagonal blending when we find them.
    //
    // Z-shape example (horizontal):
    //
    //    ---+
    //       |
    //       +---
    //
    // This pattern shows up as: top-right edge on one pixel, then
    // bottom-right edge on the next pixel to the right.
    //

    // Check for horizontal Z-shape patterns
    bool zShapeRight = e.top && e.right && eRight.bottom;
    bool zShapeLeft  = e.top && e.left  && eLeft.bottom;

    // Check for vertical Z-shape patterns
    bool zShapeDown = e.right && e.bottom && eBottom.left;
    bool zShapeUp   = e.right && e.top    && eTop.left;

    // If we detected a Z-shape, add some diagonal blending
    if (zShapeRight || zShapeLeft || zShapeDown || zShapeUp) {
        // Sample diagonal neighbors
        vec3 colorTL = texture(colorTex, texCoord + vec2(-texelSize.x, -texelSize.y)).rgb;
        vec3 colorTR = texture(colorTex, texCoord + vec2( texelSize.x, -texelSize.y)).rgb;
        vec3 colorBL = texture(colorTex, texCoord + vec2(-texelSize.x,  texelSize.y)).rgb;
        vec3 colorBR = texture(colorTex, texCoord + vec2( texelSize.x,  texelSize.y)).rgb;

        // Add small diagonal contribution based on Z-shape direction
        float diagBlend = BLEND_STRENGTH * DIAG_BLEND_FACTOR;

        if (zShapeRight) {
            blendedColor = mix(blendedColor, colorBR, diagBlend * 0.5);
        }
        if (zShapeLeft) {
            blendedColor = mix(blendedColor, colorBL, diagBlend * 0.5);
        }
        if (zShapeDown) {
            blendedColor = mix(blendedColor, colorBL, diagBlend * 0.5);
        }
        if (zShapeUp) {
            blendedColor = mix(blendedColor, colorTR, diagBlend * 0.5);
        }
    }

    // ========================================================================
    // Output final color
    // ========================================================================

    fragColor = vec4(blendedColor, 1.0);
}

#include "flywheel:internal/material.glsl"
#include "flywheel:internal/api_impl.glsl"
#include "flywheel:internal/uniforms/uniforms.glsl"
#include "flywheel:internal/io.glsl"

FLW_LOCATION(0) in vec4 flw_vertexPos;
FLW_LOCATION(1) in vec4 flw_vertexColor;
FLW_LOCATION(2) in vec2 flw_vertexTexCoord;
FLW_LOCATION(3) flat in ivec2 flw_vertexOverlay;
FLW_LOCATION(4) in vec2 flw_vertexLight;
FLW_LOCATION(5) in vec3 flw_vertexNormal;

FLW_LOCATION(6) in float flw_distance;
FLW_LOCATION(7) in float flw_cylindricalDistance;

// Match Minecraft 26.2: spherical environment fog, cylindrical distance fog.
float _flw_linearFogFactor(float distance, vec2 range) {
    if (distance <= range.x) return 0.0;
    if (distance >= range.y) return 1.0;
    return (distance - range.x) / (range.y - range.x);
}

float _flw_environmentalFogFactor() {
    return _flw_linearFogFactor(flw_distance, flw_environmentalFogRange);
}

float _flw_renderDistanceFogFactor() {
    return _flw_linearFogFactor(flw_cylindricalDistance, flw_fogRange);
}

vec4 flw_sampleColor;

FlwMaterial flw_material;

bool flw_fragDiffuse;
vec4 flw_fragColor;
ivec2 flw_fragOverlay;
vec2 flw_fragLight;

FLW_TEXTURE(13) uniform sampler2D flw_diffuseTex;
FLW_TEXTURE(14) uniform sampler2D flw_overlayTex;
FLW_TEXTURE(15) uniform sampler2D flw_lightTex;

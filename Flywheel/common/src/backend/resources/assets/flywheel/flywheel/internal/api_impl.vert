#include "flywheel:internal/material.glsl"
#include "flywheel:internal/api_impl.glsl"
#include "flywheel:internal/uniforms/uniforms.glsl"
#include "flywheel:internal/io.glsl"

FLW_LOCATION(0) out vec4 flw_vertexPos;
FLW_LOCATION(1) out vec4 flw_vertexColor;
FLW_LOCATION(2) out vec2 flw_vertexTexCoord;
FLW_LOCATION(3) flat out ivec2 flw_vertexOverlay;
FLW_LOCATION(4) out vec2 flw_vertexLight;
FLW_LOCATION(5) out vec3 flw_vertexNormal;

FLW_LOCATION(6) out float flw_distance;
FLW_LOCATION(7) out float flw_cylindricalDistance;

FlwMaterial flw_material;

uint flw_vertexId;

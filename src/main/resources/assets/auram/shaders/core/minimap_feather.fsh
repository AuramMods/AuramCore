#version 150

uniform sampler2D Sampler0;
uniform sampler2D Sampler1;
uniform sampler2D Sampler2;
uniform sampler2D Sampler3;
uniform sampler2D Sampler4;
uniform vec4 ColorModulator;
uniform vec3 MinimapBounds;
uniform vec3 RadarBounds;
uniform vec4 PreviousTerrain;
uniform int CircularMinimap;
uniform float TerrainBrightness;
uniform float ChunkFadeTime;
uniform float OverviewFadeTime;

in vec4 vertexColor;
in vec2 texCoord0;

out vec4 fragColor;

float fadeOpacity(float age) {
    return (1.0 - exp2(-10.0 * clamp(age, 0.0, 1.0))) / (1.0 - 1.0 / 1024.0);
}

void main() {
    vec2 offset = (texCoord0 - MinimapBounds.xy) / MinimapBounds.z;
    float radiusSquared = dot(offset, offset);
    if (CircularMinimap != 0 && radiusSquared >= 1.0) {
        discard;
    }

    vec4 color = texture(Sampler0, texCoord0);
    if (PreviousTerrain.w < 1.0) {
        vec4 old = vec4(0.0);
        vec2 previousUV = PreviousTerrain.xy + texCoord0 * PreviousTerrain.z;
        if (PreviousTerrain.z > 0.0 && all(greaterThanEqual(previousUV, vec2(0.0)))
                                    && all(lessThan(previousUV, vec2(1.0)))) {
            old = texture(Sampler2, previousUV);
        }
        float coverage = mix(old.a, color.a, PreviousTerrain.w);
        vec3 rgb = mix(old.rgb * old.a, color.rgb * color.a, PreviousTerrain.w);
        color = vec4(rgb / max(coverage, 1e-6), coverage);
    }
    if (ChunkFadeTime >= 0.0) {
        ivec2 size = textureSize(Sampler3, 0);
        ivec2 chunk = clamp(ivec2(floor(texCoord0 * vec2(size))), ivec2(0), size - 1);
        vec2 age = texelFetch(Sampler3, chunk, 0).rg;
        color.a *= fadeOpacity(dot(age, vec2(255.0, 65280.0)) / 65535.0 + ChunkFadeTime);
    }
    if (OverviewFadeTime >= 0.0 && color.a < 1.0) {
        vec4 coarse = texture(Sampler4, texCoord0);
        if (coarse.a > 0.0) {
            float age = (coarse.a * 255.0 - 1.0) / 254.0;
            float background = fadeOpacity(age + OverviewFadeTime) * (1.0 - color.a);
            float coverage = color.a + background;
            color = vec4((color.rgb * color.a + coarse.rgb * background) / max(coverage, 1e-6), coverage);
        }
    }
    color.rgb *= TerrainBrightness;
    if (RadarBounds.z > 0.0) {
        // Snap in terrain UV space so the radar texels turn and move with the map.
        vec2 terrainSize = vec2(textureSize(Sampler0, 0));
        vec2 mapPixel = (floor(texCoord0 * terrainSize) + 0.5) / terrainSize;
        vec2 radarUV = RadarBounds.xy + (mapPixel - MinimapBounds.xy) * (RadarBounds.z / MinimapBounds.z);
        if (all(greaterThanEqual(radarUV, vec2(0.0))) && all(lessThanEqual(radarUV, vec2(1.0)))) {
            vec4 radar = texture(Sampler1, radarUV);
            float terrainCoverage = color.a * (1.0 - radar.a);
            float coverage = terrainCoverage + radar.a;
            color = vec4((color.rgb * terrainCoverage + radar.rgb * radar.a) / max(coverage, 1e-6), coverage);
        }
    }
    color *= vertexColor;
    if (color.a <= 0.0) {
        discard;
    }
    const float featherStart = 0.85;
    if (CircularMinimap != 0 && radiusSquared > featherStart * featherStart) {
        // Normalize the exponential to reach zero at the rim. Ease the endpoints so
        // the feather meets the opaque center and the background smoothly.
        float edge = smoothstep(featherStart, 1.0, sqrt(radiusSquared));
        color.a *= (exp2(-2.0 * edge) - 0.25) / 0.75;
    }
    fragColor = color * ColorModulator;
}

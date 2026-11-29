#version 150

uniform sampler2D Sampler0;
uniform vec4 ColorModulator;

in vec2 texCoord0;

out vec4 fragColor;

void main() {
    // The radar origin is chunk-aligned and each weather texel covers 16 by 16 map pixels.
    // Keep linear interpolation between weather samples, but sample once per map pixel.
    vec2 mapSize = vec2(textureSize(Sampler0, 0)) * 16.0;
    vec2 mapPixel = (floor(texCoord0 * mapSize) + 0.5) / mapSize;
    fragColor = texture(Sampler0, mapPixel) * ColorModulator;
}

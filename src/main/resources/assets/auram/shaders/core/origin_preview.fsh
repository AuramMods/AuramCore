#version 150

uniform sampler2D Sampler0;
uniform float BlurStep;
uniform float Opacity;
in vec2 texCoord0;
out vec4 fragColor;

void main() {
    vec2 stepUV = BlurStep * 0.5 / vec2(textureSize(Sampler0, 0));
    vec4 color = vec4(0.0);
    float weights[5] = float[5](1.0, 4.0, 6.0, 4.0, 1.0);
    for (int y = -2; y <= 2; ++y) {
        for (int x = -2; x <= 2; ++x) {
            vec2 uv = clamp(texCoord0 + vec2(x, y) * stepUV, vec2(0.0), vec2(1.0));
            color += texture(Sampler0, uv) * weights[x + 2] * weights[y + 2];
        }
    }
    fragColor = vec4(color.rgb / 256.0, color.a / 256.0 * Opacity);
}

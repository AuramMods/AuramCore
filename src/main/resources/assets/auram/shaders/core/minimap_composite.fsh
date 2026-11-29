#version 150

uniform sampler2D Sampler0;
uniform float Opacity;
in vec2 texCoord0;
out vec4 fragColor;

void main() {
    fragColor = texture(Sampler0, texCoord0) * Opacity;
    if (fragColor.a == 0.0) discard;
}

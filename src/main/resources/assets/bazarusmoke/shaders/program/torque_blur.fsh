#version 150

uniform sampler2D DiffuseSampler;
uniform vec2 BlurDir;
uniform float Radius;
in vec2 texCoord;
in vec2 oneTexel;
out vec4 fragColor;

void main() {
	vec3 color = vec3(0.0);
	for (float offset = -Radius; offset <= Radius; offset += 1.0) {
		color += texture(DiffuseSampler, texCoord + oneTexel * offset * BlurDir).rgb;
	}
	fragColor = vec4(color / (2.0 * Radius + 1.0), 1.0);
}

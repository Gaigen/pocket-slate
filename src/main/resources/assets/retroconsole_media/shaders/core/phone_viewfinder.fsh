#version 150

uniform sampler2D Sampler0;
in vec2 texCoord;
out vec4 fragColor;

vec3 gray(vec3 rgb) {
    return vec3(dot(rgb, vec3(0.2126, 0.7152, 0.0722)));
}

vec3 sepia(vec3 rgb) {
    return vec3(dot(rgb, vec3(0.393, 0.769, 0.189)),
                dot(rgb, vec3(0.349, 0.686, 0.168)),
                dot(rgb, vec3(0.272, 0.534, 0.131)));
}

vec3 contrast(vec3 rgb, float scale) {
    return (rgb - 0.5) * scale + 0.5;
}

void main() {
    vec3 rgb = texture(Sampler0, texCoord).rgb;
    if (PHONE_FILTER == 1) rgb = gray(rgb);
    else if (PHONE_FILTER == 2) rgb = mix(rgb, sepia(rgb), 0.9);
    else if (PHONE_FILTER == 3) {
        rgb = mix(rgb, sepia(rgb), 0.29);
        rgb = mix(gray(rgb), rgb, 1.34) * 1.05;
    } else if (PHONE_FILTER == 4) {
        rgb = mix(gray(rgb), rgb, 0.82) * vec3(0.93, 1.02, 1.12) * 1.03;
    } else if (PHONE_FILTER == 5) rgb = contrast(mix(gray(rgb), rgb, 1.62), 1.12);
    else if (PHONE_FILTER == 6) rgb = contrast(mix(rgb, sepia(rgb), 0.39), 0.86) * 1.08;
    else if (PHONE_FILTER == 7) rgb = contrast(gray(rgb), 1.35) * 0.84;
    fragColor = vec4(clamp(rgb, 0.0, 1.0), 1.0);
}

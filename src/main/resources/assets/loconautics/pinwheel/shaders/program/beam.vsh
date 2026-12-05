#veil:buffer veil:camera VeilCamera

layout (location = 0) in vec3 Position;
layout (location = 1) in vec4 OriginRange;
layout (location = 2) in vec4 DirNear;
layout (location = 3) in vec4 ColorTan;
layout (location = 4) in vec4 Shape;
layout (location = 5) in vec4 Extra;

uniform sampler2D DepthSampler;

out vec3 rayPoint;
flat out float beamMode;
flat out vec3 eyePos;
flat out vec4 zRow;
flat out vec3 wRow;
flat out vec4 beamOrigin;
flat out vec4 beamDir;
flat out vec4 beamColor;
flat out vec4 beamShape;
flat out vec4 beamExtra;

const float GLARE_FACING_POW = 4.0;
const float GLARE_GAIN = 0.9;
const float GLARE_FAR = 0.35;
const float GLARE_FALLOFF = 24.0;
const float GLARE_MIN_SCREEN = 0.06;
const float GLARE_WORLD = 1.2;
const float GLARE_MAX_SCREEN = 0.7;
const float GLARE_DEPTH_MARGIN = 0.3;
const float GLARE_TAP = 1.5;
const float RING_RADIUS = 0.3;
const float RING_WIDTH = 0.03;
const vec3 GHOST_POS = vec3(-0.3, -0.7, -1.2);
const vec3 GHOST_SIZE = vec3(0.16, 0.28, 0.1);
const float GLARE_REACH = 1.8;
const vec2 MAP_TILES = vec2(8.0, 4.0);

vec4 nullVector(vec4 a, vec4 b, vec4 c) {
    return vec4(dot(a.yzw, cross(b.yzw, c.yzw)), -dot(a.xzw, cross(b.xzw, c.xzw)),
            dot(a.xyw, cross(b.xyw, c.xyw)), -dot(a.xyz, cross(b.xyz, c.xyz)));
}

void main() {
    mat4 m = VeilCamera.ProjMat * VeilCamera.ViewMat;
    vec4 r0 = vec4(m[0][0], m[1][0], m[2][0], m[3][0]);
    vec4 r1 = vec4(m[0][1], m[1][1], m[2][1], m[3][1]);
    vec4 r2 = vec4(m[0][2], m[1][2], m[2][2], m[3][2]);
    vec4 r3 = vec4(m[0][3], m[1][3], m[2][3], m[3][3]);
    vec4 e = nullVector(r0, r1, r3);
    eyePos = e.xyz / e.w;
    zRow = vec4(r2.xyz, dot(r2, vec4(eyePos, 1.0)));
    wRow = r3.xyz;
    beamOrigin = OriginRange;
    beamDir = DirNear;
    beamColor = ColorTan;
    beamShape = Shape;
    beamExtra = Extra;

    if (Position.z < 1.5) {
        beamMode = 0.0;
        vec3 d = DirNear.xyz;
        vec3 a = mix(vec3(1.0, 0.0, 0.0), vec3(0.0, 1.0, 0.0), step(abs(d.y), 0.99));
        vec3 u = normalize(cross(a, d));
        vec3 w = cross(d, u);
        float radius = DirNear.w + ColorTan.w * OriginRange.w * Position.z;
        vec3 local = OriginRange.xyz + (u * Position.x + w * Position.y) * radius + d * (Position.z * OriginRange.w);
        gl_Position = m * vec4(local, 1.0);
        rayPoint = local;
        return;
    }

    int quad = int(Position.z - 1.5);
    rayPoint = vec3(Position.xy, 0.0);
    if (Extra.w > 1.5) {
        beamMode = 3.0;
        rayPoint = vec3(Position.xy * 0.5 + 0.5, 0.0);
        gl_Position = vec4(2.0, 2.0, 2.0, 1.0);
        if (quad == 0) {
            gl_Position = vec4((Extra.xy + rayPoint.xy) / MAP_TILES * 2.0 - 1.0, 0.0, 1.0);
        }
        return;
    }
    if (Extra.w > 0.5) {
        beamMode = 2.0;
        rayPoint = vec3(Position.xy * 0.5 + 0.5, 0.0);
        gl_Position = vec4(2.0, 2.0, 2.0, 1.0);
        if (quad == 0) {
            gl_Position = vec4(Position.xy, 0.0, 1.0);
        }
        return;
    }

    beamMode = 1.0;
    vec3 o = OriginRange.xyz;
    vec4 clip = m * vec4(o, 1.0);
    vec3 toEye = eyePos - o;
    float dist = length(toEye);
    float cosA = dot(DirNear.xyz, toEye / max(dist, 1e-4));
    float facing = pow(clamp(cosA, 0.0, 1.0), GLARE_FACING_POW);
    if (clip.w <= 0.05 || facing <= 0.002 || Extra.x <= 0.0) {
        gl_Position = vec4(2.0, 2.0, 2.0, 1.0);
        return;
    }
    vec2 lens = clip.xy / clip.w;

    vec2 size = vec2(textureSize(DepthSampler, 0));
    vec2 center = (lens * 0.5 + 0.5) * size;
    vec3 v = -toEye / max(dist, 1e-4);
    float denomW = dot(wRow, v);
    float denomZ = dot(zRow.xyz, v);
    float seen = 0.0;
    for (int y = -1; y <= 1; y++) {
        for (int x = -1; x <= 1; x++) {
            vec2 tap = center + vec2(x, y) * GLARE_TAP;
            if (any(lessThan(tap, vec2(0.0))) || any(greaterThanEqual(tap, size))) {
                seen += 1.0;
                continue;
            }
            float depth = texelFetch(DepthSampler, ivec2(tap), 0).r;
            float t = 1e6;
            if (depth < 1.0) {
                t = zRow.w / ((depth * 2.0 - 1.0) * denomW - denomZ);
            }
            seen += step(dist - GLARE_DEPTH_MARGIN, t);
        }
    }
    float visible = seen / 9.0;
    if (visible <= 0.0) {
        gl_Position = vec4(2.0, 2.0, 2.0, 1.0);
        return;
    }

    float intensity = min(Shape.z, 2.0);
    float power = 0.5 + 0.5 * intensity;
    float distGain = mix(GLARE_FAR, 1.0, 1.0 / (1.0 + dist / GLARE_FALLOFF));
    float amount = GLARE_GAIN * facing * power * distGain * visible * sqrt(Shape.w) * Extra.y;
    float proj = VeilCamera.ProjMat[1][1];
    float radius = Extra.x * min(GLARE_MIN_SCREEN + GLARE_WORLD * power * proj / max(dist, 0.5), GLARE_MAX_SCREEN) * (0.5 + 0.5 * facing);
    vec2 extent = vec2(radius * VeilCamera.ProjMat[0][0] / proj, radius);
    vec2 at = lens;
    if (quad > 0) {
        at = lens * GHOST_POS[quad - 1];
        extent *= GHOST_SIZE[quad - 1];
    } else {
        extent *= GLARE_REACH;
    }
    gl_Position = vec4(at + Position.xy * extent, 0.0, 1.0);
    beamShape = vec4(amount, float(quad), RING_RADIUS * (0.7 + 0.3 * intensity), RING_WIDTH * (0.7 + 0.3 * intensity));
    vec3 tint = ColorTan.rgb / max(max(ColorTan.r, max(ColorTan.g, ColorTan.b)), 1e-4);
    beamColor = vec4(tint, facing);
}

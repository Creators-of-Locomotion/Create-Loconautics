#veil:buffer veil:camera VeilCamera

in vec3 rayPoint;
flat in float beamMode;
flat in vec3 eyePos;
flat in vec4 zRow;
flat in vec3 wRow;
flat in vec4 beamOrigin;
flat in vec4 beamDir;
flat in vec4 beamColor;
flat in vec4 beamShape;
flat in vec4 beamExtra;

uniform sampler2D DepthSampler;
uniform sampler2D SceneSampler;
uniform sampler2D LowSampler;
uniform sampler2D FullDepthSampler;
uniform sampler3D ShadowGrid;
uniform sampler2D ShadowMap;
uniform sampler3D BodyGrid;
uniform sampler2D BodyData;
uniform int BodyCount;
uniform vec3 ShadowOrigin;
uniform vec3 ShadowCell;
uniform float BeamTime;
uniform float BeamNoise;
uniform float FogStart;
uniform float FogEnd;

out vec4 fragColor;

const float TAU = 6.2831853;
const int MAX_STEPS = 8;
const float DENSITY_SCALE = 1.1;
const float VOLUME_CAP = 0.18;
const float PHASE_G = 0.35;
const float PHASE_NORM = 1.18927;
const float HOT_GAIN = 0.45;
const float HOT_LENGTH = 0.6;
const float SPREAD_REF = 0.5;
const float START_SOFT = 0.2;
const float END_SOFT = 0.2;
const float SURFACE_GAIN = 4.0;
const float SURFACE_REF = 6.0;
const float SURFACE_ALBEDO = 5.0;
const float SURFACE_FLAT = 0.12;
const float SURFACE_CAP = 0.7;
const float SURFACE_TINT = 0.45;
const float LENS_GAIN = 1.5;
const float LENS_SIZE = 0.45;
const float DEPTH_BIAS = 0.02;
const float DEPTH_BIAS_SCALE = 0.002;
const float UPSAMPLE_EPS = 1e-4;

const int SHADOW_TAPS = 4;
const int SHADOW_SIZE = 64;
const int SHADOW_CELLS = 192;
const int MAP_COLUMNS = 8;
const float MAP_NONE = 4096.0;
const float SHADOW_LIFT = 0.08;
const float SHADOW_LAMP_CLEAR = 1.2;
const float SHADOW_DARK = 0.9;
const float SHADOW_SOFT = 0.12;
const float SHADOW_CONTACT = 4.0;
const float SHADOW_CONTACT_START = 1e-3;
const float SHADOW_SEARCH = 2.5;
const float SHADOW_PCF_MIN = 0.75;
const float SHADOW_PEN_MAX = 3.0;
const float SHADOW_LIGHT_MIN = 0.25;
const float SHADOW_LIGHT_SCALE = 1.5;
const float SHADOW_FADE = 0.3;
const float SHADOW_FADE_LENGTH = 32.0;
const float SHADOW_WOBBLE = 0.25;
const float FOG_SHADOW = 0.95;
const float FOG_SOFT = 1.0;

const float FLICKER = 0.04;
const float HAZE_AMOUNT = 0.22;
const float HAZE_FREQ = 0.45;
const float HAZE_DRIFT = 0.6;
const float STREAK_AMOUNT = 0.08;
const float STREAK_COUNT = 7.0;
const float EDGE_AMOUNT = 0.12;
const float WARM_SHIFT = 0.08;

const float GLARE_REACH = 1.8;
const float CORE_SIZE = 0.06;
const float CORE_WHITE = 0.55;
const float INNER_GAIN = 0.6;
const float INNER_SIZE = 0.05;
const float BLOOM_GAIN = 0.25;
const float BLOOM_LENGTH = 0.2;
const float HAZE_GAIN = 0.1;
const float HAZE_LENGTH = 0.35;
const vec4 RAY_LONG = vec4(7.0, 0.6, 0.5, 0.022);
const vec4 RAY_MID = vec4(13.0, 0.36, 0.28, 0.014);
const vec4 RAY_SHORT = vec4(29.0, 0.18, 0.16, 0.008);
const vec3 RAY_PRESENCE = vec3(0.55, 0.6, 0.7);
const float RAY_START = 0.08;
const float RAY_JITTER = 0.9;
const float RAY_TAPER = 0.7;
const float RAY_FAN = 0.015;
const float RAY_GLOW = 0.35;
const float RAY_WAVE = 0.35;
const float RAY_CLUMP = 0.6;
const float RAY_DRIFT = 0.05;
const float RAY_AWAY = 0.35;
const float RAY_SHIMMER = 0.7;
const float RAY_SHIMMER_AMOUNT = 0.25;
const float RING_GAIN = 0.09;
const float RING_WOBBLE = 0.08;
const float RING_SHIFT = 0.05;
const float RING_ARC = 0.7;
const float RING_HUE = 1.6;
const float RING_SATURATION = 0.55;
const float GHOST_GAIN = 0.06;
const vec3 GHOST_TINT_A = vec3(0.45, 1.0, 0.55);
const vec3 GHOST_TINT_B = vec3(0.85, 0.55, 1.0);
const vec3 GHOST_TINT_C = vec3(0.5, 0.75, 1.0);

float profile(float x) {
    x = clamp(x, 0.0, 1.0);
    return (1.0 - smoothstep(0.3, 1.0, x)) * (0.75 + 0.25 * (1.0 - x));
}

float fogProfile(float x) {
    return 1.0 - smoothstep(0.05, 1.0, clamp(x, 0.0, 1.0));
}

float axial(float s, float len, float falloff, float start) {
    float f = clamp(s / len, 0.0, 1.0);
    return pow(1.0 - f, falloff) * (1.0 - smoothstep(1.0 - END_SOFT, 1.0, f)) * smoothstep(0.0, start, s);
}

float phase(float c) {
    float m = max(1.0 + PHASE_G * PHASE_G - 2.0 * PHASE_G * c, 1e-4);
    return 0.6 + 0.4 * PHASE_NORM * inversesqrt(m * m * m);
}

float hash(float x) {
    return fract(sin(x * 12.9898 + 4.1414) * 43758.5453);
}

vec3 basisHelper(vec3 dir) {
    return mix(vec3(1.0, 0.0, 0.0), vec3(0.0, 1.0, 0.0), step(abs(dir.y), 0.9));
}

vec3 warp(vec3 p) {
    vec3 world = p + ShadowCell;
    return vec3(sin(world.z * TAU / 8.0 + world.y * TAU / 16.0),
            sin(world.x * TAU / 8.0 + world.z * TAU / 32.0),
            sin(world.x * TAU / 16.0 + world.y * TAU / 8.0));
}

vec3 scenePoint(ivec2 pixel, vec3 ray) {
    vec3 r = normalize(ray);
    float depth = texelFetch(DepthSampler, pixel, 0).r;
    return eyePos + r * (zRow.w / ((depth * 2.0 - 1.0) * dot(wRow, r) - dot(zRow.xyz, r)));
}

vec3 surfaceSide(ivec2 pixel, ivec2 offset, vec3 ps, vec3 v, vec3 dv) {
    ivec2 last = textureSize(DepthSampler, 0) - 1;
    vec3 ahead = scenePoint(min(pixel + offset, last), v + dv) - ps;
    vec3 behind = ps - scenePoint(max(pixel - offset, ivec2(0)), v - dv);
    if (dot(ahead, ahead) > 0.0 && (dot(ahead, ahead) < dot(behind, behind) || dot(behind, behind) <= 0.0)) {
        return ahead;
    }
    return behind;
}

vec3 bodyTurn(int slot, vec3 v) {
    return vec3(dot(texelFetch(BodyData, ivec2(0, slot), 0).xyz, v),
            dot(texelFetch(BodyData, ivec2(1, slot), 0).xyz, v),
            dot(texelFetch(BodyData, ivec2(2, slot), 0).xyz, v));
}

vec3 bodyPoint(int slot, vec3 p) {
    return bodyTurn(slot, p) + vec3(texelFetch(BodyData, ivec2(0, slot), 0).w,
            texelFetch(BodyData, ivec2(1, slot), 0).w,
            texelFetch(BodyData, ivec2(2, slot), 0).w);
}

ivec3 bodySize(int slot) {
    return ivec3(texelFetch(BodyData, ivec2(3, slot), 0).xyz + 0.5);
}

float solidAt(ivec3 cell, int slot) {
    if (slot < 0) {
        return texelFetch(ShadowGrid, cell, 0).r;
    }
    return texelFetch(BodyGrid, cell + ivec3(0, 0, slot * SHADOW_SIZE), 0).r;
}

vec2 march(vec3 start, vec3 dir, float s0, float s1, ivec3 size, int slot) {
    vec3 safe = dir;
    if (abs(safe.x) < 1e-5) {
        safe.x = 1e-5;
    }
    if (abs(safe.y) < 1e-5) {
        safe.y = 1e-5;
    }
    if (abs(safe.z) < 1e-5) {
        safe.z = 1e-5;
    }
    vec3 inv = 1.0 / safe;
    vec3 ta = -start * inv;
    vec3 tb = (vec3(size) - start) * inv;
    vec3 lo = min(ta, tb);
    vec3 hi = max(ta, tb);
    float t = max(max(lo.x, lo.y), max(lo.z, s0));
    float leave = min(min(hi.x, hi.y), min(hi.z, s1));
    vec2 result = vec2(MAP_NONE);
    if (t >= leave) {
        return result;
    }
    ivec3 cell = clamp(ivec3(floor(start + safe * (t + 1e-3))), ivec3(0), size - 1);
    vec3 dirSign = sign(safe);
    ivec3 stepCell = ivec3(dirSign);
    vec3 next = (vec3(cell) + max(dirSign, vec3(0.0)) - start) * inv;
    vec3 delta = abs(inv);
    float found = 0.0;
    for (int i = 0; i < SHADOW_CELLS; i++) {
        if (solidAt(cell, slot) > 0.5) {
            if (found < 0.5) {
                result.x = t;
                found = 1.0;
            }
        } else if (found > 0.5) {
            result.y = t;
            return result;
        }
        float tn = min(next.x, min(next.y, next.z));
        if (tn >= leave) {
            break;
        }
        t = tn;
        if (next.x <= next.y && next.x <= next.z) {
            cell.x += stepCell.x;
            next.x += delta.x;
        } else if (next.y <= next.z) {
            cell.y += stepCell.y;
            next.y += delta.y;
        } else {
            cell.z += stepCell.z;
            next.z += delta.z;
        }
        if (any(lessThan(cell, ivec3(0))) || any(greaterThanEqual(cell, size))) {
            break;
        }
    }
    if (found > 0.5) {
        result.y = leave;
    }
    return result;
}

vec2 traceMap() {
    vec2 x = rayPoint.xy * 2.0 - 1.0;
    vec3 d = beamDir.xyz;
    vec3 bu = normalize(cross(basisHelper(d), d));
    vec3 bw = cross(d, bu);
    vec3 side = bu * x.x + bw * x.y;
    vec3 start = beamOrigin.xyz + side * beamDir.w;
    vec3 dir = d + side * beamColor.w;
    vec2 nearest = march(start - ShadowOrigin, dir, SHADOW_LAMP_CLEAR, beamOrigin.w, ivec3(SHADOW_SIZE), -1);
    for (int i = 0; i < BodyCount; i++) {
        vec2 hit = march(bodyPoint(i, start), bodyTurn(i, dir), SHADOW_LAMP_CLEAR, beamOrigin.w, bodySize(i), i);
        if (hit.x < nearest.x) {
            nearest = hit;
        }
    }
    return nearest;
}

vec2 mapFetch(ivec2 base, int res, vec2 texel) {
    ivec2 t = clamp(ivec2(floor(texel)), ivec2(0), ivec2(res - 1));
    return texelFetch(ShadowMap, base + t, 0).rg;
}

vec2 mapTexel(vec3 q, float s, vec3 d, vec3 bu, vec3 bw, float radius, int res) {
    vec3 pr = q - d * s;
    return (0.5 + 0.5 * vec2(dot(pr, bu), dot(pr, bw)) / radius) * float(res);
}

float contactShadow(vec3 p, vec3 toLamp, float reach) {
    vec2 hit = march(p - ShadowOrigin, toLamp, 0.0, reach, ivec3(SHADOW_SIZE), -1);
    if (hit.x > SHADOW_CONTACT_START && hit.x < reach) {
        return 1.0 - SHADOW_DARK;
    }
    for (int i = 0; i < BodyCount; i++) {
        hit = march(bodyPoint(i, p), bodyTurn(i, toLamp), 0.0, reach, bodySize(i), i);
        if (hit.x > SHADOW_CONTACT_START && hit.x < reach) {
            return 1.0 - SHADOW_DARK;
        }
    }
    return 1.0;
}

float surfaceShadow(vec3 q, vec3 d, vec3 bu, vec3 bw, float rn, float k, ivec2 base, int res, float light, float noise) {
    float s = dot(q, d);
    if (s <= SHADOW_LAMP_CLEAR) {
        return 1.0;
    }
    float radius = rn + k * s;
    vec2 texel = mapTexel(q, s, d, bu, bw, radius, res);
    vec2 c = mapFetch(base, res, texel);
    float blocker = 0.0;
    float hits = 0.0;
    if (c.y < s) {
        blocker += c.x;
        hits += 1.0;
    }
    for (int j = 0; j < SHADOW_TAPS; j++) {
        float ang = TAU * (noise + float(j) / float(SHADOW_TAPS));
        vec2 e = mapFetch(base, res, texel + SHADOW_SEARCH * vec2(cos(ang), sin(ang)));
        if (e.y < s) {
            blocker += e.x;
            hits += 1.0;
        }
    }
    if (hits < 0.5) {
        return 1.0;
    }
    blocker /= hits;
    float gap = max(s - blocker, 0.0);
    float pen = max(min(light * gap / max(blocker, 0.5), SHADOW_PEN_MAX) * float(res) / (2.0 * radius), SHADOW_PCF_MIN);
    float occ = 0.0;
    for (int j = 0; j < SHADOW_TAPS; j++) {
        float ang = TAU * (fract(noise * 1.618034) + (float(j) + 0.5) / float(SHADOW_TAPS));
        float rad = pen * sqrt((float(j) + fract(noise * 7.13)) / float(SHADOW_TAPS));
        vec2 e = mapFetch(base, res, texel + rad * vec2(cos(ang), sin(ang)));
        occ += smoothstep(e.y, e.y + SHADOW_SOFT, s);
    }
    occ /= float(SHADOW_TAPS);
    float fade = SHADOW_FADE * smoothstep(0.0, SHADOW_FADE_LENGTH, gap);
    return 1.0 - SHADOW_DARK * occ * (1.0 - fade);
}

float fogShadow(vec3 q, float s, vec3 d, vec3 bu, vec3 bw, float radius, ivec2 base, int res, float light, float jitter) {
    if (s <= SHADOW_LAMP_CLEAR) {
        return 1.0;
    }
    vec2 texel = mapTexel(q, s, d, bu, bw, radius, res);
    vec2 c = mapFetch(base, res, texel);
    float gap = max(s - c.x, 0.0);
    float pen = max(min(light * gap / max(c.x, 0.5), SHADOW_PEN_MAX) * float(res) / (2.0 * radius), SHADOW_PCF_MIN);
    float ang = TAU * jitter;
    vec2 e = mapFetch(base, res, texel + pen * sqrt(fract(jitter * 7.13)) * vec2(cos(ang), sin(ang)));
    float occ = 0.5 * (smoothstep(c.y, c.y + FOG_SOFT, s) + smoothstep(e.y, e.y + FOG_SOFT, s));
    return 1.0 - FOG_SHADOW * occ;
}

vec3 dither(vec3 color, float noise) {
    return min(floor(min(color, vec3(1.0)) * 255.0 + noise) / 255.0, vec3(1.0));
}

float viewDistance(float depth) {
    return VeilCamera.ProjMat[3][2] / (depth * 2.0 - 1.0 + VeilCamera.ProjMat[2][2]);
}

vec3 upsample() {
    ivec2 lowSize = textureSize(LowSampler, 0);
    ivec2 fullSize = textureSize(FullDepthSampler, 0);
    ivec2 fp = min(ivec2(gl_FragCoord.xy), fullSize - 1);
    float zf = viewDistance(texelFetch(FullDepthSampler, fp, 0).r);
    vec2 lp = gl_FragCoord.xy * vec2(lowSize) / vec2(fullSize) - 0.5;
    vec2 cell = floor(lp);
    vec2 f = lp - cell;
    vec3 sum = vec3(0.0);
    float total = 0.0;
    for (int i = 0; i < 4; i++) {
        ivec2 o = ivec2(i & 1, i >> 1);
        ivec2 q = clamp(ivec2(cell) + o, ivec2(0), lowSize - 1);
        float zl = viewDistance(texelFetch(DepthSampler, q, 0).r);
        vec2 wb = mix(1.0 - f, f, vec2(o));
        float rel = (zl - zf) / max(zf, 1e-3);
        float w = wb.x * wb.y / (UPSAMPLE_EPS + rel * rel) + 1e-6;
        sum += texelFetch(LowSampler, q, 0).rgb * w;
        total += w;
    }
    return sum / total;
}

float angularNoise(float ang, float seed, float speed) {
    return 0.5 * sin(ang * 3.0 + seed * 21.0 + BeamTime * speed)
            + 0.3 * sin(ang * 7.0 + seed * 37.0 - BeamTime * speed * 1.7)
            + 0.2 * sin(ang * 13.0 + seed * 53.0);
}

float rayLayer(float rq, float ang, vec4 layer, float presence, float salt, float seed, float vary, float facing) {
    float count = layer.x;
    float sector = (ang / TAU + 0.5) * count;
    float base = floor(sector);
    float sum = 0.0;
    for (int n = -1; n <= 1; n++) {
        float idx = base + float(n);
        float key = mod(idx, count) + seed * 97.0 + salt;
        float h1 = hash(key);
        float h2 = hash(key * 1.7 + 3.1);
        float h3 = hash(key * 2.3 + 7.7);
        float h4 = hash(key * 3.1 + 11.3);
        float center = idx + 0.5 + vary * (h1 - 0.5) * RAY_JITTER;
        float da = (sector - center) / count * TAU;
        float angC = center / count * TAU;
        float wave = sin(angC * 2.0 + seed * 21.0 + BeamTime * RAY_DRIFT) + 0.5 * sin(angC * 5.0 - seed * 13.0 - BeamTime * RAY_DRIFT * 1.3);
        float on = mix(1.0, step(h2, presence) * smoothstep(-RAY_CLUMP, RAY_CLUMP, wave + 0.4), vary);
        float shimmer = BeamNoise * RAY_SHIMMER_AMOUNT * sin(BeamTime * RAY_SHIMMER * (0.6 + 0.8 * h4) + h1 * TAU);
        float pick = h3 * h3;
        float reach = layer.y * mix(1.0, (0.3 + 1.4 * pick) * (1.0 + RAY_WAVE * wave), vary) * mix(RAY_AWAY, 1.0, facing) * (1.0 + 0.5 * shimmer);
        float f = clamp(rq / max(reach, 1e-3), 0.0, 1.0);
        float halfWidth = layer.w * mix(1.0, 0.6 + 0.8 * h4, vary) * (1.0 - RAY_TAPER * f) + RAY_FAN * rq;
        float lateral = rq * sin(clamp(da, -1.5, 1.5));
        float along = (1.0 - f) * (1.0 - f) / (1.0 + rq / (RAY_GLOW * max(reach, 1e-3)));
        float bright = mix(1.0, 0.25 + 0.75 * h3, vary) * (1.0 + shimmer);
        sum += layer.z * bright * on * exp(-lateral * lateral / (halfWidth * halfWidth)) * along;
    }
    return sum;
}

vec3 glare() {
    vec2 p = rayPoint.xy;
    float rq = length(p);
    if (rq >= 1.0) {
        discard;
    }
    float amount = beamShape.x;
    int quad = int(beamShape.y + 0.5);
    vec3 tint = beamColor.rgb;
    float seed = beamExtra.z;
    float noise = BeamNoise;
    if (quad > 0) {
        vec3 ghost = GHOST_TINT_C;
        if (quad == 1) {
            ghost = GHOST_TINT_A;
        } else if (quad == 2) {
            ghost = GHOST_TINT_B;
        }
        return amount * GHOST_GAIN * ghost * tint * (1.0 - smoothstep(0.3, 1.0, rq)) * (0.6 + 0.4 * rq);
    }
    float r = rq * GLARE_REACH;
    float edge = 1.0 - smoothstep(0.55, 1.0, rq);
    float ang = atan(p.y, p.x + 1e-6);
    float facing = beamColor.w;
    float vary = min(noise * 2.0, 1.0);

    float core = exp(-r * r / (CORE_SIZE * CORE_SIZE));
    float inner = INNER_GAIN / (1.0 + r * r / (INNER_SIZE * INNER_SIZE));
    float bloom = BLOOM_GAIN / (1.0 + r * r / (BLOOM_LENGTH * BLOOM_LENGTH));
    float haze = HAZE_GAIN * exp(-rq / HAZE_LENGTH);
    float rays = rayLayer(rq, ang, RAY_LONG, RAY_PRESENCE.x, 0.0, seed, vary, facing)
            + rayLayer(rq, ang, RAY_MID, RAY_PRESENCE.y, 17.0, seed, vary, facing)
            + rayLayer(rq, ang, RAY_SHORT, RAY_PRESENCE.z, 41.0, seed, vary, facing);
    rays *= smoothstep(0.0, RAY_START, rq) * (1.0 - smoothstep(0.8, 1.0, rq));

    vec2 shift = vec2(0.0);
    float wobble = 0.0;
    float arc = 1.0;
    float drift = 0.0;
    if (noise > 0.0) {
        float side = seed * TAU;
        shift = noise * RING_SHIFT * vec2(cos(side), sin(side));
        wobble = noise * RING_WOBBLE * angularNoise(ang, seed, 0.25);
        arc = mix(1.0, (1.0 - RING_ARC + RING_ARC * (0.5 + 0.5 * cos(ang - side))) * (0.7 + 0.3 * angularNoise(ang, seed + 0.31, 0.4)), noise);
        drift = noise * 0.12 * sin(BeamTime * 0.3 + seed * 17.0 + ang * 2.0);
    }
    vec2 rp = p * GLARE_REACH - shift;
    float rr = length(rp);
    float ringRadius = beamShape.z * (1.0 + wobble);
    float ringWidth = beamShape.w * (0.6 + 0.8 * arc);
    float dr = (rr - ringRadius) / ringWidth;
    vec3 hue = 0.5 + 0.5 * cos(TAU * (0.4 - clamp(dr, -2.5, 2.5) * RING_HUE * 0.075 + vec3(0.0, 0.33, 0.67) + drift));
    vec3 ringColor = mix(vec3(1.0), hue, RING_SATURATION);
    vec3 ring = RING_GAIN * max(arc, 0.0) * exp(-0.5 * dr * dr) * ringColor;

    return amount * (core * mix(tint, vec3(1.0), CORE_WHITE) + (edge * (inner + bloom + haze) + rays) * tint + edge * ring);
}

void main() {
    float noise = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
    if (beamMode > 2.5) {
        fragColor = vec4(traceMap(), 0.0, 0.0);
        return;
    }
    if (beamMode > 1.5) {
        fragColor = vec4(upsample(), 0.0);
        return;
    }
    if (beamMode > 0.5) {
        fragColor = vec4(dither(glare(), fract(noise + 0.6180339)), 0.0);
        return;
    }
    ivec2 size = textureSize(DepthSampler, 0);
    ivec2 pixel = min(ivec2(gl_FragCoord.xy), size - 1);
    float depth = texelFetch(DepthSampler, pixel, 0).r;
    vec3 v = normalize(rayPoint - eyePos);
    float sky = step(1.0, depth);
    float tScene = 1e6;
    if (depth < 1.0) {
        tScene = zRow.w / ((depth * 2.0 - 1.0) * dot(wRow, v) - dot(zRow.xyz, v));
    }
    vec3 ps = eyePos + v * tScene;
    vec3 dvx = dFdx(v);
    vec3 dvy = dFdy(v);
    float bias = DEPTH_BIAS + (1.0 - sky) * DEPTH_BIAS_SCALE * min(tScene, 1.0e4);

    vec3 o = beamOrigin.xyz;
    float len = beamOrigin.w;
    vec3 d = beamDir.xyz;
    float rn = beamDir.w;
    float k = beamColor.w;
    float density = beamShape.x;
    float falloff = beamShape.y;
    float intensity = beamShape.z;
    float strength = beamShape.w;
    int steps = int(beamExtra.y);
    int parts = int(floor(beamExtra.w + 1e-3));
    float seed = fract(beamExtra.w);
    int tile = int(beamExtra.z + 0.5) - 1;

    vec3 wv = eyePos - o;
    float sv = dot(v, d);
    float s0 = dot(wv, d);
    float t0 = 0.0;
    float t1 = tScene;
    if (abs(sv) < 1e-6) {
        if (s0 < 0.0 || s0 > len) {
            discard;
        }
    } else {
        float ta = -s0 / sv;
        float tb = (len - s0) / sv;
        t0 = max(t0, min(ta, tb));
        t1 = min(t1, max(ta, tb));
    }

    float a0 = rn + k * s0;
    float a1 = k * sv;
    float A = 1.0 - sv * sv - a1 * a1;
    float B = dot(wv, v) - s0 * sv - a0 * a1;
    float C = dot(wv, wv) - s0 * s0 - a0 * a0;
    if (abs(A) < 1e-6) {
        if (A < 0.0) {
            A = -1e-6;
        } else {
            A = 1e-6;
        }
    }
    float disc = B * B - A * C;
    if (A > 0.0) {
        if (disc < 0.0) {
            discard;
        }
        float q = sqrt(disc);
        t0 = max(t0, (-B - q) / A);
        t1 = min(t1, (-B + q) / A);
    } else if (disc >= 0.0) {
        float q = sqrt(disc);
        float lo = (-B + q) / A;
        float hi = (-B - q) / A;
        if (min(t1, lo) - t0 >= t1 - max(t0, hi)) {
            t1 = min(t1, lo);
        } else {
            t0 = max(t0, hi);
        }
    }
    if (t1 <= t0) {
        discard;
    }

    float breathe = 1.0;
    vec3 bu = vec3(1.0, 0.0, 0.0);
    vec3 bw = vec3(0.0, 1.0, 0.0);
    if (BeamNoise > 0.0) {
        breathe = 1.0 + BeamNoise * FLICKER * (0.6 * sin(BeamTime * 1.3 + seed * 40.0) + 0.4 * sin(BeamTime * 3.7 + seed * 17.0));
    }
    if (BeamNoise > 0.0 || tile >= 0) {
        bu = normalize(cross(basisHelper(d), d));
        bw = cross(d, bu);
    }
    ivec2 mapBase = ivec2(0);
    int mapRes = 1;
    if (tile >= 0) {
        mapRes = textureSize(ShadowMap, 0).x / MAP_COLUMNS;
        mapBase = ivec2(tile % MAP_COLUMNS, tile / MAP_COLUMNS) * mapRes;
    }
    float light = max(rn, SHADOW_LIGHT_MIN) * SHADOW_LIGHT_SCALE;
    float wobble = BeamNoise * SHADOW_WOBBLE;
    vec3 gridShift = o - ShadowOrigin;

    float rref = rn + SPREAD_REF;
    float apex = rn / k;
    float start = min(START_SOFT + 0.5 * rn, 0.3 * len);
    float span = t1 - t0;

    float volume = 0.0;
    vec3 volumeTint = vec3(1.0);
    if ((parts & 1) != 0) {
        bool lensFirst = sv >= 0.0;
        float sum = 0.0;
        float along = 0.0;
        for (int i = 0; i < MAX_STEPS; i++) {
            if (i >= steps) {
                break;
            }
            float u = (float(i) + noise) / float(steps);
            float t = t1 - span * u * u;
            if (lensFirst) {
                t = t0 + span * u * u;
            }
            vec3 q = wv + v * t;
            float s = clamp(dot(q, d), 0.0, len);
            float radius = rn + k * s;
            vec3 pr = q - d * s;
            float x = length(pr) / max(radius, 1e-4);
            float haze = 1.0;
            if (BeamNoise > 0.0) {
                float ang = atan(dot(pr, bw), dot(pr, bu) + 1e-6);
                float flow = s - BeamTime * HAZE_DRIFT;
                float clump = sin(flow * HAZE_FREQ + 1.7 * sin(dot(q, vec3(0.53, 0.71, 0.37)) * HAZE_FREQ + seed * 31.0))
                        + 0.5 * sin(flow * HAZE_FREQ * 2.3 + dot(q, vec3(-0.61, 0.43, 0.67)) * HAZE_FREQ * 2.1 + seed * 17.0);
                float streak = sin(ang * STREAK_COUNT + seed * 23.0) * sin(ang * 3.0 - seed * 11.0 + s * 0.15);
                haze = max(1.0 + BeamNoise * (HAZE_AMOUNT * clump / 1.5 + STREAK_AMOUNT * streak), 0.0);
                x *= 1.0 + BeamNoise * EDGE_AMOUNT * (0.5 + 0.5 * sin(ang * 5.0 + s * 0.7 + BeamTime * 0.4 + seed * 13.0));
            }
            float r = rref / max(radius, rref);
            float spread = r * sqrt(sqrt(r));
            float hot = 1.0 + HOT_GAIN * exp(-s / HOT_LENGTH);
            vec3 ldir = normalize(q + d * apex);
            float w = fogProfile(x) * spread * hot * axial(s, len, falloff, start) * phase(dot(ldir, -v)) * u * haze;
            if (tile >= 0 && w > 0.0) {
                vec3 qw = q;
                if (wobble > 0.0) {
                    qw += wobble * warp(q + gridShift);
                }
                float sw = max(dot(qw, d), 0.0);
                w *= fogShadow(qw, sw, d, bu, bw, rn + k * sw, mapBase, mapRes, light, fract(noise + float(i) * 0.618034));
            }
            sum += w;
            along += w * s;
        }
        float tau = density * DENSITY_SCALE * sum * 2.0 * span / float(steps);
        volume = VOLUME_CAP * (1.0 - exp(-tau * intensity * breathe)) * mix(smoothstep(0.0, 2.0 * bias, span), 1.0, sky);
        if (BeamNoise > 0.0 && sum > 1e-6) {
            float warm = BeamNoise * WARM_SHIFT * (1.0 - 2.0 * along / (sum * len));
            volumeTint = vec3(1.0 + warm, 1.0, 1.0 - warm);
        }
    }

    vec3 surface = vec3(0.0);
    if ((parts & 2) != 0 && sky < 0.5 && tScene <= t1 + bias && beamExtra.x > 0.0) {
        vec3 qs = ps - o;
        float ss = dot(qs, d);
        float rs = rn + k * ss;
        float xs = length(qs - d * ss) / max(rs, 1e-4);
        if (ss > 0.0 && ss < len && xs < 1.0) {
            vec3 n = cross(surfaceSide(pixel, ivec2(1, 0), ps, v, dvx), surfaceSide(pixel, ivec2(0, 1), ps, v, dvy));
            float nl = length(n);
            if (nl > 1e-12) {
                n = n / nl;
            } else {
                n = vec3(0.0);
            }
            if (dot(n, v) > 0.0) {
                n = -n;
            }
            vec3 ldir = normalize(qs + d * apex);
            float lambert = 0.5;
            if (nl > 1e-12) {
                lambert = sqrt(max(dot(n, -ldir), 0.0));
            }
            float pool = SURFACE_GAIN * intensity * breathe * profile(xs) * axial(ss, len, falloff, start) * lambert / (1.0 + ss / SURFACE_REF);
            if (pool > 0.0 && tile >= 0) {
                vec3 qw = qs + n * SHADOW_LIFT;
                if (wobble > 0.0) {
                    qw += wobble * warp(qw + gridShift);
                }
                float lit = surfaceShadow(qw, d, bu, bw, rn, k, mapBase, mapRes, light, noise);
                float reach = min(SHADOW_CONTACT, ss - SHADOW_LAMP_CLEAR);
                if (reach > 0.0) {
                    lit = min(lit, contactShadow(ps + n * SHADOW_LIFT, -ldir, reach));
                }
                pool *= lit;
            }
            vec3 scene = texelFetch(SceneSampler, pixel, 0).rgb;
            vec3 albedo = mix(vec3(dot(scene, vec3(0.299, 0.587, 0.114))), scene, SURFACE_TINT);
            vec3 lift = beamColor.rgb * pool * (albedo * SURFACE_ALBEDO + SURFACE_FLAT);
            float peak = max(lift.r, max(lift.g, lift.b));
            surface = beamExtra.x * lift * (SURFACE_CAP * (1.0 - exp(-peak / SURFACE_CAP)) / max(peak, 1e-5));
        }
    }

    vec3 oc = o - eyePos;
    float tc = dot(oc, v);
    float lens = 0.0;
    if ((parts & 4) != 0 && tc > 0.0 && tc < tScene + bias) {
        float sigma = LENS_SIZE * max(rn, 0.02);
        float b2 = max(dot(oc, oc) - tc * tc, 0.0);
        float facing = 0.15 + 0.85 * smoothstep(0.0, 1.0, -sv);
        lens = LENS_GAIN * min(intensity, 1.5) * facing * exp(-b2 / (sigma * sigma));
    }

    if (FogEnd > FogStart) {
        float fog = 1.0 - smoothstep(FogStart, FogEnd, 0.5 * (t0 + t1));
        volume *= fog;
        surface *= fog;
        lens *= fog;
    }

    vec3 color = strength * (beamColor.rgb * volumeTint * volume + surface) + sqrt(strength) * beamColor.rgb * lens;
    fragColor = vec4(dither(color, fract(noise + 0.6180339)), 0.0);
}

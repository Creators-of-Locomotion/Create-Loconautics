package com.lycoris.loconautics.client.light;

public record BeamParams(double ox, double oy, double oz, float dx, float dy, float dz, float range, float angleRad, float nearRadius, int rgb, float intensity, float density, float falloff) {
}

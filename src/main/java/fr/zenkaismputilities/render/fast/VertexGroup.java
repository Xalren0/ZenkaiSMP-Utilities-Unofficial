package fr.zenkaismputilities.render.fast;

import com.mojang.blaze3d.vertex.VertexConsumer;

/**
 * Gathers the seven calls that describe a vertex into a single one, to benefit from direct writing. The place and normal computations
 * remain those of the game (default methods): the vertex is the same to the bit.
 */
public final class VertexGroup implements VertexConsumer {
    private VertexConsumer to;
    private float x, y, z, r, g, b, a, u, v, nx, ny, nz;
    private int overlay, light;

    public VertexGroup into(VertexConsumer target) {
        to = target;
        return this;
    }

    @Override public VertexConsumer vertex(double x, double y, double z) {
        this.x = (float) x;
        this.y = (float) y;
        this.z = (float) z;
        return this;
    }

    @Override public VertexConsumer color(float r, float g, float b, float a) {
        this.r = r;
        this.g = g;
        this.b = b;
        this.a = a;
        return this;
    }

    @Override public VertexConsumer color(int r, int g, int b, int a) {
        // The half point keeps the same value once multiplied by 255 again.
        return color((r + 0.5f) / 255, (g + 0.5f) / 255, (b + 0.5f) / 255, (a + 0.5f) / 255);
    }

    @Override public VertexConsumer uv(float u, float v) {
        this.u = u;
        this.v = v;
        return this;
    }

    @Override public VertexConsumer overlayCoords(int u, int v) {
        overlay = u & 0xFFFF | v << 16;
        return this;
    }

    @Override public VertexConsumer uv2(int u, int v) {
        light = u & 0xFFFF | v << 16;
        return this;
    }

    @Override public VertexConsumer normal(float x, float y, float z) {
        nx = x;
        ny = y;
        nz = z;
        return this;
    }

    @Override public void endVertex() {
        to.vertex(x, y, z, r, g, b, a, u, v, overlay, light, nx, ny, nz);
    }

    @Override public void defaultColor(int r, int g, int b, int a) {
        to.defaultColor(r, g, b, a);
    }

    @Override public void unsetDefaultColor() {
        to.unsetDefaultColor();
    }
}

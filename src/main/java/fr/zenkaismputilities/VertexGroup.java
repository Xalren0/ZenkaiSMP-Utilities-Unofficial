package fr.zenkaismputilities;

import com.mojang.blaze3d.vertex.VertexConsumer;

/**
 * Réunit les sept appels qui décrivent un sommet en un seul, pour profiter de l'écriture directe. Les calculs de place
 * et de normale restent ceux du jeu (méthodes par défaut) : le sommet est le même au bit près.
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
        // Le demi-point garde la même valeur une fois remultipliée par 255.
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

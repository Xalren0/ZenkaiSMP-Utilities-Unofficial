package fr.zenkaismputilities.hud;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;

/** Transparency of a block of drawing: multiplies all colours while it is active. */
public final class HudAlpha {
    private HudAlpha() {}

    private static float current = 1f;

    /** Read by RenderSystemMixin, for every colour. */
    public static float current() {
        return current;
    }

    public static void begin(GuiGraphics g, double alpha) {
        if (alpha >= 0.999) return;
        g.flush();
        current = (float) Math.max(0.05, alpha);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
    }

    public static void end(GuiGraphics g) {
        if (current >= 0.999f) return;
        g.flush();
        current = 1f;
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
    }
}

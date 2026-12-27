package fr.zenkaismputilities;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;

/** Transparence d'un bloc de dessin : multiplie toutes les couleurs tant qu'elle est active. */
public final class HudAlpha {
    private HudAlpha() {}

    /** Lu par RenderSystemMixin. */
    public static float current = 1f;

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

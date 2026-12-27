package fr.zenkaismputilities;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.versions.forge.ForgeVersion;

/** Imitation de l'écran de chargement du jeu, pour masquer le retour aux timerifts. */
final class FakeLoading {
    private FakeLoading() {}

    /** Logo déjà chargé par le jeu : rien à fournir avec le mod. */
    private static final ResourceLocation LOGO = new ResourceLocation("textures/gui/title/mojangstudios.png");

    static void draw(GuiGraphics g, double progress, double alpha) {
        int a = (int) Math.round(alpha * 255);
        // En dessous, le jeu dessine le texte en opaque : on s'arrête là.
        if (a < 8) return;
        Minecraft mc = Minecraft.getInstance();
        int w = g.guiWidth(), h = g.guiHeight(), cx = w / 2;
        // Suit l'option d'accessibilité « écran de chargement monochrome », comme le vrai.
        int back = mc.options.darkMojangStudiosBackground().get() ? 0x000000 : 0xEF323D;
        int white = a << 24 | 0xFFFFFF;

        HudEraser.drawingOwn = true;
        g.pose().pushPose();
        g.pose().translate(0, 0, 2000);
        g.fill(RenderType.guiOverlay(), 0, 0, w, h, a << 24 | back);

        // Logo en deux moitiés, mêmes proportions que le jeu.
        double unit = Math.min(w * 0.75, h) * 0.25;
        int logoH = (int) unit, half = (int) (unit * 2), top = h / 2 - (int) (unit * 0.5);
        g.flush();
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(770, 1);
        g.setColor(1f, 1f, 1f, (float) alpha);
        g.blit(LOGO, cx - half, top, half, logoH, -0.0625f, 0f, 120, 60, 120, 120);
        g.blit(LOGO, cx, top, half, logoH, 0.0625f, 60f, 120, 60, 120, 120);
        g.setColor(1f, 1f, 1f, 1f);
        RenderSystem.defaultBlendFunc();

        int y = (int) (h * 0.8325);
        bar(g, cx - half, y - 5, cx + half, y + 5, progress, white);
        centered(g, stage(progress), cx, y - 17, white);

        // Ligne mémoire en haut et version en bas, comme au démarrage de Forge.
        Runtime run = Runtime.getRuntime();
        long max = run.maxMemory() >> 20, used = (run.totalMemory() - run.freeMemory()) >> 20;
        double part = max > 0 ? Math.min(1.0, used / (double) max) : 0;
        String memory = L.t("Memory: %s/%s MB", "Mémoire : %s/%s Mo").formatted(used, max) + " (" + Ui.percent(part) + ")";
        centered(g, memory, cx, 6, white);
        bar(g, cx - half, 17, cx + half, 24, part, white);
        text(g, SharedConstants.getCurrentVersion().getName() + "-" + ForgeVersion.getVersion(), 4, h - 12, white);

        g.pose().popPose();
        g.flush();
        HudEraser.drawingOwn = false;
    }

    private static String stage(double progress) {
        if (progress < 0.25) return L.t("Loading bootstrap resources", "Chargement des ressources de base");
        if (progress < 0.5) return L.t("Initializing game", "Initialisation du jeu");
        if (progress < 0.75) return L.t("Reloading resources", "Rechargement des ressources");
        if (progress < 0.999) return L.t("Loading terrain", "Chargement du terrain");
        return L.t("Loading complete", "Chargement terminé");
    }

    private static void centered(GuiGraphics g, String text, int cx, int y, int color) {
        text(g, text, cx - Ui.font().width(text) / 2, y, color);
    }

    private static void text(GuiGraphics g, String text, int x, int y, int color) {
        g.drawString(Ui.font(), text, x, y, color, false);
    }

    private static void bar(GuiGraphics g, int x0, int y0, int x1, int y1, double progress, int color) {
        int fill = (int) Math.ceil((x1 - x0 - 2) * progress);
        RenderType type = RenderType.guiOverlay();
        if (fill > 2) g.fill(type, x0 + 2, y0 + 2, x0 + fill, y1 - 2, color);
        g.fill(type, x0 + 1, y0, x1 - 1, y0 + 1, color);
        g.fill(type, x0 + 1, y1 - 1, x1 - 1, y1, color);
        g.fill(type, x0, y0, x0 + 1, y1, color);
        g.fill(type, x1 - 1, y0, x1, y1, color);
    }
}

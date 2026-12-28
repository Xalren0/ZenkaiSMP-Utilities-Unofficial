package fr.zenkaismputilities;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.DisplayRenderer;
import net.minecraft.world.entity.Display;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Panneaux de texte flottants (spawn, marché). Le jeu les dessine avec les entités et leur fond transparent bouche la profondeur :
 * l'aura et les effets, dessinés plus tard, disparaissaient derrière, et Photon rendait le fond tout noir. Ils sont donc dessinés
 * tout à la fin de l'image, après les auras.
 */
@Mod.EventBusSubscriber(modid = ZenkaiSMPUtilities.ID, value = Dist.CLIENT)
public final class TextPanels {
    private TextPanels() {}

    private static final class Panel {
        final PoseStack pose = new PoseStack();
        DisplayRenderer.TextDisplayRenderer renderer;
        Display.TextDisplay entity;
        Display.TextDisplay.TextRenderState state;
        int light;
        float partial;
    }

    /** Réutilisés d'une image à l'autre ; seuls les count premiers servent. */
    private static final List<Panel> PANELS = new ArrayList<>();
    /** Le plus loin d'abord : la vue regarde vers les z négatifs. */
    private static final Comparator<Panel> FAR = Comparator.comparingDouble(panel -> panel.pose.last().pose().m32());
    private static int count;
    private static boolean world;

    /** Vrai si ce panneau est gardé pour la fin de l'image. */
    public static boolean later(DisplayRenderer.TextDisplayRenderer renderer, Display.TextDisplay entity, Display.TextDisplay.TextRenderState state,
                                PoseStack pose, int light, float partial) {
        if (!world) return false;
        if (count == PANELS.size()) PANELS.add(new Panel());
        Panel panel = PANELS.get(count++);
        panel.pose.last().pose().set(pose.last().pose());
        panel.pose.last().normal().set(pose.last().normal());
        panel.renderer = renderer;
        panel.entity = entity;
        panel.state = state;
        panel.light = light;
        panel.partial = partial;
        return true;
    }

    /** En dernier : les auras se dessinent au même moment. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onStage(RenderLevelStageEvent event) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_SKY) {
            count = 0;
            world = true;
        } else if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_LEVEL) {
            world = false;
            if (count > 0) CapeLight.last(TextPanels::draw);
            count = 0;
        }
    }

    private static void draw(MultiBufferSource.BufferSource source) {
        List<Panel> shown = PANELS.subList(0, count);
        shown.sort(FAR);
        for (Panel panel : shown) {
            panel.renderer.renderInner(panel.entity, panel.state, panel.pose, source, panel.light, panel.partial);
            source.endBatch();
            panel.entity = null;
            panel.state = null;
        }
    }
}

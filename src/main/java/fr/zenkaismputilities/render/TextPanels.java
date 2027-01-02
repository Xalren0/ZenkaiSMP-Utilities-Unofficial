package fr.zenkaismputilities.render;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.zenkaismputilities.ZenkaiSMPUtilities;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.DisplayRenderer;
import net.minecraft.world.entity.Display;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Floating text panels (spawn, market). The game draws them with the entities and their transparent background blocks the depth: the aura
 * and effects, drawn later, disappeared behind, and Photon made the background fully black. They are therefore drawn at the very end of
 * the frame, after the auras.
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

    /** Reused from one frame to the next; only the first count ones are used. */
    private static final List<Panel> PANELS = new ArrayList<>();
    /** Farthest first: the view looks towards negative z. */
    private static final Comparator<Panel> FAR = Comparator.comparingDouble(panel -> panel.pose.last().pose().m32());
    private static int count;
    private static boolean world;

    /** True when this panel is kept for the end of the frame. */
    public static boolean later(DisplayRenderer.TextDisplayRenderer renderer, Display.TextDisplay entity,
            Display.TextDisplay.TextRenderState state,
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

    /** Last: the auras are drawn at the same moment. */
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

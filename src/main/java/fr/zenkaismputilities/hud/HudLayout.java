package fr.zenkaismputilities.hud;

import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.ui.Theme;
import fr.zenkaismputilities.ui.Ui;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/** Moves, resizes and hides the interface elements. */
public final class HudLayout {
    private HudLayout() {}

    public static final String HOTBAR = "minecraft:hotbar", CHAT = "minecraft:chat_panel";

    private record Pushed(String id, GuiGraphics graphics, boolean posed) {}

    private static final Deque<Pushed> PUSHED = new ArrayDeque<>();
    /** Heights actually used by Forge (health, armour, food). */
    private static int healthHeight = 39, armorHeight = 39, foodHeight = 39;

    private static final Map<ResourceLocation, String> IDS = new HashMap<>();

    /** Identifier as text, requested several times per frame for each element. */
    private static String id(RenderGuiOverlayEvent event) {
        return IDS.computeIfAbsent(event.getOverlay().id(), ResourceLocation::toString);
    }

    /** Original area {x, y, width, height, anchorX, anchorY}, or null when unknown. */
    public static double[] box(String id, int w, int h) {
        Minecraft mc = Minecraft.getInstance();
        Settings s = Settings.get();
        switch (id) {
            case HOTBAR:
                if (s.hud.hotbarVertical) return new double[]{4, h / 2.0 - 91, 22, 182, 4, h / 2.0};
                return new double[]{w / 2.0 - 91, h - 22, 182, 22, w / 2.0, h};
            case CHAT: {
                int cw = mc.gui.getChat().getWidth() + 12;
                int ch = mc.gui.getChat().getHeight();
                return new double[]{0, h - 40 - ch, cw, ch, 0, h - 40};
            }
            case "minecraft:player_health":
                return new double[]{w / 2.0 - 91, h - healthHeight, 81, 9, w / 2.0 - 91, h - 30};
            case "minecraft:armor_level":
                return new double[]{w / 2.0 - 91, h - armorHeight, 81, 9, w / 2.0 - 91, h - 30};
            case "minecraft:food_level":
                return new double[]{w / 2.0 + 10, h - foodHeight, 81, 9, w / 2.0 + 91, h - 30};
            case "minecraft:experience_bar":
                return new double[]{w / 2.0 - 91, h - 36, 182, 12, w / 2.0, h - 24};
            case "minecraft:boss_event_progress":
                return new double[]{w / 2.0 - 91, 2, 182, 20, w / 2.0, 0};
            case "minecraft:scoreboard":
                return new double[]{w - 100, h / 2.0 - 40, 98, 80, w, h / 2.0};
            case "minecraft:potion_icons":
                return new double[]{w - 52, 0, 50, 50, w, 0};
            case "dragonminez:xenoversehud":
            case "dragonminez:alternativehud":
            case "dragonminez:modernhud":
                return new double[]{0, 0, 200, 56, 0, 0};
            default:
                return null;
        }
    }

    /** Point around which the element grows or shrinks. */
    private static double[] anchor(String id, HudSettings.Element e, double[] box, int w, int h) {
        if (e != null && e.anchor >= 0 && e.anchor < 9) {
            return new double[]{w * (e.anchor % 3) / 2.0, h * (e.anchor / 3) / 2.0};
        }
        if (box != null) return new double[]{box[4], box[5]};
        return new double[]{w / 2.0, h / 2.0};
    }

    private static double scale(HudSettings.Element e, double[] box) {
        double own = e == null ? 1.0 : e.scale;
        return box == null ? own : own * Settings.get().hud.hudScale;
    }

    public static boolean changes(String id, int w, int h) {
        HudSettings.Element e = Settings.get().hud.layout.get(id);
        // The case of almost every element: no need to look for their place.
        if (e == null && Settings.get().hud.hudScale == 1.0) return false;
        double s = scale(e, box(id, w, h));
        return s != 1.0 || (e != null && (e.dx != 0 || e.dy != 0));
    }

    public static void transform(GuiGraphics g, String id, int w, int h) {
        HudSettings.Element e = Settings.get().hud.layout.get(id);
        double[] box = box(id, w, h);
        double[] a = anchor(id, e, box, w, h);
        double s = scale(e, box);
        double dx = e == null ? 0 : e.dx * w, dy = e == null ? 0 : e.dy * h;
        g.pose().translate(dx + a[0], dy + a[1], 0);
        g.pose().scale((float) s, (float) s, 1f);
        g.pose().translate(-a[0], -a[1], 0);
    }

    /** Displayed area after offset and scaling {x, y, width, height}. */
    public static double[] shown(String id, int w, int h) {
        double[] box = box(id, w, h);
        return box == null ? null : place(id, box, w, h);
    }

    /** The same for a given original area: the editor knows more elements than box(). */
    static double[] place(String id, double[] raw, int w, int h) {
        double[] box = box(id, w, h);
        HudSettings.Element e = Settings.get().hud.layout.get(id);
        double[] a = anchor(id, e, box, w, h);
        double s = scale(e, box);
        double dx = e == null ? 0 : e.dx * w, dy = e == null ? 0 : e.dy * h;
        return new double[]{dx + a[0] + (raw[0] - a[0]) * s, dy + a[1] + (raw[1] - a[1]) * s, raw[2] * s, raw[3] * s};
    }

    /** Mouse position on one axis, brought back to the original place of the chat. */
    private static double unmap(double mouse, boolean horizontal) {
        Minecraft mc = Minecraft.getInstance();
        int w = mc.getWindow().getGuiScaledWidth(), h = mc.getWindow().getGuiScaledHeight();
        double[] box = box(CHAT, w, h), shown = shown(CHAT, w, h);
        int i = horizontal ? 0 : 1;
        double scale = shown[2] / box[2];
        return box[i] + (mouse - shown[i]) / scale;
    }

    public static double chatX(double x) {
        return unmap(x, true);
    }

    public static double chatY(double y) {
        return unmap(y, false);
    }

    /** The current drawing belongs to the game interface (and not to a menu). */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void hudStart(RenderGuiEvent.Pre event) {
        HudEraser.inHud(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void measure(RenderGuiOverlayEvent.Pre event) {
        if (!(Minecraft.getInstance().gui instanceof ForgeGui gui)) return;
        String id = id(event);
        if (id.equals("minecraft:player_health")) healthHeight = gui.leftHeight;
        if (id.equals("minecraft:armor_level")) armorHeight = gui.leftHeight;
        if (id.equals("minecraft:food_level")) foodHeight = gui.rightHeight;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void before(RenderGuiOverlayEvent.Pre event) {
        String id = id(event);
        Settings s = Settings.get();
        if (s.hud.isHidden(id)) {
            event.setCanceled(true);
            return;
        }
        HudPreview.begin(id);
        Minecraft mc = Minecraft.getInstance();
        int w = event.getWindow().getGuiScaledWidth();
        int h = event.getWindow().getGuiScaledHeight();
        GuiGraphics g = event.getGuiGraphics();

        if (HOTBAR.equals(id) && s.hud.hotbarVertical && mc.player != null && !mc.player.isSpectator()) {
            event.setCanceled(true);
            if (mc.options.hideGui) return;
            g.pose().pushPose();
            transform(g, id, w, h);
            boolean ours = HudEraser.beginOwn();
            HudAlpha.begin(g, alpha(id));
            verticalHotbar(g, h);
            HudAlpha.end(g);
            HudEraser.endOwn(ours);
            g.pose().popPose();
            return;
        }
        double[] announce = Announce.anchor(id);
        if (announce != null && Announce.invisible()) {
            event.setCanceled(true);
            return;
        }
        double shrink = announce == null ? 1 : Announce.scale();
        boolean posed = changes(id, w, h) || shrink != 1;
        double alpha = announce == null ? alpha(id) : alpha(id) * Announce.alpha();
        if (!posed && alpha >= 0.999) return;
        if (posed) {
            g.pose().pushPose();
            transform(g, id, w, h);
            if (shrink != 1) {
                g.pose().translate(w * announce[0], h * announce[1], 0);
                g.pose().scale((float) shrink, (float) shrink, 1f);
                g.pose().translate(-w * announce[0], -h * announce[1], 0);
            }
        }
        HudAlpha.begin(g, alpha);
        PUSHED.push(new Pushed(id, g, posed));
    }

    /** Opacity of an element: general setting multiplied by its own. */
    private static double alpha(String id) {
        HudSettings.Element e = Settings.get().hud.layout.get(id);
        return Settings.get().hud.hudOpacity * (e == null ? 1.0 : e.alpha);
    }

    private static void close() {
        Pushed top = PUSHED.pop();
        HudAlpha.end(top.graphics);
        if (top.posed) top.graphics.pose().popPose();
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void after(RenderGuiOverlayEvent.Post event) {
        HudPreview.end();
        Pushed top = PUSHED.peek();
        if (top != null && top.id.equals(id(event))) close();
    }

    /** Safety: when an element did not signal its end, we close here. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void end(RenderGuiEvent.Post event) {
        HudPreview.end();
        while (!PUSHED.isEmpty()) close();
        Announce.end(event.getGuiGraphics());
        HudEraser.inHud(false);
    }

    private static void verticalHotbar(GuiGraphics g, int h) {
        Minecraft mc = Minecraft.getInstance();
        Inventory inventory = mc.player.getInventory();
        int x = 4, top = h / 2 - 91;
        g.fill(x - 1, top - 1, x + 23, top + 183, 0xC0141210);
        g.fill(x - 1, top - 3, x + 23, top - 1, Ui.ORANGE);
        g.fill(x - 1, top + 183, x + 23, top + 185, Ui.ORANGE);
        for (int i = 0; i < 9; i++) {
            int y = top + 1 + i * 20;
            boolean selected = inventory.selected == i;
            if (selected) g.fill(x, y - 1, x + 22, y + 21, Ui.ORANGE);
            g.fill(x + 1, y, x + 21, y + 20, selected ? Theme.on() ? Ui.HOVER : 0xFF4A3818 : Ui.ROW);
            item(g, inventory.items.get(i), x + 3, y + 2);
        }
        ItemStack off = mc.player.getOffhandItem();
        if (!off.isEmpty()) {
            g.fill(x, top - 27, x + 22, top - 5, 0xC0141210);
            item(g, off, x + 3, top - 24);
        }
    }

    private static void item(GuiGraphics g, ItemStack stack, int x, int y) {
        if (stack.isEmpty()) return;
        g.renderItem(stack, x, y);
        g.renderItemDecorations(Ui.font(), stack, x, y);
    }
}

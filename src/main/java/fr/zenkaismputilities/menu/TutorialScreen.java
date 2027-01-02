package fr.zenkaismputilities.menu;

import fr.zenkaismputilities.ModKeys;
import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.ui.Theme;
import fr.zenkaismputilities.ui.Ui;
import fr.zenkaismputilities.ui.ZScreen;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.util.FormattedCharSequence;
import org.lwjgl.glfw.GLFW;

/** Guide for new players, page by page. The keys shown are the player's own. */
public final class TutorialScreen extends ZScreen {
    private static final int W = 300, H = 220;

    private record Page(String title, String icon, boolean camera, Features.Tip... tips) {}

    /** Screen to open again on leaving, or null to go back to the game. */
    private final Screen parent;
    private int page;
    private Page[] pages;

    public TutorialScreen(Screen parent) {
        super(L.t("Tutorial"));
        this.parent = parent;
    }

    private static String key(KeyMapping key) {
        return key.isUnbound() ? L.t("(no key set)")
                : key.getTranslatedKeyMessage().getString();
    }

    /** Fixed pages, with those of the Features list right before the last one. */
    private Page[] pages() {
        List<Page> all = new ArrayList<>(List.of(fixedPages()));
        Features.pages().forEach((title, features) -> all.add(all.size() - 1, new Page(title, features.get(0).icon(),
                false, features.stream().flatMap(f -> Stream.of(f.tips())).toArray(Features.Tip[]::new))));
        return all.toArray(Page[]::new);
    }

    private Page[] fixedPages() {
        String menu = key(ModKeys.MENU), wheel = key(ModKeys.WHEEL), zoom = key(ModKeys.ZOOM);
        String free = key(ModKeys.FREE), f5 = key(minecraft.options.keyTogglePerspective);
        boolean needsKey = Settings.get().camera.zoomNeedsCtrl, toggle = Settings.get().camera.freeViewToggle;
        return new Page[]{
                new Page(L.t("Welcome!"), "minecraft:nether_star", false,
                        new Features.Tip(menu, L.t("Opens and closes the mod menu. Also: /zmputils.")),
                        new Features.Tip(L.t("Hover a setting"),
                                L.t("A description tells you what it does.")),
                        new Features.Tip(L.t("Click a line with an arrow"),
                                L.t("It opens the advanced settings.")),
                        new Features.Tip(L.t("See this guide again"),
                                L.t("Menu > Settings > News and help."))),
                new Page("Zoom", "minecraft:spyglass", true,
                        new Features.Tip(needsKey ? L.t("%s + mouse wheel").formatted(zoom) : L.t("Mouse wheel"),
                                L.t("Moves the camera closer or further (mod third person view).")),
                        new Features.Tip(L.t("From first person"),
                        L.t("%s + wheel goes out to third person, and back in when you zoom all the way.").formatted(zoom)),
                        new Features.Tip(L.t("Zoom lock"), L.t("Menu > View & screen > Zoom, if you keep zooming by mistake."))),
                new Page(L.t("Free view"), "minecraft:ender_eye", true,
                        new Features.Tip((toggle ? L.t("Press %s") : L.t("Hold %s")).formatted(free),
                                L.t("Look around you without turning your character.")),
                        new Features.Tip(L.t("Mouse wheel"), L.t("Zoom right up to your face, no other key needed.")),
                        new Features.Tip(L.t("%s + mouse").formatted(zoom),
                                L.t("Turns only the head. Seen on your screen only.")),
                        new Features.Tip(L.t("Hold or toggle"),
                                L.t("Your choice: menu > View & screen > Mod camera."))),
                new Page(L.t("Views"), "minecraft:painting", true,
                        new Features.Tip(f5, L.t("First person or mod camera, nothing else.")),
                        new Features.Tip(L.t("3 camera modes"), L.t("Cinematic, Combat, Custom. A quick key can be set in Options > Controls.")),
                        new Features.Tip(L.t("Prefer the game's F5?"),
                                L.t("Menu > View & screen > Mod camera: OFF."))),
                new Page(L.t("Wheels"), "minecraft:compass", false,
                        new Features.Tip(L.t("Hold %s").formatted(wheel),
                                L.t("Aim at a command and release. Center: cancel.")),
                        new Features.Tip(L.t("Right click"), L.t("Next wheel, like the mouse wheel. + adds one, - deletes it, up to 20 wheels.")),
                        new Features.Tip(L.t("Home: push further out"),
                                L.t("Your homes open next to it. Release on one to go there.")),
                        new Features.Tip(L.t("Make it yours"),
                                L.t("Shortcuts, release or click, three styles, colors, and the spell wheel: Menu > Settings."))),
                new Page("Interface", "minecraft:item_frame", false,
                        new Features.Tip(L.t("Menu > View & screen > Interface editor"),
                                L.t("Drag an element, use the wheel to resize it.")),
                        new Features.Tip(L.t("The panel is in the way?"),
                                L.t("Drag its title, pull its corner, or fold it with -.")),
                        new Features.Tip(L.t("Element not on screen?"),
                                L.t("An example is drawn at its place.")),
                        new Features.Tip(L.t("Delete key"),
                                L.t("Hides or shows the selected element.")),
                        new Features.Tip(L.t("Erase zone"), L.t("Draw a box over an icon you do not want."))),
                new Page("Timerifts", "minecraft:clock", false,
                        new Features.Tip("/exit", L.t("After a cleared time rift, you are sent straight back.")),
                        new Features.Tip(L.t("Loading screen"),
                                L.t("Shown on purpose: it hides the spawn.")),
                        new Features.Tip(L.t("Return fails?"), L.t("Menu > Adventure > Time rifts: raise the return delay a little."))),
                new Page(L.t("Photo mode"), "minecraft:spyglass", false,
                        new Features.Tip(key(ModKeys.PHOTO), L.t("Hides the interface and frees the camera.")),
                        new Features.Tip(L.t("Drag and move keys"),
                                L.t("Look and fly around your character.")),
                        new Features.Tip("C", L.t("Control your character, the camera stays still. %s: back.").formatted(key(ModKeys.PHOTO))),
                        new Features.Tip(L.t("Scene"), L.t("Tabs on the left: camera, pose, character, sky and effects.")),
                        new Features.Tip("H / F2", L.t("Hide the panel / take a clean photo."))),
                new Page(L.t("Bonus"), "minecraft:chest", false,
                        new Features.Tip(L.t("Auto join"), L.t("In Automations. Hold Shift at launch to stay on the main menu.")),
                        new Features.Tip("Borderless", L.t("Menu > View & screen > Window: fast Alt+Tab.")),
                        new Features.Tip(L.t("Made a mess?"), L.t("Each menu has a Reset line to open.")))
        };
    }

    private int left() {
        return (width - W) / 2;
    }

    private int top() {
        return Math.max(2, (height - H) / 2);
    }

    @Override
    protected void init() {
        int x = left() + 10, y = top() + H - 24, last;
        pages = pages();
        last = pages.length - 1;
        if (page > 0) {
            addRenderableWidget(new Ui.Btn(x, y, 90, L.t("Previous"), "", () -> turn(-1)));
        }
        addRenderableWidget(new Ui.Btn(x + 190, y, 90,
                page < last ? L.t("Next") : L.t("Let's go!"), "", () -> {
            if (page < last) turn(1);
            else onClose();
        }));
        if (page < last) {
            addRenderableWidget(new Ui.Btn(x + 110, y, 60, L.t("Close"), "", this::onClose));
        }
    }

    private void turn(int step) {
        int wanted = Math.max(0, Math.min(pages.length - 1, page + step));
        if (wanted == page) return;
        page = wanted;
        rebuildWidgets();
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_LEFT || keyCode == GLFW.GLFW_KEY_RIGHT) {
            turn(keyCode == GLFW.GLFW_KEY_LEFT ? -1 : 1);
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        turn(-(int) Math.signum(scrollY));
        return true;
    }

    private List<FormattedCharSequence> split(String text) {
        return Ui.split(text, W - 30);
    }

    private int lines(GuiGraphics g, String text, int y, int color) {
        for (FormattedCharSequence part : split(text)) {
            Ui.draw(g, part, (width - font.width(part)) / 2, y, color);
            y += 10;
        }
        return y;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        Page p = pages[page];
        int x = left(), y = top(), cx = width / 2;
        g.fill(0, 0, width, height, Theme.veil(0x80000000));
        Ui.frame(g, x, y, W, H);
        Ui.banner(g, cx, y + 7, 200, p.title());

        g.pose().pushPose();
        g.pose().translate(cx, y + 40, 0);
        g.pose().scale(1.8f, 1.8f, 1f);
        g.renderItem(Ui.icon(p.icon()), -8, -8);
        g.pose().popPose();

        String off = p.camera() && !Settings.get().camera.cameraModule
                ? L.t("Mod camera is currently OFF.") : null;
        int needed = off == null ? 0 : 10 * split(off).size();
        for (Features.Tip tip : p.tips()) {
            needed += 10 * (split(tip.action()).size() + split(tip.text()).size()) + 4;
        }
        // When the page is too high for the frame, it is shrunk instead of overflowing.
        float scale = Math.min(1f, 126f / Math.max(1, needed));
        g.pose().pushPose();
        g.pose().translate(cx, y + 57, 0);
        g.pose().scale(scale, scale, 1f);
        g.pose().translate(-cx, 0, 0);
        int line = 0;
        for (Features.Tip tip : p.tips()) {
            line = lines(g, tip.action(), line, Ui.VALUE);
            line = lines(g, tip.text(), line, Ui.TEXT) + 4;
        }
        if (off != null) lines(g, off, line, Ui.ORANGE);
        g.pose().popPose();
        // Progress dots, tightened to stay inside the frame.
        int step = Math.min(10, (W - 20) / pages.length);
        for (int i = 0; i < pages.length; i++) {
            int dot = cx - pages.length * step / 2 + i * step;
            g.fill(dot + (step - 5) / 2, y + H - 33, dot + (step - 5) / 2 + 5, y + H - 28, i == page ? Ui.ORANGE : Ui.MUTED);
        }
    }
}

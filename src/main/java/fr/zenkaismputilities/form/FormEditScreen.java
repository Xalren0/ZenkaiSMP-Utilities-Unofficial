package fr.zenkaismputilities.form;

import com.mojang.blaze3d.platform.InputConstants;
import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.form.FormApi.Choice;
import fr.zenkaismputilities.form.FormBook.Power;
import fr.zenkaismputilities.form.FormLogic.Form;
import fr.zenkaismputilities.form.FormLogic.State;
import fr.zenkaismputilities.ui.IconPicker;
import fr.zenkaismputilities.ui.Sfx;
import fr.zenkaismputilities.ui.Ui;
import fr.zenkaismputilities.ui.ZScreen;
import fr.zenkaismputilities.wardrobe.PresetLogic;
import fr.zenkaismputilities.wardrobe.Wardrobe;
import fr.zenkaismputilities.wheel.WheelSettings;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import org.lwjgl.glfw.GLFW;

/** A transformation preset. Settings on the left, forms and Kaioken in the middle with their mastery, preview on the right. */
final class FormEditScreen extends ZScreen {
    private static final int H = 232, SIDE = 120, ROW = 13, SHOWN = 11, FORMS = 138, STACKS = 98;
    /** Mark of a title row in a list. */
    private static final String TITLE = "#";

    private final Screen parent;
    private final Power power;
    private int left, top, w;
    private boolean preview;
    /** Key of the preset being waited for. */
    private boolean binding;
    private boolean sure;
    private String note = "";
    /** Forms, then Kaioken: what is shown, the chosen identifier, and the scroll of each list. */
    private final List<List<Choice>> lists = new ArrayList<>();
    private final int[] scroll = new int[2];
    /** Mastery shown at the end of each row, in the order of the lists. */
    private final List<List<String>> values = new ArrayList<>();

    FormEditScreen(Screen parent, Power power) {
        super(L.t("Edit a preset"));
        this.parent = parent;
        this.power = power;
    }

    private static List<Choice> list(boolean stack) {
        List<Choice> list = new ArrayList<>();
        // form null: leave it alone.
        list.add(new Choice(null, L.t("Do not change"), true, ""));
        list.add(new Choice(Form.NONE, FormApi.label(Form.NONE, stack), true, ""));
        String group = "";
        for (Choice choice : FormApi.choices(stack)) {
            if (!choice.group().equals(group)) list.add(new Choice(null, group = choice.group(), false, TITLE));
            list.add(choice);
        }
        return list;
    }

    @Override
    protected void init() {
        preview = width >= 474;
        w = preview ? 470 : 12 + SIDE + 8 + FORMS + 6 + STACKS + 12;
        left = (width - w) / 2;
        top = Math.max(2, (height - H) / 2);
        if (lists.isEmpty()) read();
        for (int i = 0; i < 2; i++) clamp(i);
        content(left + 12, top + 32);
        actions(left + 12, top + 32 + 5 * 19);
        addRenderableWidget(new Ui.Btn(left + w - 142, top + H - 24, 64, L.t("Launch"), "", () -> {
            minecraft.setScreen(null);
            Forms.launch(power);
        }));
        addRenderableWidget(new Ui.Btn(left + w - 72, top + H - 24, 60, L.t("Done"), "", this::onClose));
    }

    /** The forms of the character and their mastery, read once. */
    private void read() {
        lists.add(list(false));
        lists.add(list(true));
        for (int i = 0; i < 2; i++) {
            List<String> shown = new ArrayList<>();
            for (Choice choice : lists.get(i)) {
                double[] mastery = choice.form() == null || choice.form().none() ? null : FormApi.mastery(choice.form(), i == 1);
                shown.add(mastery == null ? "" : "" + (int) mastery[0]);
            }
            values.add(shown);
        }
        for (int i = 0; i < 2; i++) scroll[i] = Math.max(0, chosen(i) - SHOWN / 2);
    }

    /** What the preset holds: name, icon, Ki, skins, appearance. */
    private void content(int x, int y) {
        EditBox name = Ui.input(x, y, SIDE, 14, L.t("Name"), PresetLogic.MAX_NAME);
        name.setValue(power.name);
        name.setResponder(this::rename);
        addRenderableWidget(name);
        addRenderableWidget(new Ui.Btn(x, y += 19, SIDE, L.t("Icon"), "", () -> open(new IconPicker(this, power.icon, icon -> {
            each(shortcut -> shortcut.icon = icon);
            power.icon = icon;
        }))));
        State now = FormApi.state();
        // The slider goes from "unchanged", then 0 %, to the character's real maximum, in steps of 5.
        int full = Math.max(10, now == null ? 100 : now.max()), end = full / 5 * 5;
        addRenderableWidget(new Ui.Slider(x, y += 19, SIDE, "Ki", FormLogic.place(power.ki, end), -FormLogic.STEP,
                end, value -> power.ki = FormLogic.slid(value, end), value -> {
            int ki = FormLogic.slid(value, end);
            return ki == FormLogic.MAX ? L.t("max (%s%%)").formatted(full) : ki == FormLogic.KEEP ? L.t("unchanged")
                    : Math.max(0, ki) + " %";
        }).tip(L.t("Released power. At 0%, your Ki goes down to nothing once the form is on: it no longer drains. Below the maximum, the limit of DragonMineZ is set to this percentage; at the maximum, it is removed.")));
        addRenderableWidget(new Ui.Btn(x, y += 19, SIDE, "Skins", power.skins.isEmpty() ? L.t("None") : power.skins, () -> {
            List<String> names = Wardrobe.names();
            int at = power.skins.isEmpty() ? -1 : PresetLogic.find(names, power.skins);
            // A skin preset deleted since: start again from "none".
            power.skins = !power.skins.isEmpty() && at < 0 || at + 1 >= names.size() ? "" : names.get(at + 1);
            note = names.isEmpty() ? L.t("No skins preset yet.") : "";
            rebuildWidgets();
        }).tip(L.t("Skins preset put on at the same time. Click for the next one. They are made in Menu > My style > Outfit presets.")));
        addRenderableWidget(new Ui.Btn(x, y += 19, SIDE, L.t("Appearance"), FormLook.label(power.look),
                () -> open(new FormLookScreen(this, true, power.look, id -> power.look = id)))
                .tip(L.t("Body shown over the form: another form, or the base form. The aura stays that of the real form.")));
    }

    /** What is done with the preset: key, copy of the current form, wheel, deletion. */
    private void actions(int x, int y) {
        addRenderableWidget(new Ui.Btn(x, y, SIDE, L.t("Key"),
                binding ? L.t("Press a key...") : power.key.isEmpty() ? L.t("Choose a key") : FormBook.keyLabel(power), () -> {
            binding = true;
            note = L.t("Esc: cancel. Delete: remove.");
            rebuildWidgets();
        }).tip(L.t("Launches this preset in one press, even if another one is active.")));
        addRenderableWidget(new Ui.Btn(x, y += 19, SIDE, L.t("As I am now"), "", () -> {
            FormBook.copyNow(power);
            for (int i = 0; i < 2; i++) {
                scroll[i] = chosen(i) - SHOWN / 2;
                clamp(i);
            }
        }).tip(L.t("Takes your current form and Kaioken.")));
        addRenderableWidget(new Ui.Btn(x, y += 19, SIDE, L.t("Add to my wheel"), "", () -> {
            int[] there = {0};
            each(shortcut -> there[0]++);
            if (there[0] == 0) Settings.get().wheel.place(new WheelSettings.Shortcut(power.name, FormBook.command(power.name), power.icon));
            int[] after = {0};
            each(shortcut -> after[0]++);
            note = there[0] > 0 ? L.t("Already in your wheel.") : after[0] > 0 ? L.t("Added to your wheel.") : L.t("Your wheels are full.");
        }));
        addRenderableWidget(new Ui.Btn(x, y + 19, SIDE, sure ? L.t("Sure? Click again") : L.t("Delete"), "", () -> {
            if (sure) {
                FormBook.all().remove(power);
                for (List<WheelSettings.Shortcut> wheel : Settings.get().wheel.wheels) wheel.removeIf(this::mine);
                onClose();
            } else {
                sure = true;
                rebuildWidgets();
            }
        }).tip(L.t("Also removes its shortcut from the wheel.")));
    }

    private boolean mine(WheelSettings.Shortcut shortcut) {
        return shortcut.command.trim().equalsIgnoreCase(FormBook.command(power.name));
    }

    private void each(Consumer<WheelSettings.Shortcut> action) {
        for (List<WheelSettings.Shortcut> wheel : Settings.get().wheel.wheels)
            for (WheelSettings.Shortcut shortcut : wheel) if (mine(shortcut)) action.accept(shortcut);
    }

    private void rename(String text) {
        String clean = PresetLogic.clean(text);
        int same = PresetLogic.find(FormBook.names(), clean);
        if (clean.isEmpty() || same >= 0 && FormBook.all().get(same) != power) return;
        // The wheel shortcut follows the new name.
        each(shortcut -> {
            shortcut.command = FormBook.command(clean);
            shortcut.label = clean;
        });
        power.name = clean;
    }

    // ------------------------------------------------------------------ lists

    private int listX(int which) {
        return left + 12 + SIDE + 8 + (which == 0 ? 0 : FORMS + 6);
    }

    private int listW(int which) {
        return which == 0 ? FORMS : STACKS;
    }

    private int listY() {
        return top + 45;
    }

    private void clamp(int which) {
        scroll[which] = Math.max(0, Math.min(scroll[which], lists.get(which).size() - SHOWN));
    }

    private static boolean title(Choice choice) {
        return TITLE.equals(choice.group());
    }

    private boolean chosen(int which, Choice choice) {
        if (title(choice)) return false;
        String id = which == 0 ? power.form : power.stack;
        if (id == null || choice.form() == null) return id == null && choice.form() == null;
        return Form.of(id).same(choice.form());
    }

    private int chosen(int which) {
        for (int i = 0; i < lists.get(which).size(); i++) if (chosen(which, lists.get(which).get(i))) return i;
        return 0;
    }

    private int rowAt(int which, double mx, double my) {
        int i = (int) Math.floor((my - listY()) / ROW);
        return mx >= listX(which) && mx < listX(which) + listW(which) && i >= 0 && i < SHOWN && i + scroll[which] < lists.get(which)
                .size() ? i + scroll[which] : -1;
    }

    private void bind(InputConstants.Key key) {
        binding = false;
        FormBook.bind(power, key);
        String used = FormBook.usedBy(power);
        note = used.isEmpty() ? "" : L.t("Also used: %s").formatted(used);
        rebuildWidgets();
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (!binding) return super.keyPressed(keyCode, scanCode, modifiers);
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            binding = false;
            note = "";
            rebuildWidgets();
        } else bind(keyCode == GLFW.GLFW_KEY_DELETE ? InputConstants.UNKNOWN : InputConstants.getKey(keyCode, scanCode));
        return true;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (binding) {
            // Left click is used to operate the screen: it cancels instead of being chosen.
            if (button != 0) bind(InputConstants.Type.MOUSE.getOrCreate(button));
            else {
                binding = false;
                note = "";
                rebuildWidgets();
            }
            return true;
        }
        if (super.mouseClicked(mx, my, button)) return true;
        setFocused(null);
        for (int which = 0; which < 2 && button == 0; which++) {
            int row = rowAt(which, mx, my);
            if (row < 0) continue;
            Choice choice = lists.get(which).get(row);
            if (title(choice)) return true;
            String id = choice.form() == null ? null : choice.form().id();
            if (which == 0) power.form = id;
            else power.stack = id;
            note = "";
            Sfx.click();
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double dx, double dy) {
        int which = mx >= listX(1) ? 1 : 0;
        scroll[which] -= (int) Math.signum(dy);
        clamp(which);
        return true;
    }

    @Override
    public void removed() {
        FormBook.save();
        super.removed();
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        backdrop(g);
        Ui.frame(g, left, top, w, H);
        Ui.banner(g, width / 2, top + 7, w - 40, L.t("Edit a preset"));
        Choice pointed = null;
        int pointedList = 0;
        for (int which = 0; which < 2; which++) {
            List<Choice> list = lists.get(which);
            int x = listX(which), wide = listW(which), over = rowAt(which, mouseX, mouseY);
            Ui.center(g, which == 0 ? L.t("Form") : L.t("On top"), x + wide / 2, top + 33, wide, Ui.SECTION);
            for (int i = scroll[which]; i < Math.min(list.size(), scroll[which] + SHOWN); i++) {
                Choice choice = list.get(i);
                int y = listY() + (i - scroll[which]) * ROW;
                if (title(choice)) {
                    Ui.center(g, choice.label(), x + (wide - 4) / 2, y + 3, wide - 30, Ui.SECTION);
                    continue;
                }
                boolean on = chosen(which, choice);
                if (i == over) {
                    pointed = choice;
                    pointedList = which;
                }
                g.fill(x, y, x + wide - 4, y + ROW - 1, on ? Ui.ORANGE_DARK : i == over ? 0x40FFFFFF : 0x60000000);
                String value = choice.ready() ? values.get(which).get(i) : "";
                if (value.isEmpty()) Ui.center(g, choice.label(), x + (wide - 4) / 2, y + 2, wide - 10,
                        on ? Ui.TEXT : choice.ready() ? Ui.LABEL : Ui.MUTED);
                else Ui.labels(g, choice.label(), value, x, y, wide - 4, ROW - 1);
            }
            Ui.scrollbar(g, x + wide - 2, listY(), SHOWN * ROW, scroll[which] * ROW, Math.max(0, (list.size() - SHOWN) * ROW));
        }
        Ui.center(g, note, left + 12 + SIDE / 2, top + H - 20, SIDE, Ui.SECTION);
        Form form = Form.of(power.form), stack = Form.of(power.stack);
        if (pointed != null && pointed.form() != null) {
            if (pointedList == 0) form = pointed.form();
            else {
                form = Form.NONE;
                stack = pointed.form();
            }
        }
        boolean pile = pointed != null ? pointedList == 1 : form.none();
        Ui.center(g, about(pile ? stack : form, pile, pointed), left + 12 + SIDE + 8 + 95, top + H - 20, 180, Ui.LABEL);
        if (!preview) return;
        int x = listX(1) + STACKS + 6, end = left + w - 12, floor = listY() + SHOWN * ROW;
        g.fill(x, top + 32, end, floor, 0x90000000);
        g.enableScissor(x, top + 32, end, floor);
        FormApi.preview(g, (x + end) / 2, floor - 14, 44, mouseX, mouseY, form, stack);
        g.disableScissor();
    }

    /** What to know about the form shown: locked, to be charged, or immediate. */
    private String about(Form form, boolean stack, Choice pointed) {
        if (pointed != null && !pointed.ready()) return L.t("Not unlocked yet.");
        if (form.none()) return "";
        if (!form.same(aboutForm) || stack != aboutStack) {
            aboutForm = form;
            aboutStack = stack;
            double[] mastery = FormApi.mastery(form, stack);
            about = mastery == null ? "" : mastery[0] >= mastery[1] ? L.t("Immediate transformation") : L.t("To charge: immediate from %s mastery")
                    .formatted((int) Math.ceil(mastery[1]));
        }
        return about;
    }

    private Form aboutForm = Form.NONE;
    private boolean aboutStack;
    private String about = "";

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        Ui.drawIcon(g, power.icon, left + 12 + SIDE - 20, top + 51);
    }
}

package fr.zenkaismputilities;

import com.mojang.blaze3d.platform.InputConstants;
import fr.zenkaismputilities.FormLogic.Form;
import fr.zenkaismputilities.FormLogic.State;
import fr.zenkaismputilities.Forms.Choice;
import fr.zenkaismputilities.Forms.Power;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/** Un préset de transformation. Réglages à gauche, formes et Kaioken au milieu avec leur maîtrise, aperçu à droite. */
final class FormEditScreen extends ZScreen {
    private static final int H = 232, SIDE = 120, ROW = 13, SHOWN = 11, FORMS = 138, STACKS = 98;
    /** Repère d'une ligne de titre dans une liste. */
    private static final String TITLE = "#";

    private final Screen parent;
    private final Power power;
    private int left, top, w;
    private boolean preview;
    /** Touche du préset en attente. */
    private boolean binding;
    private boolean sure;
    private String note = "";
    /** Formes, puis Kaioken : ce qui est affiché, l'identifiant choisi, et le défilement de chaque liste. */
    private final List<List<Choice>> lists = new ArrayList<>();
    private final int[] scroll = new int[2];
    /** Maîtrise affichée au bout de chaque ligne, dans l'ordre des listes. */
    private final List<List<String>> values = new ArrayList<>();

    FormEditScreen(Screen parent, Power power) {
        super(L.t("Edit a preset", "Modifier un préset"));
        this.parent = parent;
        this.power = power;
    }

    private static List<Choice> list(boolean stack) {
        List<Choice> list = new ArrayList<>();
        // form à null : ne pas y toucher.
        list.add(new Choice(null, L.t("Do not change", "Ne pas changer"), true, ""));
        list.add(new Choice(Form.NONE, Forms.label(Form.NONE, stack), true, ""));
        String group = "";
        for (Choice choice : Forms.choices(stack)) {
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
        if (lists.isEmpty()) {
            lists.add(list(false));
            lists.add(list(true));
            for (int i = 0; i < 2; i++) {
                List<String> shown = new ArrayList<>();
                for (Choice choice : lists.get(i)) {
                    double[] mastery = choice.form() == null || choice.form().none() ? null : Forms.mastery(choice.form(), i == 1);
                    shown.add(mastery == null ? "" : "" + (int) mastery[0]);
                }
                values.add(shown);
            }
            for (int i = 0; i < 2; i++) scroll[i] = Math.max(0, chosen(i) - SHOWN / 2);
        }
        for (int i = 0; i < 2; i++) clamp(i);
        int x = left + 12, y = top + 32;
        EditBox name = Ui.input(x, y, SIDE, 14, L.t("Name", "Nom"), PresetLogic.MAX_NAME);
        name.setValue(power.name);
        name.setResponder(this::rename);
        addRenderableWidget(name);
        addRenderableWidget(new Ui.Btn(x, y += 19, SIDE, L.t("Icon", "Icône"), "", () -> open(new IconPicker(this, power.icon, icon -> {
            each(shortcut -> shortcut.icon = icon);
            power.icon = icon;
        }))));
        State now = Forms.state();
        // Le curseur va de « inchangé » au vrai maximum du personnage, par pas de 5.
        int full = Math.max(10, now == null ? 100 : now.max()), end = full / 5 * 5;
        addRenderableWidget(new Ui.Slider(x, y += 19, SIDE, "Ki", power.ki == FormLogic.MAX ? end : Math.min(end, power.ki), 0, end, value -> {
            int step = (int) Math.round(value / 5) * 5;
            power.ki = step >= end ? FormLogic.MAX : step;
        }, value -> {
            int step = (int) Math.round(value / 5) * 5;
            return step >= end ? L.t("max (%s%%)", "max (%s %%)").formatted(full) : step == 0 ? L.t("unchanged", "inchangé") : step + " %";
        }).tip(L.t("Released power. Below the maximum, the limit of DragonMineZ is set to this percentage; at the maximum, it is removed.", "Puissance libérée. Sous le maximum, la limite de DragonMineZ est réglée sur ce pourcentage ; au maximum, elle est enlevée.")));
        addRenderableWidget(new Ui.Btn(x, y += 19, SIDE, "Skins", power.skins.isEmpty() ? L.t("None", "Aucun") : power.skins, () -> {
            List<String> names = Wardrobe.names();
            int at = power.skins.isEmpty() ? -1 : PresetLogic.find(names, power.skins);
            // Un préset de skins supprimé depuis : on repart de « aucun ».
            power.skins = !power.skins.isEmpty() && at < 0 || at + 1 >= names.size() ? "" : names.get(at + 1);
            note = names.isEmpty() ? L.t("No skins preset yet.", "Pas encore de préset de skins.") : "";
            rebuildWidgets();
        }).tip(L.t("Skins preset put on at the same time. Click for the next one. They are made in Menu > Skins.", "Préset de skins mis en même temps. Clique pour passer au suivant. Ils se font dans Menu > Skins.")));
        addRenderableWidget(new Ui.Btn(x, y += 19, SIDE, L.t("Key", "Touche"), binding ? L.t("Press a key...", "Appuie...") : power.key.isEmpty() ? L.t("Choose a key", "Choisir") : Forms.keyLabel(power), () -> {
            binding = true;
            note = L.t("Esc: cancel. Delete: remove.", "Échap : annuler. Suppr : enlever.");
            rebuildWidgets();
        }).tip(L.t("Launches this preset in one press, even if another one is active.", "Lance ce préset en jeu d'un seul appui, même si un autre est actif.")));
        addRenderableWidget(new Ui.Btn(x, y += 19, SIDE, L.t("As I am now", "Comme maintenant"), "", () -> {
            Forms.copyNow(power);
            for (int i = 0; i < 2; i++) {
                scroll[i] = chosen(i) - SHOWN / 2;
                clamp(i);
            }
        }).tip(L.t("Takes your current form and Kaioken.", "Prend ta forme et ton Kaioken du moment.")));
        addRenderableWidget(new Ui.Btn(x, y += 19, SIDE, L.t("Add to my wheel", "Mettre dans ma roue"), "", () -> {
            int[] there = {0};
            each(shortcut -> there[0]++);
            if (there[0] == 0) Settings.get().place(new Settings.Shortcut(power.name, Forms.command(power.name), power.icon));
            int[] after = {0};
            each(shortcut -> after[0]++);
            note = there[0] > 0 ? L.t("Already in your wheel.", "Déjà dans ta roue.") : after[0] > 0 ? L.t("Added to your wheel.", "Ajouté à ta roue.") : L.t("Your wheels are full.", "Tes roues sont pleines.");
        }));
        addRenderableWidget(new Ui.Btn(x, y + 19, SIDE, sure ? L.t("Sure? Click again", "Sûr ? Reclique") : L.t("Delete", "Supprimer"), "", () -> {
            if (sure) {
                Forms.all().remove(power);
                for (List<Settings.Shortcut> wheel : Settings.get().wheels) wheel.removeIf(this::mine);
                onClose();
            } else {
                sure = true;
                rebuildWidgets();
            }
        }).tip(L.t("Also removes its shortcut from the wheel.", "Enlève aussi son raccourci de la roue.")));
        addRenderableWidget(new Ui.Btn(left + w - 142, top + H - 24, 64, L.t("Launch", "Lancer"), "", () -> {
            minecraft.setScreen(null);
            Forms.launch(power);
        }));
        addRenderableWidget(new Ui.Btn(left + w - 72, top + H - 24, 60, L.t("Done", "Terminé"), "", this::onClose));
    }

    private boolean mine(Settings.Shortcut shortcut) {
        return shortcut.command.trim().equalsIgnoreCase(Forms.command(power.name));
    }

    private void each(java.util.function.Consumer<Settings.Shortcut> action) {
        for (List<Settings.Shortcut> wheel : Settings.get().wheels) for (Settings.Shortcut shortcut : wheel) if (mine(shortcut)) action.accept(shortcut);
    }

    private void rename(String text) {
        String clean = PresetLogic.clean(text);
        int same = PresetLogic.find(Forms.names(), clean);
        if (clean.isEmpty() || same >= 0 && Forms.all().get(same) != power) return;
        // Le raccourci de la roue suit le nouveau nom.
        each(shortcut -> {
            shortcut.command = Forms.command(clean);
            shortcut.label = clean;
        });
        power.name = clean;
    }

    // ------------------------------------------------------------------ listes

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
        return mx >= listX(which) && mx < listX(which) + listW(which) && i >= 0 && i < SHOWN && i + scroll[which] < lists.get(which).size() ? i + scroll[which] : -1;
    }

    private void bind(InputConstants.Key key) {
        binding = false;
        Forms.bind(power, key);
        String used = Forms.usedBy(power);
        note = used.isEmpty() ? "" : L.t("Also used: %s", "Aussi utilisée : %s").formatted(used);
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
            // Le clic gauche sert à utiliser l'écran : il annule au lieu d'être choisi.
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
        Forms.save();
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
        Ui.banner(g, width / 2, top + 7, w - 40, L.t("Edit a preset", "Modifier un préset"));
        Choice pointed = null;
        int pointedList = 0;
        for (int which = 0; which < 2; which++) {
            List<Choice> list = lists.get(which);
            int x = listX(which), wide = listW(which), over = rowAt(which, mouseX, mouseY);
            Ui.center(g, which == 0 ? L.t("Form", "Forme") : L.t("On top", "Par-dessus"), x + wide / 2, top + 33, wide, Ui.SECTION);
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
                if (value.isEmpty()) Ui.center(g, choice.label(), x + (wide - 4) / 2, y + 2, wide - 10, on ? Ui.TEXT : choice.ready() ? Ui.LABEL : Ui.MUTED);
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
        Forms.preview(g, (x + end) / 2, floor - 14, 44, mouseX, mouseY, form, stack);
        g.disableScissor();
    }

    /** Ce qu'il faut savoir de la forme montrée : bloquée, à charger, ou immédiate. */
    private String about(Form form, boolean stack, Choice pointed) {
        if (pointed != null && !pointed.ready()) return L.t("Not unlocked yet.", "Pas encore débloqué.");
        if (form.none()) return "";
        if (!form.same(aboutForm) || stack != aboutStack) {
            aboutForm = form;
            aboutStack = stack;
            double[] mastery = Forms.mastery(form, stack);
            about = mastery == null ? "" : mastery[0] >= mastery[1] ? L.t("Immediate transformation", "Transformation immédiate") : L.t("To charge: immediate from %s mastery", "À charger : immédiate dès %s de maîtrise").formatted((int) Math.ceil(mastery[1]));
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

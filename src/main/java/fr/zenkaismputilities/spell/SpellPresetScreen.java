package fr.zenkaismputilities.spell;

import fr.zenkaismputilities.ModCommands;
import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.ui.Sfx;
import fr.zenkaismputilities.ui.Ui;
import fr.zenkaismputilities.ui.ZScreen;
import fr.zenkaismputilities.wardrobe.PresetLogic;
import fr.zenkaismputilities.wheel.WheelSettings;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;

/** Technique presets: the list on the left, the wheel of the chosen preset on the right. */
public final class SpellPresetScreen extends ZScreen {
    private static final int W = 400, H = 226, ROW = 18, LIST = 130, SHOWN = 8;

    private final Screen parent;
    private int chosen, left, top, scroll;
    private boolean sure;
    private String note = "";
    private EditBox name;
    private List<Spell> wheel = List.of();

    public SpellPresetScreen(Screen parent) {
        super(L.t("Spell presets"));
        this.parent = parent;
        chosen = Math.max(0, PresetLogic.find(SpellPresets.names(), Settings.get().spell.lastSpellPreset));
    }

    private SpellSettings.SpellPreset preset() {
        List<SpellSettings.SpellPreset> all = SpellPresets.all();
        return chosen < all.size() ? all.get(chosen) : null;
    }

    private void select(int index) {
        chosen = Math.max(0, index);
        sure = false;
        rebuildWidgets();
    }

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = Math.max(2, (height - H) / 2);
        int size = SpellPresets.all().size(), foot = top + H - 24, right = left + LIST + 22;
        chosen = Math.max(0, Math.min(chosen, size - 1));
        scroll = Math.max(0, Math.min(scroll, size - SHOWN));
        SpellSettings.SpellPreset preset = preset();
        wheel = preset == null ? List.of() : SpellBook.preview(preset.slots);
        addRenderableWidget(new Ui.Btn(left + 12, foot, LIST, L.t("Save my spells"), "", () -> {
            boolean full = size >= PresetLogic.MAX;
            if (SpellPresets.save() != null) {
                note = "";
                scroll = size;
                select(size);
            } else note = full ? L.t("The list is full.")
                    : L.t("No spell in your DragonMineZ slots.");
        }).tip(L.t("Makes a preset with the 8 slots you have now in the DragonMineZ menu.")));
        addRenderableWidget(new Ui.Btn(left + W - 72, foot, 60, L.t("Done"), "", this::onClose));
        if (preset == null) return;
        name = Ui.input(right, top + 34, 112, 14, L.t("Name"), PresetLogic.MAX_NAME);
        name.setValue(preset.name);
        name.setResponder(text -> {
            String clean = PresetLogic.clean(text);
            int same = PresetLogic.find(SpellPresets.names(), clean);
            if (clean.isEmpty() || same >= 0 && same != chosen) return;
            Settings s = Settings.get();
            // The wheel shortcut follows the new name.
            for (List<WheelSettings.Shortcut> shortcuts : s.wheel.wheels) for (WheelSettings.Shortcut shortcut : shortcuts) {
                if (shortcut.command.equals(command(preset.name))) {
                    shortcut.command = command(clean);
                    shortcut.label = clean;
                }
            }
            if (s.spell.lastSpellPreset.equals(preset.name)) s.spell.lastSpellPreset = clean;
            preset.name = clean;
        });
        addRenderableWidget(name);
        addRenderableWidget(new Ui.Btn(right, top + 56, 112, L.t("Equip"), "", () -> {
            SpellPresets.apply(preset);
            onClose();
        }).tip(L.t("Puts these spells back in the same slots. An empty slot of the preset is left as it is.")));
        addRenderableWidget(new Ui.Btn(right, top + 76, 112, L.t("Replace"), "", () -> {
            String[] now = SpellBook.slots();
            if (now == null || Arrays.stream(now).allMatch(String::isEmpty)) return;
            preset.slots = new ArrayList<>(Arrays.asList(now));
            select(chosen);
        }).tip(L.t("This preset takes the spells you have now.")));
        addRenderableWidget(new Ui.Btn(right, top + 96, 112, L.t("Add to my wheel"), "", () -> {
            Settings.get().wheel.place(new WheelSettings.Shortcut(preset.name, command(preset.name), "minecraft:blaze_powder"));
            note = L.t("Added to your wheel.");
        })
                .tip(L.t("One shortcut of your command wheel equips this preset.")));
        addRenderableWidget(new Ui.Btn(right, top + 116, 112, sure ? L.t("Sure? Click again") : L.t("Delete"), "", () -> {
            if (sure) {
                SpellPresets.all().remove(preset);
                select(chosen - 1);
            } else {
                sure = true;
                rebuildWidgets();
            }
        }));
    }

    private static String command(String name) {
        return "/" + ModCommands.SPELL_PRESET + " " + name;
    }

    private int rowAt(double mx, double my) {
        int i = (int) Math.floor((my - top - 34) / ROW);
        return mx >= left + 12 && mx < left + 12 + LIST && i >= 0 && i < SHOWN && i + scroll < SpellPresets.all().size() ? i + scroll : -1;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (super.mouseClicked(mx, my, button)) return true;
        setFocused(null);
        int row = button == 0 ? rowAt(mx, my) : -1;
        if (row < 0) return false;
        Sfx.click();
        select(row);
        return true;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double dx, double dy) {
        scroll = Math.max(0, Math.min(scroll - (int) Math.signum(dy), SpellPresets.all().size() - SHOWN));
        return true;
    }

    @Override
    public void removed() {
        Settings.get().save();
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        backdrop(g);
        Ui.frame(g, left, top, W, H);
        Ui.banner(g, width / 2, top + 7, W - 40, L.t("Spell presets"));
        List<SpellSettings.SpellPreset> all = SpellPresets.all();
        if (all.isEmpty()) Ui.center(g, note.isEmpty() ? L.t("Equip your spells in the DragonMineZ menu, then save them here.") : note,
                width / 2, top + H / 2 - 4, W - 40, Ui.TEXT);
        if (all.isEmpty()) return;
        int over = rowAt(mouseX, mouseY);
        for (int i = scroll; i < Math.min(all.size(), scroll + SHOWN); i++) {
            int x = left + 12, y = top + 34 + (i - scroll) * ROW;
            g.fill(x, y, x + LIST, y + ROW - 2, i == chosen ? Ui.ORANGE_DARK : i == over ? 0x40FFFFFF : 0x60000000);
            Ui.center(g, all.get(i).name, x + LIST / 2, y + 4, LIST - 8, Ui.TEXT);
        }
        int from = left + LIST + 140, room = left + W - 10 - from;
        Ui.center(g, note, left + LIST + 22 + 56, top + 142, 116, Ui.SECTION);
        if (wheel.isEmpty()) return;
        g.pose().pushPose();
        g.pose().translate(from + room / 2f, top + 104, 0);
        g.pose().scale(room / 196f, room / 196f, 1f);
        SpellView.draw(g, wheel, -1, 1, 0, 0, false, System.currentTimeMillis());
        g.pose().popPose();
    }
}

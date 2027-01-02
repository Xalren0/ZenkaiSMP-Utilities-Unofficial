package fr.zenkaismputilities.wheel;

import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.menu.ConfigScreen;
import fr.zenkaismputilities.ui.IconPicker;
import fr.zenkaismputilities.ui.Ui;
import fr.zenkaismputilities.ui.ZScreen;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;

/** Add, rename and order the shortcuts of the wheel. */
public final class WheelEditor extends ZScreen {
    /** Wheel being edited, from 0. */
    private static int page;

    private static List<WheelSettings.Shortcut> list() {
        List<List<WheelSettings.Shortcut>> wheels = Settings.get().wheel.wheels;
        page = Math.max(0, Math.min(page, wheels.size() - 1));
        return wheels.get(page);
    }

    public WheelEditor() {
        super(L.t("Wheel editor"));
    }

    @Override
    protected void init() {
        List<WheelSettings.Shortcut> list = list();
        int x = width / 2 - 150, y = 30;
        for (int i = 0; i < list.size() && i < WheelSettings.MAX_SHORTCUTS; i++) {
            int index = i;
            WheelSettings.Shortcut shortcut = list.get(i);
            addRenderableWidget(new Ui.Btn(x, y, 22, "", "",
                    () -> open(new IconPicker(this, shortcut.icon, icon -> shortcut.icon = icon))).tip(L.t("Click to change the icon.")));
            EditBox label = Ui.input(x + 27, y + 1, 76, 14, L.t("Name"), 14);
            label.setValue(shortcut.label);
            label.setResponder(v -> shortcut.label = v);
            addRenderableWidget(label);
            EditBox command = Ui.input(x + 108, y + 1, 130, 14, L.t("Command"), 100);
            command.setValue(shortcut.command);
            command.setResponder(v -> shortcut.command = v);
            addRenderableWidget(command);
            addRenderableWidget(new Ui.Btn(x + 242, y, 18, "^", "", () -> {
                if (index > 0) Collections.swap(list, index, index - 1);
                rebuildWidgets();
            }).tip(L.t("Move up.")));
            addRenderableWidget(new Ui.Btn(x + 262, y, 18, "v", "", () -> {
                if (index < list.size() - 1) Collections.swap(list, index, index + 1);
                rebuildWidgets();
            }).tip(L.t("Move down.")));
            addRenderableWidget(new Ui.Btn(x + 282, y, 18, "x", "", () -> {
                list.remove(index);
                rebuildWidgets();
            }).tip(L.t("Delete this shortcut.")));
            y += 19;
        }
        WheelSettings s = Settings.get().wheel;
        if (s.wheelsBefore != null) addRenderableWidget(new Ui.Btn(x, height - 46, 300,
                s.wheelsOld ? L.t("Take the new first wheel") : L.t("Put back my wheels from before"), "", () -> {
            Wheels.swap(s);
            page = 0;
            rebuildWidgets();
        }).tip(L.t("Version 3.1 brought a new first wheel and moved yours after it. One click puts all your wheels back as they were, another one brings the new ones back.")));
        addRenderableWidget(new Ui.Btn(x, height - 26, 96, L.t("Add"),
                list.size() + "/" + WheelSettings.MAX_SHORTCUTS, () -> {
            if (list.size() < WheelSettings.MAX_SHORTCUTS) {
                list.add(Wheels.has(Settings.get().wheel, Wheels.auto())
                        ? new WheelSettings.Shortcut("Home 2", "/home name", "minecraft:red_bed") : Wheels.auto());
            }
            rebuildWidgets();
        }).tip(L.t("Add a shortcut to this wheel.")));
        addRenderableWidget(new Ui.Btn(x + 102, height - 26, 96, L.t("Wheel"),
                (page + 1) + "/" + Settings.get().wheel.wheels.size(), () -> {
            page = (page + 1) % Settings.get().wheel.wheels.size();
            rebuildWidgets();
        }).tip(L.t("Edit the next wheel.")));
        addRenderableWidget(new Ui.Btn(x + 204, height - 26, 96, L.t("Done"), "",
                () -> open(ConfigScreen.back())));
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        Ui.frame(g, width / 2 - 158, 2, 316, height - 4);
        Ui.banner(g, width / 2, 7, 180, L.t("Wheel %s").formatted(page + 1));
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        List<WheelSettings.Shortcut> list = list();
        for (int i = 0; i < list.size() && i < WheelSettings.MAX_SHORTCUTS; i++) {
            Ui.drawIcon(g, list.get(i).icon, width / 2 - 147, 30 + i * 19);
        }
    }

    static void page(int chosen) {
        page = chosen;
    }
}

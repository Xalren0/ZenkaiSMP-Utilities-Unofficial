package fr.zenkaismputilities;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Petite fenêtre par-dessus un écran : un lot d'icônes, un clic pour choisir. */
final class IconPicker extends ZScreen {
    private static final int CELL = 20, COLUMNS = 12;
    /** Icônes du menu Échap du serveur, dans le modpack. */
    private static final String[] SERVER = {"profile", "character", "social", "community", "clan", "missions", "story", "dungeons",
            "worldbosses", "enemies", "combattraining", "mentaltraining", "whistraining", "timechamber", "dragonballs", "limitbreak",
            "farm", "fishingbook", "market", "shop", "store", "battlepass", "warps", "rtp", "lobbymap", "options", "help"};
    private static final String[] DRAGON = {"dball1", "dball2", "dball3", "dball4", "dball5", "dball6", "dball7", "senzu_bean",
            "capsule", "dball_radar", "flying_nimbus", "black_nimbus", "red_scouter", "green_scouter", "blue_scouter", "pothala_pair",
            "z_sword", "brave_sword", "yajirobe_katana", "power_pole", "might_tree_fruit", "weight_turtle_shell", "saiyan_ship", "demon_eye"};
    private static final String[] GAME = {"ender_chest", "chest", "red_bed", "compass", "clock", "filled_map", "spyglass", "iron_sword",
            "diamond_sword", "netherite_sword", "bow", "shield", "gold_ingot", "gold_block", "emerald", "diamond", "ender_pearl",
            "ender_eye", "nether_star", "beacon", "book", "writable_book", "knowledge_book", "painting", "brush", "glass_pane",
            "fishing_rod", "crafting_table", "furnace", "enchanting_table", "experience_bottle", "anvil", "grass_block", "diamond_pickaxe",
            "golden_apple", "cooked_beef", "cake", "firework_rocket", "tnt", "bell", "lantern", "campfire", "player_head", "name_tag",
            "poppy", "totem_of_undying", "elytra", "snowball"};

    private static List<String> icons;

    private final Screen parent;
    private final String current;
    private final Consumer<String> pick;
    private int left, top, w, h, rows, scroll;

    IconPicker(Screen parent, String current, Consumer<String> pick) {
        super(L.t("Choose an icon", "Choisis une icône"));
        this.parent = parent;
        this.current = current;
        this.pick = pick;
    }

    /** Seulement ce que le jeu du joueur possède. */
    private static List<String> icons() {
        if (icons == null) {
            icons = new ArrayList<>();
            for (String name : SERVER) {
                String id = "zenkaiextra:textures/gui/esc/icon-" + name + ".png";
                if (Theme.present(new ResourceLocation(id))) icons.add(id);
            }
            for (String name : DRAGON) add("dragonminez:" + name);
            for (String name : GAME) add("minecraft:" + name);
        }
        return icons;
    }

    private static void add(String id) {
        if (BuiltInRegistries.ITEM.containsKey(new ResourceLocation(id))) icons.add(id);
    }

    private int lines() {
        return (icons().size() + COLUMNS - 1) / COLUMNS;
    }

    @Override
    protected void init() {
        // La fenêtre du jeu a pu changer de taille : l'écran derrière suit.
        parent.resize(minecraft, width, height);
        w = COLUMNS * CELL + 26;
        rows = Math.max(1, Math.min(lines(), (height - 66) / CELL));
        h = rows * CELL + 58;
        left = (width - w) / 2;
        top = (height - h) / 2;
        scroll = Math.max(0, Math.min(scroll, lines() - rows));
        addRenderableWidget(new Ui.Btn(width / 2 - 45, top + h - 23, 90, L.t("Cancel", "Annuler"), "", this::onClose));
    }

    private int at(double mx, double my) {
        int x = (int) Math.floor((mx - left - 11) / CELL), y = (int) Math.floor((my - top - 28) / CELL);
        int index = (y + scroll) * COLUMNS + x;
        return x >= 0 && x < COLUMNS && y >= 0 && y < rows && index < icons().size() ? index : -1;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (super.mouseClicked(mx, my, button)) return true;
        int index = at(mx, my);
        boolean outside = mx < left || mx >= left + w || my < top || my >= top + h;
        if (button != 0 || index < 0 && !outside) return false;
        Sfx.click();
        if (index >= 0) pick.accept(icons().get(index));
        onClose();
        return true;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double scrollX, double scrollY) {
        scroll = Math.max(0, Math.min(scroll - (int) Math.signum(scrollY), lines() - rows));
        return true;
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        parent.render(g, -1000, -1000, partialTick);
        g.pose().pushPose();
        // Devant les objets dessinés par l'écran du dessous.
        g.pose().translate(0, 0, 400);
        g.fill(0, 0, width, height, 0x90000000);
        Ui.frame(g, left, top, w, h);
        Ui.banner(g, width / 2, top + 7, w - 30, L.t("Choose an icon", "Choisis une icône"));
        int over = at(mouseX, mouseY);
        for (int i = scroll * COLUMNS; i < Math.min(icons().size(), (scroll + rows) * COLUMNS); i++) {
            String id = icons().get(i);
            int x = left + 11 + i % COLUMNS * CELL, y = top + 28 + (i / COLUMNS - scroll) * CELL;
            boolean chosen = id.equals(current);
            if (chosen || i == over) g.fill(x, y, x + CELL, y + CELL, chosen ? Ui.ORANGE : Ui.LINE);
            Ui.drawIcon(g, id, x + 2, y + 2);
        }
        Ui.scrollbar(g, left + w - 12, top + 28, rows * CELL, scroll * CELL, (lines() - rows) * CELL);
        g.pose().popPose();
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g, mouseX, mouseY, partialTick);
        g.pose().pushPose();
        g.pose().translate(0, 0, 400);
        for (var child : children()) {
            if (child instanceof Renderable shown) shown.render(g, mouseX, mouseY, partialTick);
        }
        g.pose().popPose();
    }
}

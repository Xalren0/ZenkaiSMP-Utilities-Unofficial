package fr.zenkaismputilities;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.util.FormattedCharSequence;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/** Guide des nouveaux joueurs, page par page. Les touches affichées sont celles du joueur. */
public final class TutorialScreen extends ZScreen {
    private static final int W = 300, H = 220;

    private record Page(String title, String icon, boolean camera, Features.Tip... tips) {}

    /** Écran à rouvrir en quittant, ou null pour revenir au jeu. */
    private final Screen parent;
    private int page;
    private Page[] pages;

    public TutorialScreen(Screen parent) {
        super(L.t("Tutorial", "Tutoriel"));
        this.parent = parent;
    }

    private static String key(KeyMapping key) {
        return key.isUnbound() ? L.t("(no key set)", "(aucune touche)")
                : key.getTranslatedKeyMessage().getString();
    }

    /** Pages fixes, avec celles de la liste Features juste avant la dernière. */
    private Page[] pages() {
        List<Page> all = new ArrayList<>(List.of(fixedPages()));
        Features.pages().forEach((title, features) -> all.add(all.size() - 1, new Page(title, features.get(0).icon(),
                false, features.stream().flatMap(f -> Stream.of(f.tips())).toArray(Features.Tip[]::new))));
        return all.toArray(Page[]::new);
    }

    private Page[] fixedPages() {
        String menu = key(ClientEvents.MENU), wheel = key(ClientEvents.WHEEL), zoom = key(ClientEvents.ZOOM);
        String free = key(ClientEvents.FREE), f5 = key(minecraft.options.keyTogglePerspective);
        boolean needsKey = Settings.get().zoomNeedsCtrl, toggle = Settings.get().freeViewToggle;
        return new Page[]{
                new Page(L.t("Welcome!", "Bienvenue !"), "minecraft:nether_star", false,
                        new Features.Tip(menu, L.t("Opens and closes the mod menu. Also: /zmputils.", "Ouvre et ferme le menu du mod. Aussi : /zmputils.")),
                        new Features.Tip(L.t("Hover a setting", "Survole un réglage"),
                                L.t("A description tells you what it does.", "Une description explique à quoi il sert.")),
                        new Features.Tip(L.t("Click a line with an arrow", "Clique une ligne avec une flèche"),
                                L.t("It opens the advanced settings.", "Elle ouvre les réglages plus poussés.")),
                        new Features.Tip(L.t("See this guide again", "Revoir ce guide"),
                                L.t("Info tab of the mod menu.", "Onglet Infos du menu du mod."))),
                new Page("Zoom", "minecraft:spyglass", true,
                        new Features.Tip(needsKey ? L.t("%s + mouse wheel", "%s + molette").formatted(zoom) : L.t("Mouse wheel", "Molette"),
                                L.t("Moves the camera closer or further (mod third person view).",
                                        "Rapproche ou éloigne la caméra (vue 3e personne du mod).")),
                        new Features.Tip(L.t("From first person", "Depuis la première personne"), L.t("%s + wheel goes out to third person, and back in when you zoom all the way.",
                                "%s + molette passe en troisième personne, et y revient quand tu zoomes à fond.").formatted(zoom)),
                        new Features.Tip(L.t("Zoom lock", "Bloquer le zoom"), L.t("Camera > Mouse wheel zoom, if you keep zooming by mistake.",
                                "Caméra > Zoom à la molette, si tu zoomes sans faire exprès."))),
                new Page(L.t("Free view", "Vue libre"), "minecraft:ender_eye", true,
                        new Features.Tip((toggle ? L.t("Press %s", "Appuie sur %s") : L.t("Hold %s", "Maintiens %s")).formatted(free),
                                L.t("Look around you without turning your character.",
                                        "Regarde autour de toi sans tourner ton personnage.")),
                        new Features.Tip(L.t("Mouse wheel", "Molette"), L.t("Zoom right up to your face, no other key needed.",
                                "Zoome jusque sur ton visage, sans autre touche.")),
                        new Features.Tip(L.t("%s + mouse", "%s + souris").formatted(zoom),
                                L.t("Turns only the head. Seen on your screen only.", "Tourne seulement la tête. Visible sur ton écran seulement.")),
                        new Features.Tip(L.t("Hold or toggle", "Maintenir ou bascule"),
                                L.t("Your choice: Camera > More view options.", "Au choix : Caméra > Plus d'options de vue."))),
                new Page(L.t("Views", "Les vues"), "minecraft:painting", true,
                        new Features.Tip(f5, L.t("First person or mod camera, nothing else.",
                                "Première personne ou caméra du mod, rien d'autre.")),
                        new Features.Tip(L.t("3 camera modes", "3 modes de caméra"), L.t(
                                "Cinematic, Combat, Custom. A quick key can be set in Options > Controls.",
                                "Cinématique, Combat, Perso. Une touche rapide se règle dans Options > Contrôles.")),
                        new Features.Tip(L.t("Prefer the game's F5?", "Tu préfères le F5 du jeu ?"),
                                L.t("Camera > Mod camera > OFF.", "Caméra > Caméra du mod > NON."))),
                new Page(L.t("Wheels", "Les roues"), "minecraft:compass", false,
                        new Features.Tip(L.t("Hold %s", "Maintiens %s").formatted(wheel),
                                L.t("Aim at a command and release. Center: cancel.",
                                        "Vise une commande et relâche. Au centre : annuler.")),
                        new Features.Tip(L.t("Right click", "Clic droit"), L.t(
                                "Next wheel, like the mouse wheel. + adds one, - deletes it, up to 20 wheels.",
                                "Roue suivante, comme la molette. + en ajoute une, - la supprime, jusqu'à 20 roues.")),
                        new Features.Tip(L.t("Home: push further out", "Home : pousse plus loin"),
                                L.t("Your homes open next to it. Release on one to go there.", "Tes homes s'ouvrent à côté. Relâche sur l'un d'eux pour y aller.")),
                        new Features.Tip(L.t("Make it yours", "À ta façon"),
                                L.t("Wheel tab: shortcuts, release or click, three styles, colors, and the spell wheel.", "Onglet Roue : raccourcis, relâcher ou cliquer, trois styles, couleurs, et la roue des sorts."))),
                new Page("Interface", "minecraft:item_frame", false,
                        new Features.Tip(L.t("Interface tab > Move", "Onglet Interface > Déplacer"),
                                L.t("Drag an element, use the wheel to resize it.",
                                        "Fais glisser un élément, molette pour sa taille.")),
                        new Features.Tip(L.t("The panel is in the way?", "Le panneau gêne ?"),
                                L.t("Drag its title, pull its corner, or fold it with -.", "Glisse son titre, tire son coin, ou replie-le avec -.")),
                        new Features.Tip(L.t("Element not on screen?", "Élément absent ?"),
                                L.t("An example is drawn at its place.", "Un exemple est dessiné à sa place.")),
                        new Features.Tip(L.t("Delete key", "Touche Suppr"),
                                L.t("Hides or shows the selected element.", "Masque ou affiche l'élément choisi.")),
                        new Features.Tip(L.t("Erase zone", "Effacer zone"), L.t("Draw a box over an icon you do not want.",
                                "Trace un rectangle sur une icône qui te gêne."))),
                new Page("Timerifts", "minecraft:clock", false,
                        new Features.Tip("/exit", L.t("After a cleared time rift, you are sent straight back.",
                                "Après une timerift terminée, tu y retournes directement.")),
                        new Features.Tip(L.t("Loading screen", "Écran de chargement"),
                                L.t("Shown on purpose: it hides the spawn.", "Voulu : il cache le passage au spawn.")),
                        new Features.Tip(L.t("Return fails?", "Retour raté ?"), L.t("Automations > Delays: raise the return delay a little.",
                                "Automatismes > Délais : augmente un peu le délai de retour."))),
                new Page(L.t("Photo mode", "Mode photo"), "minecraft:spyglass", false,
                        new Features.Tip(key(ClientEvents.PHOTO), L.t("Hides the interface and frees the camera.",
                                "Cache l'interface et libère la caméra.")),
                        new Features.Tip(L.t("Drag and move keys", "Glisser et touches de marche"),
                                L.t("Look and fly around your character.", "Regarde et vole autour de ton personnage.")),
                        new Features.Tip("C", L.t("Control your character, the camera stays still. %s: back.",
                                "Contrôle ton personnage, la caméra reste en place. %s : retour.").formatted(key(ClientEvents.PHOTO))),
                        new Features.Tip("H / F2", L.t("Hide the panel / take a clean photo.",
                                "Cacher le panneau / prendre une photo propre."))),
                new Page(L.t("Bonus", "Bonus"), "minecraft:chest", false,
                        new Features.Tip(L.t("Auto join", "Connexion auto"), L.t(
                                "In Automations. Hold Shift at launch to stay on the main menu.",
                                "Dans Automatismes. Maintiens Maj au lancement pour rester au menu.")),
                        new Features.Tip("Borderless", L.t("Interface tab: fast Alt+Tab.", "Onglet Interface : Alt+Tab rapide.")),
                        new Features.Tip(L.t("Made a mess?", "Tout déréglé ?"), L.t("Each menu has a Reset line to open.",
                                "Chaque menu a une ligne Réinitialiser à déplier.")))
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
            addRenderableWidget(new Ui.Btn(x, y, 90, L.t("Previous", "Précédent"), "", () -> turn(-1)));
        }
        addRenderableWidget(new Ui.Btn(x + 190, y, 90,
                page < last ? L.t("Next", "Suivant") : L.t("Let's go!", "C'est parti !"), "", () -> {
            if (page < last) turn(1);
            else onClose();
        }));
        if (page < last) {
            addRenderableWidget(new Ui.Btn(x + 110, y, 60, L.t("Close", "Fermer"), "", this::onClose));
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
        g.fill(0, 0, width, height, 0x80000000);
        Ui.frame(g, x, y, W, H);
        Ui.banner(g, cx, y + 7, 200, p.title());

        g.pose().pushPose();
        g.pose().translate(cx, y + 40, 0);
        g.pose().scale(1.8f, 1.8f, 1f);
        g.renderItem(Ui.icon(p.icon()), -8, -8);
        g.pose().popPose();

        String off = p.camera() && !Settings.get().cameraModule
                ? L.t("Mod camera is currently OFF.", "La caméra du mod est désactivée.") : null;
        int needed = off == null ? 0 : 10 * split(off).size();
        for (Features.Tip tip : p.tips()) {
            needed += 10 * (split(tip.action()).size() + split(tip.text()).size()) + 4;
        }
        // Si la page est trop haute pour le cadre, elle est réduite au lieu de déborder.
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
        // Points de progression, resserrés pour rester dans le cadre.
        int step = Math.min(10, (W - 20) / pages.length);
        for (int i = 0; i < pages.length; i++) {
            int dot = cx - pages.length * step / 2 + i * step;
            g.fill(dot + (step - 5) / 2, y + H - 33, dot + (step - 5) / 2 + 5, y + H - 28, i == page ? Ui.ORANGE : Ui.MUTED);
        }
    }
}

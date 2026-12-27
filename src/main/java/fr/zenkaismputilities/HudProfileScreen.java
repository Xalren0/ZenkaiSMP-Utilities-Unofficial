package fr.zenkaismputilities;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;

import java.util.List;

/** Profils d'interface : enregistrer la sienne, l'envoyer, prendre celle d'un autre joueur. */
final class HudProfileScreen extends ZScreen {
    private static final int ROW = 18;
    private String typed = "", message = "";
    private boolean failed;
    private int deleting = -1, scroll, rows, w, h, left, top;

    HudProfileScreen() {
        super(L.t("Interface profiles", "Profils d'interface"));
    }

    private void say(String text, boolean failed) {
        message = text;
        this.failed = failed;
        deleting = -1;
        rebuildWidgets();
    }

    @Override
    protected void init() {
        w = Math.min(330, width - 12);
        h = Math.min(232, height - 8);
        left = (width - w) / 2;
        top = (height - h) / 2;
        Settings s = Settings.get();
        int x = left + 10, inner = w - 20, half = (inner - 4) / 2;
        addRenderableWidget(new Ui.Btn(x, top + 28, half, L.t("Import", "Importer"), "", this::paste)
                .tip(L.t("Copy the text of a profile first (from Discord for example), then click here. It is saved below and used at once, fitted to your screen.",
                        "Copie d'abord le texte d'un profil (sur Discord par exemple), puis clique ici. Il est enregistré en dessous et utilisé tout de suite, adapté à ton écran.")));
        addRenderableWidget(new Ui.Btn(x + half + 4, top + 28, half, L.t("Export mine", "Exporter le mien"), "", () -> {
            minecraft.keyboardHandler.setClipboard(HudProfiles.encode(HudProfiles.current(typed)));
            say(L.t("Copied: paste it where you want.", "Copié : colle-le où tu veux."), false);
        }).tip(L.t("Copies your current interface as a text, to send to another player.", "Copie ton interface actuelle en texte, à envoyer à un autre joueur.")));
        EditBox name = Ui.input(x + 1, top + 49, inner - 92, 14, L.t("Name", "Nom"), HudProfiles.MAX_NAME);
        name.setValue(typed);
        name.setHint(Ui.text(L.t("Name of the profile", "Nom du profil")));
        name.setResponder(v -> typed = v);
        addRenderableWidget(name);
        addRenderableWidget(new Ui.Btn(x + inner - 86, top + 48, 86, L.t("Save", "Enregistrer"), "", () -> {
            if (add(HudProfiles.current(typed))) {
                typed = "";
                say(L.t("Interface saved.", "Interface enregistrée."), false);
            }
        }).tip(L.t("Keeps your current interface in the list.", "Garde ton interface actuelle dans la liste.")));

        rows = Math.max(1, (h - 72 - 42) / ROW);
        List<Settings.HudProfile> list = s.hudProfiles;
        scroll = Math.max(0, Math.min(scroll, list.size() - rows));
        for (int i = 0; i < rows && i + scroll < list.size(); i++) {
            int index = i + scroll, y = top + 72 + i * ROW;
            Settings.HudProfile profile = list.get(index);
            addRenderableWidget(new Ui.Btn(x, y, inner - 118, profile.name, L.t("Use", "Utiliser"), () -> use(profile.code))
                    .tip(L.t("Replaces your interface with this profile, fitted to your current screen.", "Remplace ton interface par ce profil, adapté à ton écran actuel.")));
            addRenderableWidget(new Ui.Btn(x + inner - 114, y, 50, L.t("Copy", "Copier"), "", () -> {
                minecraft.keyboardHandler.setClipboard(profile.code);
                say(L.t("Copied: paste it where you want.", "Copié : colle-le où tu veux."), false);
            }));
            addRenderableWidget(new Ui.Btn(x + inner - 60, y, 54, deleting == index ? L.t("Sure?", "Sûr ?") : L.t("Delete", "Supprimer"), "", () -> {
                if (deleting == index) {
                    list.remove(index);
                    say(L.t("Profile deleted.", "Profil supprimé."), false);
                } else {
                    deleting = index;
                    rebuildWidgets();
                }
            }));
        }
        int foot = top + h - 23;
        if (!s.hudUndo.isEmpty()) {
            addRenderableWidget(new Ui.Btn(x, foot, 150, L.t("Undo last change", "Annuler le changement"), "", () -> use(s.hudUndo))
                    .tip(L.t("Brings back the interface you had before the last profile.", "Remet l'interface que tu avais avant le dernier profil.")));
        }
        addRenderableWidget(new Ui.Btn(left + w - 90, foot, 80, L.t("Back", "Retour"), "", () -> open(new ConfigScreen())));
    }

    /** Faux si la liste est pleine : rien n'est perdu en silence. */
    private boolean add(HudProfiles.Data data) {
        List<Settings.HudProfile> list = Settings.get().hudProfiles;
        if (list.size() >= HudProfiles.MAX) {
            say(L.t("List full: delete a profile first.", "Liste pleine : supprime d'abord un profil."), true);
            return false;
        }
        if (data.name.isEmpty()) data.name = L.t("Profile %s", "Profil %s").formatted(list.size() + 1);
        list.add(new Settings.HudProfile(data.name, HudProfiles.encode(data)));
        scroll = list.size();
        return true;
    }

    private void paste() {
        HudProfiles.Data data = HudProfiles.decode(minecraft.keyboardHandler.getClipboard());
        if (data == null) {
            say(L.t("No complete profile in what you copied.", "Aucun profil complet dans ce que tu as copié."), true);
            return;
        }
        if (!add(data)) return;
        HudProfiles.apply(data);
        say(L.t("Profile imported and used.", "Profil importé et utilisé."), false);
    }

    private void use(String code) {
        HudProfiles.Data data = HudProfiles.decode(code);
        if (data == null) {
            say(L.t("This profile is damaged.", "Ce profil est abîmé."), true);
            return;
        }
        HudProfiles.apply(data);
        say(L.t("Interface changed.", "Interface changée."), false);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        scroll -= (int) Math.signum(scrollY);
        deleting = -1;
        rebuildWidgets();
        return true;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        backdrop(g);
        Ui.frame(g, left, top, w, h);
        Ui.banner(g, width / 2, top + 7, w - 40, L.t("Interface profiles", "Profils d'interface"));
        int count = Settings.get().hudProfiles.size();
        if (count == 0) Ui.center(g, L.t("No saved profile yet.", "Aucun profil enregistré."), width / 2, top + 84, w - 24, Ui.MUTED);
        Ui.scrollbar(g, left + w - 13, top + 72, rows * ROW, scroll * ROW, (count - rows) * ROW);
        Ui.center(g, message, width / 2, top + h - 37, w - 24, failed ? 0xFFFF6B5E : Ui.VALUE);
    }
}

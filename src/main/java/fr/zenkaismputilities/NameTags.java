package fr.zenkaismputilities;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;

/** Pseudo, tag (grade et clan) et titre au-dessus des joueurs, chacun affiché ou non. Seulement sur cet écran. */
public final class NameTags {
    private NameTags() {}

    private static final Component NOTHING = Component.empty();
    /** Une ligne ne change que quand le serveur la renvoie : son découpage est gardé. */
    private static final Map<Component, Component> CUT = new WeakHashMap<>();
    private static int cutFor;
    /** Joueur dont ZenkaiExtra dessine les lignes. */
    private static String drawing = "";

    private static boolean mine(Entity entity) {
        Player me = Minecraft.getInstance().player;
        // Par son identifiant : le serveur dessine parfois une copie du joueur.
        return me != null && (entity == me || entity instanceof Player && entity.getUUID().equals(me.getUUID()));
    }

    /**
     * Rien au-dessus de cette entité. Vérifié au moment du dessin : pendant un ritual ou une aura spéciale, ZenkaiExtra
     * redessine les noms lui-même sans tenir compte d'un refus.
     */
    public static boolean hidden(Entity entity) {
        if (!(entity instanceof Player)) return false;
        Settings s = Settings.get();
        return PhotoMode.active() || s.hideOwnName && mine(entity) || s.hideNames && s.hideTags && s.hideTitles;
    }

    public static void start(Entity entity) {
        drawing = entity instanceof Player player ? player.getGameProfile().getName() : "";
    }

    public static boolean hidesTitle() {
        return Settings.get().hideTitles;
    }

    public static boolean hidesTag() {
        return Settings.get().hideTags;
    }

    /** Ligne de ZenkaiExtra, sans les parties cachées. */
    public static Component cut(Component line) {
        return cut(line, drawing);
    }

    /** Nom simple du jeu, quand le serveur n'a rien envoyé pour ce joueur. */
    public static Component cut(Component line, Entity entity) {
        return entity instanceof Player player ? cut(line, player.getGameProfile().getName()) : line;
    }

    private static Component cut(Component line, String name) {
        Settings s = Settings.get();
        if (line == null || !s.hideNames && !s.hideTags) return line;
        int wanted = (s.hideNames ? 1 : 0) + (s.hideTags ? 2 : 0);
        if (cutFor != wanted) {
            CUT.clear();
            cutFor = wanted;
        }
        Component known = CUT.get(line);
        if (known != null) return known;
        int[] keep = NameLogic.keep(line.getString(), name, s.hideNames, s.hideTags);
        MutableComponent out = Component.empty();
        int[] at = {0};
        line.visit((style, text) -> {
            StringBuilder kept = new StringBuilder();
            for (int i = 0; i < text.length(); i++, at[0]++) {
                if (at[0] >= keep[0] && at[0] < keep[1] || at[0] >= keep[2] && at[0] < keep[3]) kept.append(text.charAt(i));
            }
            if (!kept.isEmpty()) out.append(Ui.text(kept.toString()).setStyle(style));
            return Optional.empty();
        }, net.minecraft.network.chat.Style.EMPTY);
        Component result = out.getString().isBlank() ? NOTHING : out;
        CUT.put(line, result);
        return result;
    }

    public static boolean nothing(Component line) {
        return line == NOTHING || line.getString().isEmpty();
    }
}

package fr.zenkaismputilities.hud;

import fr.zenkaismputilities.camera.PhotoMode;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.ui.Ui;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

/** Name, tag (rank and clan) and title above players, each one shown or not. On this screen only. */
public final class NameTags {
    private NameTags() {}

    private static final Component NOTHING = Component.empty();
    /** A line only changes when the server sends it again: how it is split is kept. */
    private static final Map<Component, Component> CUT = new WeakHashMap<>();
    private static int cutFor;
    /** Player whose lines ZenkaiExtra is drawing. */
    private static String drawing = "";

    private static boolean mine(Entity entity) {
        Player me = Minecraft.getInstance().player;
        // By identifier: the server sometimes draws a copy of the player.
        return me != null && (entity == me || entity instanceof Player && entity.getUUID().equals(me.getUUID()));
    }

    /**
     * Nothing above this entity. Checked while drawing: during a ritual or a special aura, ZenkaiExtra redraws the names itself without
     * taking a refusal into account.
     */
    public static boolean hidden(Entity entity) {
        if (!(entity instanceof Player)) return false;
        Settings s = Settings.get();
        return PhotoMode.active() || s.hud.hideOwnName && mine(entity) || s.hud.hideNames && s.hud.hideTags && s.hud.hideTitles;
    }

    public static void start(Entity entity) {
        drawing = entity instanceof Player player ? player.getGameProfile().getName() : "";
    }

    public static boolean hidesTitle() {
        return Settings.get().hud.hideTitles;
    }

    public static boolean hidesTag() {
        return Settings.get().hud.hideTags;
    }

    /** ZenkaiExtra line, without the hidden parts. */
    public static Component cut(Component line) {
        return cut(line, drawing);
    }

    /** Plain game name, when the server sent nothing for this player. */
    public static Component cut(Component line, Entity entity) {
        return entity instanceof Player player ? cut(line, player.getGameProfile().getName()) : line;
    }

    private static Component cut(Component line, String name) {
        Settings s = Settings.get();
        if (line == null || !s.hud.hideNames && !s.hud.hideTags) return line;
        int wanted = (s.hud.hideNames ? 1 : 0) + (s.hud.hideTags ? 2 : 0);
        if (cutFor != wanted) {
            CUT.clear();
            cutFor = wanted;
        }
        Component known = CUT.get(line);
        if (known != null) return known;
        int[] keep = NameLogic.keep(line.getString(), name, s.hud.hideNames, s.hud.hideTags);
        MutableComponent out = Component.empty();
        int[] at = {0};
        line.visit((style, text) -> {
            StringBuilder kept = new StringBuilder();
            for (int i = 0; i < text.length(); i++, at[0]++) {
                if (at[0] >= keep[0] && at[0] < keep[1] || at[0] >= keep[2] && at[0] < keep[3]) kept.append(text.charAt(i));
            }
            if (!kept.isEmpty()) out.append(Ui.text(kept.toString()).setStyle(style));
            return Optional.empty();
        }, Style.EMPTY);
        Component result = out.getString().isBlank() ? NOTHING : out;
        CUT.put(line, result);
        return result;
    }

    public static boolean nothing(Component line) {
        return line == NOTHING || line.getString().isEmpty();
    }
}

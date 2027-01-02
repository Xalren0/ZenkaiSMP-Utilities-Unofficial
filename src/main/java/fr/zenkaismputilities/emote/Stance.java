package fr.zenkaismputilities.emote;

import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.hud.MenuTwin;
import fr.zenkaismputilities.wardrobe.Looks;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;

/**
 * Base pose: how a player stands when they do nothing. It gives way to everything else and comes back by itself. Only the choice is told
 * to the others: each PC sees on its own when the player is at rest.
 */
public final class Stance {
    private Stance() {}

    /** A pose held by someone, and for how many ticks they have been at rest. */
    private static final class Held {
        EmotePlay.Act act;
        int rest;
    }

    private static final Map<UUID, Held> HELD = new HashMap<>();

    /** Number of the pose chosen by the player, 0 for the normal one. */
    public static int mine() {
        Emote emote = chosen();
        return emote == null ? 0 : emote.id();
    }

    static Emote chosen() {
        String key = Settings.get().emote.stance;
        return key.isEmpty() ? null : EmoteList.stance(key);
    }

    /** As shown in the menus. */
    public static String name() {
        Emote emote = chosen();
        return emote == null ? L.t("Normal") : emote.name().get();
    }

    /** Null: the normal one. */
    static void choose(Emote emote) {
        Settings.get().emote.stance = emote == null ? "" : emote.key();
        Settings.get().save();
    }

    static EmotePlay.Act of(Player player) {
        Held held = HELD.isEmpty() ? null : HELD.get(MenuTwin.real(player).getUUID());
        return held == null ? null : held.act;
    }

    static void clear() {
        HELD.clear();
    }

    static void frame(double step) {
        for (Held held : HELD.values()) {
            EmotePlay.Act act = held.act;
            if (act == null) continue;
            act.time += step;
            act.weight = EmoteLogic.weight(act.weight, step, act.ending);
            if (act.ending && act.weight <= 0) held.act = null;
        }
    }

    static void tick(Minecraft mc) {
        for (Player player : mc.level.players()) {
            Emote wanted = player == mc.player ? chosen()
                    : Settings.get().emote.emoteOthers ? EmoteList.stance(Looks.stance(player)) : null;
            if (wanted == null && !HELD.containsKey(player.getUUID())) continue;
            hold(HELD.computeIfAbsent(player.getUUID(), id -> new Held()), player, wanted);
        }
        for (Iterator<UUID> ids = HELD.keySet().iterator(); ids.hasNext(); ) if (mc.level.getPlayerByUUID(ids.next()) == null) ids.remove();
    }

    private static void hold(Held held, Player player, Emote wanted) {
        held.rest = wanted != null && rests(player) ? held.rest + 1 : 0;
        boolean shown = EmoteLogic.settled(held.rest);
        if (held.act != null && (!shown || held.act.emote != wanted)) held.act.ending = true;
        // The previous pose fades first: the two never mix.
        if (held.act == null && shown && wanted.known()) held.act = new EmotePlay.Act(wanted);
    }

    private static boolean rests(Player player) {
        return EmotePlay.of(player) == null && !player.isCrouching() && !player.isUsingItem() && (player.onGround() || DmzPlayer.flying(player))
                && !EmotePlay.over(player, true, true) && DmzPlayer.idle(player);
    }
}

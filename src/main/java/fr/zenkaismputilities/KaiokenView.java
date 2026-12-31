package fr.zenkaismputilities;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;

/** Kaioken du joueur, à son écran seulement : ni rouge sur la peau, ni aura. La forme en dessous garde les siens. */
public final class KaiokenView {
    private KaiokenView() {}

    /** Fiche Character de DragonMineZ, vue par KaiokenSheetMixin. */
    public interface Sheet {
        boolean zenkaismp$stack();

        String zenkaismp$group();

        String zenkaismp$selectedGroup();
    }

    private static boolean broken;

    /** Réponse donnée à DragonMineZ quand il choisit la teinte de la peau : le personnage a-t-il une forme cumulée ? */
    public static boolean tintStack(Object sheet, Object stats) {
        return stack(sheet, stats, Settings.get().hideKaiokenTint);
    }

    /** Couleur de l'aura reflétée sur la peau : une seule des deux options suffit à la rendre à la forme de base. */
    public static boolean glowStack(Object sheet, Object stats) {
        Settings s = Settings.get();
        return stack(sheet, stats, s.hideKaiokenTint || s.hideKaiokenAura);
    }

    /** Pareil pour l'aura, sa taille, ses éclairs et sa traînée. */
    public static boolean auraStack(Object sheet, Object stats) {
        return stack(sheet, stats, Settings.get().hideKaiokenAura);
    }

    private static boolean stack(Object sheet, Object stats, boolean hide) {
        if (!(sheet instanceof Sheet read)) return plain(sheet);
        return read.zenkaismp$stack() && !(hide && kaioken(read.zenkaismp$group()) && mine(sheet, stats));
    }

    /** Fiche sans KaiokenSheetMixin (DragonMineZ changé) : sa réponse normale. */
    private static boolean plain(Object sheet) {
        try {
            return (boolean) Reflect.call(sheet, "hasActiveStackForm");
        } catch (ReflectiveOperationException e) {
            return fail(e);
        }
    }

    /** L'action en charge de DragonMineZ (Status). */
    public static boolean charging(Object status) {
        try {
            return (boolean) Reflect.call(status, "isActionCharging");
        } catch (ReflectiveOperationException e) {
            return fail(e);
        }
    }

    /** Aura rouge qui monte pendant le passage au Kaioken, ou au palier suivant. */
    public static boolean hidesCharge(Object stats) {
        if (!Settings.get().hideKaiokenAura || broken) return false;
        try {
            if (!"STACK".equals(String.valueOf(Reflect.call(Reflect.call(stats, "getStatus"), "getSelectedAction")))) return false;
            Sheet sheet = (Sheet) Reflect.call(stats, "getCharacter");
            return kaioken(sheet.zenkaismp$stack() ? sheet.zenkaismp$group() : sheet.zenkaismp$selectedGroup()) && mine(sheet, stats);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return fail(e);
        }
    }

    /**
     * Vie perdue sans coup reçu : le Kaioken la prend lui-même, et le jeu faisait rougir le corps. Un vrai coup garde son effet,
     * le serveur l'annonce à part.
     */
    public static boolean calmLoss(Player player) {
        if (!Settings.get().hideKaiokenTint || broken) return false;
        try {
            Object stats = Reflect.stats(player);
            return stats != null && Reflect.call(stats, "getCharacter") instanceof Sheet sheet && sheet.zenkaismp$stack() && kaioken(sheet.zenkaismp$group());
        } catch (ReflectiveOperationException | RuntimeException e) {
            return fail(e);
        }
    }

    private static boolean kaioken(String group) {
        return "kaioken".equalsIgnoreCase(group);
    }

    /** Sans la fiche complète, la comparaison se fait avec celle du joueur ; avec elle, son double du menu V compte aussi. */
    private static boolean mine(Object sheet, Object stats) {
        Player me = Minecraft.getInstance().player;
        if (me == null || broken) return false;
        try {
            if (stats != null) return Reflect.call(stats, "getPlayer") instanceof Player owner && MenuTwin.real(owner) == me;
            Object own = Reflect.stats(me);
            return own != null && Reflect.call(own, "getCharacter") == sheet;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return fail(e);
        }
    }

    private static boolean fail(Exception e) {
        broken = true;
        ZenkaiSMPUtilities.LOGGER.warn("DragonMineZ changed, Kaioken is shown as usual", e);
        return false;
    }
}

package fr.zenkaismputilities.render;

import fr.zenkaismputilities.ZenkaiSMPUtilities;
import fr.zenkaismputilities.core.Reflect;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.wardrobe.Traits;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;

/** Kaioken without red skin or without aura, for the players who chose it (Traits). The form underneath keeps its own. */
public final class KaiokenView {
    private KaiokenView() {}

    /** DragonMineZ Character sheet, seen by KaiokenSheetMixin. */
    public interface Sheet {
        boolean zenkaismp$stack();

        String zenkaismp$group();

        String zenkaismp$selectedGroup();

        /** Player this sheet belongs to, once known: some calls only receive the sheet. */
        Player zenkaismp$owner();

        void zenkaismp$owner(Player owner);
    }

    private static boolean broken;

    /** Answer given to DragonMineZ when it chooses the skin tint: does the character have a stacked form? */
    public static boolean tintStack(Object sheet, Object stats) {
        return stack(sheet, stats, Traits.NO_TINT);
    }

    /** Colour of the aura reflected on the skin: one of the two options is enough to give it back to the base form. */
    public static boolean glowStack(Object sheet, Object stats) {
        return stack(sheet, stats, Traits.NO_TINT | Traits.NO_KAIOKEN_AURA);
    }

    /** Same for the aura, its size, its sparks and its trail. */
    public static boolean auraStack(Object sheet, Object stats) {
        return stack(sheet, stats, Traits.NO_KAIOKEN_AURA);
    }

    private static boolean stack(Object sheet, Object stats, int hiding) {
        if (!(sheet instanceof Sheet read)) return plain(sheet);
        return read.zenkaismp$stack() && !(kaioken(read.zenkaismp$group()) && Traits.any(owner(read, stats), hiding));
    }

    /** Sheet without KaiokenSheetMixin (DragonMineZ changed): its normal answer. */
    private static boolean plain(Object sheet) {
        try {
            return (boolean) Reflect.call(sheet, "hasActiveStackForm");
        } catch (ReflectiveOperationException e) {
            return fail(e);
        }
    }

    /** The action DragonMineZ is charging (Status). */
    public static boolean charging(Object status) {
        try {
            return (boolean) Reflect.call(status, "isActionCharging");
        } catch (ReflectiveOperationException e) {
            return fail(e);
        }
    }

    /** Red aura rising while going into Kaioken, or to the next level. */
    public static boolean hidesCharge(Object stats) {
        if (broken) return false;
        try {
            if (!"STACK".equals(String.valueOf(Reflect.call(Reflect.call(stats, "getStatus"), "getSelectedAction")))) return false;
            Sheet sheet = (Sheet) Reflect.call(stats, "getCharacter");
            return kaioken(sheet.zenkaismp$stack() ? sheet.zenkaismp$group() : sheet.zenkaismp$selectedGroup())
                    && Traits.any(owner(sheet, stats), Traits.NO_KAIOKEN_AURA);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return fail(e);
        }
    }

    /**
     * Life lost without a hit: the Kaioken takes it itself, and the game turned the body red. A real hit keeps its effect, the server
     * announces it separately.
     */
    public static boolean calmLoss(Player player) {
        if (!Settings.get().effects.hideKaiokenTint || broken) return false;
        try {
            Object stats = Reflect.stats(player);
            return stats != null && Reflect.call(stats, "getCharacter") instanceof Sheet sheet && sheet.zenkaismp$stack()
                    && kaioken(sheet.zenkaismp$group());
        } catch (ReflectiveOperationException | RuntimeException e) {
            return fail(e);
        }
    }

    private static boolean kaioken(String group) {
        return "kaioken".equalsIgnoreCase(group);
    }

    /** Null while unknown: another player is then drawn normally, until the first call that gives the complete sheet. */
    private static Player owner(Sheet sheet, Object stats) {
        Player known = sheet.zenkaismp$owner();
        if (known != null && !known.isRemoved()) return known;
        if (broken) return null;
        Player me = Minecraft.getInstance().player;
        try {
            if (stats == null) {
                Object own = me == null ? null : Reflect.stats(me);
                return own != null && Reflect.call(own, "getCharacter") == sheet ? me : null;
            }
            if (!(Reflect.call(stats, "getPlayer") instanceof Player owner)) return null;
            sheet.zenkaismp$owner(owner);
            return owner;
        } catch (ReflectiveOperationException | RuntimeException e) {
            fail(e);
            return null;
        }
    }

    private static boolean fail(Exception e) {
        broken = true;
        ZenkaiSMPUtilities.LOGGER.warn("DragonMineZ changed, Kaioken is shown as usual", e);
        return false;
    }
}

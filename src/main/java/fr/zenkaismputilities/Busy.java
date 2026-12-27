package fr.zenkaismputilities;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;

import java.lang.reflect.Method;

/** Ce que le joueur est en train de faire : on ne l'emmène jamais ailleurs pendant un donjon, une timerift ou un combat. */
final class Busy {
    private Busy() {}

    private static final String EXTRA = "com.nonopichy.yggdrasilremake.client.zenkai.";
    /** Plus loin que ça du point d'arrivée, la timerift est quittée. */
    private static final double RIFT_REACH = 300;
    /** Le point d'arrivée est noté un peu après le message, une fois le joueur déplacé. */
    private static final int SETTLE = 40;

    private static boolean searched;
    private static Method dungeon, travel;
    private static int riftWait = -1;
    private static ClientLevel riftLevel;
    private static Vec3 rift;

    private static Method find(String type, String name) {
        try {
            return Class.forName(EXTRA + type).getMethod(name);
        } catch (ReflectiveOperationException | LinkageError e) {
            ZenkaiSMPUtilities.LOGGER.info("ZenkaiExtra has no {}.{}", type, name);
            return null;
        }
    }

    private static boolean ask(boolean dungeons) {
        if (!searched) {
            searched = true;
            dungeon = find("hud.ZenkaiDungeonHud", "isActive");
            travel = find("gui.WarpTravelClient", "active");
        }
        Method method = dungeons ? dungeon : travel;
        try {
            return method != null && (boolean) method.invoke(null);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return false;
        }
    }

    static boolean dungeon() {
        return ask(true);
    }

    /** Voyage du serveur en cours (carte du lobby, warps), de la demande à l'arrivée. */
    static boolean travelling() {
        return ask(false);
    }

    static boolean knowsTravel() {
        ask(false);
        return travel != null;
    }

    static void line(String text) {
        if (DungeonLogic.enteredRift(text)) riftWait = SETTLE;
    }

    static void tick(Minecraft mc) {
        if (riftWait < 0 || mc.player == null) return;
        if (riftWait > 0) {
            if (--riftWait == 0) {
                rift = mc.player.position();
                riftLevel = mc.level;
            }
        } else if (mc.level != riftLevel || mc.player.position().distanceToSqr(rift) > RIFT_REACH * RIFT_REACH) {
            riftWait = -1;
            riftLevel = null;
        }
    }

    /** Une de nos listes d'objets est en cours : elle a besoin que le joueur reste où il est. */
    private static boolean working() {
        return SellEngine.running() || SmeltEngine.running() || BlockEngine.running();
    }

    static boolean now(Minecraft mc) {
        return mc.player == null || mc.level == null || mc.player.isDeadOrDying() || mc.player.isSpectator() || PhotoMode.active()
                || riftWait >= 0 || FightAlert.fighting() || working() || travelling() || dungeon();
    }
}

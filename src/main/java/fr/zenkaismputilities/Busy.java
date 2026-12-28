package fr.zenkaismputilities;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.lang.reflect.Method;

/** Ce que le joueur est en train de faire : on ne l'emmène jamais ailleurs pendant un donjon, une timerift ou un combat. */
public final class Busy {
    private Busy() {}

    private static final String EXTRA = "com.nonopichy.yggdrasilremake.client.zenkai.";
    /** Plus loin que ça du point d'arrivée, la timerift est quittée. */
    private static final double RIFT_REACH = 300;
    /** Le point d'arrivée est noté un peu après le message, une fois le joueur déplacé. */
    private static final int SETTLE = 40;

    /**
     * Rien d'automatique juste après une arrivée sur un lobby. Le proxy vient souvent d'y envoyer une commande avec sa propre
     * horloge : la nôtre, datée un peu plus tôt, ferait expulser le joueur (« out-of-order chat packet »).
     */
    private static final long ARRIVED_MS = 6_000;
    private static long arrived;
    /** Le joueur a déjà été expulsé ainsi : même le retour aux timerifts, qui part d'habitude tout de suite, attend. */
    private static boolean late;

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

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onJoin(ClientPlayerNetworkEvent.LoggingIn event) {
        arrived = System.currentTimeMillis();
    }

    /** Une commande automatique peut partir : le joueur est installé et aucun voyage n'est en cours. */
    static boolean settled() {
        long since = System.currentTimeMillis() - arrived;
        return (since < 0 || since >= ARRIVED_MS) && !travelling();
    }

    /** Retour rapide aux timerifts : sans attendre, sauf pour un joueur dont l'horloge a déjà posé problème. */
    static boolean quick() {
        return !late || settled();
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    public static void onChat(ClientChatReceivedEvent event) {
        if (late || !event.isSystem()) return;
        String text = ChatLogic.plain(event.getMessage().getString());
        if (ChatLogic.sender(text) != null || !text.contains(I18n.get("multiplayer.disconnect.out_of_order_chat")) && !text.contains("Out-of-order chat")) return;
        late = true;
        Minecraft mc = Minecraft.getInstance();
        // Après la ligne du serveur.
        mc.tell(() -> {
            if (mc.player != null) mc.player.displayClientMessage(Ui.text("[Zenkai] " + L.t(
                    "The server refused a command dated too early. Set the clock of your PC: Windows Settings > Time and language > Sync now.",
                    "Le serveur a refusé une commande datée trop tôt. Règle l'heure de ton PC : Paramètres Windows > Heure et langue > Synchroniser.")), false);
        });
    }

    static boolean dungeon() {
        return ask(true);
    }

    static boolean rift() {
        return riftWait >= 0;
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
        return SellEngine.running() || SmeltEngine.running() || BlockEngine.running() || KeyForge.running();
    }

    static boolean now(Minecraft mc) {
        return mc.player == null || mc.level == null || mc.player.isDeadOrDying() || mc.player.isSpectator() || PhotoMode.active()
                || riftWait >= 0 || FightAlert.fighting() || working() || travelling() || dungeon();
    }
}

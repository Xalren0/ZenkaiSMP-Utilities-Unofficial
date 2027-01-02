package fr.zenkaismputilities.core;

import fr.zenkaismputilities.ZenkaiSMPUtilities;
import fr.zenkaismputilities.camera.PhotoMode;
import fr.zenkaismputilities.chat.ChatLogic;
import fr.zenkaismputilities.combat.FightAlert;
import fr.zenkaismputilities.craft.BlockEngine;
import fr.zenkaismputilities.craft.KeyForge;
import fr.zenkaismputilities.craft.SmeltEngine;
import fr.zenkaismputilities.item.VaultRun;
import fr.zenkaismputilities.market.SellEngine;
import fr.zenkaismputilities.market.VaultSale;
import fr.zenkaismputilities.travel.DungeonLogic;
import fr.zenkaismputilities.ui.Ui;
import java.lang.reflect.Method;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/** What the player is doing: they are never taken elsewhere during a dungeon, a time rift or a fight. */
public final class Busy {
    private Busy() {}

    private static final String EXTRA = "com.nonopichy.yggdrasilremake.client.zenkai.";
    /** Farther than this from the arrival point, the time rift has been left. */
    private static final double RIFT_REACH = 300;
    /** The arrival point is recorded shortly after the message, once the player has moved. */
    private static final int SETTLE = 40;

    /**
     * Nothing automatic right after arriving in a lobby. The proxy has often just sent a command there with its own clock: ours, dated
     * slightly earlier, would get the player kicked ("out-of-order chat packet").
     */
    private static final long ARRIVED_MS = 6_000;
    private static long arrived;
    /** The player was already kicked this way: even the return to time rifts, which usually starts at once, waits. */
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

    /** An automatic command may be sent: the player is settled and no travel is in progress. */
    public static boolean settled() {
        long since = System.currentTimeMillis() - arrived;
        return (since < 0 || since >= ARRIVED_MS) && !travelling();
    }

    /** Quick return to time rifts: without waiting, except for a player whose clock already caused trouble. */
    public static boolean quick() {
        return !late || settled();
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    public static void onChat(ClientChatReceivedEvent event) {
        if (late || !event.isSystem()) return;
        String text = ChatLogic.plain(event.getMessage().getString());
        if (ChatLogic.sender(text) != null || !text.contains(I18n.get("multiplayer.disconnect.out_of_order_chat"))
                && !text.contains("Out-of-order chat")) return;
        late = true;
        Minecraft mc = Minecraft.getInstance();
        // After the server line.
        mc.tell(() -> {
            if (mc.player != null) mc.player.displayClientMessage(Ui.text("[Zenkai] " + L.t(
                    "The server refused a command dated too early. Set the clock of your PC: Windows Settings > Time and language > Sync now.")),
                    false);
        });
    }

    public static boolean dungeon() {
        return ask(true);
    }

    public static boolean rift() {
        return riftWait >= 0;
    }

    /** Server travel in progress (lobby map, warps), from the request to the arrival. */
    public static boolean travelling() {
        return ask(false);
    }

    public static boolean knowsTravel() {
        ask(false);
        return travel != null;
    }

    public static void line(String text) {
        if (DungeonLogic.enteredRift(text)) riftWait = SETTLE;
    }

    public static void tick(Minecraft mc) {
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

    /** One of our item lists is running: it needs the player to stay where they are. */
    private static boolean working() {
        return SellEngine.running() || SmeltEngine.running() || BlockEngine.running() || KeyForge.running() || VaultSale.running();
    }

    /** Items of the inventory are moved by one of our actions: what changes there does not come from the player. */
    public static boolean sorting() {
        return working() || VaultRun.running();
    }

    public static boolean now(Minecraft mc) {
        return mc.player == null || mc.level == null || mc.player.isDeadOrDying() || mc.player.isSpectator() || PhotoMode.active()
                || riftWait >= 0 || FightAlert.fighting() || working() || travelling() || dungeon();
    }
}

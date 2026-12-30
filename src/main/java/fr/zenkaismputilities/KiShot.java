package fr.zenkaismputilities;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Ki blast de DragonMineZ. Sa commande est Alt + clic droit, mais Alt ouvre aussi notre roue, et DragonMineZ ne lit plus rien
 * quand un écran est ouvert. Il part donc de la roue, ou d'un clic droit avec un senzu en main gauche. Même message que
 * DragonMineZ : le serveur garde son attente et son coût en ki.
 */
public final class KiShot {
    private KiShot() {}

    /** Alt et clic droit presque ensemble : un ki blast, pas la roue suivante. */
    private static final long CHORD = 300_000_000L;
    private static final ResourceLocation SENZU = new ResourceLocation("dragonminez", "senzu_bean");
    private static final String NET = "com.dragonminez.common.network.", EVENTS = "com.dragonminez.client.events.ClientStatsEvents";
    private static boolean broken;
    private static long lastUse;

    /** La main gauche passe après la main droite : un coffre ou un PNJ a déjà répondu, et le clic n'arrive pas ici. */
    @SubscribeEvent
    public static void onUse(InputEvent.InteractionKeyMappingTriggered event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (!event.isUseItem() || event.getHand() != InteractionHand.OFF_HAND || player == null || !Settings.get().senzuClick || broken) return;
        // Accroupi, le senzu se mange comme d'habitude.
        if (player.isShiftKeyDown() || !SENZU.equals(ForgeRegistries.ITEMS.getKey(player.getOffhandItem().getItem()))) return;
        try {
            Object data = Reflect.stats(player);
            if (data == null || !able(data)) return;
            event.setCanceled(true);
            event.setSwingHand(false);
            // Bouton gardé enfoncé : le jeu répète le clic, un seul ki blast part.
            long now = System.nanoTime();
            boolean held = now - lastUse < CHORD;
            lastUse = now;
            // Avec Alt, DragonMineZ l'envoie déjà.
            if (!held && !second().isDown()) fire(data);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            fail(e);
        }
    }

    /** Clic droit dans la roue, ouverte depuis ce moment. Vrai si le ki blast est parti. */
    static boolean fromWheel(KeyMapping wheel, long opened) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || broken) return false;
        try {
            if (!second().getKey().equals(wheel.getKey()) || System.nanoTime() - opened > CHORD && Settings.get().wheels.size() > 1) return false;
            Object data = Reflect.stats(player);
            if (data == null || !able(data)) return false;
            fire(data);
            return true;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            fail(e);
            return false;
        }
    }

    private static KeyMapping second() throws ReflectiveOperationException {
        return (KeyMapping) Reflect.field(Class.forName("com.dragonminez.client.util.KeyBinds"), "SECOND_FUNCTION_KEY").get(null);
    }

    private static boolean yes(Object target, String question) throws ReflectiveOperationException {
        return (boolean) Reflect.call(target, question);
    }

    private static boolean able(Object data) throws ReflectiveOperationException {
        Object status = Reflect.call(data, "getStatus"), techniques = Reflect.call(data, "getTechniques"), skills = Reflect.call(data, "getSkills");
        return yes(status, "isHasCreatedCharacter") && !yes(status, "isStunned") && !yes(status, "isFused") && !yes(status, "isFusionLeader")
                && !yes(techniques, "isTechniqueCharging") && !yes(techniques, "isTechniqueChargeActive")
                && (boolean) Reflect.method(skills.getClass(), "hasSkill", String.class).invoke(skills, "kicontrol");
    }

    /** Couleur de l'aura en cours, comme DragonMineZ : forme cumulée, forme, puis personnage. */
    private static float[] color(Object data) throws ReflectiveOperationException {
        Object character = Reflect.call(data, "getCharacter");
        for (String[] form : new String[][]{{"hasActiveStackForm", "getActiveStackFormData"}, {"hasActiveForm", "getActiveFormData"}}) {
            Object active = yes(character, form[0]) ? Reflect.call(character, form[1]) : null;
            if (active != null && Reflect.call(active, "getAuraColor") instanceof String color && !color.isEmpty()) return (float[]) Reflect.call(active, "getRgbAuraColor");
        }
        return (float[]) Reflect.call(character, "getRgbAuraColor");
    }

    private static void fire(Object data) throws ReflectiveOperationException {
        float[] rgb = color(data);
        Class<?> colors = Class.forName("com.dragonminez.client.util.ColorUtils"), events = Class.forName(EVENTS);
        int main = (int) Reflect.method(colors, "rgbToInt", float.class, float.class, float.class).invoke(null, rgb[0], rgb[1], rgb[2]);
        int border = (int) Reflect.method(colors, "darkenColor", int.class, float.class).invoke(null, main, 0.85f);
        Object shot = Class.forName(NET + "C2S.KiBlastC2S").getConstructor(boolean.class, int.class, int.class).newInstance(true, main, border);
        Class.forName(NET + "NetworkHandler").getMethod("sendToServer", Object.class).invoke(null, shot);
        // DragonMineZ finit lui-même le geste du bras.
        Reflect.field(events, "kiBlastTimer").setInt(null, 10);
        Reflect.field(events, "blockLockTicks").setInt(null, 20);
    }

    private static void fail(Throwable why) {
        broken = true;
        ZenkaiSMPUtilities.LOGGER.warn("Ki blast of DragonMineZ not readable", why);
    }
}

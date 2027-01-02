package fr.zenkaismputilities.combat;

import fr.zenkaismputilities.ZenkaiSMPUtilities;
import fr.zenkaismputilities.core.Reflect;
import fr.zenkaismputilities.core.Settings;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * DragonMineZ ki blast. Its command is Alt + right click, but Alt also opens our wheel, and DragonMineZ reads nothing while a screen is
 * open. So it is fired from the wheel, or by a right click with a senzu in the off hand. Same message as DragonMineZ: the server keeps
 * its cooldown and ki cost.
 */
public final class KiShot {
    private KiShot() {}

    /** Alt and right click almost together: a ki blast, not the next wheel. */
    private static final long CHORD = 300_000_000L;
    private static final ResourceLocation SENZU = new ResourceLocation("dragonminez", "senzu_bean");
    private static final String NET = "com.dragonminez.common.network.", EVENTS = "com.dragonminez.client.events.ClientStatsEvents";
    private static boolean broken;
    private static long lastUse;

    /** The off hand comes after the main hand: a chest or an NPC has already answered, and the click does not get here. */
    @SubscribeEvent
    public static void onUse(InputEvent.InteractionKeyMappingTriggered event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (!event.isUseItem() || event.getHand() != InteractionHand.OFF_HAND || player == null || !Settings.get().combat.senzuClick
                || broken) return;
        // Sneaking, the senzu is eaten as usual.
        if (player.isShiftKeyDown() || !SENZU.equals(ForgeRegistries.ITEMS.getKey(player.getOffhandItem().getItem()))) return;
        try {
            Object data = Reflect.stats(player);
            if (data == null || !able(data)) return;
            event.setCanceled(true);
            event.setSwingHand(false);
            // Button kept down: the game repeats the click, a single ki blast is fired.
            long now = System.nanoTime();
            boolean held = now - lastUse < CHORD;
            lastUse = now;
            // With Alt, DragonMineZ already sends it.
            if (!held && !second().isDown()) fire(data);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            fail(e);
        }
    }

    /** Right click in the wheel, open since this time. True when the ki blast was fired. */
    public static boolean fromWheel(KeyMapping wheel, long opened) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || broken) return false;
        try {
            if (!second().getKey().equals(wheel.getKey()) || System.nanoTime() - opened > CHORD && Settings.get().wheel.wheels.size() > 1)
                return false;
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
        Object status = Reflect.call(data, "getStatus"), techniques = Reflect.call(data, "getTechniques"),
                skills = Reflect.call(data, "getSkills");
        return yes(status, "isHasCreatedCharacter") && !yes(status, "isStunned") && !yes(status, "isFused") && !yes(status, "isFusionLeader")
                && !yes(techniques, "isTechniqueCharging") && !yes(techniques, "isTechniqueChargeActive")
                && (boolean) Reflect.method(skills.getClass(), "hasSkill", String.class).invoke(skills, "kicontrol");
    }

    /** Current aura colour, like DragonMineZ: stacked form, form, then character. */
    private static float[] color(Object data) throws ReflectiveOperationException {
        Object character = Reflect.call(data, "getCharacter");
        for (String[] form : new String[][]{{"hasActiveStackForm", "getActiveStackFormData"}, {"hasActiveForm", "getActiveFormData"}}) {
            Object active = yes(character, form[0]) ? Reflect.call(character, form[1]) : null;
            if (active != null && Reflect.call(active, "getAuraColor") instanceof String color && !color.isEmpty())
                return (float[]) Reflect.call(active, "getRgbAuraColor");
        }
        return (float[]) Reflect.call(character, "getRgbAuraColor");
    }

    private static void fire(Object data) throws ReflectiveOperationException {
        float[] rgb = color(data);
        Class<?> colors = Class.forName("com.dragonminez.client.util.ColorUtils"), events = Class.forName(EVENTS);
        int main = (int) Reflect.method(colors, "rgbToInt", float.class, float.class, float.class).invoke(null, rgb[0], rgb[1], rgb[2]);
        int border = (int) Reflect.method(colors, "darkenColor", int.class, float.class).invoke(null, main, 0.85f);
        Object shot = Class.forName(NET + "C2S.KiBlastC2S").getConstructor(boolean.class, int.class, int.class).newInstance(true,
                main, border);
        Class.forName(NET + "NetworkHandler").getMethod("sendToServer", Object.class).invoke(null, shot);
        // DragonMineZ finishes the arm gesture itself.
        Reflect.field(events, "kiBlastTimer").setInt(null, 10);
        Reflect.field(events, "blockLockTicks").setInt(null, 20);
    }

    private static void fail(Throwable why) {
        broken = true;
        ZenkaiSMPUtilities.LOGGER.warn("Ki blast of DragonMineZ not readable", why);
    }
}

package fr.zenkaismputilities.wardrobe;

import fr.zenkaismputilities.ZenkaiSMPUtilities;
import fr.zenkaismputilities.core.Reflect;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

/**
 * Cosmetics of ZenkaiExtra and auras of DragonMineZ, read and requested by their names: the only class of the wardrobe to look at when
 * they change. After an error, nothing more is read until the next launch.
 */
public final class WardrobeApi {
    private WardrobeApi() {}

    private static final String ZE = "com.nonopichy.yggdrasilremake.", CLIENT = ZE + "client.zenkai.", DMZ = "com.dragonminez.";
    static final byte ON = 1, OFF = 2;
    /** Kinds of cosmetics, in the order of the server messages. */
    static final String[] KINDS = {PresetLogic.HALO, PresetLogic.AURA, PresetLogic.CAPE};
    private static final String[] LISTS = {"HALOS", "AURAS", "CAPES"};

    static boolean broken;

    private static Class<?> type(String name) throws ClassNotFoundException {
        return Class.forName(name);
    }

    static void failed(Throwable e) {
        if (!broken) ZenkaiSMPUtilities.LOGGER.warn("Wardrobe of ZenkaiExtra not readable", e);
        broken = true;
    }

    static boolean broken() {
        return broken;
    }

    /** Worn according to the server, which announces it to everyone. */
    private static String worn(String holder, String map, Player me) throws ReflectiveOperationException {
        Object id = ((Map<?, ?>) Reflect.field(type(holder), map).get(null)).get(me.getUUID());
        return id == null ? "" : (String) id;
    }

    /** Accessories, halo, cape and aura the server announces for this player. */
    static void equipped(Map<String, String> worn, Player me) {
        try {
            Map<?, ?> all = (Map<?, ?>) Reflect.field(type(CLIENT + "cosmetics.ClientWearables"), "EQUIPPED").get(null);
            Map<?, ?> mine = all.get(me.getUUID()) instanceof Map<?, ?> found ? found : Map.of();
            for (String slot : new String[]{PresetLogic.HEAD, PresetLogic.BACK, PresetLogic.SHOULDER}) {
                worn.put(slot, mine.get(slot) instanceof String id ? id : "");
            }
            worn.put(PresetLogic.HALO, worn(CLIENT + "halloween.ClientHalos", "EQUIPPED", me));
            worn.put(PresetLogic.CAPE, worn(CLIENT + "capas.ClientCapas", "VESTIDAS", me));
            String aura = worn(CLIENT + "cosmetics.ClientAuras", "EQUIPPED", me);
            worn.put(PresetLogic.AURA, aura.isEmpty() ? free3D() : aura);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            failed(e);
        }
    }

    /** Free 3D aura chosen in DragonMineZ, or empty. */
    private static String free3D() throws ReflectiveOperationException {
        Class<?> state = type(DMZ + "client.render.effects.AuraModeState");
        return (boolean) Reflect.method(state, "localPreference").invoke(null)
                ? PresetLogic.FREE_3D + Reflect.method(state, "localStyle").invoke(null) : "";
    }

    /** Cape the player wears now, or empty. */
    static String cape() {
        Player me = Minecraft.getInstance().player;
        if (me == null || broken) return "";
        try {
            return worn(CLIENT + "capas.ClientCapas", "VESTIDAS", me);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            failed(e);
            return "";
        }
    }

    static String hood(String cape) {
        if (cape == null || cape.isEmpty() || broken) return null;
        try {
            return (String) Reflect.method(type(ZE + "common.zenkai.cosmetics.Cosmetics"), "capeHead", String.class).invoke(null, cape);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            failed(e);
            return null;
        }
    }

    /** 3D model of a server aura, or empty when it is drawn flat. */
    public static String cosmetic3D(String aura) {
        if (aura.isEmpty() || broken) return "";
        try {
            Object model = Reflect.method(type(ZE + "common.zenkai.cosmetics.Cosmetics"), "aura3D", String.class).invoke(null, aura);
            return model == null ? "" : (String) model;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            failed(e);
            return "";
        }
    }

    /** Image of the flames of a flat aura. */
    public static ResourceLocation flames(String aura) {
        String name = "kakarot";
        if (!aura.isEmpty() && !broken) {
            try {
                Object own = Reflect.method(type(ZE + "common.zenkai.cosmetics.Cosmetics"), "auraTexture", String.class).invoke(null, aura);
                if (own != null) name = (String) own;
            } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
                failed(e);
            }
        }
        return new ResourceLocation("dragonminez", "textures/entity/races/aura/" + name + "_aura.png");
    }

    static Map<?, ?> entries() throws ReflectiveOperationException {
        return (Map<?, ?>) Reflect.method(type(ZE + "common.zenkai.cosmetics.WardrobeCatalog"), "entries").invoke(null);
    }

    /** Cosmetics of this kind known by ZenkaiExtra. */
    static List<?> cosmetics(int kind) throws ReflectiveOperationException {
        return (List<?>) Reflect.field(type(ZE + "common.zenkai.cosmetics.Cosmetics"), LISTS[kind]).get(null);
    }

    static int kind(String slot) {
        for (int i = 0; i < KINDS.length; i++) if (KINDS[i].equals(slot)) return i;
        return -1;
    }

    static Object answer() {
        try {
            return broken ? null : Reflect.method(type(CLIENT + "cosmetics.ClientCosmetics"), "ultima").invoke(null);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            failed(e);
            return null;
        }
    }

    // ------------------------------------------------------------------ requests

    /** Asks for the list of the cosmetics; it arrives a moment later. */
    static void ask() throws ReflectiveOperationException {
        Reflect.method(type(CLIENT + "cosmetics.ClientCosmetics"), "pedir").invoke(null);
    }

    /** Same message as a click in /skins. */
    static void skin(String id) throws ReflectiveOperationException {
        Object action = type(ZE + "common.zenkai.net.SkinActionC2S").getConstructor(String.class).newInstance(id);
        Reflect.method(type(ZE + "common.zenkai.net.ZenkaiNet"), "sendToServer", Object.class).invoke(null, action);
    }

    static void act(byte action, int kind, String id) throws ReflectiveOperationException {
        Reflect.method(type(CLIENT + "cosmetics.ClientCosmetics"), "acao", byte.class, byte.class, String.class)
                .invoke(null, action, (byte) kind, id);
    }

    /** Same sequence as the server's cosmetics screen. */
    static void choose3D(String style) throws ReflectiveOperationException {
        Class<?> manager = type(DMZ + "common.config.ConfigManager");
        Object config = Reflect.method(manager, "getUserConfig").invoke(null);
        if (config == null) return;
        Reflect.method(config.getClass(), "setAura3DPersonal", Boolean.class).invoke(config, style != null);
        if (style != null) Reflect.method(config.getClass(), "setAura3DStyle", String.class).invoke(config, style);
        Reflect.method(manager, "saveGeneralUserConfig").invoke(null);
        Reflect.method(type(DMZ + "client.render.effects.AuraModeState"), "pushLocalPreference").invoke(null);
    }
}

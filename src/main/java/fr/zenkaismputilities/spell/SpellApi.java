package fr.zenkaismputilities.spell;

import fr.zenkaismputilities.core.Reflect;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;

/**
 * The techniques of DragonMineZ, read by their names: the only class to look at when they change. When something is missing, the
 * constructor throws.
 */
final class SpellApi {
    static final int SLOTS = 8;
    private static final String DMZ = "com.dragonminez.common.stats.";
    private static final int STRIKE = 0xFF7A3C, OTHER = 0x45D6B8;

    private final Method status, created, techniques, equipped, unlocked, name, cooldowns, cooldown, color;
    private final Class<?> ki, strike;
    /** Slot being charged. Null: it cannot be read, a technique is then fired without waiting for the end of the previous one. */
    private Field charging;

    SpellApi() throws ReflectiveOperationException {
        Class<?> stats = Class.forName(DMZ + "StatsData"), data = Class.forName(DMZ + "techniques.TechniqueData");
        status = stats.getMethod("getStatus");
        created = status.getReturnType().getMethod("isHasCreatedCharacter");
        techniques = stats.getMethod("getTechniques");
        equipped = techniques.getReturnType().getMethod("getEquippedSlots");
        unlocked = techniques.getReturnType().getMethod("getUnlockedTechniques");
        name = data.getMethod("getName");
        cooldowns = stats.getMethod("getCooldowns");
        cooldown = cooldowns.getReturnType().getMethod("getCooldown", String.class);
        ki = Class.forName(DMZ + "techniques.KiAttackData");
        strike = Class.forName(DMZ + "techniques.StrikeAttackData");
        color = ki.getMethod("getColorExterior");
        try {
            charging = Reflect.field(Class.forName("com.dragonminez.client.events.ClientStatsEvents"), "activeChargeSlot");
        } catch (ReflectiveOperationException | LinkageError e) {
            charging = null;
        }
    }

    /** Sheet of the player, or null before their character is created. */
    private Object data(LocalPlayer player) throws ReflectiveOperationException {
        Object data = Reflect.stats(player);
        return data == null || !(boolean) created.invoke(status.invoke(data)) ? null : data;
    }

    /** The equipped techniques, or those of a preset. Empty slots and techniques the player does not own are left out. */
    List<Spell> read(LocalPlayer player, String[] preset) throws ReflectiveOperationException {
        List<Spell> list = new ArrayList<>();
        Object data = data(player);
        if (data == null) return list;
        Object mine = techniques.invoke(data);
        String[] ids = preset != null ? preset : (String[]) equipped.invoke(mine);
        Map<?, ?> known = (Map<?, ?>) unlocked.invoke(mine);
        for (int i = 0; i < ids.length && i < SLOTS; i++) {
            Object technique = ids[i] == null || ids[i].isEmpty() ? null : known.get(ids[i]);
            if (technique == null) continue;
            String raw = (String) name.invoke(technique);
            list.add(new Spell(i, ids[i], raw.contains(".") ? Component.translatable(raw).getString() : raw, tint(technique)));
        }
        wait(data, list);
        return list;
    }

    private int tint(Object technique) throws ReflectiveOperationException {
        if (ki.isInstance(technique)) return Spell.visible((int) color.invoke(technique));
        return strike.isInstance(technique) ? STRIKE : OTHER;
    }

    /** The slots of the DragonMineZ menu, "" for the empty ones; null when they have not arrived. */
    String[] slots(LocalPlayer player) throws ReflectiveOperationException {
        Object data = data(player);
        if (data == null) return null;
        String[] ids = ((String[]) equipped.invoke(techniques.invoke(data))).clone();
        for (int i = 0; i < ids.length; i++) if (ids[i] == null) ids[i] = "";
        return ids.length < SLOTS ? null : ids;
    }

    /** Reads the remaining times again. */
    void wait(LocalPlayer player, List<Spell> list) throws ReflectiveOperationException {
        Object data = data(player);
        if (data != null) wait(data, list);
    }

    private void wait(Object data, List<Spell> list) throws ReflectiveOperationException {
        Object all = cooldowns.invoke(data);
        long now = System.currentTimeMillis();
        for (Spell spell : list) spell.sync((int) cooldown.invoke(all, "TechniqueCooldown_" + spell.id), now);
    }

    /** True while a technique is charging. */
    boolean busy() {
        if (charging == null) return false;
        try {
            return charging.getInt(null) >= 0;
        } catch (ReflectiveOperationException e) {
            charging = null;
            return false;
        }
    }
}

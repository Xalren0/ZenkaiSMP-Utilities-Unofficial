package fr.zenkaismputilities.wardrobe;

import fr.zenkaismputilities.chat.ChatLogic;
import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.core.Reflect;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Catalogue of the armour, skins, halos, capes and auras, and what the player owns: the two lists of the server, asked for without opening
 * its pages.
 */
public final class WardrobeList {
    private WardrobeList() {}

    /** How long the answer to our request stays off the screen. */
    static final long PATIENCE = 4000;

    /** Something to preview. armor: feet, legs, chest, head. source: where to find it. */
    record Piece(String slot, String id, String title, String detail, String source, ItemStack icon, ResourceLocation image, int imageW,
            int imageH, ItemStack[] armor) {}

    /** A row of the answer to /skins. */
    private record Known(String id, String name, String icon, String type, String source, boolean owned, boolean hidden) {
        /** Number of the model written in the icon, "item#number"; 0: none. */
        int model() {
            try {
                return Integer.parseInt(icon.substring(icon.indexOf('#') + 1));
            } catch (NumberFormatException e) {
                return 0;
            }
        }
    }

    static final String ARMOR = "armor", WEAPON = PresetLogic.WEAPON;

    private static Map<String, Known> skins;
    private static UUID account;
    private static long quietUntil;
    private static boolean asking;
    /** Changes on each server answer: the screen then reads its lists again. */
    static int version;

    /** Weapon skin of this item, from the server list; empty: none, or list not received yet. */
    static String skinOf(ItemStack stack) {
        int model = Weapons.model(stack);
        if (model != 0 && skins != null) for (Known known : skins.values()) if (known.model() == model && !catalogued(known.id))
            return known.id;
        return "";
    }

    static String plain(String text) {
        return ChatLogic.plain(text);
    }

    private static ItemStack modelled(Item item, int model) {
        ItemStack stack = new ItemStack(item);
        if (model > 0) stack.getOrCreateTag().putInt("CustomModelData", model);
        return stack;
    }

    private static final String[] PARTS = {"boots", "leggings", "chestplate", "helmet"};

    private static int part(String name) {
        for (int i = 0; i < PARTS.length; i++) if (PARTS[i].equals(name)) return i;
        return -1;
    }

    private static Piece armor(String id, String title, String detail, String source, ItemStack[] pieces) {
        ItemStack icon = first(pieces);
        for (int i = 0; i < pieces.length; i++) if (pieces[i] == null) pieces[i] = ItemStack.EMPTY;
        return new Piece(ARMOR, id, title, detail, source, icon, null, 0, 0, pieces);
    }

    /** The piece that stands for the whole set: the chestplate, otherwise the helmet, the leggings, the boots. */
    private static ItemStack first(ItemStack[] pieces) {
        for (int i : new int[]{2, 3, 1, 0}) if (pieces[i] != null && !pieces[i].isEmpty()) return pieces[i];
        return ItemStack.EMPTY;
    }

    /** Everything that can be previewed, in display order. Read again when the screen opens and after a server answer. */
    static Map<String, List<Piece>> catalog() {
        Map<String, List<Piece>> all = new LinkedHashMap<>();
        for (String slot : new String[]{ARMOR, PresetLogic.HEAD, PresetLogic.BACK, PresetLogic.SHOULDER, PresetLogic.HALO,
                PresetLogic.CAPE, PresetLogic.AURA, WEAPON}) {
            all.put(slot, new ArrayList<>());
        }
        all.get(ARMOR).addAll(armors());
        try {
            accessories(all);
            cosmetics(all);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            WardrobeApi.failed(e);
        }
        if (skins != null) {
            for (Known known : skins.values()) {
                if (known.hidden && !known.owned || known.id.isEmpty() || catalogued(known.id)) continue;
                int hash = known.icon.indexOf('#');
                ResourceLocation item = ResourceLocation.tryParse(hash > 0 ? known.icon.substring(0, hash) : known.icon);
                Item found = item == null ? null : ForgeRegistries.ITEMS.getValue(item);
                if (found == null || found == Items.AIR) continue;
                all.get(WEAPON).add(new Piece(WEAPON, known.id, known.name, known.type, known.source,
                        modelled(found, known.model()), null, 0,
                        0, null));
            }
        }
        return all;
    }

    /** The item of this weapon skin, empty when the server has not shown its list yet. */
    static ItemStack weapon(String id) {
        if (!id.isEmpty()) for (Piece piece : catalog().getOrDefault(WEAPON, List.of())) if (piece.id().equals(id)) return piece.icon();
        return ItemStack.EMPTY;
    }

    private static boolean catalogued(String id) {
        try {
            return WardrobeApi.entries().containsKey(id);
        } catch (ReflectiveOperationException | LinkageError e) {
            return false;
        }
    }

    /** All the armour outfits, without those of /skins. */
    static List<Piece> armors() {
        List<Piece> all = new ArrayList<>();
        armors(all);
        return all;
    }

    /** The DragonMineZ armour, then our outfits. */
    private static void armors(List<Piece> to) {
        Map<String, ItemStack[]> sets = new LinkedHashMap<>();
        for (Map.Entry<ResourceKey<Item>, Item> e : ForgeRegistries.ITEMS.getEntries()) {
            ResourceLocation id = e.getKey().location();
            if (!(e.getValue() instanceof ArmorItem) || id.getNamespace().equals("minecraft")) continue;
            String[] piece = PresetLogic.piece(id.getPath());
            if (piece != null) sets.computeIfAbsent(id.getNamespace() + ":" + piece[0],
                    key -> new ItemStack[4])[part(piece[1])] = new ItemStack(e.getValue());
        }
        to.add(armor("champa", "Champa", L.t("Instead of Beerus"), "", Skins.champa()));
        sets.forEach((id, pieces) -> {
            ItemStack first = first(pieces);
            String text = plain(first.getHoverName().getString());
            // Outfit not translated by the server yet: its identifier, in plain text.
            if (text.startsWith("item.")) text = id.substring(id.indexOf(':') + 1).replace('_', ' ');
            PresetLogic.Name name = PresetLogic.name(text);
            to.add(armor(id, name.title(), name.detail(), Shops.source(id), pieces));
        });
    }

    /** All the armour outfits of /skins, even those the server does not show yet: same list for everyone. */
    static Map<String, ItemStack[]> skinSets() {
        Map<String, ItemStack[]> sets = new HashMap<>();
        Item[] bases = {Items.NETHERITE_BOOTS, Items.NETHERITE_LEGGINGS, Items.NETHERITE_CHESTPLATE, Items.NETHERITE_HELMET};
        try {
            for (Object entry : WardrobeApi.entries().values()) {
                int part = part((String) Reflect.get(entry, "type"));
                if (part < 0) continue;
                String id = (String) Reflect.get(entry, "id");
                ItemStack stack = modelled(bases[part], (int) Reflect.get(entry, "cmd"));
                stack.getOrCreateTag().putString("ZenkaiSkin", id);
                sets.computeIfAbsent("skin:" + id.substring(0, Math.max(0, id.lastIndexOf('_'))),
                        key -> new ItemStack[]{ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY})[part] = stack;
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            WardrobeApi.failed(e);
        }
        return sets;
    }

    private static void accessories(Map<String, List<Piece>> all) throws ReflectiveOperationException {
        Map<String, ItemStack[]> sets = new LinkedHashMap<>();
        Map<String, String> names = new HashMap<>(), sources = new HashMap<>();
        Item[] bases = {Items.NETHERITE_BOOTS, Items.NETHERITE_LEGGINGS, Items.NETHERITE_CHESTPLATE, Items.NETHERITE_HELMET};
        for (Object entry : WardrobeApi.entries().values()) {
            String id = (String) Reflect.get(entry, "id"), slot = (String) Reflect.get(entry, "type"),
                    name = (String) Reflect.get(entry, "name");
            int model = (int) Reflect.get(entry, "cmd");
            Known known = skins == null ? null : skins.get(id);
            // The server does not yet show those it hides in /skins.
            if (skins != null && (known == null || known.hidden && !known.owned)) continue;
            String source = known == null ? "" : known.source;
            int part = part(slot);
            if (part < 0) {
                List<Piece> list = all.get(slot);
                if (list != null) list.add(new Piece(slot, id, name, "", source, modelled(Items.PAPER, model), null, 0, 0, null));
                continue;
            }
            ItemStack stack = modelled(bases[part], model);
            stack.getOrCreateTag().putString("ZenkaiSkin", id);
            String set = "skin:" + id.substring(0, Math.max(0, id.lastIndexOf('_')));
            sets.computeIfAbsent(set, key -> new ItemStack[4])[part] = stack;
            if (part == 2 || !names.containsKey(set)) names.put(set, name);
            if (!source.isEmpty()) sources.putIfAbsent(set, source);
        }
        List<Piece> armors = all.get(ARMOR);
        int at = 0;
        for (Map.Entry<String, ItemStack[]> e : sets.entrySet()) {
            armors.add(at++, armor(e.getKey(), PresetLogic.name(names.get(e.getKey())).title(), "/skins",
                    sources.getOrDefault(e.getKey(), ""), e.getValue()));
        }
    }

    private static final String[] FOLDERS = {"halos/", "auras/", "capes/"};
    private static final int[][] SIZES = {{56, 46}, {23, 24}, {24, 24}};

    private static void cosmetics(Map<String, List<Piece>> all) throws ReflectiveOperationException {
        List<Piece> auras = all.get(PresetLogic.AURA);
        auras.add(aura("", L.t("Normal aura")));
        auras.add(aura("smooth", L.t("Smooth 3D aura")));
        auras.add(aura("sparking", L.t("Sparking 3D aura")));
        for (int kind = 0; kind < WardrobeApi.KINDS.length; kind++) {
            for (Object item : WardrobeApi.cosmetics(kind)) {
                String id = (String) Reflect.get(item, "id"), origin = (String) Reflect.get(item, "origin");
                // Without an origin: not announced by the server yet, its own page hides it too.
                if (origin.isEmpty() && !owned(WardrobeApi.KINDS[kind], id)) continue;
                all.get(WardrobeApi.KINDS[kind]).add(new Piece(WardrobeApi.KINDS[kind], id, (String) Reflect.get(item, "name"), "", origin,
                        ItemStack.EMPTY,
                        image(FOLDERS[kind] + id), SIZES[kind][0], SIZES[kind][1], null));
            }
        }
    }

    private static Piece aura(String style, String title) {
        return new Piece(PresetLogic.AURA, style.isEmpty() ? "" : PresetLogic.FREE_3D + style, title, L.t("Free"), "", ItemStack.EMPTY,
                image("auras/" + (style.isEmpty() ? "default" : style)), 23, 24, null);
    }

    private static ResourceLocation image(String path) {
        return new ResourceLocation("zenkaiextra", "textures/gui/cosmetics/" + path + ".png");
    }

    // ------------------------------------------------------------------ what the player owns

    /** Also false as long as the server has not answered. */
    public static boolean owned(String slot, String id) {
        if (id.isEmpty() || id.startsWith(PresetLogic.FREE_3D)) return true;
        int kind = WardrobeApi.kind(slot);
        if (kind < 0) {
            Known known = skins == null ? null : skins.get(id);
            return known != null && known.owned;
        }
        Object answer = WardrobeApi.answer();
        if (answer == null) return false;
        try {
            for (Object entry : (List<?>) Reflect.get(answer, "entries")) {
                if ((byte) Reflect.get(entry, "kind") == kind && id.equals(Reflect.get(entry, "id")))
                    return (boolean) Reflect.get(entry, "owned");
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            WardrobeApi.failed(e);
        }
        return false;
    }

    /** True when the list of this slot has arrived. */
    static boolean listed(String slot) {
        return WardrobeApi.kind(slot) >= 0 ? WardrobeApi.answer() != null : skins != null;
    }

    static String name(String slot, String id) {
        if (id.isEmpty()) return L.t("Nothing");
        for (Piece piece : catalog().getOrDefault(slot, List.of())) if (piece.id.equals(id)) return piece.title;
        return id;
    }

    /** Requests both lists, as the server screens do when they open. */
    public static void ask() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.getConnection() == null || WardrobeApi.broken()) return;
        if (!mc.player.getUUID().equals(account)) {
            account = mc.player.getUUID();
            skins = null;
        }
        // The server only announces allowed commands.
        if (mc.getConnection().getCommands().getRoot().getChild("skins") == null) return;
        try {
            WardrobeApi.ask();
            quiet();
            asking = true;
            mc.getConnection().sendCommand("skins");
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            WardrobeApi.failed(e);
        } finally {
            asking = false;
        }
    }

    /** Command written by the player: the server page must then open normally. */
    public static void sent(String command) {
        if (!asking && command.strip().equals("skins")) quietUntil = 0;
    }

    /** Answer to /skins. True when it answers our request: the server page does not open. */
    public static boolean received(Object message) {
        try {
            if (!(boolean) Reflect.get(message, "loading")) {
                Map<String, Known> all = new LinkedHashMap<>();
                Set<?> hidden = (Set<?>) Reflect.get(message, "hiddenFromCatalog");
                for (Object e : (List<?>) Reflect.get(message, "entries")) {
                    String id = (String) Reflect.get(e, "id");
                    all.put(id, new Known(id, plain((String) Reflect.get(e, "name")), (String) Reflect.get(e, "icon"),
                            plain((String) Reflect.get(e, "type")),
                            plain((String) Reflect.get(e, "source")), (boolean) Reflect.get(e, "owned"), hidden.contains(id)));
                }
                skins = all;
                version++;
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            WardrobeApi.failed(e);
            return false;
        }
        var screen = Minecraft.getInstance().screen;
        if (screen instanceof WardrobeScreen) return true;
        return System.currentTimeMillis() < quietUntil && (screen == null || !screen.getClass().getName().endsWith(".SkinsScreen"));
    }

    /** The next answer to /skins is ours: the page of the server does not open. */
    static void quiet() {
        quietUntil = System.currentTimeMillis() + PATIENCE;
    }

    /** Number of the model of a weapon skin; 0: unknown. */
    static int model(String id) {
        Known known = skins == null ? null : skins.get(id);
        return known == null ? 0 : known.model();
    }

    static int version() {
        return version;
    }

    /** What is owned or shown changed: the screen reads everything again. */
    static void changed() {
        version++;
    }
}

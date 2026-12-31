package fr.zenkaismputilities;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Garde-robe : catalogue des skins, halos, capes et auras de ZenkaiExtra, ce que le joueur a et porte, et application d'un préset.
 * Un préset ne part qu'après un clic, une touche ou une commande : une demande à la fois, la suivante après la réponse du serveur.
 */
public final class Wardrobe {
    private Wardrobe() {}

    private static final String ZE = "com.nonopichy.yggdrasilremake.", CLIENT = ZE + "client.zenkai.", DMZ = "com.dragonminez.";
    /** Le serveur ignore deux demandes à moins de 250 ms. */
    private static final long PACE = 300, PATIENCE = 4000;
    private static final byte ON = 1, OFF = 2;

    /** Une chose à essayer. armor : pieds, jambes, torse, tête. source : où la trouver. */
    record Piece(String slot, String id, String title, String detail, String source, ItemStack icon, ResourceLocation image, int imageW, int imageH,
                 ItemStack[] armor) {}

    /** Une ligne de la réponse à /skins. */
    private record Known(String id, String name, String icon, String type, String source, boolean owned, boolean hidden) {
        /** Numéro du modèle écrit dans l'icône, « objet#numéro » ; 0 : aucun. */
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
    private static boolean asking, broken;
    /** Change à chaque réponse du serveur : l'écran relit alors ses listes. */
    static int version;

    private static Map<String, String> wanted;
    private static String label = "", status = "";
    private static boolean good;
    private static final Set<String> skipped = new HashSet<>();
    private static final List<String> missing = new ArrayList<>(), refused = new ArrayList<>();
    private static PresetLogic.Step pending;
    private static long sentAt, startedAt;
    private static Object answerBefore;
    /** Le skin d'arme demandé n'a trouvé aucune arme à portée. */
    private static boolean unarmed;

    // ------------------------------------------------------------------ lecture de ZenkaiExtra

    private static Class<?> type(String name) throws ClassNotFoundException {
        return Class.forName(name);
    }

    private static void failed(Throwable e) {
        if (!broken) ZenkaiSMPUtilities.LOGGER.warn("Wardrobe of ZenkaiExtra not readable", e);
        broken = true;
    }

    /** Porté selon le serveur, qui l'annonce à tous. */
    private static String worn(String holder, String map, Player me) throws ReflectiveOperationException {
        Object id = ((Map<?, ?>) Reflect.field(type(holder), map).get(null)).get(me.getUUID());
        return id == null ? "" : (String) id;
    }

    /** Ce que le joueur porte maintenant, réglages de l'onglet compris. */
    static Map<String, String> worn() {
        Map<String, String> worn = new HashMap<>();
        Player me = Minecraft.getInstance().player;
        Settings s = Settings.get();
        worn.put(PresetLogic.CHAMPA, s.champaSkin ? "1" : "0");
        worn.put(PresetLogic.NO_MASK, s.doomNoMask ? "1" : "0");
        for (int i = 0; i < LookLogic.PARTS; i++) worn.put(LookLogic.slot(i), Skins.whole() ? "" : Looks.chosen(i));
        if (OutfitPack.ADDED != null) worn.put(OutfitPack.ADDED.key(), String.valueOf(OutfitPack.worn()));
        if (me == null) return worn;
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
        worn.put(WEAPON, skinOf(Weapons.mine(me)));
        return worn;
    }

    /** Skin d'arme de cet objet, d'après la liste du serveur ; vide : aucun, ou liste pas encore reçue. */
    private static String skinOf(ItemStack stack) {
        int model = Weapons.model(stack);
        if (model != 0 && skins != null) for (Known known : skins.values()) if (known.model() == model && !catalogued(known.id)) return known.id;
        return "";
    }

    /** Aura 3D gratuite choisie dans DragonMineZ, ou vide. */
    private static String free3D() throws ReflectiveOperationException {
        Class<?> state = type(DMZ + "client.render.effects.AuraModeState");
        return (boolean) Reflect.method(state, "localPreference").invoke(null)
                ? PresetLogic.FREE_3D + Reflect.method(state, "localStyle").invoke(null) : "";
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

    /** Modèle 3D d'une aura du serveur, ou vide si elle est dessinée à plat. */
    static String cosmetic3D(String aura) {
        if (aura.isEmpty() || broken) return "";
        try {
            Object model = Reflect.method(type(ZE + "common.zenkai.cosmetics.Cosmetics"), "aura3D", String.class).invoke(null, aura);
            return model == null ? "" : (String) model;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            failed(e);
            return "";
        }
    }

    /** Image des flammes d'une aura à plat. */
    static ResourceLocation flames(String aura) {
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

    private static String plain(String text) {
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
        ItemStack icon = ItemStack.EMPTY;
        for (int i : new int[]{2, 3, 1, 0}) {
            if (pieces[i] == null) pieces[i] = ItemStack.EMPTY;
            else if (icon.isEmpty()) icon = pieces[i];
        }
        return new Piece(ARMOR, id, title, detail, source, icon, null, 0, 0, pieces);
    }

    /** Tout ce qui peut être essayé, dans l'ordre d'affichage. Relu à l'ouverture de l'écran et après une réponse du serveur. */
    static Map<String, List<Piece>> catalog() {
        Map<String, List<Piece>> all = new LinkedHashMap<>();
        for (String slot : new String[]{ARMOR, PresetLogic.HEAD, PresetLogic.BACK, PresetLogic.SHOULDER, PresetLogic.HALO, PresetLogic.CAPE, PresetLogic.AURA, WEAPON}) {
            all.put(slot, new ArrayList<>());
        }
        all.get(ARMOR).addAll(armors());
        try {
            accessories(all);
            cosmetics(all);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            failed(e);
        }
        if (skins != null) {
            for (Known known : skins.values()) {
                if (known.hidden && !known.owned || known.id.isEmpty() || catalogued(known.id)) continue;
                int hash = known.icon.indexOf('#');
                ResourceLocation item = ResourceLocation.tryParse(hash > 0 ? known.icon.substring(0, hash) : known.icon);
                Item found = item == null ? null : ForgeRegistries.ITEMS.getValue(item);
                if (found == null || found == Items.AIR) continue;
                all.get(WEAPON).add(new Piece(WEAPON, known.id, known.name, known.type, known.source, modelled(found, known.model()), null, 0, 0, null));
            }
        }
        return all;
    }

    private static boolean catalogued(String id) {
        try {
            return entries().containsKey(id);
        } catch (ReflectiveOperationException | LinkageError e) {
            return false;
        }
    }

    private static Map<?, ?> entries() throws ReflectiveOperationException {
        return (Map<?, ?>) Reflect.method(type(ZE + "common.zenkai.cosmetics.WardrobeCatalog"), "entries").invoke(null);
    }

    /** Toutes les tenues d'armure, sans celles de /skins. */
    static List<Piece> armors() {
        List<Piece> all = new ArrayList<>();
        armors(all);
        return all;
    }

    /** Les armures de DragonMineZ, puis nos tenues. */
    private static void armors(List<Piece> to) {
        Map<String, ItemStack[]> sets = new LinkedHashMap<>();
        for (Map.Entry<net.minecraft.resources.ResourceKey<Item>, Item> e : ForgeRegistries.ITEMS.getEntries()) {
            ResourceLocation id = e.getKey().location();
            if (!(e.getValue() instanceof ArmorItem) || id.getNamespace().equals("minecraft")) continue;
            String[] piece = PresetLogic.piece(id.getPath());
            if (piece != null) sets.computeIfAbsent(id.getNamespace() + ":" + piece[0], key -> new ItemStack[4])[part(piece[1])] = new ItemStack(e.getValue());
        }
        to.add(armor("champa", "Champa", L.t("Instead of Beerus", "Au lieu de Beerus"), "", Skins.pieces(Skins.CHAMPA)));
        OutfitPack pack = OutfitPack.ADDED;
        if (pack != null) for (int i = 1; i <= pack.count(); i++) to.add(armor(pack.key() + i, pack.card(i), pack.section(), "", Skins.pieces(i)));
        sets.forEach((id, pieces) -> {
            ItemStack first = pieces[2] != null ? pieces[2] : pieces[3] != null ? pieces[3] : pieces[1] != null ? pieces[1] : pieces[0];
            String text = plain(first.getHoverName().getString());
            // Tenue pas encore traduite par le serveur : son identifiant, en clair.
            if (text.startsWith("item.")) text = id.substring(id.indexOf(':') + 1).replace('_', ' ');
            PresetLogic.Name name = PresetLogic.name(text);
            to.add(armor(id, name.title(), name.detail(), Shops.source(id), pieces));
        });
    }

    /** Toutes les tenues d'armure de /skins, même celles que le serveur ne montre pas encore : même liste chez tous. */
    static Map<String, ItemStack[]> skinSets() {
        Map<String, ItemStack[]> sets = new HashMap<>();
        Item[] bases = {Items.NETHERITE_BOOTS, Items.NETHERITE_LEGGINGS, Items.NETHERITE_CHESTPLATE, Items.NETHERITE_HELMET};
        try {
            for (Object entry : entries().values()) {
                int part = part((String) Reflect.get(entry, "type"));
                if (part < 0) continue;
                String id = (String) Reflect.get(entry, "id");
                ItemStack stack = modelled(bases[part], (int) Reflect.get(entry, "cmd"));
                stack.getOrCreateTag().putString("ZenkaiSkin", id);
                sets.computeIfAbsent("skin:" + id.substring(0, Math.max(0, id.lastIndexOf('_'))),
                        key -> new ItemStack[]{ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY})[part] = stack;
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            failed(e);
        }
        return sets;
    }

    private static void accessories(Map<String, List<Piece>> all) throws ReflectiveOperationException {
        Map<String, ItemStack[]> sets = new LinkedHashMap<>();
        Map<String, String> names = new HashMap<>(), sources = new HashMap<>();
        Item[] bases = {Items.NETHERITE_BOOTS, Items.NETHERITE_LEGGINGS, Items.NETHERITE_CHESTPLATE, Items.NETHERITE_HELMET};
        for (Object entry : entries().values()) {
            String id = (String) Reflect.get(entry, "id"), slot = (String) Reflect.get(entry, "type"), name = (String) Reflect.get(entry, "name");
            int model = (int) Reflect.get(entry, "cmd");
            Known known = skins == null ? null : skins.get(id);
            // Le serveur ne montre pas encore ceux qu'il cache dans /skins.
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
            armors.add(at++, armor(e.getKey(), PresetLogic.name(names.get(e.getKey())).title(), "/skins", sources.getOrDefault(e.getKey(), ""), e.getValue()));
        }
    }

    private static final String[] KINDS = {PresetLogic.HALO, PresetLogic.AURA, PresetLogic.CAPE}, LISTS = {"HALOS", "AURAS", "CAPES"},
            FOLDERS = {"halos/", "auras/", "capes/"};
    private static final int[][] SIZES = {{56, 46}, {23, 24}, {24, 24}};

    private static void cosmetics(Map<String, List<Piece>> all) throws ReflectiveOperationException {
        List<Piece> auras = all.get(PresetLogic.AURA);
        auras.add(aura("", L.t("Normal aura", "Aura normale")));
        auras.add(aura("smooth", L.t("Smooth 3D aura", "Aura 3D lisse")));
        auras.add(aura("sparking", L.t("Sparking 3D aura", "Aura 3D étincelante")));
        Class<?> cosmetics = type(ZE + "common.zenkai.cosmetics.Cosmetics");
        for (int kind = 0; kind < KINDS.length; kind++) {
            for (Object item : (List<?>) Reflect.field(cosmetics, LISTS[kind]).get(null)) {
                String id = (String) Reflect.get(item, "id"), origin = (String) Reflect.get(item, "origin");
                // Sans origine : pas encore annoncé par le serveur, sa propre page le cache aussi.
                if (origin.isEmpty() && !owned(KINDS[kind], id)) continue;
                all.get(KINDS[kind]).add(new Piece(KINDS[kind], id, (String) Reflect.get(item, "name"), "", origin, ItemStack.EMPTY,
                        image(FOLDERS[kind] + id), SIZES[kind][0], SIZES[kind][1], null));
            }
        }
    }

    private static Piece aura(String style, String title) {
        return new Piece(PresetLogic.AURA, style.isEmpty() ? "" : PresetLogic.FREE_3D + style, title, L.t("Free", "Gratuite"), "", ItemStack.EMPTY,
                image("auras/" + (style.isEmpty() ? "default" : style)), 23, 24, null);
    }

    private static ResourceLocation image(String path) {
        return new ResourceLocation("zenkaiextra", "textures/gui/cosmetics/" + path + ".png");
    }

    // ------------------------------------------------------------------ ce que le joueur a

    private static int kind(String slot) {
        for (int i = 0; i < KINDS.length; i++) if (KINDS[i].equals(slot)) return i;
        return -1;
    }

    private static Object answer() {
        try {
            return broken ? null : Reflect.method(type(CLIENT + "cosmetics.ClientCosmetics"), "ultima").invoke(null);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            failed(e);
            return null;
        }
    }

    /** Faux aussi tant que le serveur n'a pas répondu. */
    static boolean owned(String slot, String id) {
        if (id.isEmpty() || id.startsWith(PresetLogic.FREE_3D)) return true;
        int kind = kind(slot);
        if (kind < 0) {
            Known known = skins == null ? null : skins.get(id);
            return known != null && known.owned;
        }
        Object answer = answer();
        if (answer == null) return false;
        try {
            for (Object entry : (List<?>) Reflect.get(answer, "entries")) {
                if ((byte) Reflect.get(entry, "kind") == kind && id.equals(Reflect.get(entry, "id"))) return (boolean) Reflect.get(entry, "owned");
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            failed(e);
        }
        return false;
    }

    /** Vrai quand la liste de cet emplacement est arrivée. */
    static boolean listed(String slot) {
        return kind(slot) >= 0 ? answer() != null : skins != null;
    }

    static String name(String slot, String id) {
        if (id.isEmpty()) return L.t("Nothing", "Rien");
        for (Piece piece : catalog().getOrDefault(slot, List.of())) if (piece.id.equals(id)) return piece.title;
        return id;
    }

    /** Demande les deux listes, comme le font les écrans du serveur à leur ouverture. */
    static void ask() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.getConnection() == null || broken) return;
        if (!mc.player.getUUID().equals(account)) {
            account = mc.player.getUUID();
            skins = null;
        }
        // Le serveur n'annonce que les commandes permises.
        if (mc.getConnection().getCommands().getRoot().getChild("skins") == null) return;
        try {
            Reflect.method(type(CLIENT + "cosmetics.ClientCosmetics"), "pedir").invoke(null);
            quietUntil = System.currentTimeMillis() + PATIENCE;
            asking = true;
            mc.getConnection().sendCommand("skins");
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            failed(e);
        } finally {
            asking = false;
        }
    }

    /** Commande écrite par le joueur : la page du serveur doit alors s'ouvrir normalement. */
    public static void sent(String command) {
        if (!asking && command.strip().equals("skins")) quietUntil = 0;
    }

    /** Réponse à /skins. Vrai si elle répond à notre demande : la page du serveur ne s'ouvre pas. */
    public static boolean received(Object message) {
        try {
            if (!(boolean) Reflect.get(message, "loading")) {
                Map<String, Known> all = new LinkedHashMap<>();
                Set<?> hidden = (Set<?>) Reflect.get(message, "hiddenFromCatalog");
                for (Object e : (List<?>) Reflect.get(message, "entries")) {
                    String id = (String) Reflect.get(e, "id");
                    all.put(id, new Known(id, plain((String) Reflect.get(e, "name")), (String) Reflect.get(e, "icon"), plain((String) Reflect.get(e, "type")),
                            plain((String) Reflect.get(e, "source")), (boolean) Reflect.get(e, "owned"), hidden.contains(id)));
                }
                skins = all;
                version++;
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            failed(e);
            return false;
        }
        var screen = Minecraft.getInstance().screen;
        if (screen instanceof WardrobeScreen) return true;
        return System.currentTimeMillis() < quietUntil && (screen == null || !screen.getClass().getName().endsWith(".SkinsScreen"));
    }

    // ------------------------------------------------------------------ présets

    static List<Settings.SkinPreset> presets() {
        Player me = Minecraft.getInstance().player;
        return me == null ? new ArrayList<>() : Settings.get().skinPresets.computeIfAbsent(me.getUUID().toString(), key -> new ArrayList<>());
    }

    static List<String> names() {
        return presets().stream().map(preset -> preset.name).toList();
    }

    /** Depuis le chat ou la roue. */
    static void apply(String name) {
        List<Settings.SkinPreset> all = presets();
        int at = PresetLogic.find(names(), name);
        if (at < 0) say(L.t("No preset named %s", "Aucun préset nommé %s").formatted(PresetLogic.clean(name)), false);
        else apply(all.get(at));
    }

    static void next() {
        int at = PresetLogic.after(names(), Settings.get().lastPreset);
        if (at < 0) say(L.t("No preset yet: Menu > Skins", "Pas encore de préset : Menu > Skins"), false);
        else apply(presets().get(at));
    }

    static void apply(Settings.SkinPreset preset) {
        Settings s = Settings.get();
        s.lastPreset = preset.name;
        String champa = preset.slots.get(PresetLogic.CHAMPA), mask = preset.slots.get(PresetLogic.NO_MASK);
        if (champa != null) s.champaSkin = champa.equals("1");
        if (mask != null) s.doomNoMask = mask.equals("1");
        for (int i = 0; i < LookLogic.PARTS; i++) if (preset.slots.containsKey(LookLogic.slot(i))) Looks.choose(i, preset.slots.get(LookLogic.slot(i)));
        OutfitPack pack = OutfitPack.ADDED;
        if (pack != null && pack.allowed() && preset.slots.containsKey(pack.key())) pack.choose(OutfitPack.number(preset.slots.get(pack.key())));
        s.save();
        apply(preset.name, preset.slots);
    }

    /** Un changement déjà parti est d'abord fini : la suite se décide avec ce que le serveur aura répondu. */
    static void apply(String name, Map<String, String> slots) {
        wanted = new HashMap<>(slots);
        label = name;
        skipped.clear();
        missing.clear();
        refused.clear();
        Warm.watch();
        unarmed = false;
        startedAt = System.currentTimeMillis();
        boolean known = true;
        for (String slot : PresetLogic.WORN) {
            String id = slots.get(slot);
            if (id != null && !owned(slot, id)) known = false;
        }
        // Tout est déjà connu : rien à redemander, le changement part tout de suite.
        if (!known) {
            version++;
            fresh = version;
            ask();
        } else fresh = -1;
        say(L.t("Changing: %s", "Changement : %s").formatted(name), true);
    }

    /** Version des listes au moment de la demande ; -1 : rien à attendre. */
    private static int fresh = -1;

    static boolean busy() {
        return wanted != null;
    }

    static String status() {
        return status;
    }

    static boolean good() {
        return good;
    }

    static void forget() {
        status = "";
    }

    static void tick(Minecraft mc) {
        if (mc.player == null) {
            Weapons.forget();
            wanted = null;
            pending = null;
            return;
        }
        if (pending == null && wanted == null) return;
        long now = System.currentTimeMillis();
        Map<String, String> worn = worn();
        if (pending != null) {
            boolean done = pending.to().equals(worn.getOrDefault(pending.slot(), ""));
            String notice = done ? null : refusal();
            if (!done && notice == null && now - sentAt < PATIENCE) return;
            if (!done && wanted != null) {
                skipped.add(pending.slot());
                refused.add(notice != null && !notice.isEmpty() ? notice : name(pending.slot(), pending.to().isEmpty() ? pending.from() : pending.to()));
            }
            pending = null;
        }
        if (wanted == null || now - sentAt < PACE) return;
        if (fresh >= 0) {
            boolean skinsKnown = version != fresh, cosmeticsKnown = answer() != null;
            if ((!skinsKnown || !cosmeticsKnown) && now - startedAt < PATIENCE) return;
            fresh = -1;
            if (!skinsKnown && !cosmeticsKnown) {
                stop();
                say(L.t("The server did not answer. Try again.", "Le serveur n'a pas répondu. Réessaie."), false);
                return;
            }
        }
        PresetLogic.Step step = PresetLogic.next(wanted, worn, skipped);
        if (step == null) {
            finish();
            return;
        }
        if (!owned(step.slot(), step.to())) {
            skipped.add(step.slot());
            missing.add(name(step.slot(), step.to()));
            return;
        }
        if (step.slot().equals(WEAPON)) {
            Known known = skins.get(step.to().isEmpty() ? step.from() : step.to());
            Weapons.Ready ready = Weapons.ready(mc, known == null ? 0 : known.model());
            if (ready == Weapons.Ready.SOON) return;
            if (ready == Weapons.Ready.NO) {
                skipped.add(WEAPON);
                unarmed = true;
                return;
            }
        }
        try {
            send(step);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            failed(e);
            stop();
            say(L.t("Skins of the server not readable", "Skins du serveur illisibles"), false);
        }
    }

    static void stop() {
        Weapons.back();
        wanted = null;
        pending = null;
    }

    private static void finish() {
        Weapons.back();
        wanted = null;
        version++;
        if (!refused.isEmpty()) say(L.t("Refused by the server: %s", "Refusé par le serveur : %s").formatted(String.join(", ", refused)), false);
        else if (unarmed) say(L.t("Put that weapon in your hotbar, then try again", "Mets cette arme dans ta barre, puis réessaie"), false);
        else if (!missing.isEmpty()) say(L.t("Not yours yet: %s", "Pas encore à toi : %s").formatted(String.join(", ", missing)), false);
        else say(L.t("Done: %s", "C'est fait : %s").formatted(label), true);
    }

    /** Refus écrit par le serveur dans sa réponse, ou null. */
    private static String refusal() {
        Object answer = answer();
        if (answer == null || answer == answerBefore || kind(pending.slot()) < 0) return null;
        try {
            return (boolean) Reflect.get(answer, "noticeError") ? plain((String) Reflect.get(answer, "notice")) : null;
        } catch (ReflectiveOperationException e) {
            return null;
        }
    }

    private static void send(PresetLogic.Step step) throws ReflectiveOperationException {
        sentAt = System.currentTimeMillis();
        int kind = kind(step.slot());
        if (kind < 0) {
            // Une seule commande pour mettre et enlever : cliquer celui qu'on porte l'enlève. Pour une arme, c'est un nom vide.
            quietUntil = sentAt + PATIENCE;
            Object action = type(ZE + "common.zenkai.net.SkinActionC2S").getConstructor(String.class).newInstance(step.to().isEmpty() && !step.slot().equals(WEAPON) ? step.from() : step.to());
            Reflect.method(type(ZE + "common.zenkai.net.ZenkaiNet"), "sendToServer", Object.class).invoke(null, action);
            pending = step;
            return;
        }
        answerBefore = answer();
        String off = step.from();
        if (kind == 1) {
            // Les auras 3D gratuites sont un réglage de DragonMineZ : elles s'effacent devant une aura du serveur.
            boolean free = step.to().startsWith(PresetLogic.FREE_3D);
            choose3D(free ? step.to().substring(PresetLogic.FREE_3D.length()) : null);
            if (off.startsWith(PresetLogic.FREE_3D)) off = "";
            if (free || step.to().isEmpty()) {
                if (!off.isEmpty()) act(OFF, kind, off);
                pending = step;
                return;
            }
        }
        if (step.to().isEmpty()) act(OFF, kind, off);
        else act(ON, kind, step.to());
        pending = step;
    }

    private static void act(byte action, int kind, String id) throws ReflectiveOperationException {
        Reflect.method(type(CLIENT + "cosmetics.ClientCosmetics"), "acao", byte.class, byte.class, String.class).invoke(null, action, (byte) kind, id);
    }

    /** Même suite que l'écran des cosmétiques du serveur. */
    private static void choose3D(String style) throws ReflectiveOperationException {
        Class<?> manager = type(DMZ + "common.config.ConfigManager");
        Object config = Reflect.method(manager, "getUserConfig").invoke(null);
        if (config == null) return;
        Reflect.method(config.getClass(), "setAura3DPersonal", Boolean.class).invoke(config, style != null);
        if (style != null) Reflect.method(config.getClass(), "setAura3DStyle", String.class).invoke(config, style);
        Reflect.method(manager, "saveGeneralUserConfig").invoke(null);
        Reflect.method(type(DMZ + "client.render.effects.AuraModeState"), "pushLocalPreference").invoke(null);
    }

    private static void say(String text, boolean fine) {
        status = text;
        good = fine;
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen == null) mc.gui.setOverlayMessage((Component) Ui.text(text), false);
    }
}

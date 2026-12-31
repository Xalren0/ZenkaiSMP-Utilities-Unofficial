package fr.zenkaismputilities;

import com.google.gson.Gson;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ShulkerBoxMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Coffres choisis par le joueur, comptés dans l'atelier. Le serveur n'envoie le contenu d'un coffre qu'à son ouverture :
 * il est retenu à chaque fermeture, avec l'heure, dans un fichier par compte. Rien n'est ouvert ni pris tout seul.
 */
public final class ChestBook {
    private ChestBook() {}

    private static final int MAX = 200, INVENTORY = 36, CLICK_TICKS = 60;

    /** Un objet et ses données, sans quantité. */
    private record Key(Item item, CompoundTag tag) {
        static Key of(ItemStack stack) {
            return new Key(stack.getItem(), stack.getTag());
        }
    }

    /** Un coffre retenu. Noms courts : ce sont ceux du fichier. */
    static final class Chest {
        /** Dimension et bloc. */
        String d = "", b = "";
        int x, y, z;
        long t;
        Map<String, Integer> i = new LinkedHashMap<>();
        private transient Map<Key, Integer> items;

        String place() {
            return x + " " + y + " " + z;
        }

        int count(ItemStack stack) {
            return items.getOrDefault(Key.of(stack), 0);
        }

        /** Contenu, du plus nombreux au moins nombreux. */
        List<ItemStack> content() {
            List<ItemStack> list = new ArrayList<>();
            items.entrySet().stream().sorted(Map.Entry.<Key, Integer>comparingByValue().reversed()).forEach(e -> list.add(one(e.getKey())));
            return list;
        }
    }

    private static final class Saved {
        List<Chest> chests = new ArrayList<>();
    }

    /** Carte d'un matériau : have compte le joueur et ses coffres. */
    static final class Material extends SmeltEngine.Entry {
        private final String name;
        int own, kept;

        private Material(ItemStack stack) {
            super(stack, stack);
            name = stack.getHoverName().getString().toLowerCase(Locale.ROOT);
        }
    }

    /** Carte d'un coffre. */
    static final class Place extends SmeltEngine.Entry {
        final Chest chest;

        private Place(ItemStack stack, Chest chest) {
            super(stack, stack);
            this.chest = chest;
        }
    }

    private static final Gson GSON = new Gson();
    private static final List<Chest> CHESTS = new ArrayList<>();
    private static final Map<Key, Integer> TOTALS = new HashMap<>();
    private static String account;

    /** Vrai : l'onglet montre les coffres ; faux : les matériaux. */
    static boolean places;
    static String filter = "";
    private static Map<Key, Material> materials = new HashMap<>();
    private static List<SmeltEngine.Entry> cards = new ArrayList<>();

    /** Dernier bloc de rangement cliqué, puis celui dont l'écran est ouvert. */
    private static Chest clicked, shown;
    private static BlockPos otherHalf;
    private static int size;
    private static long clickTime;
    /** Le clic qui a ouvert le coffre affiché, pour pouvoir le rouvrir. */
    private static net.minecraft.world.phys.BlockHitResult hit, shownHit;
    private static AbstractContainerMenu menu;

    private static ItemStack one(Key key) {
        ItemStack stack = new ItemStack(key.item);
        if (key.tag != null) stack.setTag(key.tag.copy());
        return stack;
    }

    // ------------------------------------------------------------------ fichier

    private static Path file() {
        return Paths.get(System.getProperty("user.home"), "ZenkaiSMPUtilities", "chests-" + account + ".json");
    }

    private static void load() {
        String id = Minecraft.getInstance().getUser().getProfileId().toString();
        if (id.equals(account)) return;
        account = id;
        CHESTS.clear();
        try {
            Saved saved = GSON.fromJson(new String(Files.readAllBytes(file()), StandardCharsets.UTF_8), Saved.class);
            if (saved != null && saved.chests != null) for (Chest chest : saved.chests) {
                if (chest == null || chest.d == null || chest.b == null || chest.i == null || CHESTS.size() >= MAX) continue;
                read(chest);
                CHESTS.add(chest);
            }
        } catch (NoSuchFileException e) {
            // Aucun coffre pour l'instant.
        } catch (Exception e) {
            ZenkaiSMPUtilities.LOGGER.warn("Cannot read the chests", e);
            try {
                // Le fichier abîmé est gardé à part, jamais écrasé.
                Files.move(file(), file().resolveSibling("chests-" + account + ".damaged.json"), StandardCopyOption.REPLACE_EXISTING);
            } catch (Exception ignored) {
                ZenkaiSMPUtilities.LOGGER.warn("Cannot keep a copy of the damaged chest file");
            }
        }
        sum();
    }

    private static void read(Chest chest) {
        chest.items = new HashMap<>();
        chest.i.forEach((text, count) -> {
            if (count == null || count <= 0) return;
            try {
                ItemStack stack = ItemStack.of(TagParser.parseTag(text));
                if (!stack.isEmpty()) chest.items.merge(Key.of(stack), count, Integer::sum);
            } catch (CommandSyntaxException e) {
                ZenkaiSMPUtilities.LOGGER.warn("Unreadable item skipped in a chest");
            }
        });
    }

    private static void sum() {
        TOTALS.clear();
        for (Chest chest : CHESTS) chest.items.forEach((key, count) -> TOTALS.merge(key, count, Integer::sum));
    }

    private static void save() {
        sum();
        Saved saved = new Saved();
        saved.chests = CHESTS;
        Path target = file();
        String text = GSON.toJson(saved);
        // Settings.write passe par un fichier à côté : une coupure en pleine écriture ne perd pas la liste.
        Disk.later(target.toString(), () -> Settings.write(target, text));
    }

    // ------------------------------------------------------------------ atelier

    static List<Chest> chests() {
        load();
        return CHESTS;
    }

    static boolean any() {
        return !chests().isEmpty();
    }

    /** Quantité de cet objet dans tous les coffres choisis, au dernier passage. */
    static int count(ItemStack stack) {
        load();
        return TOTALS.getOrDefault(Key.of(stack), 0);
    }

    static List<SmeltEngine.Entry> cards() {
        return cards;
    }

    static void refresh() {
        load();
        List<SmeltEngine.Entry> fresh = new ArrayList<>();
        if (places) {
            for (Chest chest : CHESTS) {
                Place place = null;
                for (SmeltEngine.Entry known : cards) if (known instanceof Place p && p.chest == chest) place = p;
                if (place == null) {
                    ResourceLocation id = ResourceLocation.tryParse(chest.b);
                    Item item = id == null ? Items.AIR : BuiltInRegistries.ITEM.get(id);
                    place = new Place(new ItemStack(item == Items.AIR ? Items.CHEST : item), chest);
                }
                place.have = chest.items.values().stream().mapToInt(n -> n).sum();
                fresh.add(place);
            }
        } else {
            Map<Key, Material> next = new HashMap<>();
            LocalPlayer player = Minecraft.getInstance().player;
            for (int i = 0; player != null && i < INVENTORY; i++) {
                ItemStack stack = player.getInventory().getItem(i);
                if (!stack.isEmpty()) material(next, Key.of(stack)).own += stack.getCount();
            }
            TOTALS.forEach((key, count) -> material(next, key).kept = count);
            materials = next;
            String wanted = filter.trim().toLowerCase(Locale.ROOT);
            for (Material material : next.values()) {
                material.have = material.own + material.kept;
                if (material.name.contains(wanted)) fresh.add(material);
            }
            fresh.sort(Comparator.comparingInt((SmeltEngine.Entry e) -> -e.have).thenComparing(e -> ((Material) e).name));
        }
        cards = fresh;
    }

    /** La carte déjà connue est reprise : elle reste choisie quand les quantités changent. */
    private static Material material(Map<Key, Material> next, Key key) {
        return next.computeIfAbsent(key, k -> {
            Material known = materials.get(k);
            if (known == null) known = new Material(one(k));
            known.own = known.kept = 0;
            return known;
        });
    }

    static void forget(Chest chest) {
        CHESTS.remove(chest);
        save();
    }

    static String age(Chest chest) {
        long minutes = Math.max(0, System.currentTimeMillis() - chest.t) / 60_000;
        if (minutes < 1) return L.t("just now", "à l'instant");
        if (minutes < 60) return L.t("%s min ago", "il y a %s min").formatted(minutes);
        if (minutes < 48 * 60) return L.t("%s h ago", "il y a %s h").formatted(minutes / 60);
        return L.t("%s days ago", "il y a %s jours").formatted(minutes / (24 * 60));
    }

    // ------------------------------------------------------------------ coffre ouvert

    /** Retient quel bloc le joueur ouvre : l'écran du coffre ne dit pas où il est. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onClick(PlayerInteractEvent.RightClickBlock event) {
        Level level = event.getLevel();
        if (!level.isClientSide || event.getEntity() != Minecraft.getInstance().player) return;
        clicked = null;
        BlockPos pos = event.getPos();
        if (!(level.getBlockEntity(pos) instanceof Container container)) return;
        BlockState state = level.getBlockState(pos);
        size = container.getContainerSize();
        otherHalf = null;
        if (state.getBlock() instanceof ChestBlock && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
            // Un double coffre n'a qu'une entrée, quelle que soit la moitié cliquée.
            BlockPos other = pos.relative(ChestBlock.getConnectedDirection(state));
            size *= 2;
            otherHalf = pos.compareTo(other) < 0 ? other : pos;
            pos = pos.compareTo(other) < 0 ? pos : other;
        }
        clicked = new Chest();
        clicked.d = level.dimension().location().toString();
        clicked.b = BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
        clicked.x = pos.getX();
        clicked.y = pos.getY();
        clicked.z = pos.getZ();
        clickTime = level.getGameTime();
        hit = event.getHitVec();
    }

    private static Chest find(String dimension, int x, int y, int z) {
        for (Chest chest : chests()) if (chest.x == x && chest.y == y && chest.z == z && chest.d.equals(dimension)) return chest;
        return null;
    }

    /** Vrai si ce bloc est un coffre compté dans l'atelier. */
    static boolean counts(Level level, BlockPos pos) {
        return find(level.dimension().location().toString(), pos.getX(), pos.getY(), pos.getZ()) != null;
    }

    /** Vrai si ce menu est un coffre posé dans le monde, pas un menu du serveur. */
    static boolean real(AbstractContainerMenu open) {
        return open == menu && shown != null;
    }

    /** Coffre rouvert par le mod, hors de l'écran pour l'instant : c'est toujours le même. */
    static void reopened(AbstractContainerMenu open) {
        if (clicked == null) return;
        menu = open;
        shown = clicked;
        shownHit = hit;
        clicked = null;
    }

    static net.minecraft.world.phys.BlockHitResult hit() {
        return shownHit;
    }

    private static Chest known() {
        return shown == null ? null : find(shown.d, shown.x, shown.y, shown.z);
    }

    /** Coffre choisi par le joueur et ouvert en ce moment, ou null. */
    static String place() {
        Chest chest = known();
        return chest == null ? null : chest.d + " " + chest.place();
    }

    /** Bouton au-dessus du coffre, au même endroit que ceux de l'établi. */
    @SubscribeEvent
    public static void onInit(ScreenEvent.Init.Post event) {
        if (!(event.getScreen() instanceof AbstractContainerScreen<?> screen)) return;
        AbstractContainerMenu opened = screen.getMenu();
        if (!(opened instanceof ChestMenu) && !(opened instanceof ShulkerBoxMenu)) return;
        if (opened != menu) {
            // Les menus du serveur (/ah, vaults) sont aussi des coffres : il faut un clic tout juste fait, et la bonne taille.
            Level level = Minecraft.getInstance().level;
            boolean real = clicked != null && level != null && level.getGameTime() - clickTime <= CLICK_TICKS && opened.slots.size() - INVENTORY == size;
            menu = opened;
            shown = real ? clicked : null;
            shownHit = real ? hit : null;
            clicked = null;
        }
        if (shown == null || !Settings.get().chestButton) return;
        String on = L.t("Counted in the workshop", "Compté dans l'atelier"), off = L.t("Count in the workshop", "Compter dans l'atelier");
        int bw = Math.max(Ui.width(on), Ui.width(off)) + 26;
        event.addListener(new Market.Button((screen.width - bw) / 2, Math.max(2, screen.getGuiTop() - 20), bw, 16, () -> known() != null ? on : off, () -> {
            Chest chest = known();
            if (chest != null) forget(chest);
            else {
                CHESTS.add(shown);
                if (!record()) shown.items = new HashMap<>();
                save();
            }
        }).icon("minecraft:chest").lit(() -> known() != null).usable(() -> known() != null || chests().size() < MAX).tip(L.t(
                "The content of this chest joins the Chests tab of your workshop (/%s). It is read again each time you open it. Added by %s.",
                "Le contenu de ce coffre rejoint l'onglet Coffres de ton atelier (/%s). Il est relu à chaque fois que tu l'ouvres. Ajouté par %s.").formatted(ClientEvents.BLOCKS, ZenkaiSMPUtilities.NAME)));
    }

    /** Dernier état vu avant la fermeture. */
    @SubscribeEvent
    public static void onClose(ScreenEvent.Closing event) {
        if (!(event.getScreen() instanceof AbstractContainerScreen<?> screen) || screen.getMenu() != menu) return;
        if (known() != null && record()) save();
        menu = null;
        shown = null;
    }

    private static boolean record() {
        // 0 : le serveur n'a pas encore envoyé le contenu, le coffre n'est pas vide pour autant.
        if (menu.getStateId() == 0) return false;
        Chest chest = known();
        if (otherHalf != null) CHESTS.remove(find(chest.d, otherHalf.getX(), otherHalf.getY(), otherHalf.getZ()));
        chest.b = shown.b;
        chest.t = System.currentTimeMillis();
        chest.i = new LinkedHashMap<>();
        for (int i = 0; i < menu.slots.size() - INVENTORY; i++) {
            ItemStack stack = menu.getSlot(i).getItem();
            if (!stack.isEmpty()) chest.i.merge(stack.copyWithCount(1).save(new CompoundTag()).toString(), stack.getCount(), Integer::sum);
        }
        read(chest);
        return true;
    }
}

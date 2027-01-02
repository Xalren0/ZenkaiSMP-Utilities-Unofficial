package fr.zenkaismputilities.market;

import fr.zenkaismputilities.ZenkaiSMPUtilities;
import fr.zenkaismputilities.chat.ChatFilter;
import fr.zenkaismputilities.chat.ChatLogic;
import fr.zenkaismputilities.chat.ChatTime;
import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.mixin.ChatAccess;
import fr.zenkaismputilities.ui.Sfx;
import fr.zenkaismputilities.ui.Ui;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.GuiMessage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.lwjgl.glfw.GLFW;

/**
 * Sales announced in the chat: name colours, grouped repetitions, items to show or hide, and sound when a chosen price is reached. Only
 * reads and displays: nothing is sent to the server.
 */
public final class ListingBook {
    private ListingBook() {}

    /** An item the player can choose. name: with its colours. */
    record Entry(String name, String key, Component shown, ItemStack icon) {}

    /** Read in English, the language of the announcements, whatever the game's. Replaced all at once, when ready. */
    private record Game(MarketLogic.Names names, List<Entry> items, Map<String, ItemStack> icons, Map<String, Integer> usual,
                        Map<Item, String> keys) {}

    private static volatile Game game = new Game(new MarketLogic.Names(), List.of(), Map.of(), Map.of(), Map.of());
    /** Most listed items so far, with their number of announcements: the list is useful from the first opening. */
    private static final ResourceLocation USUAL = new ResourceLocation(ZenkaiSMPUtilities.ID, "listings.tsv");

    public static final int MAX_SEEN = 300;
    private static final MarketLogic.Repeats REPEATS = new MarketLogic.Repeats();
    /** Displayed lines of each recent announcement, to change its counter in place. */
    private static final Map<Component, List<GuiMessage.Line>> LINES = new IdentityHashMap<>();

    /** The game texts were loaded or changed. Off the game thread: there are several thousand lines. */
    public static void reload(ResourceManager manager) {
        List<String> learned = List.copyOf(Settings.get().market.itemColors);
        Util.backgroundExecutor().execute(() -> {
            try {
                Game fresh = read(manager);
                learned.forEach(fresh.names()::tint);
                game = fresh;
            } catch (RuntimeException e) {
                ZenkaiSMPUtilities.LOGGER.warn("Item names unreadable, listings keep their raw names", e);
            }
        });
    }

    private static Game read(ResourceManager manager) {
        Map<String, String> texts = new HashMap<>();
        for (String space : manager.getNamespaces()) {
            for (Resource file : manager.getResourceStack(new ResourceLocation(space, "lang/en_us.json"))) {
                try (InputStream in = file.open()) {
                    Language.loadFromJson(in, texts::put);
                } catch (IOException | RuntimeException e) {
                    ZenkaiSMPUtilities.LOGGER.debug("Unreadable language file of {}", space, e);
                }
            }
        }
        MarketLogic.Names names = new MarketLogic.Names();
        Map<String, ItemStack> icons = new HashMap<>();
        List<Entry> items = new ArrayList<>();
        Map<Item, String> keys = new IdentityHashMap<>();
        for (Item item : BuiltInRegistries.ITEM) {
            String name = texts.get(item.getDescriptionId());
            if (name == null || name.isBlank()) continue;
            names.add(name);
            String key = MarketLogic.key(name);
            keys.put(item, key);
            ItemStack stack = item.getDefaultInstance();
            if (stack.isEmpty() || icons.putIfAbsent(key, stack) != null) continue;
            // A rare item keeps the colour of its rarity, as in the inventory.
            ChatFormatting rarity = stack.getRarity().color;
            if (rarity != ChatFormatting.WHITE) names.tint(rarity + name);
            items.add(new Entry(name, key, Ui.text(name), stack));
        }
        items.sort(Comparator.comparing(Entry::key));
        return new Game(names, List.copyOf(items), icons, usual(manager), keys);
    }

    /** Name of a stack as the announcements write it: in English, whatever the language of the game. Empty when unknown. */
    static String key(ItemStack stack) {
        if (stack.isEmpty()) return "";
        if (stack.hasCustomHoverName()) return MarketLogic.key(MarketLogic.listed(stack.getHoverName().getString(), game.names()));
        // The name follows the content (a potion, a key of a dungeon): the one shown is more precise than the one of the item.
        boolean own = !stack.getDescriptionId().equals(stack.getItem().getDescriptionId());
        return own ? MarketLogic.key(stack.getHoverName().getString()) : game.keys().getOrDefault(stack.getItem(), "");
    }

    /**
     * A menu closes: the items it showed give their real colours (SPIN TICKET, CLAIM BLOCKS...), which the announcements do not write.
     * Remembered from one session to the next.
     */
    @SubscribeEvent
    public static void onClose(ScreenEvent.Closing event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        for (Slot slot : mc.player.containerMenu.slots) look(slot.getItem());
        for (MarketItems.Offer offer : MarketItems.shown(event.getScreen())) {
            look(offer.stack());
            PriceBook.seen(key(offer.stack()), offer.seller(), MarketLogic.unit(offer.price(), offer.stack().getCount()));
        }
    }

    private static void look(ItemStack stack) {
        if (stack.isEmpty() || !Settings.get().market.listingColors) return;
        StringBuilder out = new StringBuilder();
        boolean[] colored = {false};
        stack.getHoverName().visit((style, part) -> {
            ChatFormatting color = style.getColor() == null ? null : ChatFormatting.getByName(style.getColor().serialize());
            if (color != null) out.append(color);
            if (style.isBold()) out.append(ChatFormatting.BOLD);
            colored[0] |= color != null && color != ChatFormatting.WHITE || part.indexOf('\u00a7') >= 0;
            out.append(part);
            return Optional.empty();
        }, Style.EMPTY);
        String name = out.toString();
        if (!colored[0] || name.length() > MarketLogic.MAX_NAME || !game.names().tint(name)) return;
        List<String> known = Settings.get().market.itemColors;
        known.add(name);
        if (known.size() > MAX_SEEN) known.remove(0);
    }

    private static Map<String, Integer> usual(ResourceManager manager) {
        Map<String, Integer> usual = new HashMap<>();
        try (BufferedReader in = manager.openAsReader(USUAL)) {
            for (String line = in.readLine(); line != null; line = in.readLine()) {
                int tab = line.indexOf('\t');
                if (tab > 0) usual.put(line.substring(tab + 1), Integer.parseInt(line.substring(0, tab)));
            }
        } catch (IOException | NumberFormatException e) {
            ZenkaiSMPUtilities.LOGGER.warn("Unreadable list of usual listings", e);
        }
        return usual;
    }

    /** The server only gives the name: the picture comes from the game item with this name, or with the end of it ("Dungeon Key"). */
    private static ItemStack icon(String key) {
        Map<String, ItemStack> icons = game.icons();
        for (int at = 0; at >= 0; at = key.indexOf(' ', at) + 1) {
            ItemStack icon = icons.get(key.substring(at));
            if (icon != null) return icon;
            if (key.indexOf(' ', at) < 0) break;
        }
        if (key.startsWith("orb:")) return Ui.icon("minecraft:heart_of_the_sea");
        return Ui.icon(key.endsWith(" key") ? "minecraft:tripwire_hook" : "minecraft:name_tag");
    }

    static Entry entry(String name) {
        String key = MarketLogic.key(name);
        boolean any = key.startsWith(MarketLogic.ANY);

        return new Entry(name, key, Ui.text(any ? L.t("All with %s").formatted(name.substring(1))
                : MarketLogic.paint(name, game.names())),
                any ? Ui.icon("minecraft:spyglass") : icon(key));
    }

    /** Announced items, from the most to the least often listed, then the other items of the game. */
    static List<Entry> all() {
        Map<String, Integer> times = new HashMap<>();
        Map<String, String> names = new HashMap<>();
        for (Map<String, Integer> source : List.of(game.usual(), Settings.get().market.listingCounts)) {
            source.forEach((name, count) -> {
                String key = MarketLogic.key(name);
                times.merge(key, count, Integer::sum);
                names.putIfAbsent(key, name);
            });
        }
        List<Entry> list = new ArrayList<>();
        names.values().forEach(name -> list.add(entry(name)));
        list.sort(Comparator.<Entry>comparingInt(entry -> -times.get(entry.key())).thenComparing(Entry::key));
        for (Entry entry : game.items()) {
            // "Dungeon Key": the server always names the dungeon, this name alone would catch nothing.
            if (!times.containsKey(entry.key()) && times.keySet().stream().noneMatch(name -> MarketLogic.vague(entry.key(), name)))
                list.add(entry);
        }
        return list;
    }

    private static void learn(String name, Settings s) {
        String key = MarketLogic.key(name);
        // A rude name has no place in the lists.
        if (key.isEmpty() || name.length() > MarketLogic.MAX_NAME || !ChatLogic.censor(key).equals(key)) return;
        Map<String, Integer> counts = s.market.listingCounts;
        if (counts.merge(name, 1, Integer::sum) > 1 || counts.size() <= MAX_SEEN) return;
        // Full list: the least sold item gives its place to the new one.
        counts.entrySet().stream().filter(seen -> !seen.getKey().equals(name)).min(Map.Entry.comparingByValue())
                .ifPresent(least -> counts.remove(least.getKey()));
    }

    private static boolean wanted(MarketLogic.Listing listing, String name, Settings s) {
        if (!s.market.listingAlert || ChatFilter.isSelf(listing.seller())) return false;
        for (MarketSettings.PriceAlert alert : s.market.priceAlerts) {
            if (listing.unit() <= alert.price && MarketLogic.matches(alert.item, name)) return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ chat

    /**
     * Received line, when it is a sale announcement. hidden: the player no longer wants to see these announcements; an alert still goes
     * through, otherwise the sound would have no explanation. Returns true when the line must not be added to the chat.
     */
    public static boolean receive(ClientChatReceivedEvent event, MarketLogic.Listing listing, boolean hidden) {
        Settings s = Settings.get();
        String name = MarketLogic.paint(listing.item(), game.names());
        String item = MarketLogic.listed(name, game.names());
        learn(item, s);
        String key = MarketLogic.key(item);
        int cut = PriceBook.bargain(key, listing.seller(), listing.unit());
        PriceBook.seen(key, listing.seller(), listing.unit());
        long now = System.currentTimeMillis();
        MarketLogic.Repeat repeat = REPEATS.add(listing, item, now);
        boolean wanted = wanted(listing, item, s);
        if (wanted && listing.unit() < repeat.rung) {
            repeat.rung = listing.unit();
            ring();
        }
        if (!wanted && (hidden || !MarketLogic.shown(s.market.listingMode, s.market.listingItems, item))) return true;
        Component line = event.getMessage();
        if (s.market.listingColors && !name.equals(listing.item())) line = ChatFilter.replace(line, listing.from(), listing.to(), name);
        if (s.chat.chatFilter) line = ChatFilter.censor(line);
        if (cut > 0) line = PriceBook.mark(line, cut);
        if (s.market.listingRepeats && repeat.line != null && update(repeat, line)) return true;
        LINES.keySet().removeIf(shown -> !REPEATS.shows(shown));
        repeat.shown(line, now);
        LINES.put(line, List.of());
        event.setMessage(line);
        return false;
    }

    private static void ring() {
        Sfx.play(Sfx.Slot.MARKET);
        Minecraft mc = Minecraft.getInstance();
        // Game in the background: its icon flashes in the taskbar.
        if (!mc.isWindowActive()) GLFW.glfwRequestWindowAttention(mc.getWindow().getWindow());
    }

    /** The chat has just displayed this message, new or put back: its lines are at the start of the list. */
    public static void added(Component message, List<GuiMessage.Line> lines) {
        if (LINES.isEmpty() || !LINES.containsKey(message)) return;
        int size = 1;
        while (size < lines.size() && !lines.get(size).endOfEntry()) size++;
        LINES.put(message, List.copyOf(lines.subList(0, Math.min(size, lines.size()))));
    }

    /** Replaces the announcement already displayed with the last one, with its counter. False when it is no longer in the chat. */
    private static boolean update(MarketLogic.Repeat repeat, Component line) {
        ChatComponent chat = Minecraft.getInstance().gui.getChat();
        List<GuiMessage> messages = ((ChatAccess) chat).zenkaismp$messages();
        int at = 0;
        while (at < messages.size() && messages.get(at).content() != repeat.line) at++;
        if (at == messages.size()) return false;
        repeat.times++;
        Component counted = ChatFilter.count(line, repeat.times);
        ChatTime.stamp(counted);
        GuiMessage old = messages.get(at);
        messages.set(at, new GuiMessage(old.addedTime(), counted, old.signature(), old.tag()));
        List<GuiMessage.Line> shown = LINES.remove(repeat.line);
        repeat.line = counted;
        LINES.put(counted, shown == null || shown.isEmpty() ? List.of() : swap(chat, shown, counted));
        return true;
    }

    /** Only redoes the lines of this announcement: splitting the whole chat again on each repetition would take too long. */
    private static List<GuiMessage.Line> swap(ChatComponent chat, List<GuiMessage.Line> shown, Component message) {
        List<GuiMessage.Line> lines = ((ChatAccess) chat).zenkaismp$lines();
        GuiMessage.Line first = shown.get(0);
        int at = 0;
        while (at < lines.size() && lines.get(at) != first) at++;
        // Too old, or in another tab: it is no longer displayed.
        if (at + shown.size() > lines.size()) return List.of();
        int room = Mth.floor(chat.getWidth() / chat.getScale());
        if (first.tag() != null && first.tag().icon() != null) room -= first.tag().icon().width + 6;
        List<FormattedCharSequence> parts = Ui.chatLines(message, room);
        List<GuiMessage.Line> fresh = new ArrayList<>();
        for (int i = parts.size() - 1; i >= 0; i--)
            fresh.add(new GuiMessage.Line(first.addedTime(), parts.get(i), first.tag(), i == parts.size() - 1));
        lines.subList(at, at + shown.size()).clear();
        lines.addAll(at, fresh);
        return fresh;
    }
}

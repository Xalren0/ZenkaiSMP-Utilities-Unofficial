package fr.zenkaismputilities;

import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.GuiMessage;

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

import fr.zenkaismputilities.mixin.ChatAccess;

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

/**
 * Mises en vente annoncées dans le chat : couleurs du nom, répétitions regroupées, objets à montrer ou à cacher, et son
 * quand un prix choisi est atteint. Ne fait que lire et afficher : rien n'est envoyé au serveur.
 */
public final class ListingBook {
    private ListingBook() {}

    /** Un objet que le joueur peut choisir. name : avec ses couleurs. */
    record Entry(String name, String key, Component shown, ItemStack icon) {}

    /** Lus en anglais, la langue des annonces, quelle que soit celle du jeu. Remplacés d'un coup, une fois prêts. */
    private record Game(MarketLogic.Names names, List<Entry> items, Map<String, ItemStack> icons, Map<String, Integer> usual) {}

    private static volatile Game game = new Game(new MarketLogic.Names(), List.of(), Map.of(), Map.of());
    /** Objets les plus mis en vente jusqu'ici, avec leur nombre d'annonces : la liste est utile dès la première ouverture. */
    private static final ResourceLocation USUAL = new ResourceLocation(ZenkaiSMPUtilities.ID, "listings.tsv");

    static final int MAX_SEEN = 300;
    private static final MarketLogic.Repeats REPEATS = new MarketLogic.Repeats();
    /** Lignes affichées de chaque annonce récente, pour changer son compteur sur place. */
    private static final Map<Component, List<GuiMessage.Line>> LINES = new IdentityHashMap<>();

    /** Les textes du jeu ont été chargés ou ont changé. Hors du fil du jeu : il y a plusieurs milliers de lignes. */
    static void reload(ResourceManager manager) {
        List<String> learned = List.copyOf(Settings.get().itemColors);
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
        for (Item item : BuiltInRegistries.ITEM) {
            String name = texts.get(item.getDescriptionId());
            if (name == null || name.isBlank()) continue;
            names.add(name);
            String key = MarketLogic.key(name);
            ItemStack stack = item.getDefaultInstance();
            if (stack.isEmpty() || icons.putIfAbsent(key, stack) != null) continue;
// Un objet rare garde la couleur de sa rareté, comme dans l'inventaire.
ChatFormatting rarity = stack.getRarity().color;
if (rarity != ChatFormatting.WHITE) names.tint(rarity + name);
items.add(new Entry(name, key, Ui.text(name), stack));
        }
        items.sort(Comparator.comparing(Entry::key));
        return new Game(names, List.copyOf(items), icons, usual(manager));
    }

/**
 * Un menu se ferme : les objets qu'il montrait donnent leurs vraies couleurs (SPIN TICKET, CLAIM BLOCKS...), que les annonces
 * n'écrivent pas. Retenues d'une session à l'autre.
 */
@SubscribeEvent
public static void onClose(ScreenEvent.Closing event) {
    Minecraft mc = Minecraft.getInstance();
    if (!Settings.get().listingColors || mc.player == null) return;
    for (Slot slot : mc.player.containerMenu.slots) look(slot.getItem());
    for (ItemStack stack : MarketItems.shown(event.getScreen())) look(stack);
}

private static void look(ItemStack stack) {
    if (stack.isEmpty()) return;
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
    List<String> known = Settings.get().itemColors;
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

    /** Le serveur ne dit que le nom : l'image vient de l'objet du jeu qui porte ce nom, ou la fin de ce nom (« Dungeon Key »). */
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

        return new Entry(name, key, Ui.text(any ? L.t("All with %s", "Tous avec %s").formatted(name.substring(1))
                : MarketLogic.paint(name, game.names())),
                any ? Ui.icon("minecraft:spyglass") : icon(key));
    }

    /** Les objets annoncés, du plus souvent mis en vente au moins souvent, puis les autres objets du jeu. */
    static List<Entry> all() {
        Map<String, Integer> times = new HashMap<>();
        Map<String, String> names = new HashMap<>();
        for (Map<String, Integer> source : List.of(game.usual(), Settings.get().listingCounts)) {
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
            // « Dungeon Key » : le serveur annonce toujours le donjon, ce nom seul n'attraperait rien.
            if (!times.containsKey(entry.key()) && times.keySet().stream().noneMatch(name -> MarketLogic.vague(entry.key(), name))) list.add(entry);
        }
        return list;
    }

    private static void learn(String name, Settings s) {
        String key = MarketLogic.key(name);
        // Un nom grossier n'a rien à faire dans les listes.
        if (key.isEmpty() || name.length() > MarketLogic.MAX_NAME || !ChatLogic.censor(key).equals(key)) return;
        Map<String, Integer> counts = s.listingCounts;
        if (counts.merge(name, 1, Integer::sum) > 1 || counts.size() <= MAX_SEEN) return;
        // Liste pleine : le moins vendu laisse sa place au nouveau.
        counts.entrySet().stream().filter(seen -> !seen.getKey().equals(name)).min(Map.Entry.comparingByValue())
                .ifPresent(least -> counts.remove(least.getKey()));
    }

    private static boolean wanted(MarketLogic.Listing listing, String name, Settings s) {
        if (!s.listingAlert || ChatFilter.isSelf(listing.seller())) return false;
        for (Settings.PriceAlert alert : s.priceAlerts) {
            if (listing.unit() <= alert.price && MarketLogic.matches(alert.item, name)) return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ chat

    /**
     * Ligne reçue, si c'est une mise en vente. hidden : le joueur ne veut plus voir ces annonces ; une alerte passe quand même,
     * sinon le son n'aurait pas d'explication. Rend vrai si la ligne ne doit pas s'ajouter au chat.
     */
    static boolean receive(ClientChatReceivedEvent event, MarketLogic.Listing listing, boolean hidden) {
        Settings s = Settings.get();
        String name = MarketLogic.paint(listing.item(), game.names());
        String item = MarketLogic.listed(name, game.names());
        learn(item, s);
        long now = System.currentTimeMillis();
        MarketLogic.Repeat repeat = REPEATS.add(listing, item, now);
        boolean wanted = wanted(listing, item, s);
        if (wanted && listing.unit() < repeat.rung) {
            repeat.rung = listing.unit();
            ring();
        }
        if (!wanted && (hidden || !MarketLogic.shown(s.listingMode, s.listingItems, item))) return true;
        Component line = event.getMessage();
        if (s.listingColors && !name.equals(listing.item())) line = ChatFilter.replace(line, listing.from(), listing.to(), name);
        if (s.chatFilter) line = ChatFilter.censor(line);
        if (s.listingRepeats && repeat.line != null && update(repeat, line)) return true;
        LINES.keySet().removeIf(shown -> !REPEATS.shows(shown));
        repeat.shown(line, now);
        LINES.put(line, List.of());
        event.setMessage(line);
        return false;
    }

    private static void ring() {
        Sfx.play(Sfx.Slot.MARKET);
        Minecraft mc = Minecraft.getInstance();
        // Jeu en arrière-plan : son icône clignote dans la barre des tâches.
        if (!mc.isWindowActive()) GLFW.glfwRequestWindowAttention(mc.getWindow().getWindow());
    }

    /** Le chat vient d'afficher ce message, nouveau ou remis en place : ses lignes sont au début de la liste. */
    public static void added(Component message, List<GuiMessage.Line> lines) {
        if (LINES.isEmpty() || !LINES.containsKey(message)) return;
        int size = 1;
        while (size < lines.size() && !lines.get(size).endOfEntry()) size++;
        LINES.put(message, List.copyOf(lines.subList(0, Math.min(size, lines.size()))));
    }

    /** Remplace l'annonce déjà affichée par la dernière, avec son compteur. Faux si elle n'est plus dans le chat. */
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

    /** Refait seulement les lignes de cette annonce : tout le chat serait trop long à recouper à chaque répétition. */
    private static List<GuiMessage.Line> swap(ChatComponent chat, List<GuiMessage.Line> shown, Component message) {
        List<GuiMessage.Line> lines = ((ChatAccess) chat).zenkaismp$lines();
        GuiMessage.Line first = shown.get(0);
        int at = 0;
        while (at < lines.size() && lines.get(at) != first) at++;
        // Trop ancienne, ou dans un autre onglet : elle n'est plus affichée.
        if (at + shown.size() > lines.size()) return List.of();
        int room = Mth.floor(chat.getWidth() / chat.getScale());
        if (first.tag() != null && first.tag().icon() != null) room -= first.tag().icon().width + 6;
        List<FormattedCharSequence> parts = Ui.chatLines(message, room);
        List<GuiMessage.Line> fresh = new ArrayList<>();
        for (int i = parts.size() - 1; i >= 0; i--) fresh.add(new GuiMessage.Line(first.addedTime(), parts.get(i), first.tag(), i == parts.size() - 1));
        lines.subList(at, at + shown.size()).clear();
        lines.addAll(at, fresh);
        return fresh;
    }
}

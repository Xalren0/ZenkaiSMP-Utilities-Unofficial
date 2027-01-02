package fr.zenkaismputilities.market;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import fr.zenkaismputilities.ZenkaiSMPUtilities;
import fr.zenkaismputilities.chat.ChatFilter;
import fr.zenkaismputilities.core.Disk;
import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.ui.Ui;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * Usual price of the items, learned from the listings of the chat and from the pages of /ah the player opens. Kept on this PC, asks
 * nothing from the server, and never sets a price by itself.
 */
public final class PriceBook {
    private PriceBook() {}

    private static final int MAX_ITEMS = 800;
    private static final Gson GSON = new Gson();
    private static Map<String, List<PriceLogic.Seen>> prices;
    private static boolean changed;
    private static int ticks;

    private static Path file() {
        return Minecraft.getInstance().gameDirectory.toPath().resolve("ZenkaiSMPUtilities").resolve("prices.json");
    }

    private static int today() {
        return (int) LocalDate.now().toEpochDay();
    }

    private static Map<String, List<PriceLogic.Seen>> prices() {
        if (prices != null) return prices;
        prices = new HashMap<>();
        Map<String, List<PriceLogic.Seen>> read = Disk.read(file(), text -> GSON.fromJson(text, new TypeToken<>() {}));
        if (read == null) return prices;
        int today = today();
        read.forEach((key, list) -> {
            if (key == null || list == null) return;
            PriceLogic.clean(list, today);
            if (!list.isEmpty()) prices.put(key, new ArrayList<>(list));
        });
        return prices;
    }

    /** A listing seen in the chat or in /ah. Its price counts for the next ones, whoever sells. */
    static void seen(String key, String seller, long unit) {
        if (key.isEmpty() || key.endsWith("\u2026") || unit == Long.MAX_VALUE) return;
        Map<String, List<PriceLogic.Seen>> all = prices();
        List<PriceLogic.Seen> list = all.computeIfAbsent(key, k -> new ArrayList<>());
        changed |= PriceLogic.add(list, unit, seller.toLowerCase(Locale.ROOT).hashCode(), today());
        if (all.size() > MAX_ITEMS) forgetOldest(all, key);
    }

    private static void forgetOldest(Map<String, List<PriceLogic.Seen>> all, String except) {
        String oldest = null;
        int day = Integer.MAX_VALUE;
        for (Map.Entry<String, List<PriceLogic.Seen>> entry : all.entrySet()) {
            List<PriceLogic.Seen> list = entry.getValue();
            int last = list.isEmpty() ? 0 : list.get(list.size() - 1).day;
            if (last >= day || entry.getKey().equals(except)) continue;
            day = last;
            oldest = entry.getKey();
        }
        all.remove(oldest);
    }

    static PriceLogic.Usual usual(String key) {
        List<PriceLogic.Seen> list = prices().get(key);
        return list == null ? null : PriceLogic.usual(list, today());
    }

    /** Discount of a listing against the usual price, 0 when there is nothing to say. Asked before the listing itself is counted. */
    static int bargain(String key, String seller, long unit) {
        return Settings.get().market.priceBargains && !ChatFilter.isSelf(seller) ? PriceLogic.bargain(usual(key), unit) : 0;
    }

    /** The same line, with the discount at its end. */
    static Component mark(Component line, int cut) {
        return Component.empty().append(line).append(" ").append(Ui.text("-" + cut + "%").withStyle(ChatFormatting.GREEN,
                ChatFormatting.BOLD));
    }

    /** Every minute at most, and only when a price arrived: the chat can announce ten listings in a row. */
    public static void tick(Minecraft mc) {
        if (++ticks % 1200 == 0) save();
    }

    public static void save() {
        if (!changed) return;
        changed = false;
        String text = GSON.toJson(prices);
        Path file = file();
        Disk.later("prices", () -> Disk.write(file, text));
    }

    /** Price known for this stack, or null. Asked at each frame while the mouse stays on an item: the answer is kept. */
    static PriceLogic.Usual of(ItemStack stack) {
        String key = ListingBook.key(stack);
        return key.isEmpty() ? null : usual(key);
    }

    private static final List<Component> LINES = new ArrayList<>();
    private static ItemStack lastStack = ItemStack.EMPTY;
    private static int lastCount;
    private static long lastAt;

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onTooltip(ItemTooltipEvent event) {
        // Without a player, the game reads every tooltip to build its search.
        if (event.getEntity() == null || SellRules.Look.reading || !Settings.get().market.priceTip
                || !Minecraft.getInstance().isSameThread()) return;
        ItemStack stack = event.getItemStack();
        long now = System.currentTimeMillis();
        if (stack != lastStack || stack.getCount() != lastCount || now - lastAt > 1000) {
            lastStack = stack;
            lastCount = stack.getCount();
            lastAt = now;
            fill(stack);
        }
        event.getToolTip().addAll(LINES);
    }

    private static void fill(ItemStack stack) {
        LINES.clear();
        PriceLogic.Usual usual = of(stack);
        if (usual == null) return;
        LINES.add(Ui.text(L.t("Usual price: $%s each").formatted(PriceLogic.about(usual.usual()))).withStyle(ChatFormatting.GOLD));
        if (stack.getCount() > 1) LINES.add(Ui.text(L.t("This stack: about $%s").formatted(
                PriceLogic.about(PriceLogic.times(usual.usual(), stack.getCount())))).withStyle(ChatFormatting.YELLOW));
        LINES.add(Ui.text(L.t("From $%s to $%s, %s sellers seen").formatted(PriceLogic.about(usual.low()), PriceLogic.about(usual.high()),
                usual.count())).withStyle(ChatFormatting.GRAY));
    }
}

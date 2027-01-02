package fr.zenkaismputilities.market;

import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.item.VaultRun;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * Sale of the saved items kept in the vaults. Turn by turn: VaultRun takes as many whole lots as the inventory can hold, SellEngine sells
 * them, and so on. Only what came out of the vaults is sold, and the sell menu must stay open.
 */
public final class VaultSale implements VaultRun.Errand {
    private enum Step { FETCH, SELL }

    /** The sale going on, or null. */
    private static VaultSale current;
    private static String result = "";

    /** Only this item, or null for all the saved ones. */
    private final SellRules.Rule only;
    private final LocalPlayer owner = Minecraft.getInstance().player;
    private Step step = Step.FETCH;
    /** Lots the inventory already held: they are not for sale here. */
    private List<SellRules.Rule> before = List.of();
    private int lots;

    private VaultSale(SellRules.Rule only) {
        this.only = only;
    }

    public static boolean running() {
        return current != null;
    }

    /** What the sell menu says: progress, then the result until the next sale. */
    static String status() {
        if (current == null) return result;
        return current.step == Step.SELL ? SellEngine.status() : L.t("Taking your items out of the vaults...");
    }

    static void start(SellRules.Rule only) {
        if (current != null || SellEngine.running()) return;
        result = "";
        VaultSale sale = new VaultSale(only);
        if (sale.fetch(1)) current = sale;
        else result = L.t("Not now: free two inventory slots, and wait for the end of the other actions.");
    }

    /** STOP button, menu closed, or an error: what is out of the vaults stays in the inventory. */
    public static void stop() {
        if (current == null) return;
        current = null;
        VaultRun.stop(L.t("Stopped"));
        SellEngine.stop(L.t("Stopped"));
    }

    private boolean fetch(int from) {
        before = plan();
        step = Step.FETCH;
        return VaultRun.fetch(this, from);
    }

    private List<SellRules.Rule> plan() {
        List<SellRules.Rule> plan = SellEngine.plan(true);
        if (only != null) plan.removeIf(rule -> rule != only);
        return plan;
    }

    public static void tick() {
        VaultSale sale = current;
        if (sale == null) return;
        if (!sale.goes()) stop();
        else if (sale.step == Step.FETCH) sale.fetched();
        else sale.sold();
    }

    /** The items are out: the sale starts. */
    private void fetched() {
        if (VaultRun.running()) return;
        if (!VaultRun.fetched()) {
            // VaultRun already said why.
            current = null;
            return;
        }
        List<SellRules.Rule> plan = new ArrayList<>(plan());
        before.forEach(plan::remove);
        if (plan.isEmpty()) {
            end();
            return;
        }
        SellEngine.start(plan);
        if (SellEngine.running()) step = Step.SELL;
        else end();
    }

    private void sold() {
        if (SellEngine.running()) return;
        lots += SellEngine.sold();
        // Market full, or anything unexpected: nothing more leaves the vaults.
        if (!SellEngine.complete()) current = null;
        else if (!VaultRun.packed() || !fetch(VaultRun.vault())) end();
    }

    private void end() {
        current = null;
        result = lots == 0 ? L.t("No whole lot of your saved items in your vaults.") : L.t("From your vaults: %s lots sold").formatted(lots);
    }

    @Override
    public boolean goes() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player == owner && mc.screen instanceof SellScreen;
    }

    /** Next stack to take out: only what makes whole lots with the rest of the inventory. */
    @Override
    public int pick(List<ItemStack> vault) {
        for (SellRules.Rule rule : only == null ? SellRules.get() : List.of(only)) for (ItemStack kind : vault) {
            if (kind.isEmpty() || !rule.matches(SellRules.Look.of(kind))) continue;
            int inside = 0, best = -1;
            for (int i = 0; i < vault.size(); i++) {
                ItemStack stack = vault.get(i);
                if (!ItemStack.isSameItemSameTags(stack, kind)) continue;
                inside += stack.getCount();
                if (best < 0 || stack.getCount() > vault.get(best).getCount()) best = i;
            }
            int held = owner.getInventory().items.stream().filter(stack -> ItemStack.isSameItemSameTags(stack, kind)).mapToInt(ItemStack::getCount).sum();
            if (SellLogic.missing(held, inside, rule.lot) > 0) return best;
        }
        return -1;
    }
}

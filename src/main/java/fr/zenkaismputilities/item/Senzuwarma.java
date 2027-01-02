package fr.zenkaismputilities.item;

import com.mojang.datafixers.util.Either;
import fr.zenkaismputilities.ZenkaiSMPUtilities;
import fr.zenkaismputilities.combat.FightAlert;
import fr.zenkaismputilities.core.Busy;
import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.hud.MenuTwin;
import fr.zenkaismputilities.menu.Features;
import fr.zenkaismputilities.ui.Ui;
import fr.zenkaismputilities.wardrobe.Looks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.event.RenderTooltipEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * The Senzu Bean drawn as a shawarma, a running gag of the server. Each player picks one of five, or the plain bean, and the other players
 * of the mod see that choice in their hands (Looks). Only the picture and the name on screen change: for the server and for every other
 * class of the mod, the item is the same Senzu Bean.
 */
public final class Senzuwarma {
    private Senzuwarma() {}

    /** 0: the plain bean, then the five wraps. */
    public static final int COUNT = 6, DEFAULT = 2;
    private static final String NAME = "Senzuwarma";
    private static final ResourceLocation BEAN = new ResourceLocation("dragonminez", "senzu_bean");
    private static final ResourceLocation LOGO = new ResourceLocation("zenkaiextra", "textures/gui/esc/logo.png");
    /** The usual look of the bean, then ours; none when one is missing. A bean to which the server gives another look keeps it. */
    private static volatile BakedModel bean;
    private static volatile BakedModel[] wraps;
    /** Look being drawn on the page where it is chosen, -1 elsewhere. */
    private static int shown = -1;
    private static int calm;

    private static ResourceLocation model(int pick) {
        return new ResourceLocation(ZenkaiSMPUtilities.ID, "item/hd/senzuwarma_" + pick);
    }

    public static void onModels(ModelEvent.RegisterAdditional event) {
        for (int pick = 1; pick < COUNT; pick++) event.register(model(pick));
    }

    public static void onBaked(ModelEvent.BakingCompleted event) {
        BakedModel[] found = new BakedModel[COUNT];
        // The wrapper shows the logo of the server, read in ZenkaiExtra: without it, the usual bean.
        boolean ready = Minecraft.getInstance().getResourceManager().getResource(LOGO).isPresent();
        for (int pick = 1; pick < COUNT; pick++) {
            found[pick] = event.getModels().get(model(pick));
            ready &= found[pick] != null && found[pick] != event.getModelManager().getMissingModel();
        }
        wraps = ready ? found : null;
        bean = event.getModels().get(new ModelResourceLocation(BEAN, "inventory"));
    }

    /** The wrap of the player, or the default one for those who chose the plain bean. */
    public static int meal() {
        int pick = Settings.get().wardrobe.senzuwarmaPick;
        return pick == 0 ? DEFAULT : pick;
    }

    /** Beans on the player, off hand included. */
    public static int carried(Player player) {
        int count = 0;
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (isBean(stack)) count += stack.getCount();
        }
        return count;
    }

    private static boolean isBean(ItemStack stack) {
        return BEAN.equals(ForgeRegistries.ITEMS.getKey(stack.getItem()));
    }

    /** This player has a bean in a hand: the others need to know which one to draw. */
    public static boolean held(Player player) {
        return wraps != null && (isBean(player.getMainHandItem()) || isBean(player.getOffhandItem()));
    }

    /** Our model in place of the bean's, or null. Without a holder (menus, ground), the choice of whoever is looking. */
    public static BakedModel of(BakedModel server, LivingEntity holder) {
        BakedModel[] ours = wraps;
        if (server != bean || ours == null) return null;
        int pick = shown >= 0 ? shown : Settings.get().wardrobe.senzuwarmaPick;
        if (shown < 0 && holder instanceof Player player) {
            Player real = MenuTwin.real(player);
            if (real != Minecraft.getInstance().player) pick = Looks.senzuwarma(real);
        }
        return ours[pick];
    }

    /** Name of a look, on the page where it is chosen. */
    public static String title(int pick) {
        return switch (pick) {
            case 1 -> L.t("The generous one");
            case 2 -> L.t("Double meat");
            case 3 -> L.t("The Senzu bouquet");
            case 4 -> L.t("White sauce");
            case 5 -> L.t("Grilled, giant Senzu");
            default -> L.t("Plain Senzu");
        };
    }

    /** Draws a look, whatever the player chose. */
    public static void draw(GuiGraphics g, int pick, float x, float y, float size) {
        ItemStack stack = Ui.icon(BEAN.toString());
        if (stack.isEmpty()) return;
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(size / 16, size / 16, 1);
        shown = pick;
        try {
            g.renderItem(stack, 0, 0);
        } finally {
            shown = -1;
            g.pose().popPose();
        }
    }

    /** Name to show for this item: the one received, unless it is a plain bean. */
    public static Component name(ItemStack stack, Component name) {
        if (wraps == null || Settings.get().wardrobe.senzuwarmaPick == 0 || stack.hasCustomHoverName() || !isBean(stack)) return name;
        return Ui.text(NAME).withStyle(style -> style.applyTo(name.getStyle()));
    }

    /** The tooltip is changed when it is drawn, never when the sale or the vaults read it. */
    @SubscribeEvent
    public static void onTooltip(RenderTooltipEvent.GatherComponents event) {
        var lines = event.getTooltipElements();
        if (lines.isEmpty() || !(lines.get(0).left().orElse(null) instanceof Component first)) return;
        Component name = name(event.getItemStack(), first);
        if (name != first) lines.set(0, Either.left(name));
    }

    /** The choice is offered once, after the news was closed, when the player has been quiet for a moment. */
    public static void offer(Minecraft mc) {
        Settings s = Settings.get();
        if (s.wardrobe.senzuwarmaAsked || wraps == null) return;
        boolean quiet = s.menu.setupDone && Features.current().equals(s.menu.seenVersion) && mc.player != null && mc.screen == null
                && mc.getOverlay() == null && mc.player.hurtTime == 0 && !mc.player.swinging && !Busy.now(mc) && !FightAlert.fighting();
        calm = quiet ? calm + 1 : 0;
        if (calm < 20) return;
        calm = 0;
        mc.setScreen(new SenzuwarmaScreen(null));
    }
}

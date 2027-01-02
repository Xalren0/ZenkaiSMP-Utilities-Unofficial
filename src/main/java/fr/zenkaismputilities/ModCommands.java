package fr.zenkaismputilities;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import fr.zenkaismputilities.body.BodyScreen;
import fr.zenkaismputilities.core.Quick;
import fr.zenkaismputilities.craft.KeyForgeScreen;
import fr.zenkaismputilities.craft.SmeltScreen;
import fr.zenkaismputilities.emote.EmoteList;
import fr.zenkaismputilities.emote.EmoteMenu;
import fr.zenkaismputilities.emote.EmotePlay;
import fr.zenkaismputilities.form.FormBook;
import fr.zenkaismputilities.form.FormScreen;
import fr.zenkaismputilities.form.Forms;
import fr.zenkaismputilities.menu.ConfigScreen;
import fr.zenkaismputilities.menu.ToolsScreen;
import fr.zenkaismputilities.session.SessionScreen;
import fr.zenkaismputilities.quality.QualityScreen;
import fr.zenkaismputilities.remind.ReminderScreen;
import fr.zenkaismputilities.remind.Reminders;
import fr.zenkaismputilities.slot.SlotBook;
import fr.zenkaismputilities.slot.SlotPlay;
import fr.zenkaismputilities.slot.SlotScreen;
import fr.zenkaismputilities.spell.SpellPresets;
import fr.zenkaismputilities.tips.ChatPages;
import fr.zenkaismputilities.tips.Rules;
import fr.zenkaismputilities.tips.TipsScreen;
import fr.zenkaismputilities.travel.LobbyMap;
import fr.zenkaismputilities.wardrobe.Wardrobe;
import fr.zenkaismputilities.wardrobe.WardrobeScreen;
import fr.zenkaismputilities.world.PlanetScreen;
import fr.zenkaismputilities.world.SagaChain;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraftforge.client.event.RegisterClientCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/** The commands of the mod. They stay on this PC: nothing is sent to the server. */
public final class ModCommands {
    private ModCommands() {}

    /** Opens the mod menu, from the chat or the wheel. Stays on this PC. */
    public static final String COMMAND = "zmputils";
    /** Workshop tabs, destroyed planets, stop or resume of the chained saga, and NPCs of the wheel. */
    public static final String AUTO = "zmpuauto", SMELT = "zmpuautosmelt", BLOCKS = "zmpublocks", CRAFT = "zmpuautocraft",
            PLANETS = "zmpuplanets", SAGA = "zmpusaga", NPC = "zmpunpc", OFF = "zmpuoff",
            SKINS = "zmpuskins", PRESET = "zmpupreset", SPELL_PRESET = "zmpuspells", KEYCRAFT = "zmpukeys", FORM = "zmpuform", DASH = "zmpudash", QUALITY = "zmpuquality",
            EMOTE = "zmpuemote",
            BODY = "zmpubody", SLOTS = "zmpuslots", REMIND = "zmpuremind", TIPS = "zmputips", RULES = "rules", HELP = "help";
    /** Screen to open on the next tick: the chat closes right after the command and would close it too. */
    private static Supplier<Screen> asked;

    @SubscribeEvent
    public static void onCommands(RegisterClientCommandsEvent event) {
        var to = event.getDispatcher();
        to.register(screen(COMMAND, ConfigScreen::new));
        to.register(screen(AUTO, ToolsScreen::new));
        to.register(screen(SMELT, () -> new SmeltScreen(SmeltScreen.SMELT)));
        to.register(screen(BLOCKS, () -> new SmeltScreen(SmeltScreen.BLOCKS)));
        to.register(screen(CRAFT, () -> new SmeltScreen(SmeltScreen.RECIPES)));
        to.register(screen(PLANETS, PlanetScreen::new));
        to.register(screen(DASH, SessionScreen::new));
        to.register(screen(QUALITY, () -> new QualityScreen(null)));
        to.register(screen(TIPS, TipsScreen::new));
        // The server has neither of them, and its players look for both.
        to.register(action(HELP, () -> {
            ChatPages.help(1);
            asked = TipsScreen::commands;
        }).then(Commands.argument("page", IntegerArgumentType.integer(1)).executes(context -> {
            ChatPages.help(IntegerArgumentType.getInteger(context, "page"));
            return 1;
        })));
        if (Rules.known()) to.register(action(RULES, () -> {
            ChatPages.rules();
            asked = TipsScreen::rules;
        }));
        to.register(screen(SKINS, () -> new WardrobeScreen(null)));
        to.register(screen(BODY, () -> new BodyScreen(null)));
        to.register(named(screen(SLOTS, () -> new SlotScreen(null)), SlotBook::names, SlotPlay::launch));
        to.register(named(screen(REMIND, () -> new ReminderScreen(null)), List::of, Reminders::typed));
        to.register(screen(KEYCRAFT, KeyForgeScreen::new));
        // Without a name: the forms menu, or the next preset.
        to.register(named(screen(FORM, () -> new FormScreen(null)), FormBook::names, Forms::launch));
        to.register(named(screen(EMOTE, EmoteMenu::new), EmoteList::names, EmotePlay::launch));
        to.register(named(action(PRESET, Wardrobe::next), Wardrobe::names, Wardrobe::apply));
        to.register(named(action(SPELL_PRESET, SpellPresets::next), SpellPresets::names, SpellPresets::apply));
        to.register(action(OFF, () -> Quick.off(null)));
        to.register(action(SAGA, SagaChain::toggle));
        // The NPCs of the wheel go through here.
        to.register(Commands.literal(NPC).then(Commands.argument("id", StringArgumentType.greedyString()).executes(context -> {
            LobbyMap.ask(StringArgumentType.getString(context, "id"));
            return 1;
        })));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> action(String name, Runnable run) {
        return Commands.literal(name).executes(context -> {
            run.run();
            return 1;
        });
    }

    private static LiteralArgumentBuilder<CommandSourceStack> screen(String name, Supplier<Screen> screen) {
        return action(name, () -> asked = screen);
    }

    /** Adds the name of a preset after the command, with the list of the existing ones. */
    private static LiteralArgumentBuilder<CommandSourceStack> named(LiteralArgumentBuilder<CommandSourceStack> command,
                                                                    Supplier<List<String>> names, Consumer<String> run) {
        return command.then(Commands.argument("name", StringArgumentType.greedyString()).suggests((context, builder) -> {
            names.get().forEach(builder::suggest);
            return builder.buildFuture();
        }).executes(context -> {
            run.accept(StringArgumentType.getString(context, "name"));
            return 1;
        }));
    }

    static void open(Minecraft mc) {
        if (asked == null) return;
        if (mc.screen == null) mc.setScreen(asked.get());
        asked = null;
    }
}

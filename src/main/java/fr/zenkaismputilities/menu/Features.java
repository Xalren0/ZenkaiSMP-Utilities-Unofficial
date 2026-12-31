package fr.zenkaismputilities.menu;

import fr.zenkaismputilities.ClientEvents;
import fr.zenkaismputilities.ZenkaiSMPUtilities;
import fr.zenkaismputilities.chat.AdScreen;
import fr.zenkaismputilities.chat.ChatTabs;
import fr.zenkaismputilities.core.Borderless;
import fr.zenkaismputilities.core.KeyBind;
import fr.zenkaismputilities.core.KeyLabels;
import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.core.UpdateNotice;
import fr.zenkaismputilities.craft.BlockEngine;
import fr.zenkaismputilities.market.ListingScreen;
import fr.zenkaismputilities.travel.Homes;
import fr.zenkaismputilities.ui.ColorScreen;
import fr.zenkaismputilities.ui.CustomScreen;
import fr.zenkaismputilities.ui.Theme;
import fr.zenkaismputilities.ui.Ui;
import fr.zenkaismputilities.wheel.WheelSkin;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraftforge.fml.ModList;

/**
 * The functions to be discovered. A single line here is enough for a new feature to appear: in the news screen (depending on its
 * version), in the tutorial (when it has tips) and in the first setup (when it has a choice).
 */
public final class Features {
    private Features() {}

    /** Animated drawing of a slide, in a 296 x 110 area. */
    interface Picture {
        void draw(GuiGraphics g, int x, int y, double t, double since);
    }

    /** A tip: the gesture to make (in yellow), then what it does. */
    record Tip(String action, String text) {}

    /** Value set with a slider, from min to max, rounded to step. */
    record Range(String label, int min, int max, int step, String unit, IntSupplier get, IntConsumer set) {
        int round(double value) {
            return (int) Math.round(value / step) * step;
        }
    }

    /** Several answers: a click goes to the next one. */
    record Cycle(Supplier<String> name, Runnable next) {}

    /**
     * Yes/no choice; on and off describe the effect of each answer in a few words. Without a drawing, the switch is in the news but not
     * in the first setup. key: the choice is a key. screen: the choice has its own screen. range: it is a value. cycle: several answers.
     * Otherwise, a switch.
     */
    record Choice(BooleanSupplier get, Consumer<Boolean> set, String on, String off, Picture picture,
                  KeyMapping key, UnaryOperator<Screen> screen, Range range, Cycle cycle) {
        Choice(Range range) {
            this(() -> false, v -> { }, null, null, null, null, null, range, null);
        }

        Choice(Cycle cycle) {
            this(() -> false, v -> { }, null, null, null, null, null, null, cycle);
        }

        Choice(BooleanSupplier get, Consumer<Boolean> set, String on, String off, Picture picture,
               KeyMapping key, UnaryOperator<Screen> screen) {
            this(get, set, on, off, picture, key, screen, null, null);
        }

        Choice(BooleanSupplier get, Consumer<Boolean> set, String on, String off, Picture picture) {
            this(get, set, on, off, picture, null, null);
        }

        Choice(BooleanSupplier get, Consumer<Boolean> set) {
            this(get, set, null, null, null);
        }
    }

    /**
     * @param since  official version in which the feature arrives; "0": there since forever, absent from the history
     * @param page   tutorial page: features with the same page are grouped there
     * @param choice null when there is nothing to choose at first launch
     */
    public record Feature(String since, String icon, String title, String text, String page, Choice choice, Tip... tips) {}

    /** Button of a choice that is not a plain yes/no, or null. */
    static AbstractWidget button(Choice choice, int x, int y, int w, Screen from, Runnable refresh) {
        if (choice.range() != null) {
            Range range = choice.range();
            return new Ui.Slider(x, y, w, range.label(), range.get().getAsInt(), range.min(), range.max(),
                    v -> range.set().accept(range.round(v)), v -> range.round(v) + range.unit());
        }
        if (choice.cycle() != null) {
            return new Ui.Btn(x, y, w, choice.cycle().name().get(), "", () -> {
                choice.cycle().next().run();
                refresh.run();
            });
        }
        if (choice.key() != null) return KeyBind.button(x, y, w, choice.key(), refresh);
        if (choice.screen() == null) return null;
        return new Ui.Btn(x, y, w, L.t("Choose"), "",
                () -> Minecraft.getInstance().setScreen(choice.screen().apply(from)));
    }

    /** Created again on each call, as the language may change: to be kept while a screen is displayed. */
    static List<Feature> all() {
        Settings s = Settings.get();
        List<Feature> list = new ArrayList<>();
        String fight = L.t("Lock-on and flight"), loot = L.t("Dragon Balls and chests");
        String talk = L.t("Chat tabs and emotes");
        String steady = L.t("Steady camera"), dungeons = L.t("Dungeons"), find = L.t("Find a setting");
        list.add(new Feature("3.0", "minecraft:fire_charge", L.t("The seven balls"),
                L.t("The menu is new: seven Dragon Balls, one per theme, and everything about a feature on one page. Your settings and favorites are kept."),
                find, null,
                new Tip(L.t("Click a ball"), L.t("Or press 1 to 7. Escape goes back one step.")),
                new Tip(L.t("Click a feature"), L.t("All its settings and its key open together. The switch turns it on or off at once.")),
                new Tip(L.t("Write a word"), L.t("The search finds any setting, from the first page.")),
                new Tip(L.t("Menu animations"), L.t("Full, reduced or instant: Menu > Settings > Menu animations."))));
        list.add(new Feature("3.0", "minecraft:blaze_powder", L.t("Your aura, the same for everyone"),
                L.t("No red skin, no Kaioken aura, no dust, no stones: these choices now follow you. Players who have the 3.0 see you as you chose, and you see them as they chose. Menu > View & screen > Auras."),
                null, null));
        list.add(new Feature("3.0", "minecraft:netherite_sword", L.t("The whole wardrobe in HD"),
                L.t("Armors, capes, hats, back and shoulder accessories, weapons and tools of the server, redrawn in the style of the others. The cape of King Vegeta no longer flickers. Menu > My style > HD skins."),
                null, null));
        list.add(new Feature("3.0", "minecraft:green_wool", L.t("Doom hood down"),
                L.t("With a Doom cape, the hood can rest on your back, with or without the mask. Players who have the 3.0 see it. Menu > My style > Doctor Doom capes."),
                null, null));
        list.add(new Feature("3.0", "dragonminez:senzu_bean", "Senzuwarma",
                L.t("The Senzu Bean looks like a shawarma, in HD: five to choose from, or the plain bean. The other players of the mod see yours in your hands. For the server, it is still a Senzu Bean."),
                null, null));
        list.add(new Feature("3.0", "minecraft:pink_dye", L.t("Hair for male Majins"),
                L.t("Male Majins can wear hair too: choose it at Mr. Popo (Haircut) or when you customize your character. Players who have the 3.0 see it. The forms without hair stay without hair."),
                null, new Choice(() -> s.majinHair, v -> s.majinHair = v)));
        list.add(new Feature("3.0", "minecraft:nether_star", L.t("Form appearance"),
                L.t("Keep the strength of your best form with the body of another one, or of your base form. The aura always stays that of the real form. Players who have the 3.0 see it. Menu > Combat > Form presets."),
                null, null));
        if (UpdateNotice.possible()) list.add(new Feature("3.0", "minecraft:bell", L.t("New versions"),
                L.t("One line in the chat when a newer version is on CurseForge, with its link. Nothing is downloaded by the mod. It works from the 3.0 on. Menu > Settings > News and help."),
                null, new Choice(() -> s.updateNotice, v -> s.updateNotice = v)));
        list.add(new Feature("3.0", "minecraft:nether_star", L.t("Profiles"),
                L.t("Simple, Combat or Complete: one click turns a group of features on or off, another one goes back. Your keys, wheels, presets and lists stay. Menu > Settings > Profile."),
                null, null));
        list.add(new Feature("3.0", "minecraft:writable_book", L.t("Report a bug"),
                L.t("A problem? The menu prepares a text to paste on Discord: versions, changed switches and last error. No name, no password, and nothing is sent by the mod. Menu > Settings > Report a bug."),
                null, null));
        list.add(new Feature("2.7", "minecraft:feather", L.t("Smooth fights"),
                L.t("Hits, explosions, beam clashes and mental training no longer shake your view, and the lock-on turns to its target smoothly. Menu > Combat > Smooth fights."),
                null, null));
        list.add(new Feature("2.7", "minecraft:target", L.t("A lock-on that keeps up"),
                L.t("It comes back by itself on an enemy that transforms, then goes to the next one. Already locked, a short press changes target. Menu > Combat > Lock-on."),
                fight, null,
                new Tip(L.t("Lock-on key, short press"), L.t("Locks, then goes to the next target.")),
                new Tip(L.t("Lock-on key, longer press"), L.t("Unlocks, and it stays unlocked."))));
        list.add(new Feature("2.7", "minecraft:elytra", L.t("Stable flight"),
                L.t("Your flight stays at the same height in search and combat mode, handy for building. Jump and sneak still go up and down. Off by default. Menu > Combat > Stable flight."),
                fight, null,
                new Tip(L.t("Menu > Combat > Stable flight"),
                L.t("You keep your height. Jump and sneak go up and down; sprint to fly where you look.")),
                new Tip(L.t("Stable flight key"),
                L.t("Turns it off for a moment, on a press or while held. You also choose the modes: combat, search or both."))));
        list.add(new Feature("2.7", "minecraft:gold_block", L.t("Are you sure?"),
                L.t("In /ah, buying a listing at 100M or more now asks first: no more purchase by mistake. Change the amount at the top of the market, with the slider or by writing it."),
                L.t("Selling"), new Choice(() -> s.buyAsk, v -> s.buyAsk = v),
                new Tip(L.t("Confirm from, at the top of /ah"), L.t("Slide it, or write 100M, 1.5B or the full number."))));
        list.add(new Feature("2.7", "minecraft:armor_stand", L.t("Hide a part of your body"),
                L.t("Forearm, arm, lower leg or leg, each side on its own: nothing is drawn there, no skin, no armor, no item. Capes and long coats stay. Players with the mod see it too. Menu > My style > Hidden body parts."),
                null, null));
        list.add(new Feature("2.7", "minecraft:redstone", L.t("A discreet Kaioken"),
                L.t("Two options for your Kaioken: no red on your skin, and no Kaioken aura. The aura of your form stays. Off by default. Menu > View & screen > Auras."),
                null, null));
        list.add(new Feature("2.7", "minecraft:gunpowder", L.t("Auras without dust"),
                L.t("Removes the cloud of dust at the feet of your aura. The dust of hits stays. Off by default. Menu > View & screen > Auras."),
                null, new Choice(() -> s.hideAuraDust, v -> s.hideAuraDust = v)));
        list.add(new Feature("2.7", "minecraft:ender_pearl", L.t("Skills without a surprise teleport"),
                L.t("Spamming right click for a skill no longer teleports you to the enemy. You choose when the follow teleport works. Menu > Combat > Follow teleport."),
                null, null));
        list.add(new Feature("2.7", "minecraft:fire_charge", L.t("Dragon Ball tracker"),
                L.t("Where they are, an arrow to the closest one, the time before the next summon, and one click to get close. Planets menu, /zmpuplanets."),
                loot, null,
                new Tip("/zmpuplanets", L.t("Last tab: choose a Dragon Ball, follow the arrow, or click to get close."))));
        list.add(new Feature("2.7", "minecraft:chest", L.t("Tidy chests and vaults"),
                L.t("A Sort button on your chests, a button to empty a vault into the open chest, and if you want, chosen items that go into your vaults by themselves. Menu > Items & money > Tidy chests."),
                loot, null,
                new Tip(L.t("Sort, next to a chest"), L.t("Puts everything in order. Click again to stop.")),
                new Tip(L.t("Empty vault, next to a chest"), L.t("Pours the vault you choose into the open chest. The arrows change its number.")),
                new Tip(L.t("Menu > Items & money > Vaults"), L.t("Click the items that must go into your vaults, then turn it on."))));
        list.add(new Feature("2.7", "minecraft:name_tag", L.t("Names, tags and titles"),
                L.t("Hide the name, the rank and clan, or the title above every player, each on its own. Your own name stays hidden when you ask for it. Menu > View & screen > Names, tags and titles."),
                null, null));
        list.add(new Feature("2.7", "minecraft:player_head", L.t("The real you in the character menu"),
                L.t("The /skins, halo, cape and accessories now show on the character of the V menu. A button there turns the Zenkai card off: your character follows the mouse again."),
                null, null));
        list.add(new Feature("2.7", "minecraft:diamond_sword", L.t("Weapon skins everywhere"),
                L.t("Every weapon of /skins shows on the back with its skin, and presets change the weapon skin too. Other players of the mod see a new outfit much sooner."),
                null, null));
        list.add(new Feature("2.7", "minecraft:writable_book", L.t("Play with the chat open"),
                L.t("The farm autoclick keeps going in every menu, and the windows of the mod show up while you write. The emote bar scrolls with the mouse wheel to reach all of them."),
                null, null));
        list.add(new Feature("2.7", "minecraft:barrier", L.t("Two small comforts"),
                L.t("With the camera of the mod off, your F5 can still stay locked. And a key you choose closes the game at once. Menu > Camera and menu > Keybinds."),
                null, null));
        list.add(new Feature("2.7", "minecraft:clock", L.t("Fewer freezes"),
                L.t("The images of your presets are read before you need them, and the mod saves its files on another core. Nothing changes on screen."),
                null, null));
        list.add(new Feature("2.7", "minecraft:amethyst_shard", L.t("Cleaner auras"),
                L.t("The light of divine, ritual and Blue auras is no longer cut in a straight line between two players, and the tips of the 2D auras no longer turn gray. A crowd of Angels with their aura is much lighter to draw."),
                null, null));
        list.add(new Feature("2.7", "minecraft:glowstone_dust", L.t("Lighter 3D auras"),
                L.t("Exactly the same picture, less work for the graphics card. The Mahoraga wheels also keep their own light with a shader."),
                null, null));
        list.add(new Feature("2.6", "minecraft:nether_star", L.t("Form presets"),
                L.t("Your form, your Kaioken, your Ki and your outfit change together, in one click or with one key per preset. Menu > Combat > Form presets."),
                null, null));
        list.add(new Feature("2.6", "minecraft:compass", L.t("Move the balls of the menu"),
                L.t("Drag a ball of the menu to put it where you want. Your order is kept."),
                find, null,
                new Tip(L.t("Drag a ball"), L.t("Moves the ball. Original order: Menu > My style > Themes, sounds, icons."))));
        list.add(new Feature("2.6", "minecraft:painting", L.t("A menu that fits every screen"),
                L.t("The icons of the menu no longer overlap, whatever the size of the window and the GUI scale."),
                null, null));
        list.add(new Feature("2.6", "minecraft:golden_helmet", L.t("Crown and kanabo in HD"),
                L.t("The Dark King Crown and the Thunder Kanabo in HD, in the style of the original, on every player. The lightning of the kanabo is finer and also on its sides. Menu > My style > HD skins."),
                null, null));
        list.add(new Feature("2.6", "minecraft:armor_stand", L.t("Wardrobe piece by piece"),
                L.t("Keep your armor on and choose the look of the head, chest, leggings and boots one by one. Players with the mod see it. A piece unlocks after 3 minutes worn or stored in your vaults and chosen chests, or at once when you buy it in /ah or /gemshop. Menu > My style > Wardrobe."),
                null, null));
        list.add(new Feature("2.6", "dragonminez:senzu_bean", L.t("Ki blast in one click"),
                L.t("With a senzu in your left hand, a right click fires a ki blast. Turn it on in Menu > Combat > Ki blast on right click. Alt + right click also works again with the wheel on Alt."),
                null, null));
        list.add(new Feature("2.6", "dragonminez:brave_sword", L.t("Your weapon skin on your back"),
                L.t("Z Sword, Brave Sword and Power Pole: put away, the weapon keeps its skin. For other players, once you have seen it in their hand."),
                null, null));
        list.add(new Feature("2.5", "minecraft:clock", L.t("A smoother way back to the time rifts"),
                L.t("From /exit until you arrive, you stay still under a loading screen that fades in and out, so the teleport is no longer cancelled. Menu > Adventure > Time rifts."),
                null, null));
        list.add(new Feature("2.5", "minecraft:ender_eye", L.t("Night vision that stays"),
                L.t("When a teleport makes you lose /nv, the mod sends it again. Menu > Adventure > Keep /nv after a teleport. Off by default."),
                null, new Choice(() -> s.nightKeep, v -> s.nightKeep = v)));
        list.add(new Feature("2.5", "minecraft:glow_ink_sac", L.t("A clean glow"),
                L.t("The light around a transformed player follows the outfit and the blade. No more big square around weapons with effects."),
                null, null));
        list.add(new Feature("2.4.2", "minecraft:blaze_powder", L.t("Spell presets"),
                L.t("Save the spells of your 8 DragonMineZ slots and equip them all again in one click, with a key or from the wheel. Menu > Combat > Spell presets."),
                null, null));
        list.add(new Feature("2.4.2", "minecraft:nether_star", L.t("Favorite items"),
                L.t("Choose the items you can no longer drop, by key, with Ctrl or outside a menu. Auto drop leaves them too. Menu > Items & money > Favorite items."),
                null, null));
        list.add(new Feature("2.4.2", "minecraft:tripwire_hook", "Keycraft",
                L.t("Near your chests, makes the /keyforge keys by itself and, if you want, sells them one by one at your price. Menu > Items & money > Keycraft, or /zmpukeys."),
                null, null));
        list.add(new Feature("2.4.2", "minecraft:golden_chestplate", L.t("Skins in HD"),
                L.t("Kimonos, samurai armors and Halloween Candlelight from /skins in HD. Menu > My style > HD skins."),
                null, null));
        list.add(new Feature("2.4.2", "minecraft:clock", L.t("Fewer interruptions"),
                L.t("No more commands sent when you enter a dungeon, no window over your farm, and a calmer return to the time rifts."),
                null, null));
        list.add(new Feature("2.4.1", "minecraft:leather_chestplate", L.t("Wardrobe"),
                L.t("Try every armor of the server, and every halo, cape, aura and /skins, on your own character, even without owning them. Menu > My style > Wardrobe."),
                L.t("Wardrobe"), null,
                new Tip(L.t("Menu > My style > Wardrobe"), L.t("Click to try, drag the character to turn it, scroll on it to zoom. Only you see it.")),
                new Tip(L.t("Walk with it"), L.t("Move (F6) opens photo mode with the outfit on. Press C to control your character.")),
                new Tip(L.t("Presets"), L.t("Save the accessories, halo, cape and aura together, and put them back in one click, with a key, or from the wheel."))));
        list.add(new Feature("2.4.1", "minecraft:chest", L.t("Skins presets"),
                L.t("Save your outfits and change everything at once: /skins, halo, cape and aura. Menu > My style > Outfit presets."),
                null, null));
        list.add(new Feature("2.3.8", "minecraft:armor_stand", L.t("Armors in HD"),
                L.t("41 armors of the server that were still blurry, and Beerus, are redrawn in the style of the others. Menu > My style > HD skins."),
                null, new Choice(() -> s.armorsHd, v -> s.armorsHd = v)));
        list.add(new Feature("2.3.7", "minecraft:fire_charge", L.t("Spell wheel"),
                L.t("One key instead of eight: hold it, flick the mouse towards a technique, and it is cast. The wheel shows by itself the techniques of your 8 DragonMineZ slots, their colors and their cooldowns."),
                L.t("Fast spells"), new Choice(() -> !ClientEvents.SPELLS.isUnbound(), v -> { },
                L.t("Your key, to hold in a fight"),
                L.t("Choose a key, or leave it off"), SetupArt::spells, ClientEvents.SPELLS, null),
                new Tip(L.t("Hold, flick"),
                L.t("The technique starts during the flick. Keep holding to charge it: the camera is yours again to aim.")),
                new Tip(L.t("Release without moving"), L.t("Nothing is cast.")),
                new Tip(L.t("Menu > Combat > Fast spell"), L.t("Flick, release or click, size and opacity. Its key: menu > Combat > Fast spell.")),
                new Tip(L.t("Release: move and aim"),
                L.t("Point at a spell and stop for an instant. The camera is yours again: walk, aim, let go to cast. Right click: choose again.")),
                new Tip(L.t("Your colors"), L.t("Three styles, the colors of the wheel, and a color for each spell."))));
        list.add(new Feature("2.3.7", "minecraft:paper", L.t("No more wasted tickets"),
                L.t("Using a ticket to force a time rift now opens a big window first. No ticket is spent until you click Yes."),
                null, new Choice(() -> s.riftTicketAsk, v -> s.riftTicketAsk = v)));
        list.add(new Feature("2.3.7", "minecraft:player_head", L.t("Your DMZ party stays"),
                L.t("Party lost after a dungeon or a lobby change? As soon as your teammates are on your lobby, the mod invites them back, or accepts their invitation. Best if they have the mod too."),
                null, new Choice(() -> s.partyKeep, v -> s.partyKeep = v)));
        list.add(new Feature("2.3.7", "minecraft:compass", L.t("Release or click"),
                L.t("Choose how your wheels work: let go of the key, or click like on the server's wheel. The mouse wheel goes from one wheel to the next, spell wheel included."),
                null, new Choice(new Cycle(() -> s.wheelClick ? L.t("Click") : L.t("Release"), () -> s.wheelClick = !s.wheelClick))));
        list.add(new Feature("2.3.7", "minecraft:golden_sword", L.t("Sagas without waiting"),
                L.t("A big ON / OFF button in the quest menu. Once on, each quest of the saga starts the moment you enter the right biome or place, and a refusal of the server no longer stops anything."),
                L.t("Sagas"), new Choice(() -> s.sagaChain, v -> s.sagaChain = v),
                new Tip(L.t("Quest menu, top left"), L.t("Show the saga you want, click Auto saga, close the menu and go.")),
                new Tip(L.t("Quest failed or cancelled"), L.t("It does not start again by itself: restart it, or press the button again."))));
        list.add(new Feature("2.3.7", "minecraft:ender_eye", L.t("Mental training alert"),
                L.t("No more watching the clock: a banner and a sound tell you when mental training is available again, like for the Money Tournament. On by default."),
                null, new Choice(() -> s.mentalAlert, v -> s.mentalAlert = v)));
        list.add(new Feature("2.3.7", "minecraft:clock", L.t("Mental training again"),
                L.t("As soon as the wait is over, it can start again by itself, with the same opponents and the same difficulty. Never in a fight, a dungeon, a time rift or a teleport. Off by default."),
                null, new Choice(() -> s.mentalAgain, v -> s.mentalAgain = v)));
        list.add(new Feature("2.3.7", "minecraft:tripwire_hook", L.t("All the keys together"),
                L.t("Every key of the mod is now in one place: Menu > Settings > Keybinds. The fast spell wheel now opens with the first side button of the mouse."),
                null, null));
        list.add(new Feature("2.3.7", "minecraft:hopper", L.t("Auto drop"),
                L.t("Pick the items you never want to keep: they are thrown on the ground by themselves. Same name, same look, same enchantments: a renamed or enchanted item stays with you. Menu > Items & money > Auto drop. Off by default."),
                null, new Choice(() -> s.dropOn, v -> s.dropOn = v)));
        list.add(new Feature("2.3.7", "minecraft:book", L.t("Wheel changes the page"),
                L.t("In the server menus with pages (time rifts, shops, fusion...), the mouse wheel goes to the next or previous page."),
                null, new Choice(() -> s.pageWheel, v -> s.pageWheel = v)));
        list.add(new Feature("2.3.7", "minecraft:lever", L.t("AZERTY keys"),
                L.t("When a fight, a counter, a time rift or the fusion asks for keys, the letters now match your keyboard: Z Q S D instead of W A S D. Menu > Settings > Keybinds. On by itself in French (France), off otherwise."),
                null, new Choice(KeyLabels::on, KeyLabels::set)));
        list.add(new Feature("2.3.7", "minecraft:bell", L.t("Chat sound alert"),
                L.t("A sound when another player writes your name in the chat, or one of the words you choose."),
                "Chat", new Choice(() -> s.mentionAlert, v -> s.mentionAlert = v),
                new Tip(L.t("Menu > Chat > Sound alert"), L.t("Up to 30 words, and the sound of your choice."))));
        list.add(new Feature("2.3.6", "minecraft:target", L.t("Reliable lock-on"),
                L.t("One press locks the target and keeps it. A slightly longer press unlocks. Aiming beside the enemy is enough, and it stays locked when it moves or hides for a moment. Menu > Combat > Lock-on."),
                null, new Choice(() -> s.lockKey, v -> s.lockKey = v)));
        list.add(new Feature("2.3.6", "minecraft:amethyst_shard", L.t("Boss effects with shaders"),
                L.t("With Photon, the energy balls and halos of bosses, like Super 17, were solid shapes. They are see-through again."),
                null, null));
        list.add(new Feature("2.3.6", "minecraft:name_tag", L.t("Private dungeons"),
                L.t("Write the dungeon password once: Join my party and Join my clan then work with private dungeons, and it is already typed when you open one. Menu > Adventure > Dungeons."),
                null, null));
        list.add(new Feature("2.3.6", "minecraft:gold_block", L.t("Blocks with a reserved slot"),
                L.t("Automatic blocks now also start when Reserve First Hotbar Slot keeps your first slot empty, and that slot stays empty."),
                null, null));
        list.add(new Feature("2.3.6", "minecraft:wheat", L.t("Farm and Alt+Tab"),
                L.t("With the wheel on Alt, switching to another window no longer stops the farm auto click."),
                null, null));
        list.add(new Feature("2.3.5", "minecraft:blaze_powder", L.t("Auras fixed with shaders"),
                L.t("With any shader, your aura and its flight trail stay on your character, auras no longer flash white, and the wings, discs and other effects of /profile no longer turn into black or solid shapes."),
                null, null));

        list.add(new Feature("2.3.5", "minecraft:firework_rocket", L.t("Lighter flight trails"),
                L.t("Auras leave a colored trail in fast flight. Choose how much of it you see, down to none. Menu > View & screen > Auras."),
                null, new Choice(new Range(L.t("Opacity"), 0, 100, 1, "%", () -> s.flightTrail, v -> s.flightTrail = v))));
        list.add(new Feature("2.3.5", "minecraft:spyglass", L.t("Galaxy planets with shaders"),
                L.t("In the galaxy, shaders hid, cut or washed out the planets. They now keep their real colors and shape with any shader."),
                null, null));
        list.add(new Feature("2.3.5", "minecraft:clock", L.t("Time rift open"),
                L.t("When a time rift opens, a window says which one and offers to take you there. Never during a fight, a dungeon or the farm auto click."),
                null, new Choice(() -> s.riftPopup, v -> s.riftPopup = v)));
        list.add(new Feature("2.3.5", "minecraft:nether_star", L.t("Search and favorites"),
                L.t("A search bar at the top of the menu finds any setting. The star in front of a setting puts it in your favorites, with a button that stops every automatic trip at once."),
                find, null,
                new Tip(L.t("Write a word"), L.t("Type a word: the settings found can be changed right there.")),
                new Tip(L.t("Click a star"), L.t("Adds the setting to your favorites, or removes it.")),
                new Tip("/zmpuoff", L.t("Stops every automatic trip, even in a hurry."))));
        list.add(new Feature("2.3.5", "minecraft:item_frame", L.t("Interface profiles"),
                L.t("Save your interface, send it to a friend as a text, or import one. It fits your screen by itself."),
                L.t("Profiles"), null,
                new Tip(L.t("Export mine"), L.t("Copies a text: paste it on Discord.")),
                new Tip(L.t("Import"), L.t("Copy a friend's text, then click Import.")),
                new Tip(L.t("Undo last change"), L.t("Your previous interface comes back."))));
        list.add(new Feature("2.3.5", "minecraft:tripwire_hook", L.t("Join the dungeons of your party"),
                L.t("When a member of your DMZ party enters a dungeon and you have its key, you join too. Another option does it for your clan. Your key is used. Off by default, menu > Adventure > Dungeons."),
                dungeons, new Choice(() -> s.dungeonParty, v -> s.dungeonParty = v),
                new Tip(L.t("Join my party, Join my clan"), L.t("Only with the key in your inventory, and never during a fight.")),
                new Tip(L.t("Dungeon password"), L.t("Private dungeons too, once you wrote their password in the same place.")),
                new Tip(L.t("[Turn off]"), L.t("Click it in the chat after an automatic trip."))));
        list.add(new Feature("2.3.5", "minecraft:iron_door", L.t("Leave finished dungeons"),
                L.t("Dungeon won, rewards given: /exit is sent for you, and you stay where the server puts you. Off by default."),
                null, new Choice(() -> s.dungeonExit, v -> s.dungeonExit = v)));
        list.add(new Feature("2.3.5", "minecraft:clock", L.t("Time in the chat"),
                L.t("Your local time in front of each message. Off by default, menu > Chat > History and time."),
                null, new Choice(() -> s.chatTime, v -> {
                    s.chatTime = v;
                    Minecraft.getInstance().gui.getChat().rescaleChat();
                })));
        list.add(new Feature("2.3.5", "minecraft:gold_block", L.t("Back to the Money Tournament"),
                L.t("When your next fight is ready, a window in the middle of the screen takes you to its NPC in one click. A second option, off by default, goes there without asking."),
                null, new Choice(() -> s.fightPopup, v -> s.fightPopup = v)));
        list.add(new Feature("2.3", "minecraft:ender_eye", steady,
                L.t("The camera no longer moves at each step, nor when you take a hit or charge your ki. In first and third person, with or without the mod camera. Scripted scenes keep their movement."),
                steady, new Choice(() -> s.steadyCamera, v -> s.steadyCamera = v,
                L.t("The view stays still when you walk or get hit"),
                L.t("The view moves with your steps and the hits"), SetupArt::steady),
                new Tip(steady, L.t("Off by default. Menu > View & screen > Steady camera. Your Minecraft options are not changed."))));
        String listings = L.t("Auction house listings");
        list.add(new Feature("2.3", "minecraft:bell", L.t("Listings you can read"),
                L.t("Items put up for sale show their real colors in the chat, without the stray letters. Same player, same item: one line with a counter (x2, x3...) for 30 seconds, instead of a full chat."),
                listings, new Choice(() -> s.listingRepeats, v -> s.listingRepeats = v),
                new Tip("x2, x3...", L.t("The same listing again: only its counter grows."))));
        list.add(new Feature("2.3", "minecraft:gold_ingot", L.t("Your listings, your prices"),
                L.t("In the Sell menu, Listings tab: choose which items show in the chat when someone lists them, and a price for one item. A sound rings as soon as one is listed at that price or less."),
                listings, new Choice(() -> false, v -> { }, null, null, null, null, from -> new ListingScreen(false)),
                new Tip(L.t("Sell > Listings"), L.t("Click an item to hide it from the chat or set a price alert.")),
                new Tip(L.t("Search a word"), L.t("The first card covers every name with that word."))));
        list.add(new Feature("2.3", "minecraft:wheat", L.t("Farm in the background"),
                L.t("In /farms with the auto click on (B), you can switch to another window: the pause menu no longer opens and the farm goes on. No more F3+P. Only there."),
                null, new Choice(() -> s.farmFocus, v -> s.farmFocus = v)));
        list.add(new Feature("2.3", "minecraft:cobblestone", L.t("Auras without stones"),
                L.t("Removes the small stones that rise from the ground around your aura. Also in the photo mode panel. Off by default."),
                null, new Choice(() -> s.hideAuraRocks, v -> s.hideAuraRocks = v)));
        list.add(new Feature("2.3", "minecraft:glowstone_dust", L.t("A clear view in first person"),
                L.t("Your own aura no longer covers your screen in first person. Others keep theirs, and third person does not change. A second option does it only while you fly. Menu > View & screen > Auras."),
                null, new Choice(() -> s.hideOwnAura, v -> s.hideOwnAura = v)));
        list.add(new Feature("2.3", "minecraft:shield", L.t("Both hands refill"),
                L.t("The off hand now does it too: it shows your total, and the next stack comes when the last one runs out."),
                null, new Choice(() -> s.handRefill, v -> s.handRefill = v)));
        list.add(new Feature("2.3", "minecraft:sugar", L.t("Smoother in a crowd"),
                L.t("Places full of players, like the spawn, take much less work to draw, above all with shaders: characters, hair, capes, worn items, aura particles. Nothing is removed: the picture stays the same. Automatic, nothing to set."),
                null, null));
        list.add(new Feature("2.3", "minecraft:name_tag", L.t("A clearer name"),
                L.t("The mod is now called ZenkaiSMP Utilities (Unofficial): it is made by a player, not by the server. Your settings, wheels and keys are kept."),
                null, null));
        list.add(new Feature("2.2.5", "minecraft:netherite_hoe", L.t("Smaller ki weapons"),
                L.t("In first person, your ki blade, scythe or claw can hide the screen: choose its size, down to hidden. Only for you, others see it as usual. Menu > View & screen > Ki weapons."),
                null, new Choice(new Range(L.t("Size"), 0, 100, 1, "%", () -> s.kiWeaponView, v -> s.kiWeaponView = v))));
        list.add(new Feature("2.2.5", "dragonminez:senzu_bean", L.t("Your hand refills itself"),
                L.t("Two stacks of senzus? Your hand shows 128. And when a stack runs out, the next one comes to your hand. Not if you drop it or put it away yourself."),
                L.t("Item in hand"), new Choice(() -> s.handRefill, v -> s.handRefill = v,
                L.t("The next stack comes to your hand"),
                L.t("You take the next stack yourself"), SetupArt::refill),
                new Tip(L.t("Refill my hand"), L.t("On by default. Menu > Adventure > DMZ party."))));
        list.add(new Feature("2.2.5", "minecraft:writable_book", L.t("The chat follows you"),
                L.t("Changing lobby or teleporting no longer empties the chat. It also stays if you leave and come back, until you close the game."),
                talk, new Choice(() -> s.keepChat, v -> s.keepChat = v)));
        list.add(new Feature("2.2", "minecraft:hopper", L.t("All the auto menus in one place"),
                L.t("The Sell icon of the mod menu becomes Auto menus: sell, smelt, blocks, recipes, chests and planets. Auto craft and Planets also join your wheel."),
                L.t("Workshop"), null,
                new Tip(L.t("Auto menus"), L.t("On the home page of the mod menu, on your wheel, or with /zmpuauto. One click opens each menu."))));
        list.add(new Feature("2.2", "minecraft:experience_bottle", L.t("Mastery bar"),
                L.t("Your current form and its mastery replace the XP bar, live. Without a form, the XP bar comes back."),
                L.t("Interface"), new Choice(() -> s.masteryBar, v -> s.masteryBar = v,
                L.t("The bar shows your form and its mastery"),
                L.t("The bar shows your experience"), SetupArt::mastery),
                new Tip(L.t("Mastery bar"), L.t("Off by default. Menu > View & screen > On-screen elements. It moves and resizes with the XP bar."))));
        list.add(new Feature("2.2", "minecraft:crafting_table", L.t("Your saved recipes"),
                L.t("Save any recipe from a crafting table, server ones included. Your workshop then crafts it in any quantity, and each account has its own list."),
                L.t("Workshop"), new Choice(() -> s.blockButton, v -> s.blockButton = v),
                new Tip(L.t("Save this recipe"), L.t("Place the recipe on a crafting table, then click the button above it.")),
                new Tip("/zmpuautocraft", L.t("Third tab of the workshop. Auto crafts a recipe when your inventory is full."))));
        list.add(new Feature("2.2", "minecraft:chest", L.t("Your chests in the workshop"),
                L.t("Choose the chests of your base: the workshop counts their materials with yours, and shows how many of each recipe you could craft."),
                L.t("Workshop"), new Choice(() -> s.chestButton, v -> s.chestButton = v),
                new Tip(L.t("Count in the workshop"),
                L.t("Open a chest, then click the button above it. Its content is read again each time you open it.")),
                new Tip(L.t("Chests"), L.t("Fourth tab of the workshop: all your materials, and where they are. To craft, take them with you."))));
        list.add(new Feature("2.2", "minecraft:name_tag", L.t("Hide my own name"),
                L.t("In F5, your name, rank and title no longer show above you. You still see those of other players, and they still see yours."),
                L.t("Interface"), new Choice(() -> s.hideOwnName, v -> s.hideOwnName = v),
                new Tip(L.t("Hide my own name"), L.t("Off by default. Menu > View & screen > On-screen elements."))));
        list.add(new Feature("2.2", "minecraft:filled_map", L.t("Better lobby map"),
                L.t("/lobbymap joins your wheel. On the map: favorite NPCs and last visited in the bottom bar, one click to teleport. Any NPC can go on a wheel."),
                L.t("Lobby map"), new Choice(() -> s.lobbyMapExtras, v -> s.lobbyMapExtras = v),
                new Tip(L.t("The star"), L.t("In the list of the map: adds the NPC to your favorites.")),
                new Tip(L.t("Add to the wheel"), L.t("Click an NPC: the button is under the question. The wheel then takes you there directly."))));
        list.add(new Feature("2.2", "minecraft:iron_block", L.t("Ingots into blocks"),
                L.t("The smelt menu becomes a workshop. The switch: when your inventory is full, ingots, raw ores, gems, coal... become blocks by themselves. Needs /craft, from the Patroller rank. Without it: a button on crafting tables."),
                L.t("Workshop"), new Choice(() -> s.autoBlocks, v -> {
            s.autoBlocks = v;
            BlockEngine.retry();
        }, L.t("Full inventory: ingots become blocks"),
                L.t("You make your blocks yourself"), SetupArt::blocks),
                new Tip("/zmpublocks", L.t("Choose how many blocks to make, like for smelting.")),
                new Tip(L.t("Automatic blocks"), L.t("Off by default. Menu > Items & money > Workshop."))));
        list.add(new Feature("2.2", "minecraft:ender_eye", L.t("Destroyed planets"),
                L.t("Every planet you destroy is kept, with its loot, from one session to the next. /zmpuplanets shows it by planet, by loot or in order: today, 7 days, 30 days or everything."),
                L.t("Planets"), new Choice(() -> s.planetTracker, v -> s.planetTracker = v,
                L.t("Planets and loot are counted for you"),
                L.t("Nothing is counted"), SetupArt::planets),
                new Tip("/zmpuplanets", L.t("Your history. Also: menu > Adventure > Destroyed planets.")),
                new Tip(L.t("Click a planet or a loot"), L.t("Its totals open on the right."))));
        list.add(new Feature("2.2", "minecraft:compass", L.t("Three wheels to choose from"),
                L.t("The server's wheel, the mod's first wheel, and a new one: the seven Dragon Balls. All three can take the colors of your menu theme, or your own."),
                null, new Choice(wheelStyle())));
        list.add(new Feature("2.2", "minecraft:red_bed", L.t("Your homes in the wheel"),
                L.t("Aim at the Home shortcut and keep pushing outwards: the list of your own homes opens. Release on one to go there. It follows /sethome and /delhome."),
                null, new Choice(() -> s.wheelHomes, v -> {
            s.wheelHomes = v;
            if (v) Homes.refresh();
        })));
        list.add(new Feature("2.2", "minecraft:magenta_dye", L.t("Your own colors"),
                L.t("One color or a gradient, for the menus and for the wheels. Menu > My style > Themes, sounds, icons."),
                null, new Choice(() -> false, v -> { }, null, null, null, null, ColorScreen::new)));
        list.add(new Feature("2.2", "minecraft:item_frame", L.t("An editor out of your way"),
                L.t("Interface editor: drag its panel by the title, resize it by the corner, or fold it. Elements now have real names and a list to pick from."),
                null, null));
        list.add(new Feature("2.2", "minecraft:glass", L.t("See what you move"),
                L.t("An element that is not on screen, like the beam clash, gets an example at its place: set it up before the fight. The editor also tells you when it shows."),
                null, new Choice(() -> s.editorPreview, v -> s.editorPreview = v)));
        list.add(new Feature("2.2", "minecraft:spyglass", L.t("Zoom out of first person"),
                L.t("In first person, zoom key + wheel glides out to the mod camera, and back in when you zoom all the way. Opening the menu no longer changes your view."),
                null, new Choice(() -> s.zoomFromFirst, v -> s.zoomFromFirst = v)));
        list.add(new Feature("2.2", "minecraft:lectern", L.t("Chat tabs"),
                L.t("Open the chat: tabs appear above it. All shows everything, the second one only your clan, your private messages and your DMZ party. Up to 5 tabs, each with your choice of messages."),
                talk, new Choice(() -> s.chatTabs, v -> {
            s.chatTabs = v;
            if (Minecraft.getInstance().level != null) ChatTabs.select(0);
        }, L.t("Click a tab above the open chat"),
                L.t("A single chat, with everything"), SetupArt::tabs),
                new Tip(L.t("Open the chat, click a tab"), L.t("+ adds one. Right click: its name and its messages."))));
        list.add(new Feature("2.2", "minecraft:poppy", L.t("Emote bar"),
                L.t("The server's emotes, just above the typing line: one click and it is in your message. The bar follows the ones players use the most."),
                talk, new Choice(() -> s.emoteBar, v -> s.emoteBar = v,
                L.t("One click adds the emote"),
                L.t("You type its code yourself"), SetupArt::emotes),
                new Tip(L.t("Emote bar"), L.t("Click one to add it. Hover: its code.")),
                new Tip(L.t("Right click the bar, or +"), L.t("Choose your emotes, drag them in your order, and set the opacity."))));
        list.add(new Feature("2.2", "minecraft:paper", L.t("Copy the chat"),
                L.t("Drag the mouse over the open chat to select text, then Ctrl+C or the Copy button. Links and names still work with a simple click."),
                talk, null,
                new Tip(L.t("Drag over the chat"), L.t("Selects text. Ctrl+C copies it."))));
        list.add(new Feature("2.2", "minecraft:bookshelf", L.t("Longer chat history"),
                L.t("Scroll much further up: 1000 messages instead of 100. From 100 to 3000 in menu > Chat > History and time, lower on a small PC."),
                talk, new Choice(new Range("", Settings.MIN_HISTORY, Settings.MAX_HISTORY, 100, "", () -> s.chatHistory, v -> s.chatHistory = v)),
                new Tip(L.t("Messages kept"), L.t("Menu > Chat > History and time: how far up you can scroll."))));
        list.add(new Feature("2.1", "minecraft:item_frame", L.t("Simpler menus"),
                L.t("Three families: Visual, Tools, Social and info. The usual settings come first, and a click on an arrow opens the advanced ones. All your settings are kept."),
                null, null));
        list.add(new Feature("2.1", "minecraft:book", L.t("Update history"),
                L.t("Keep scrolling here: the previous updates are listed below, from the newest to the oldest."),
                null, null));
        list.add(new Feature("2.1", "minecraft:brush", L.t("Menu themes"),
                L.t("Each Legendary trophy of /trophies unlocks a theme for all the mod's menus: same background, same frame. The mod reads yours by itself when you join."),
                L.t("Customize"), new Choice(Theme::on, v -> { },
                L.t("Your theme is on every menu"),
                L.t("Unlocked by your Legendary trophies"), SetupArt::themes, null, CustomScreen::new),
                new Tip(L.t("Menu > My style > Themes, sounds, icons"),
                        L.t("Pick an unlocked theme. A padlock shows what to do to earn it.")),
                new Tip("/trophies", L.t("No need to open it: your trophies are read once at each launch."))));
        list.add(new Feature("2.1", "minecraft:bell", L.t("Your sounds and icons"),
                L.t("Choose the sounds of the wheel, the clicks and the fight alert, with a preview and a volume slider. Click any icon of the menu or of your wheels to change it."),
                L.t("Customize"), new Choice(() -> false, v -> { }, null, null, null, null, CustomScreen::new),
                new Tip(L.t("Sounds"), L.t("A name chooses the sound, the speaker only plays it.")),
                new Tip(L.t("Icons"), L.t("Click one, then pick another in the small window."))));
        list.add(new Feature("2.1", "minecraft:golden_sword", L.t("Saga quests in a row"),
                L.t("Start a saga quest once. The mod then claims the rewards and starts the next quest for you, until the end of the saga. You only fight."),
                L.t("Sagas"), new Choice(() -> s.sagaChain, v -> s.sagaChain = v,
                L.t("The next quest starts by itself"),
                L.t("You open the quest menu each time"), SetupArt::saga),
                new Tip(L.t("Menu > Adventure > Sagas"),
                        L.t("Turn it on, start a saga quest, and play. Also in the quest menu: the big Auto saga button.")),
                new Tip("/zmpusaga", L.t("Stops the saga, or resumes it."))));
        list.add(new Feature("2.1", "minecraft:furnace", L.t("Auto smelt"),
                L.t("/zmpuautosmelt opens a menu with everything you can smelt. Choose stacks or exact quantities: each item is taken in hand and smelted with /smelt. Needs a rank with /smelt."),
                L.t("Workshop"), null,
                new Tip(L.t("Second wheel"), L.t("Auto smelt is already there, one click away.")),
                new Tip("/zmpuautosmelt", L.t("- and + choose how much, a click on a card gives the exact quantity."))));
        list.add(new Feature("2.1", "minecraft:clock", L.t("No more pack loading"),
                L.t("The server's texture pack is loaded with the game and stays loaded when you leave and come back. The red loading screen only returns when the pack is updated."),
                L.t("Start"), new Choice(() -> s.keepPack, v -> s.keepPack = v),
                new Tip(L.t("Menu > Settings > Connection and pack"),
                        L.t("On by default. The main menu keeps the server's textures; solo worlds and other servers do not."))));
        list.add(new Feature("2.1", "minecraft:compass", L.t("The server's wheel"),
                L.t("Your wheels now look and sound like the server's (X key), and you can have 20 of them. The switch: left click shows the previous wheel."),
                null, new Choice(() -> s.wheelLeftBack, v -> s.wheelLeftBack = v)));
        list.add(new Feature("2.1", "minecraft:spyglass", L.t("OptiFine zoom"),
                L.t("Hold a key to see far away. It has no key yet: choose yours. Strength: menu > View & screen > Zoom."),
                L.t("OptiFine zoom"), new Choice(() -> !ClientEvents.LOOK.isUnbound(), v -> { },
                L.t("Hold your key to see far away"),
                L.t("Choose a key, or leave it off"), SetupArt::zoom, ClientEvents.LOOK, null),
                new Tip(L.t("Menu > View & screen > Zoom"),
                        L.t("Choose the key. While held, what you aim at comes closer.")),
                new Tip(L.t("Strength"), L.t("From x2 to x10, just below the key."))));
        list.add(new Feature("2.1", "minecraft:painting", L.t("Discreet announcements"),
                L.t("The big on-screen announcements become small and see-through during a fight. Exact size and opacity: menu > View & screen > On-screen announcements."),
                L.t("Alerts"), new Choice(() -> s.announceScale < 1 || s.announceAlpha < 1, v -> {
            // Already on: keep the size and opacity chosen in the menu.
            if (v && (s.announceScale < 1 || s.announceAlpha < 1)) return;
            s.announceScale = v ? 0.6 : 1;
            s.announceAlpha = v ? 0.4 : 1;
        }, L.t("Small and see-through in combat"),
                L.t("Always big, even in combat"), SetupArt::announce),
                new Tip(L.t("On-screen announcements"), L.t("Menu > View & screen > On-screen announcements: size, opacity, only in combat or always."))));
        list.add(new Feature("2.1", "minecraft:oak_sign", L.t("Clean chat"),
                L.t("Hide the repeated server messages, each with its own switch: clans, gem shop, dungeons... Nothing is hidden until you choose."),
                "Chat", new Choice(() -> !s.hiddenAds.isEmpty(), v -> { },
                L.t("The announcements you chose are hidden"),
                L.t("Choose what you no longer want to see"), SetupArt::ads, null, AdScreen::new),
                new Tip(L.t("Server announcements"), L.t("Menu > Chat > Server announcements: one switch for each kind of message."))));
        list.add(new Feature("0", "minecraft:glass_pane", "Borderless",
                L.t("Full screen window without borders: fast Alt+Tab."),
                null, new Choice(() -> s.borderless, Borderless::set,
                L.t("Full screen, and fast Alt+Tab"),
                L.t("The game's normal window"), SetupArt::borderless)));
        list.add(new Feature("2.0", "minecraft:bell", L.t("Fight alert"),
                L.t("A big banner and a sound as soon as you can fight again: Money Tournament and Christmas fights."),
                L.t("Alerts"), new Choice(() -> s.fightAlert, v -> s.fightAlert = v,
                L.t("You are told as soon as the wait is over"),
                L.t("You watch the time yourself"), SetupArt::alert),
                new Tip("Money Tournament", L.t("After a fight, the mod counts the wait for you, even in a menu.")),
                new Tip(L.t("No Christmas fight left?"), L.t("No alert until your next fight.")),
                new Tip(L.t("Fight alert"), L.t("Menu > Adventure > Tournaments and fights: turn it on or off."))));
        list.add(new Feature("2.0", "minecraft:spyglass", L.t("Move in photo mode"),
                L.t("Move it (C) keeps the camera still while you walk, attack or play an animation. The photo key brings the camera back."),
                null, null));
        list.add(new Feature("2.0", "minecraft:ender_eye", L.t("Turn your head in free view"),
                L.t("Hold the zoom key and move the mouse: only the head turns, on your screen. The wheel alone still zooms."),
                null, null));
        list.add(new Feature("2.0", "minecraft:gold_ingot", L.t("New sell menu"),
                L.t("It now looks like the server market: cards, search, sorting, and items picked from your inventory."),
                L.t("Selling"), null,
                new Tip(L.t("Menu > Items & money > Auto sell"),
                        L.t("Click an item, choose the lot size, type the price.")),
                new Tip(L.t("- and + on a card"),
                        L.t("How many lots to sell. Hold Shift for none or all.")),
                new Tip(L.t("Click a card"),
                        L.t("Change its price, compare the description or forget it."))));
        list.add(new Feature("2.0", "minecraft:gold_block", L.t("Auto sell from the auction house"),
                L.t("The Auto sell button at the top left of /ah opens the sell menu."),
                L.t("Selling"), new Choice(() -> s.marketButton, v -> s.marketButton = v),
                new Tip(L.t("Auto sell button in /ah"),
                        L.t("Opens the sell menu. Back returns to the auction house."))));
        list.add(new Feature("2.0", "minecraft:writable_book", L.t("Chat filter"),
                L.t("Replaces swear words and insults with asterisks (*) in the chat. English, Spanish, Portuguese, French."),
                "Chat", new Choice(() -> s.chatFilter, v -> s.chatFilter = v,
                L.t("Swear words become *****"),
                L.t("The chat is left as it is"), SetupArt::chat),
                new Tip(L.t("Chat filter"), L.t("Menu > Chat > Chat filter: swear words become asterisks."))));
        list.add(new Feature("2.0", "minecraft:player_head", L.t("Ignored players"),
                L.t("Their messages no longer appear. Use menu > Chat > Ignored players or type /ignore NAME, and add a note to remember why."),
                "Chat", new Choice(() -> s.ignoreOn, v -> s.ignoreOn = v),
                new Tip(L.t("/ignore NAME"), L.t("Hides all the messages of this player.")),
                new Tip(L.t("Menu > Chat > Ignored players"), L.t("Pick a player, write a note, unblock."))));
        list.add(new Feature("2.0", "minecraft:nether_star", L.t("Menu from the wheel"),
                L.t("/zmputils opens the mod menu, from the chat or a wheel. A shortcut was added to your wheel if it had room."),
                null, null));
        String clean = L.t("Cleaner screen");
        list.add(new Feature("2.0", "minecraft:paper", L.t("Hide the chat warning"),
                L.t("No more Chat messages can't be verified banner when you join."),
                clean, new Choice(() -> s.hideChatWarning, v -> s.hideChatWarning = v),
                new Tip(L.t("Menu > Chat > Server announcements"),
                        L.t("Hidden by default. You can bring it back."))));
        list.add(new Feature("2.0", "minecraft:map", L.t("Hide the quests"),
                L.t("Removes Story Quest and Side Quest from the right of the screen."),
                clean, new Choice(() -> s.hideStoryQuest && s.hideSideQuest, v -> s.hideStoryQuest = s.hideSideQuest = v),
                new Tip("Story Quest / Side Quest", L.t("Menu > View & screen > On-screen elements: hide one or both."))));
        list.add(new Feature("2.0", "minecraft:book", L.t("Hide the Press O reminder"),
                L.t("Press O to check your missions never comes back. The book stays."),
                clean, new Choice(() -> s.hideMissionsHint, v -> s.hideMissionsHint = v),
                new Tip(L.t("Press O reminder"), L.t("Menu > View & screen > On-screen elements: hide it for good."))));
        list.add(new Feature("2.0", "minecraft:knowledge_book", L.t("Hide the missions book"),
                L.t("Removes the book and its key (O) from the bottom right of the screen. The key still opens your missions."),
                clean, new Choice(() -> s.hideMissionsBook, v -> s.hideMissionsBook = v,
                L.t("No more book, the O key still works"),
                L.t("The book stays at the bottom right"), SetupArt::book),
                new Tip(L.t("Missions book"), L.t("Menu > View & screen > On-screen elements: hide the book and its key (O)."))));
        // Version 1.3, from the author's announcement. No written trace of earlier versions.
        list.add(new Feature("1.3", "minecraft:ender_chest", L.t("Back to vaults"),
                L.t("Escape in a vault goes back to the vault menu."),
                null, new Choice(() -> s.vaultBack, v -> s.vaultBack = v)));
        list.add(new Feature("1.3", "minecraft:clock", L.t("Time rift loading screen"),
                L.t("A game loading screen replaces the black screen during the trip back to the time rifts."),
                null, new Choice(() -> s.riftBlack, v -> s.riftBlack = v)));
        list.add(new Feature("1.3", "minecraft:compass", L.t("More wheels"),
                L.t("Up to 8 wheels at the time: + adds one, - deletes it, right click shows the next one."), null, null));
        list.add(new Feature("1.3", "minecraft:spyglass", L.t("Photo mode"),
                L.t("Hides the interface and frees the camera for your screenshots. F6 by default."), null, null));
        list.add(new Feature("1.3", "minecraft:gold_ingot", L.t("Sell in a row"),
                L.t("Sells a whole inventory of keys at the auction house, one lot after the other."), null, null));
        list.add(new Feature("1.3", "minecraft:nether_star", L.t("Setup guide"),
                L.t("An animated guide at the first launch, to choose your options."), null, null));
        list.add(new Feature("1.3", "minecraft:writable_book", L.t("Spanish and Portuguese"),
                L.t("The mod speaks two more languages."), null, null));
        return list;
    }

    /** Wheel style, also in the first setup. */
    static Cycle wheelStyle() {
        Settings s = Settings.get();
        return new Cycle(() -> WheelSkin.name(s.wheelStyle), () -> s.wheelStyle = (s.wheelStyle + 1) % WheelSkin.COUNT);
    }

    /** Features with a drawn choice, for the first setup. */
    public static List<Feature> choices() {
        List<Feature> list = all();
        list.removeIf(f -> f.choice() == null || f.choice().picture() == null);
        return list;
    }

    /** Tutorial tips, grouped by page. */
    static Map<String, List<Feature>> pages() {
        Map<String, List<Feature>> pages = new LinkedHashMap<>();
        for (Feature f : all()) {
            if (f.page() != null && f.tips().length > 0) pages.computeIfAbsent(f.page(), k -> new ArrayList<>()).add(f);
        }
        return pages;
    }

    /** News that arrived after version "seen", up to and including "upTo". */
    public static List<Feature> news(String seen, String upTo) {
        List<Feature> list = all();
        list.removeIf(f -> !NewsLogic.isNew(f.since(), seen, upTo));
        return list;
    }

    /** Most recent version of the list, even when it is not out yet. */
    static String newest() {
        String newest = NewsLogic.FIRST;
        for (Feature f : all()) if (NewsLogic.compare(f.since(), newest) > 0) newest = f.since();
        return newest;
    }

    /** All the news up to and including "upTo", from the most recent version to the oldest. */
    static List<Feature> history(String upTo) {
        List<Feature> list = news("0", upTo);
        list.sort((a, b) -> NewsLogic.compare(b.since(), a.since()));
        return list;
    }

    /** Like current(), except for 2.3.7: some players already saw the news of its test build, under the same number. */
    public static String edition() {
        return current().equals("2.3.7") ? "2.3.7 final" : current();
    }

    public static void markSeen() {
        Settings.get().seenVersion = current();
        Settings.get().seenNews = edition();
    }

    private static String current;

    /** Installed version of the mod. */
    public static String current() {
        if (current == null) {
            String found = ModList.get().getModContainerById(ZenkaiSMPUtilities.ID)
                    .map(mod -> mod.getModInfo().getVersion().toString()).orElse("");
            current = NewsLogic.valid(found) ? found : NewsLogic.FIRST;
        }
        return current;
    }
}

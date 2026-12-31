package fr.zenkaismputilities.menu;

import fr.zenkaismputilities.ClientEvents;
import fr.zenkaismputilities.camera.FreeLook;
import fr.zenkaismputilities.camera.PhotoMode;
import fr.zenkaismputilities.camera.Zoom;
import fr.zenkaismputilities.chat.AdScreen;
import fr.zenkaismputilities.chat.ChatTabs;
import fr.zenkaismputilities.chat.ChatTabsScreen;
import fr.zenkaismputilities.chat.EmoteScreen;
import fr.zenkaismputilities.chat.Emotes;
import fr.zenkaismputilities.chat.Heart;
import fr.zenkaismputilities.chat.HeartLogic;
import fr.zenkaismputilities.chat.IgnoreScreen;
import fr.zenkaismputilities.chat.MentionScreen;
import fr.zenkaismputilities.combat.Follow;
import fr.zenkaismputilities.combat.StableFlight;
import fr.zenkaismputilities.core.Borderless;
import fr.zenkaismputilities.core.KeyLabels;
import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.core.Profiles;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.core.UpdateNotice;
import fr.zenkaismputilities.craft.BlockEngine;
import fr.zenkaismputilities.craft.KeyForgeScreen;
import fr.zenkaismputilities.craft.SmeltScreen;
import fr.zenkaismputilities.form.FormLook;
import fr.zenkaismputilities.form.FormLookScreen;
import fr.zenkaismputilities.form.FormScreen;
import fr.zenkaismputilities.form.Forms;
import fr.zenkaismputilities.hud.HudEditor;
import fr.zenkaismputilities.hud.HudLayout;
import fr.zenkaismputilities.hud.HudProfileScreen;
import fr.zenkaismputilities.item.DropScreen;
import fr.zenkaismputilities.item.Senzuwarma;
import fr.zenkaismputilities.item.SenzuwarmaScreen;
import fr.zenkaismputilities.market.BuyLogic;
import fr.zenkaismputilities.market.ListingScreen;
import fr.zenkaismputilities.market.SellRules;
import fr.zenkaismputilities.spell.SpellColorScreen;
import fr.zenkaismputilities.spell.SpellLogic;
import fr.zenkaismputilities.spell.SpellPresetScreen;
import fr.zenkaismputilities.spell.SpellPresets;
import fr.zenkaismputilities.travel.AutoJoin;
import fr.zenkaismputilities.travel.DungeonLogic;
import fr.zenkaismputilities.travel.Dungeons;
import fr.zenkaismputilities.travel.Homes;
import fr.zenkaismputilities.travel.RiftLogic;
import fr.zenkaismputilities.ui.ColorScreen;
import fr.zenkaismputilities.market.SellScreen;
import fr.zenkaismputilities.ui.CustomScreen;
import fr.zenkaismputilities.ui.Motion;
import fr.zenkaismputilities.ui.Ui;
import fr.zenkaismputilities.wardrobe.LimbLogic;
import fr.zenkaismputilities.wardrobe.Limbs;
import fr.zenkaismputilities.wardrobe.Preview;
import fr.zenkaismputilities.wardrobe.Wardrobe;
import fr.zenkaismputilities.wardrobe.WardrobeScreen;
import fr.zenkaismputilities.wheel.WheelEditor;
import fr.zenkaismputilities.wheel.WheelSkin;
import fr.zenkaismputilities.world.DragonBalls;
import fr.zenkaismputilities.world.DragonScreen;
import fr.zenkaismputilities.world.PlanetScreen;
import java.util.List;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;

/** All the settings, one method per subject. MenuMap says where each one is shown. */
public abstract class ConfigTabs extends ConfigRows {
    public static final int KEYS = 11, SKINS = 12, COMBAT = 13;
    boolean copied;

    /** The settings of a tab: these numbers start the identifiers of the favourites, they never change. */
    final void build(int tab) {
        Settings s = Settings.get();
        switch (tab) {
            case 0 -> camera(s);
            case 1 -> hud(s);
            case 2 -> wheels(s);
            case 4 -> automatic(s);
            case 7 -> chat(s);
            case KEYS -> keys();
            case SKINS -> skins(s);
            case COMBAT -> {
                forms();
                fights(s);
            }
            case 6 -> menus();
            case 9 -> looks();
            default -> about(s);
        }
    }

    private static String stableName(int mode) {
        return switch (mode) {
            case StableFlight.COMBAT -> L.t("Combat only");
            case StableFlight.SEARCH -> L.t("Search only");
            default -> L.t("Combat and search");
        };
    }

    private static String followName(int mode) {
        return switch (mode) {
            case Follow.SAFE -> L.t("Skill-safe");
            case Follow.KEY -> "Instant Transmission";
            case Follow.OFF -> L.t("Never");
            default -> L.t("2 right clicks");
        };
    }

    private void camera(Settings s) {
        Settings.Profile p = s.profile();
        toggle(L.t("Mod camera"), s.cameraModule, L.t(
                "OFF: the camera and F5 are exactly those of the game. Lock-on, view lock, free view and zoom still work, with their options below."),
                () -> {
                    FreeLook.stop();
                    s.cameraModule = !s.cameraModule;
                });
        toggle(L.t("Steady camera"), s.steadyCamera, L.t(
                "The camera no longer moves at each step, nor when you take a hit or charge your ki. Also works without the mod camera."),
                () -> s.steadyCamera = !s.steadyCamera);
        toggle(L.t("Smooth fights"), s.smoothFights, L.t(
                "Nothing shakes your view any more: hits, explosions, beam clash, mental training. The camera no longer zooms in and out near the ground. With the lock-on, the view turns to your target smoothly, even glued to it. Your steps are not changed."),
                () -> s.smoothFights = !s.smoothFights);
        if (!s.cameraModule) {
            // Disabled: the framing settings would have no effect, so they are hidden. These do not touch the game views.
            toggle(L.t("Never force my F5"), s.gameViewLock, L.t(
                    "Transformations, attacks and scenes no longer push you into third person. Only your F5 key changes the view, and its framing stays the one of the game."),
                    () -> s.gameViewLock = !s.gameViewLock);
            toggle(L.t("Free view"), s.gameFreeView, L.t("Its key turns around your character, then your view comes back as it was."),
                    () -> {
                        FreeLook.stop();
                        s.gameFreeView = !s.gameFreeView;
                    });
            opticZoom(s);
            return;
        }
        button("Mode", modeName(s.mode), L.t("Three camera presets. Each keeps its own framing, zoom and FOV."),
                () -> s.mode = (s.mode + 1) % 3);
        toggle("Shift lock", s.enabled, L.t("Turns on the mod's third person camera. OFF gives the game's normal back view."),
                () -> s.enabled = !s.enabled);
        slider("Zoom", p.distance, Settings.MIN_DISTANCE, Settings.MAX_DISTANCE,
                L.t("Distance between the camera and your character."),
                v -> p.distance = v, v -> String.format("%.1f", v));
        slider(L.t("Lower by"), p.screenPos, 0, 0.9,
                L.t("How low your character sits on screen."),
                v -> p.screenPos = v, Ui::percent);
        slider(L.t("Sideways"), p.side, -0.6, 0.6,
                L.t("Moves your character left or right (over the shoulder)."),
                v -> p.side = v, Ui::percent);
        slider("FOV", p.fov, 30, 110, L.t("Field of view: higher shows more around you."), v -> p.fov = v, Ui::whole);
        opticZoom(s);
        toggle(L.t("Body follows camera"), s.alignBody, L.t("Your body always faces where the camera looks."),
                () -> s.alignBody = !s.alignBody);
        toggle(L.t("F5 view lock"), s.lockView, L.t(
                "Stops the game or other mods from changing your view. It is also restored when you come back."),
                () -> s.lockView = !s.lockView);
        button(L.t("Free view"), s.freeViewToggle ? L.t("Toggle")
                : L.t("Hold"), L.t("Hold: active while the key is down. Toggle: press once to enter, once to leave."),
                () -> {
                    FreeLook.stop();
                    s.freeViewToggle = !s.freeViewToggle;
                });
        slider(L.t("Responsiveness"), p.smoothing, 2, 30,
                L.t("How fast the camera reaches new settings. Low is smooth, high is snappy."),
                v -> p.smoothing = v, Ui::whole);
        slider(L.t("Zoom speed"), s.zoomStep, 0.05, 0.4,
                L.t("How much each wheel notch zooms."),
                v -> s.zoomStep = v, Ui::percent);
        toggle(L.t("Zoom lock"), s.zoomLocked, L.t("The mouse wheel no longer changes the normal camera zoom."),
                () -> s.zoomLocked = !s.zoomLocked);
        toggle(L.t("Zoom needs key"), s.zoomNeedsCtrl, L.t(
                "ON: zoom only while the zoom key is held, so the wheel still changes your hotbar slot."),
                () -> s.zoomNeedsCtrl = !s.zoomNeedsCtrl);
        toggle(L.t("Zoom out of first person"), s.zoomFromFirst, L.t(
                "In first person, zoom key + wheel glides out to the mod camera, and back in when you zoom all the way."),
                () -> s.zoomFromFirst = !s.zoomFromFirst);
        toggle(L.t("Invert zoom"), s.invertZoom,
                L.t("Reverses the wheel direction for zooming."),
                () -> s.invertZoom = !s.invertZoom);
        reset(L.t("Reset this mode"), L.t("Framing, zoom, FOV and responsiveness of the current mode only."), s::resetCurrent);
    }

    private void hud(Settings s) {
        button(L.t("Move & resize elements"), "", L.t("Opens the editor: drag elements, resize them with the wheel."),
                () -> open(new HudEditor()));
        button(L.t("Interface profiles"), "",
                L.t("Save your interface, send it to a friend as a text, or import one. It fits your screen by itself."),
                () -> open(new HudProfileScreen()));
        slider(L.t("All elements size"), s.hudScale, 0.5, 2.0,
                L.t("Size of the whole interface at once."),
                v -> s.hudScale = v, Ui::percent);
        slider(L.t("Interface opacity"), s.hudOpacity, 0.1, 1.0, L.t(
                "Transparency of the game interface. Each element can also be set in the editor."),
                v -> s.hudOpacity = v, Ui::percent);
        toggle("Borderless", s.borderless, L.t("Full screen window without borders: fast Alt+Tab."), Borderless::toggle);
        toggle(L.t("HDR friendly"), s.borderlessHdr, L.t("With Borderless: keeps Windows HDR by making the window one pixel taller."),
                () -> s.borderlessHdr = !s.borderlessHdr);
        slider(L.t("Announcement size"), s.announceScale, 0.3, 1.0, L.t(
                "Big titles of the server, saga cards, regions, invasions, trophies and the fight alert."),
                v -> s.announceScale = v, Ui::percent);
        slider(L.t("Announcement opacity"), s.announceAlpha, 0, 1.0, L.t("Lower: you see the fight through them. 0% hides them."),
                v -> s.announceAlpha = v, Ui::percent);
        toggle(L.t("Only in combat"), s.announceCombat, L.t(
                "ON: size and opacity change only during a fight, until 10 seconds after the last hit. OFF: all the time."),
                () -> s.announceCombat = !s.announceCombat);
        element(L.t("Chat"), HudLayout.CHAT);
        element(L.t("Health hearts"), "minecraft:player_health");
        element(L.t("Armor bar"), "minecraft:armor_level");
        element(L.t("Food bar"), "minecraft:food_level");
        element(L.t("XP bar"), "minecraft:experience_bar");
        toggle(L.t("Mastery bar"), s.masteryBar, L.t(
                "Your current form and its mastery replace the XP bar. Without a form, the XP bar comes back."),
                () -> s.masteryBar = !s.masteryBar);
        toggle(L.t("Hide my own name"), s.hideOwnName, L.t(
                "In F5, your name, rank and title no longer show above you. You still see those of other players, and they still see yours."),
                () -> s.hideOwnName = !s.hideOwnName);
        toggle(L.t("Players' names"), !s.hideNames, L.t("The name above every player, you included. Only on your screen."),
                () -> s.hideNames = !s.hideNames);
        toggle(L.t("Players' tags"), !s.hideTags, L.t("The rank and the clan above every player. Only on your screen."),
                () -> s.hideTags = !s.hideTags);
        toggle(L.t("Players' titles"), !s.hideTitles, L.t("The title under the name of every player. Only on your screen."),
                () -> s.hideTitles = !s.hideTitles);
        toggle(L.t("Flight icon"), !s.hideFlightIcon, L.t("The small flight icon next to the hotbar."),
                () -> s.hideFlightIcon = !s.hideFlightIcon);
        toggle("Story Quest", !s.hideStoryQuest, L.t("The story quest on the right of the screen."), () -> s.hideStoryQuest = !s.hideStoryQuest);
        toggle("Side Quest", !s.hideSideQuest, L.t("The side quest on the right of the screen."), () -> s.hideSideQuest = !s.hideSideQuest);
        toggle(L.t("Press O reminder"), !s.hideMissionsHint, L.t(
                "The message Press O to check your missions. Hidden: it never comes back, only the book stays."),
                () -> s.hideMissionsHint = !s.hideMissionsHint);
        toggle(L.t("Missions book"), !s.hideMissionsBook, L.t(
                "The book and its key (O) at the bottom right. Hidden: the Press O reminder goes too, but the key still works."),
                () -> s.hideMissionsBook = !s.hideMissionsBook);
        button(L.t("Hotbar 1-9"), s.hotbarVertical ? L.t("Vertical")
                : L.t("Horizontal"), L.t("Lays the item bar flat or standing on the left."), () -> {
            s.hotbarVertical = !s.hotbarVertical;
            s.layout.remove(HudLayout.HOTBAR);
        });
        button(L.t("Preset: bar left, chat right"), "", L.t("Ready-made layout: vertical hotbar, chat at the top right."), this::preset);
        slider(L.t("Ki weapons"), s.kiWeaponView, 0, 100, L.t(
                "How much of your blade, scythe or claw you see in first person. 0 hides it, 100 is normal."),
                v -> s.kiWeaponView = (int) Math.round(v), v -> Math.round(v) + "%");
        toggle(L.t("Hide aura stones"), s.hideAuraRocks,
                L.t("The small stones that your aura tears from the ground no longer show. Players who have the 3.0 see your character this way too."),
                () -> s.hideAuraRocks = !s.hideAuraRocks);
        toggle(L.t("Hide aura dust"), s.hideAuraDust, L.t(
                "The cloud of dust at the feet of your aura no longer shows. The dust of hits stays. Players who have the 3.0 see your character this way too."),
                () -> s.hideAuraDust = !s.hideAuraDust);
        toggle(L.t("Hide my aura"), s.hideOwnAura, L.t(
                "First person only: your own aura, its lightning and its stones no longer cover the screen. You still see those of other players, and yours in F5."),
                () -> s.hideOwnAura = !s.hideOwnAura);
        toggle(L.t("Hide my aura in flight"), s.hideFlightAura, L.t(
                "First person only: the veil of your aura disappears while you fly, and comes back when you land."),
                () -> s.hideFlightAura = !s.hideFlightAura);
        toggle(L.t("Kaioken: no red skin"), s.hideKaiokenTint, L.t(
                "Your skin and hair keep the colors of your form, and the life that Kaioken takes no longer makes you flash red. Real hits still do. Players who have the 3.0 see your character this way too."),
                () -> s.hideKaiokenTint = !s.hideKaiokenTint);
        toggle(L.t("Kaioken: no aura"), s.hideKaiokenAura, L.t(
                "Your Kaioken aura no longer shows, in first and third person. The aura of the form under it stays. Players who have the 3.0 see your character this way too."),
                () -> s.hideKaiokenAura = !s.hideKaiokenAura);
        slider(L.t("Flight trails"), s.flightTrail, 0, 100, L.t(
                "The colored trail that auras leave behind in fast flight, yours and those of others. 0 removes it, 100 is normal."),
                v -> s.flightTrail = (int) Math.round(v), v -> Math.round(v) + "%");
    }

    private void wheels(Settings s) {
        button(L.t("Edit shortcuts"), "", L.t("Names, commands and icons of every wheel (8 per wheel)."), () -> open(new WheelEditor()));
        button(L.t("Wheel control"), s.wheelClick ? L.t("Click") : L.t("Release"), L.t(
                "Release: hold the key, aim, let go. Click: hold the key and left click, like the server's wheel; letting go only closes it. The mouse wheel changes wheel in both cases."),
                () -> s.wheelClick = !s.wheelClick);
        toggle(L.t("Better lobby map"), s.lobbyMapExtras, L.t("On /lobbymap: favorite NPCs, last visited, and NPCs to put on your wheels."),
                () -> s.lobbyMapExtras = !s.lobbyMapExtras);
        toggle(L.t("List of my homes"), s.wheelHomes, L.t(
                "On the Home shortcut, push the cursor out of the wheel: the list of your own homes opens. Release on one to go there."),
                () -> {
                    s.wheelHomes = !s.wheelHomes;
                    if (s.wheelHomes) Homes.refresh();
                });
        if (!s.wheelClick) toggle(L.t("Left click goes back"), s.wheelLeftBack, L.t(
                "While the wheel is open, left click shows the previous wheel. On an empty wheel, click a slot to fill it, or the center to go back."),
                () -> s.wheelLeftBack = !s.wheelLeftBack);
        button(L.t("Wheel style"), WheelSkin.name(s.wheelStyle), L.t(
                "Three looks: the server's wheel, the mod's first wheel, and the Dragon Balls. Click to see the next one on the left."),
                () -> s.wheelStyle = (s.wheelStyle + 1) % WheelSkin.COUNT);
        button(L.t("Wheel colors"), WheelSkin.colors(s.wheelColors), L.t(
                "Original, the theme chosen for the menus, or your own colors. Works with the three styles."),
                () -> s.wheelColors = (s.wheelColors + 1) % 3);
        if (s.wheelColors == 2) button(L.t("Choose my colors"), "", L.t(
                "One color or a gradient. The menus can use it too: menu > My style > Themes, sounds, icons."),
                () -> open(new ColorScreen(this)));
        slider(L.t("Size"), s.wheelRadius, 60, 110, L.t("Radius of the wheels."),
                v -> s.wheelRadius = (int) Math.round(v), Ui::whole);
        slider(L.t("Opacity"), s.wheelAllOpacity, 0.2, 1.0,
                L.t("Transparency of the whole wheel, icons and text included."),
                v -> s.wheelAllOpacity = v, Ui::percent);
        toggle("Animation", s.wheelAnimation, L.t("Small opening animation. OFF: instant."), () -> s.wheelAnimation = !s.wheelAnimation);
        toggle(L.t("Sound"), s.wheelSound, L.t("The server's wheel sound when it opens or changes."), () -> s.wheelSound = !s.wheelSound);
    }

    private void forms() {
        button(L.t("My form presets"), String.valueOf(Forms.all().size()), L.t("A form, a Kaioken, your Ki and a skins preset, together in one click or one key."),
                () -> open(new FormScreen(this)));
        button(L.t("Form appearance"), FormLook.label(), L.t(
                "A strong form you find ugly? Show the body of another form, or the base one. The aura, the size and the strength stay those of the real form."),
                () -> open(new FormLookScreen(this)));
        place = MenuMap.FORMS;
        for (Forms.Power power : List.copyOf(Forms.all())) button(power.name, L.t("Launch"), "", () -> Forms.launch(power));
        place = null;
        button(L.t("Base form"), "", L.t("Leaves the form and the Kaioken. Your Ki does not change."), Forms::base);
        keyRow(L.t("Next form preset"), L.t("One key to go from one preset to the next, in the order of the list. Delete removes it."),
                ClientEvents.NEXT_FORM);
        keyRow(L.t("Forms menu key"), L.t("Opens your form presets. No key at first. Delete: removes the key."), ClientEvents.FORMS);
    }

    private void fights(Settings s) {
        toggle(L.t("Right click with a senzu"), s.senzuClick, L.t(
                "A senzu in your left hand: a right click fires a ki blast. Sneak and right click to eat the senzu."),
                () -> s.senzuClick = !s.senzuClick);
        button(L.t("My spell presets"), String.valueOf(SpellPresets.all().size()), L.t("Save the spells of your 8 DragonMineZ slots, and equip them all again in one click."),
                () -> open(new SpellPresetScreen(this)));
        place = MenuMap.SPELLS;
        for (Settings.SpellPreset preset : SpellPresets.all()) button(preset.name, L.t("Equip"), "", () -> SpellPresets.apply(preset));
        place = null;
        keyRow(L.t("Next spell preset"), L.t("Equips your next spell preset, in order. No key at first. Delete: removes the key."),
                ClientEvents.NEXT_SPELLS);
        keyRow(L.t("Fast spell key"), L.t(
                "Hold it, flick the mouse towards a technique: it is cast. Shows the techniques of your 8 DragonMineZ slots. At first, the first side button of the mouse. Delete: no key, wheel off."),
                ClientEvents.SPELLS);
        button(L.t("Fast spell control"), s.spellClick ? L.t("Click") : s.spellInstant ? L.t("Flick") : L.t("Release"), L.t(
                "Flick: the technique starts during the flick, and charges for as long as you hold the key. Release: point at it, stop for an instant, the camera is yours again: walk, aim, and let go of the key to cast. Click: the same, but a left click casts, and holding it charges. Right click: choose again."),
                () -> {
                    boolean flick = s.spellInstant && !s.spellClick, release = !s.spellInstant && !s.spellClick;
                    s.spellClick = release;
                    s.spellInstant = !flick && !release;
                });
        slider(L.t("Fast spell wheel size"), s.spellSize, 0.6, 1.5, L.t("At 150%, the wheel takes the whole height of the screen."),
                v -> s.spellSize = v, Ui::percent);
        button(L.t("Fast spell style"), WheelSkin.name(s.spellStyle), L.t(
                "The same three looks as the shortcut wheel. Click to see the next one on the left."),
                () -> s.spellStyle = (s.spellStyle + 1) % WheelSkin.COUNT);
        button(L.t("Fast spell colors"), s.spellPaint == 0 ? L.t("Each spell") : WheelSkin.colors(s.spellPaint), L.t(
                "The color of each spell in DragonMineZ, the theme chosen for the menus, or your own colors."),
                () -> s.spellPaint = (s.spellPaint + 1) % 3);
        button(L.t("Color of each spell"), "", L.t("Give any of your spells the color you want on the wheel. The attack itself does not change."),
                () -> open(new SpellColorScreen(this)));
        slider(L.t("Flick length"), s.spellFlick, SpellLogic.MIN_FLICK, SpellLogic.MAX_FLICK, L.t(
                "How far the mouse moves to reach a spell. Short: faster. Long: a bigger zone, fewer mistakes."),
                v -> s.spellFlick = (int) Math.round(v), Ui::whole);
        slider(L.t("Fast spell wheel opacity"), s.spellOpacity, 0.3, 1.0, "",
                v -> s.spellOpacity = v, Ui::percent);
        if (s.spellPaint == 2) button(L.t("Choose my colors"), "", L.t(
                "One color or a gradient. The menus can use it too: menu > My style > Themes, sounds, icons."),
                () -> open(new ColorScreen(this)));
    }

    private void automatic(Settings s) {
        toggle(L.t("Time rift window"), s.riftPopup, L.t(
                "When a time rift opens, a window says which one and offers to take you there. Never during a fight, a dungeon or the farm auto click."),
                () -> s.riftPopup = !s.riftPopup);
        toggle(L.t("Confirm rift tickets"), s.riftTicketAsk, L.t(
                "In the time rift menu, Use ticket opens a big window first. No ticket is spent until you click Yes."),
                () -> s.riftTicketAsk = !s.riftTicketAsk);
        toggle(L.t("Back to time rifts"), s.riftReturn, L.t("After a cleared time rift and /exit, sends you back to the time rifts."),
                () -> s.riftReturn = !s.riftReturn);
        toggle(L.t("Automatic /exit"), s.riftAutoExit, L.t("Sends /exit for you when a time rift is cleared. Needs Back to time rifts."),
                () -> s.riftAutoExit = !s.riftAutoExit);
        toggle(L.t("Keep my party"), s.partyKeep, L.t(
                "Each lobby has its own parties, so yours can vanish after a dungeon or a lobby change. When your teammates are on your lobby again, they are invited back, or their invitation is accepted. Never after someone leaves or is kicked."),
                () -> s.partyKeep = !s.partyKeep);
        toggle(L.t("Leave finished dungeons"), s.dungeonExit, L.t(
                "Sends /exit for you once the dungeon is won and its rewards are given. No teleport after that."),
                () -> s.dungeonExit = !s.dungeonExit);
        slider(L.t("Dungeon exit delay"), s.dungeonExitDelayMs / 1000.0, 0, 5, L.t(
                "Wait between the death of the dungeon boss and /exit. At 0, you leave as soon as the rewards are given."),
                v -> s.dungeonExitDelayMs = (int) Math.round(v * 10) * 100, v -> String.format("%.1f s", v));
        toggle(L.t("Join my party"), s.dungeonParty, L.t(
                "A member of your DMZ party enters a dungeon and you have its key: you join by yourself, with your key. Never during a fight, a dungeon or a time rift."),
                () -> s.dungeonParty = !s.dungeonParty);
        toggle(L.t("Join my clan"), s.dungeonClan, L.t("The same for the dungeons of your clan members. Your key is used each time."),
                () -> s.dungeonClan = !s.dungeonClan);
        secret(L.t("Dungeon password"), s.dungeonCode, L.t(
                "Used to join the private dungeons of your party or clan by yourself, and already typed when you open or join one. Letters and numbers, up to 16. Empty: private dungeons are left alone."),
                Settings.MAX_CODE, DungeonLogic::allowed, v -> {
            s.dungeonCode = DungeonLogic.code(v);
            Dungeons.codeChanged();
        });
        toggle(L.t("Stable flight"), s.stableFlight, L.t(
                "Your DragonMineZ flight no longer loses height, in search and combat mode. Jump and sneak still go up and down. In search mode you move flat, handy for building; sprint to fly where you look."),
                () -> {
                    s.stableFlight = !s.stableFlight;
                    StableFlight.changed();
                });
        button(L.t("Stable in"), stableName(s.stableMode), L.t(
                "The flight modes where stable flight applies: combat, search, or both. The other one flies as in DragonMineZ."),
                () -> s.stableMode = (s.stableMode + 1) % 3);
        keyRow(L.t("Stable flight key"), L.t(
                "Turns stable flight off for a moment, without opening this menu. No key at first. Delete: removes the key."), ClientEvents.STABLE);
        toggle(L.t("Hold the flight key"), s.stableHold, L.t(
                "On: stable flight is off while you hold its key. Off: one press turns it off, the next one turns it back on."),
                () -> {
                    s.stableHold = !s.stableHold;
                    StableFlight.changed();
                });
        toggle(L.t("Reliable lock-on"), s.lockKey, L.t(
                "One press of the lock-on key locks and stays locked, even if you aim just beside the target. Hold the key a little longer to unlock. Off: the key works as in DragonMineZ."),
                () -> s.lockKey = !s.lockKey);
        toggle(L.t("Next target"), s.lockNext, L.t(
                "Already locked, a short press goes to the next target: the closest one in front of you, then the others in turn. Your party is skipped. A longer press unlocks."),
                () -> s.lockNext = !s.lockNext);
        toggle(L.t("Stay locked"), s.lockKeep, L.t(
                "When an enemy transforms, the lock-on comes back on its new form by itself. When it is defeated, the next enemy is locked. Never a player, and never after you unlock yourself."),
                () -> s.lockKeep = !s.lockKeep);
        toggle(L.t("Hold to unlock"), s.lockHold, L.t(
                "On: only a longer press unlocks, so a short press never loses your target. Off: a simple press unlocks when there is no next target. Needs the reliable lock-on."),
                () -> s.lockHold = !s.lockHold);
        slider(L.t("Hold time"), s.lockHoldMs / 1000.0, 0.1, 1, L.t("How long to hold the lock-on key to unlock. Only used with Hold to unlock."),
                v -> s.lockHoldMs = (int) Math.round(v * 20) * 50, v -> String.format("%.2f s", v));
        button(L.t("Follow teleport"), followName(s.followMode), L.t(
                "The teleport to an enemy you sent flying, on two right clicks. Skill-safe: not while a skill needs right-click spam, like the Neo Tri-Beam. Instant Transmission: that key does it instead, only while an enemy can be followed."),
                () -> s.followMode = (s.followMode + 1) % 4);
        toggle(L.t("AZERTY keys"), KeyLabels.on(), L.t(
                "The keys to press in fights, counters, time rifts, the fusion and training show the letter of your own keyboard: Z instead of W on AZERTY. Only the letter shown changes. On by itself in French (France)."),
                () -> KeyLabels.set(!KeyLabels.on()));
        toggle(L.t("Fight alert"), s.fightAlert, L.t(
                "A big banner and a sound as soon as you can fight again: Money Tournament and Christmas fights."),
                () -> s.fightAlert = !s.fightAlert);
        toggle(L.t("Mental training alert"), s.mentalAlert, L.t(
                "The same banner and sound when mental training is available again, about 5 minutes after you enter the black void. If the wait ends while you are still inside, it shows once you are out."),
                () -> s.mentalAlert = !s.mentalAlert);
        toggle(L.t("Restart mental training"), s.mentalAgain, L.t(
                "As soon as the wait is over, starts it again with the opponents and the difficulty of your last one. Never in a fight, a dungeon, a time rift or a teleport. A message warns you 5 seconds before, with a button to stop."),
                () -> s.mentalAgain = !s.mentalAgain);
        button(L.t("Tournament teleport"), travelName(s.fightTrip()), L.t(
                "When your next Money Tournament is ready. Ask: a window offers to take you to its NPC. Always: goes there without asking, and your movement keys are held until you arrive, so the teleport is not cancelled. No: nothing."),
                () -> s.fightTrip((s.fightTrip() + 1) % Settings.TRIPS));
        toggle(L.t("Saga quests in a row"), s.sagaChain, L.t(
                "Rewards are claimed and the next quest of your saga starts the moment its conditions are met: right biome, right place. Also: the big button in the quest menu, and /zmpusaga."),
                () -> s.sagaChain = !s.sagaChain);
        toggle(L.t("Button in the quest menu"), s.sagaButton, L.t("A big ON / OFF button at the top left of the quest menu, for the saga it shows."),
                () -> s.sagaButton = !s.sagaButton);
        button(L.t("Smelt, blocks, recipes"), "", L.t(
                "One menu, four tabs: smelt several items in a row, turn ingots into blocks, craft your saved recipes, count your chests. Also: /zmpuautosmelt and /zmpuautocraft."),
                () -> open(new SmeltScreen()));
        toggle(L.t("Automatic blocks"), s.autoBlocks, L.t(
                "Inventory full, with more than two slots of items that fit into blocks (ingots, raw ores, gems, coal...): they become blocks by themselves. The first slot kept empty by the server option counts as full. Needs /craft (Patroller rank or higher)."),
                () -> {
                    s.autoBlocks = !s.autoBlocks;
                    BlockEngine.retry();
                });
        toggle(L.t("Buttons on crafting tables"), s.blockButton, L.t(
                "On an open crafting table: everything into blocks in one click, and save a recipe. No rank needed."),
                () -> s.blockButton = !s.blockButton);
        toggle(L.t("Button on chests"), s.chestButton, L.t("On an open chest: count its content in your workshop."),
                () -> s.chestButton = !s.chestButton);
        toggle(L.t("Sort button on chests"), s.sortButton, L.t("On the right of an open chest, shulker box or vault. One click sorts it."),
                () -> s.sortButton = !s.sortButton);
        toggle(L.t("Sort chests by themselves"), s.chestSort, L.t(
                "Each chest is sorted as soon as you open it. Click in it to take over. The menus of the server are never touched."),
                () -> s.chestSort = !s.chestSort);
        button(L.t("Auto vault"), onOff(s.vaultOn), L.t(
                "The items of your list go into your vaults by themselves, from the first to the last one you have. In the background, whatever you are doing."),
                () -> open(new DropScreen(DropScreen.VAULT)));
        toggle(L.t("Empty a vault into a chest"), s.vaultButton, L.t(
                "On the right of an open chest: choose a vault, one click brings all of it here."),
                () -> s.vaultButton = !s.vaultButton);
        toggle(L.t("Planet tracker"), s.planetTracker, L.t("Remembers every planet you destroy and its loot, from one session to the next."),
                () -> s.planetTracker = !s.planetTracker);
        button(L.t("Destroyed planets"), "",
                L.t("Your history: by planet, by loot, or in order. Also: /zmpuplanets."), () -> open(new PlanetScreen()));
        button("Dragon Balls", "", L.t("Where they are, how long before the next summon, and one click to get close. In the planets menu."),
                () -> open(new DragonScreen()));
        toggle(L.t("Dragon Ball arrow"), s.dragonTrack, L.t(
                "An arrow at the top of the screen points to the closest one, then to the next once it is taken. The list is asked again every 2 minutes."), () -> {
            if (s.dragonTrack) DragonBalls.stop();
            else DragonBalls.start();
        });
        toggle(L.t("Farm in the background"), s.farmFocus, L.t(
                "In /farms with the auto click on (B), switch to another window: the pause menu no longer opens and the farm goes on. No more F3+P."),
                () -> s.farmFocus = !s.farmFocus);
        toggle(L.t("Refill my hand"), s.handRefill, L.t(
                "The slot you hold shows how many you have in your whole inventory. When the stack runs out, another stack of the same item takes its place. Both hands."),
                () -> s.handRefill = !s.handRefill);
        if (s.handRefill) toggle(L.t("Total on the item"), s.handTotal, L.t(
                "ON: the slot you hold shows how many you have in your whole inventory. OFF: only the stack in your hand, and it still refills."),
                () -> s.handTotal = !s.handTotal);
        toggle(L.t("Keep /nv after a teleport"), s.nightKeep, L.t(
                "When a teleport or a lobby change makes you lose the night vision, sends /nv again until it is back, twice at most. Never in a dungeon, a time rift or a fight."),
                () -> s.nightKeep = !s.nightKeep);
        button(L.t("Auto drop"), "", L.t("The items you never want to keep"), () -> open(new DropScreen()));
        button(L.t("Favorite items"), "", L.t("The items you can no longer drop"), () -> open(new DropScreen(DropScreen.KEEP)));
        button("Keycraft", "", L.t("The /keyforge keys, made from nearby chests"), () -> open(new KeyForgeScreen()));
        toggle(L.t("Wheel changes the page"), s.pageWheel, L.t(
                "In the server menus with pages (time rifts, shops, fusion...), the mouse wheel goes to the next or previous page."),
                () -> s.pageWheel = !s.pageWheel);
        toggle(L.t("Auto sell button in /ah"), s.marketButton, L.t("The Auto sell button at the top left of /ah opens the sell menu."),
                () -> s.marketButton = !s.marketButton);
        toggle(L.t("Confirm big purchases"), s.buyAsk, L.t(
                "In /ah, buying a listing at the chosen price or more first asks if you are sure. Nothing is bought until you click Yes."),
                () -> s.buyAsk = !s.buyAsk);
        slider(L.t("Confirm from this price"), BuyLogic.index(s.buyAskFrom), 0, BuyLogic.LAST, L.t(
                "The same amount as at the top of /ah, where you can also write it."),
                at -> s.buyAskFrom = BuyLogic.step((int) Math.round(at)),
                at -> BuyLogic.brief(Math.round(at) == BuyLogic.index(s.buyAskFrom) ? s.buyAskFrom : BuyLogic.step((int) Math.round(at))) + " $");
        toggle(L.t("Back to vaults"), s.vaultBack, L.t(
                "Escape in a vault goes back to the vault menu. Escape again closes it. The inventory key closes right away."),
                () -> s.vaultBack = !s.vaultBack);
        toggle(L.t("Auto join server"), s.autoJoin,
                L.t("Joins %s as soon as the game starts. Hold Shift at launch to skip.").formatted(AutoJoin.ADDRESS),
                () -> s.autoJoin = !s.autoJoin);
        toggle(L.t("Keep the server pack"), s.keepPack, L.t(
                "Loads the server's textures with the game and keeps them: no more red screen when you join, unless the pack was updated."),
                () -> s.keepPack = !s.keepPack);
        toggle(L.t("Read my trophies"), s.trophyAuto, L.t(
                "Once per launch, asks the server for your trophies without opening /trophies: your themes are ready."),
                () -> s.trophyAuto = !s.trophyAuto);
        toggle(L.t("Loading screen"), s.riftBlack, L.t("Shows a game loading screen over the spawn during the trip back."),
                () -> s.riftBlack = !s.riftBlack);
        slider(L.t("Return delay"), s.riftDelay() / 1000.0, 0,
                RiftLogic.MAX_DELAY_MS / 1000.0, L.t(
                        "Optional. Wait between reaching spawn and the warp command. 0 is fastest; raise it if the return fails."),
                v -> s.riftDelayMs = (int) Math.round(v * 10) * 100, v -> String.format("%.1f s", v));
        slider(L.t("/exit delay"), s.riftExitDelayMs / 1000.0, 0, 5, L.t(
                "Time rifts: wait between the victory and /exit. Raise it if rewards are missing."),
                v -> s.riftExitDelayMs = (int) Math.round(v * 10) * 100, v -> String.format("%.1f s", v));
        slider(L.t("Pause before a quest"), s.sagaPause, 0, 30, L.t(
                "Optional. Time to heal before the next saga quest starts. 0: no wait at all."),
                v -> s.sagaPause = (int) Math.round(v), v -> Math.round(v) + " s");
    }

    private void chat(Settings s) {
        toggle(L.t("Chat filter"), s.chatFilter, L.t(
                "Replaces swear words and insults with asterisks (*) in the chat. English, Spanish, Portuguese, French."),
                () -> s.chatFilter = !s.chatFilter);
        button(L.t("Server announcements"), AdScreen.count(), L.t("Choose, one by one, the repeated server messages you no longer want in the chat."),
                () -> open(new AdScreen(this)));
        toggle(L.t("Sound alert"), s.mentionAlert, L.t("A sound when another player writes your name or one of your words in the chat."),
                () -> s.mentionAlert = !s.mentionAlert);
        button(L.t("Words and sound of the alert"), MentionScreen.state(), L.t("Your name, up to 30 words of your choice, and the sound to play."),
                () -> open(new MentionScreen(this)));
        button(L.t("Chat tabs"), ChatTabsScreen.count(), L.t(
                "Up to 5 tabs above the open chat. Choose the name and the messages of each one: clan, private messages, party..."),
                () -> open(new ChatTabsScreen(this)));
        toggle(L.t("Emote bar"), s.emoteBar, L.t(
                "The server's emotes above the typing line. One click adds one. The most used in the chat come first."),
                () -> s.emoteBar = !s.emoteBar);
        if (Emotes.ready()) button(L.t("Edit the emote bar"), EmoteScreen.state(), L.t(
                "Your emotes, their order, and how transparent the bar is. Also: right click the bar in the chat."),
                () -> open(new EmoteScreen(this)));
        slider(L.t("Messages kept"), s.chatHistory, Settings.MIN_HISTORY, Settings.MAX_HISTORY, L.t(
                "How far up you can scroll in the chat. The game keeps 100. Lower it on a small PC."),
                v -> s.chatHistory = (int) Math.round(v / 100) * 100, v -> "" + Math.round(v / 100) * 100);
        toggle(L.t("Time of the messages"), s.chatTime, L.t("Shows your local time in front of each message, like [21:45]."), () -> {
            s.chatTime = !s.chatTime;
            minecraft.gui.getChat().rescaleChat();
        });
        toggle(L.t("Keep the chat between lobbies"), s.keepChat, L.t(
                "Changing lobby or teleporting no longer empties the chat. It also stays if you leave and come back, until you close the game."),
                () -> s.keepChat = !s.keepChat);
        toggle(L.t("Chat warning banner"), !s.hideChatWarning, L.t("The banner Chat messages can't be verified when you join the server."),
                () -> s.hideChatWarning = !s.hideChatWarning);
        toggle(L.t("Real item colors"), s.listingColors, L.t(
                "The server writes color codes as letters: dlCharge Crate becomes Charge Crate, in its own colors."),
                () -> s.listingColors = !s.listingColors);
        toggle(L.t("Group repeated listings"), s.listingRepeats, L.t(
                "Same player, same item: one line with a counter (x2, x3...) instead of a full chat. A new line after 30 seconds."),
                () -> s.listingRepeats = !s.listingRepeats);
        button(L.t("Items and price alerts"), "", L.t("Choose which listings show in the chat, and get a sound at your price."),
                () -> open(new ListingScreen(false)));
        toggle(L.t("Hide their messages"), s.ignoreOn, L.t("OFF: their messages come back, but the list and the notes are kept."),
                () -> s.ignoreOn = !s.ignoreOn);
        button(L.t("Ignored list"), "" + s.ignored.size(), L.t("Add or unblock a player, and write a note to remember why."),
                () -> open(new IgnoreScreen()));
        toggle(L.t("Show the tabs"), s.chatTabs, L.t("OFF: the chat shows everything, without tabs. Your tabs are kept."), () -> {
            s.chatTabs = !s.chatTabs;
            ChatTabs.select(0);
        });
        button(L.t("Reset the emote order"), "", L.t("The bar follows the emotes written in the chat. This starts over."), () -> {
            s.emotes.clear();
            s.emotePick = null;
        });
    }

    private void about(Settings s) {
        button(L.t("What's new"), "", L.t("The latest version first, then the previous updates."),
                () -> open(new NewsScreen(this, Features.newest())));
        button(L.t("Tutorial"), "", L.t("The guide of the mod, page by page."), () -> open(new TutorialScreen(this)));
        button(L.t("All the features"), "", L.t("One animated page per feature, with its switch."), () -> open(new SetupScreen(this)));
        button(L.t("Profile"), WelcomeScreen.name(Profiles.current(s)),
                L.t("Simple, Combat or Complete: turns a group of features on or off. Your keys, wheels, presets and lists stay."),
                () -> open(new WelcomeScreen(this, true)));
        button(L.t("Report a bug"), "", L.t("A text to paste on Discord, with what helps to find the problem. Nothing is sent by the mod."),
                () -> open(new BugScreen(this)));
        button(L.t("Menu animations"), motionName(s.menuMotion), L.t(
                "Full: everything moves. Reduced: simple fades. Instant: nothing moves. On a slow PC, they go to reduced by themselves until the menu is closed."),
                () -> s.menuMotion = (s.menuMotion + 1) % Motion.LEVELS);
        button(L.t("Language"), L.NAMES[L.index()],
                L.t("Language of the mod's menus."),
                () -> s.language = L.CODES[(L.index() + 1) % L.CODES.length]);
        if (UpdateNotice.possible()) {
            toggle(L.t("Tell me about new versions"), s.updateNotice, L.t(
                    "One line in the chat per launch when a newer version is on CurseForge. Nothing is downloaded: you update with the CurseForge app or its page."), () -> s.updateNotice = !s.updateNotice);
            String newer = UpdateNotice.newer();
            place = MenuMap.NEWS;
            if (newer != null) button(L.t("Version %s is out").formatted(newer), "CurseForge", L.t("Opens the page of the mod."),
                    () -> ConfirmLinkScreen.confirmLinkNow(UpdateNotice.PAGE, this, true));
            place = null;
        }
        reset(L.t("Reset ALL the mod"), L.t("Every option of the mod, its keys, all wheels and the ignored players. Only the language is kept."),
                () -> {
            FreeLook.stop();
            resetAll(s);
        });
        reset(L.t("Reset favorites"), L.t("The list goes back to the one you had at first. No setting changes."), s::resetFavorites);
    }

    /** All the keys of the mod, in one place. */
    private void keys() {
        keyRow(L.t("Key of this menu"), L.t("Opens and closes this menu."), ClientEvents.MENU);
        keyRow(L.t("Shortcut wheel key"), L.t("Key to hold to open the wheel."), ClientEvents.WHEEL);
        keyRow(L.t("Fast spell key"), L.t(
                "Hold it, flick the mouse towards a technique: it is cast. Shows the techniques of your 8 DragonMineZ slots. At first, the first side button of the mouse. Delete: no key, wheel off."),
                ClientEvents.SPELLS);
        keyRow(L.t("Add a wheel"), L.t("While the wheel is open. 20 wheels maximum. Right click: next wheel."), ClientEvents.WHEEL_ADD);
        keyRow(L.t("Delete a wheel"), L.t("While the wheel is open. A wheel with shortcuts asks for a second press."), ClientEvents.WHEEL_REMOVE);
        keyRow(L.t("Next skins preset"), L.t("Applies your next preset, in order. No key at first. Delete: removes the key."),
                ClientEvents.NEXT_PRESET);
        keyRow(L.t("Next spell preset"), L.t("Equips your next spell preset, in order. No key at first. Delete: removes the key."),
                ClientEvents.NEXT_SPELLS);
        keyRow(L.t("Favorite item"), L.t("Adds or removes the item under the mouse, or the one you hold. A favorite cannot be dropped. No key at first. Delete: removes the key."), ClientEvents.FAVORITE);
        keyRow(L.t("Camera mode key"), L.t("Next camera mode: Cinematic, Combat, Custom. No key at first. Delete: removes the key."),
                ClientEvents.MODE);
        keyRow(L.t("Zoom key"), L.t("Key to hold while scrolling to zoom. In free view, it turns the head."), ClientEvents.ZOOM);
        keyRow(L.t("OptiFine zoom key"), L.t("Zooms on what you aim at while held, like OptiFine. No key at first. Delete: removes the key."),
                ClientEvents.LOOK);
        keyRow(L.t("Free view key"), L.t("Look around your character without turning it. The wheel zooms. Hold the zoom key to turn its head."),
                ClientEvents.FREE);
        keyRow(L.t("Photo mode key"), L.t("Hides the interface and frees the camera for screenshots. Everything comes back on exit."),
                ClientEvents.PHOTO);
        keyRow(L.t("Stable flight key"), L.t(
                "Turns stable flight off for a moment, without opening this menu. No key at first. Delete: removes the key."), ClientEvents.STABLE);
        keyRow(L.t("Close the game now"),
                L.t("Stops the game at once, without any menu, even in a menu. Also works with a mouse button. No key at first. Delete: removes the key."), ClientEvents.CRASH);
        reset(L.t("Reset keys"),
                L.t("Only the keys of this mod go back to default."), ClientEvents::resetAllKeys);
    }

    private void resetAll(Settings s) {
        s.resetCamera();
        s.resetInterface();
        s.resetWheel();
        s.resetCombat();
        s.resetDisplay();
        s.resetGeneral();
        s.resetChat();
        s.resetIgnored();
        s.resetSell();
        s.resetLook();
        s.resetSkins();
        s.resetFavorites();
        SellRules.clear();
        ClientEvents.resetAllKeys();
    }

    /** The outfits: Skins draws them and shows them to the other players of the mod. */
    private void skins(Settings s) {
        button(L.t("Wardrobe"), "", L.t(
                "Try every armor of the server and every halo, cape, aura and /skins on your character, even without owning them. Also: /zmpuskins."),
                () -> open(new WardrobeScreen(this)));
        button(L.t("My presets"), String.valueOf(Wardrobe.presets().size()), L.t(
                "Your outfits, saved. One click changes /skins, halo, cape and aura together. Also in the wheel, or with a key."),
                () -> open(WardrobeScreen.presets(this)));
        button(L.t("Preview outfit in photo mode"), "", L.t(
                "Your character wears what you tried on, in the world. Press C to walk with it. Only you see it."), () -> {
            if (minecraft.player == null || Preview.empty()) open(new WardrobeScreen(this));
            else PhotoMode.startDressed();
        });
        toggle(L.t("Champa instead of Beerus"), s.champaSkin, L.t(
                "When you wear the Beerus armor, with a chestplate and leggings on. Players with the mod see it."),
                () -> s.champaSkin = !s.champaSkin);
        toggle(L.t("All armors in HD"), s.armorsHd, L.t(
                "The armors, capes, hats, accessories and weapons of the server, and the /skins outfits, redrawn in the style of the others. Only you see it."),
                () -> s.armorsHd = !s.armorsHd);
        toggle(L.t("Hide my mask"), s.doomNoMask, L.t(
                "With a Doom cape: only the cape and the hood stay. Players with the mod see you without the mask too."),
                () -> s.doomNoMask = !s.doomNoMask);
        toggle(L.t("Hood down"), s.doomHoodDown, L.t(
                "With a Doom cape: the hood rests on your back and your hair comes back. Players who have the 3.0 see it."),
                () -> s.doomHoodDown = !s.doomHoodDown);
        toggle(L.t("Hair for male Majins"), s.majinHair, L.t(
                "Male Majins can wear hair too: choose it at Mr. Popo (Haircut) or when you customize your character. Players who have the 3.0 see it. The forms without hair stay without hair."), () -> s.majinHair = !s.majinHair);
        button("Senzuwarma", Senzuwarma.title(s.senzuwarmaPick), L.t(
                "The Senzu Bean looks like a shawarma, in HD: five to choose from, or the plain bean. The other players of the mod see yours in your hands. For the server, it is still a Senzu Bean."),
                () -> open(new SenzuwarmaScreen(this)));
        limb(s, LimbLogic.RIGHT_ARM, L.t("Right arm"));
        limb(s, LimbLogic.LEFT_ARM, L.t("Left arm"));
        limb(s, LimbLogic.RIGHT_LEG, L.t("Right leg"));
        limb(s, LimbLogic.LEFT_LEG, L.t("Left leg"));
        reset(L.t("Reset skins"),
                L.t("No outfit, and the Doom mask, its hood and hidden body parts come back."), s::resetSkins);
    }

    private void limb(Settings s, int limb, String name) {
        boolean arm = limb == LimbLogic.RIGHT_ARM || limb == LimbLogic.LEFT_ARM;
        String now = switch (LimbLogic.level(s.hiddenLimbs, limb)) {
            case LimbLogic.HALF -> arm ? L.t("Forearm hidden") : L.t("Lower leg hidden");
            case LimbLogic.WHOLE -> L.t("All hidden");
            default -> L.t("Visible");
        };
        button(name, now, L.t(
                "Nothing is drawn on the hidden part: no skin, no armor, no item in that hand. Capes and long coats stay. Players with the mod see it too; your first person view does not change."),
                () -> Limbs.next(limb));
    }

    /** The author's note: two lines of text per settings row, to scroll with the rest. */
    final void withLove() {
        words.clear();
        paragraph(L.t("Made with Claude, for the ZenkaiSMP server, to make every day of play a little nicer."), Ui.TEXT);
        paragraph(L.t("A better camera, a HUD your way, and your shortcuts one flick away."), Ui.LABEL);
        paragraph(L.t("Got an idea or a suggestion? Add @Xaalren on Discord and send a DM!"), Ui.VALUE);
        paragraph(L.t("Thank you for playing with it. Train hard, have fun, and see you on the server!"), Ui.TEXT);
        paragraph(L.t("Want to support? Zeni donations to Off_ (that's me in game) are very welcome. No pressure... but my Saiyan eats a LOT."),
                Ui.VALUE);
        paragraph(L.t("Unofficial mod, made by a player"), Ui.MUTED);
        // The heart, on three rows.
        rows.add((x, y, w) -> addRenderableOnly((g, mouseX, mouseY, partialTick) -> {
            if (!Heart.playing()) Heart.draw(g, x + w / 2, y + 26, 5, Heart.page(), (System.nanoTime() % 1_000_000_000_000L) / 1.0e9);
        }));
        for (int i = 0; i < 2; i++) rows.add((x, y, w) -> {});
        for (int i = 0; i < words.size(); i += 2) {
            Words first = words.get(i), second = i + 1 < words.size() ? words.get(i + 1) : null;
            int line = i, lines = words.size();
            rows.add((x, y, w) -> addRenderableOnly((g, mouseX, mouseY, partialTick) -> {
                double broken = Heart.page();
                // Darker mood behind the text.
                int shade = (int) (0x90 * HeartLogic.fade(broken));
                if (shade > 0) g.fill(x, y - 1, x + w, y + 17, shade << 24);
                kind(g, first, x, y, w, broken, line, lines);
                if (second != null) kind(g, second, x, y + 9, w, broken, line + 1, lines);
            }));
        }
        button(copied ? L.t("Copied! See you on Discord")
                : L.t("Copy my Discord name"), "", "Discord: Xaalren", () -> {
            minecraft.keyboardHandler.setClipboard("Xaalren");
            copied = true;
        });
    }

    /** A line of the note, scribbled out when the heart is broken. "Unofficial mod" always stays readable. */
    private void kind(net.minecraft.client.gui.GuiGraphics g, Words words, int x, int y, int w, double broken, int line, int lines) {
        int wide = font.width(words.text()), left = x + (w - wide) / 2;
        boolean stays = words.color() == Ui.MUTED;
        Ui.draw(g, words.text(), left, y, stays ? words.color() : HeartLogic.mix(words.color(), 0xFF6A6570, HeartLogic.fade(broken)));
        if (!stays && broken > 0 && wide > 0) Heart.scribble(g, left - 2, y, wide + 4, line, HeartLogic.scribble(broken, line, lines));
    }

    /** Independent of the mod camera: visible even when it is off. */
    private void opticZoom(Settings s) {
        slider(L.t("Strength"), s.zoomPower, Zoom.MIN, Zoom.MAX, L.t("How much closer it looks. OptiFine: 4."),
                v -> s.zoomPower = v, v -> String.format("x%.1f", v));
    }

    /** Vertical hotbar on the left, chat at the top right. */
    private void preset() {
        Settings s = Settings.get();
        s.hotbarVertical = true;
        s.layout.remove(HudLayout.HOTBAR);
        s.layout.remove(HudLayout.CHAT);
        double[] chat = HudLayout.shown(HudLayout.CHAT, width, height);
        Settings.Element e = s.element(HudLayout.CHAT);
        e.dx = (width - chat[2] - 4 - chat[0]) / width;
        e.dy = (4 - chat[1]) / height;
    }

    private static String travelName(int trip) {
        return trip == Settings.TRIP_NO ? L.t("No") : trip == Settings.TRIP_ASK ? L.t("Ask") : L.t("Always");
    }

    private static String motionName(int level) {
        return level == Motion.FULL ? L.t("Full") : level == Motion.REDUCED ? L.t("Reduced") : L.t("Instant");
    }

    /** The menus that have their own screen. */
    private void menus() {
        button(L.t("Auto menus"), "", L.t("Sell, smelt, blocks, recipes, chests, planets, drops, vaults: all in one place. Also: /zmpuauto."),
                () -> open(new ToolsScreen()));
        button(L.t("Sell"), "", L.t("Your items to /ah, lot after lot"), () -> open(new SellScreen()));
        button(L.t("Smelt"), "", L.t("Several items in a row"), () -> open(new SmeltScreen(SmeltScreen.SMELT)));
        button(L.t("Blocks"), "", L.t("Ingots and gems into blocks"), () -> open(new SmeltScreen(SmeltScreen.BLOCKS)));
        button(L.t("Recipes"), "", L.t("Yours, crafted in one click"), () -> open(new SmeltScreen(SmeltScreen.RECIPES)));
        button(L.t("Chests"), "", L.t("Everything your base holds"), () -> open(new SmeltScreen(SmeltScreen.STOCK)));
    }

    private void looks() {
        String[] names = CustomScreen.pages();
        for (int i = 0; i < names.length; i++) {
            int page = i;
            button(names[i], "", L.t("Opens the Customize menu."), () -> open(new CustomScreen(this, page)));
        }
    }

    private static String modeName(int mode) {
        if (mode == 0) return L.t("Cinematic");
        if (mode == 1) return L.t("Combat");
        return L.t("Custom");
    }
}

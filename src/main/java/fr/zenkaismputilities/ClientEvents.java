package fr.zenkaismputilities;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.brigadier.arguments.StringArgumentType;
import fr.zenkaismputilities.camera.CameraController;
import fr.zenkaismputilities.camera.FreeLook;
import fr.zenkaismputilities.camera.PhotoMode;
import fr.zenkaismputilities.camera.ViewLock;
import fr.zenkaismputilities.camera.Zoom;
import fr.zenkaismputilities.chat.ChatFilter;
import fr.zenkaismputilities.chat.ChatKeep;
import fr.zenkaismputilities.chat.ChatTabs;
import fr.zenkaismputilities.chat.Heart;
import fr.zenkaismputilities.combat.FarmFocus;
import fr.zenkaismputilities.combat.FightAlert;
import fr.zenkaismputilities.combat.Follow;
import fr.zenkaismputilities.combat.KiShot;
import fr.zenkaismputilities.combat.LockKey;
import fr.zenkaismputilities.combat.MentalTimer;
import fr.zenkaismputilities.combat.Mount;
import fr.zenkaismputilities.combat.StableFlight;
import fr.zenkaismputilities.core.Borderless;
import fr.zenkaismputilities.core.Busy;
import fr.zenkaismputilities.core.CrashKey;
import fr.zenkaismputilities.core.Disk;
import fr.zenkaismputilities.core.Guard;
import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.core.Quick;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.core.UpdateNotice;
import fr.zenkaismputilities.craft.BlockEngine;
import fr.zenkaismputilities.craft.KeyForge;
import fr.zenkaismputilities.craft.KeyForgeScreen;
import fr.zenkaismputilities.craft.SmeltEngine;
import fr.zenkaismputilities.craft.SmeltScreen;
import fr.zenkaismputilities.form.FormScreen;
import fr.zenkaismputilities.form.Forms;
import fr.zenkaismputilities.hud.Announce;
import fr.zenkaismputilities.hud.CharacterMenu;
import fr.zenkaismputilities.hud.HudLayout;
import fr.zenkaismputilities.hud.MasteryBar;
import fr.zenkaismputilities.hud.Notices;
import fr.zenkaismputilities.hud.PageWheel;
import fr.zenkaismputilities.item.ChestBook;
import fr.zenkaismputilities.item.ChestSort;
import fr.zenkaismputilities.item.DropRules;
import fr.zenkaismputilities.item.Favorites;
import fr.zenkaismputilities.item.HandRefill;
import fr.zenkaismputilities.item.Senzuwarma;
import fr.zenkaismputilities.item.VaultBack;
import fr.zenkaismputilities.item.VaultRun;
import fr.zenkaismputilities.market.BuyConfirm;
import fr.zenkaismputilities.market.ListingBook;
import fr.zenkaismputilities.market.MarketButton;
import fr.zenkaismputilities.market.SellEngine;
import fr.zenkaismputilities.menu.ConfigScreen;
import fr.zenkaismputilities.menu.Features;
import fr.zenkaismputilities.menu.NewsLogic;
import fr.zenkaismputilities.menu.NewsScreen;
import fr.zenkaismputilities.menu.ToolsScreen;
import fr.zenkaismputilities.menu.WelcomeScreen;
import fr.zenkaismputilities.render.GlowHoles;
import fr.zenkaismputilities.render.Warm;
import fr.zenkaismputilities.render.fast.ItemImages;
import fr.zenkaismputilities.render.fast.KnownFiles;
import fr.zenkaismputilities.spell.SpellPresets;
import fr.zenkaismputilities.spell.SpellWheel;
import fr.zenkaismputilities.travel.AutoJoin;
import fr.zenkaismputilities.travel.Dungeons;
import fr.zenkaismputilities.travel.Homes;
import fr.zenkaismputilities.travel.LobbyMap;
import fr.zenkaismputilities.travel.MoneyTrip;
import fr.zenkaismputilities.travel.NightKeep;
import fr.zenkaismputilities.travel.PartyKeep;
import fr.zenkaismputilities.travel.Rift;
import fr.zenkaismputilities.travel.RiftCall;
import fr.zenkaismputilities.travel.RiftTicket;
import fr.zenkaismputilities.travel.ServerPack;
import fr.zenkaismputilities.ui.Trophies;
import fr.zenkaismputilities.ui.Ui;
import fr.zenkaismputilities.wardrobe.Capes;
import fr.zenkaismputilities.wardrobe.FinerItems;
import fr.zenkaismputilities.wardrobe.Looks;
import fr.zenkaismputilities.wardrobe.Preview;
import fr.zenkaismputilities.wardrobe.Skins;
import fr.zenkaismputilities.wardrobe.Wardrobe;
import fr.zenkaismputilities.wardrobe.WardrobeScreen;
import fr.zenkaismputilities.wheel.WheelScreen;
import fr.zenkaismputilities.world.DragonBalls;
import fr.zenkaismputilities.world.PlanetScreen;
import fr.zenkaismputilities.world.Planets;
import fr.zenkaismputilities.world.SagaButton;
import fr.zenkaismputilities.world.SagaChain;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.commands.Commands;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraftforge.client.event.ComputeFovModifierEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RegisterClientCommandsEvent;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.client.settings.KeyModifier;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.lwjgl.glfw.GLFW;

public final class ClientEvents {
    private ClientEvents() {}

    /** Opens the mod menu, from the chat or the wheel. Stays on this PC. */
    public static final String COMMAND = "zmputils";
    /** Workshop tabs, destroyed planets, stop or resume of the chained saga, and NPCs of the wheel. */
    public static final String AUTO = "zmpuauto", SMELT = "zmpuautosmelt", BLOCKS = "zmpublocks", CRAFT = "zmpuautocraft",
            PLANETS = "zmpuplanets", SAGA = "zmpusaga", NPC = "zmpunpc", OFF = "zmpuoff",
            SKINS = "zmpuskins", PRESET = "zmpupreset", SPELL_PRESET = "zmpuspells", KEYCRAFT = "zmpukeys", FORM = "zmpuform";
    private static Supplier<Screen> asked;

    private static final String CATEGORY = "key.categories.zenkaismp_utilities";

    public static final KeyMapping MENU = key("menu", GLFW.GLFW_KEY_KP_9);
    public static final KeyMapping WHEEL = key("wheel", GLFW.GLFW_KEY_LEFT_ALT);
    public static final KeyMapping MODE = key("mode", InputConstants.UNKNOWN.getValue());
    /** To hold in order to change the camera distance with the wheel. */
    public static final KeyMapping ZOOM = key("zoom", GLFW.GLFW_KEY_LEFT_CONTROL);
    /** OptiFine-like zoom: unbound by default. */
    public static final KeyMapping LOOK = key("look", InputConstants.UNKNOWN.getValue());
    /** Technique wheel: first side button of the mouse, as requested by the author. */
    public static final KeyMapping SPELLS = new KeyMapping("key." + ZenkaiSMPUtilities.ID + ".spells", KeyConflictContext.IN_GAME,
            InputConstants.Type.MOUSE, GLFW.GLFW_MOUSE_BUTTON_4, CATEGORY);
    public static final KeyMapping FREE = key("freeview", GLFW.GLFW_KEY_RIGHT_ALT);
    public static final KeyMapping PHOTO = key("photo", GLFW.GLFW_KEY_F6);
    public static final KeyMapping WHEEL_ADD = key("wheeladd", GLFW.GLFW_KEY_KP_ADD);
    public static final KeyMapping WHEEL_REMOVE = key("wheelremove", GLFW.GLFW_KEY_KP_SUBTRACT);
    /** Next skin preset: unbound by default. */
    public static final KeyMapping NEXT_PRESET = key("preset", InputConstants.UNKNOWN.getValue());
    public static final KeyMapping NEXT_SPELLS = key("spellpreset", InputConstants.UNKNOWN.getValue());
    /** Form presets: unbound by default. */
    public static final KeyMapping FORMS = key("forms", InputConstants.UNKNOWN.getValue());
    public static final KeyMapping NEXT_FORM = key("nextform", InputConstants.UNKNOWN.getValue());
    /** Favourite item: unbound by default. */
    public static final KeyMapping FAVORITE = new KeyMapping("key." + ZenkaiSMPUtilities.ID + ".favorite", KeyConflictContext.UNIVERSAL,
            InputConstants.UNKNOWN, CATEGORY);
    /** Pauses stable flight for a while: unbound by default. */
    public static final KeyMapping STABLE = key("stable", InputConstants.UNKNOWN.getValue());
    /** Closes the game instantly: unbound by default, to avoid an accidental press. */
    public static final KeyMapping CRASH = new KeyMapping("key." + ZenkaiSMPUtilities.ID + ".crash", KeyConflictContext.UNIVERSAL,
            InputConstants.UNKNOWN, CATEGORY);
    private static final KeyMapping[] KEYS = {MENU, WHEEL, MODE, ZOOM, FREE, PHOTO, WHEEL_ADD, WHEEL_REMOVE, LOOK, SPELLS, NEXT_PRESET, NEXT_SPELLS,
            FORMS, NEXT_FORM, FAVORITE, CRASH, STABLE};

    private static Guard guard(String name, Consumer<Minecraft> work) {
        return new Guard(name, () -> work.accept(Minecraft.getInstance()));
    }

    private static String failed() {
        return L.t("Stopped: unexpected error");
    }

    /** On every tick, in this order. An error in one stops neither the others nor the game. */
    private static final Guard[] TICKS = {
            guard("Trophies", Trophies::tick), guard("Heart", Heart::tick), guard("UpdateNotice", UpdateNotice::tick),
            guard("FarmMenus", FarmFocus::menus), guard("Looks", Looks::tick), guard("Skins", Skins::tick), guard("Forms", Forms::tick),
            guard("Wardrobe", Wardrobe::tick), guard("Warm", Warm::tick), new Guard("ViewLock", ViewLock::tick),
            new Guard("Borderless", Borderless::update),
            new Guard("Keys", ClientEvents::firstKeys), guard("ServerPack", ServerPack::tick), new Guard("AutoJoin", AutoJoin::tick),
            new Guard("SellEngine", SellEngine::tick, () -> SellEngine.stop(failed())),
            new Guard("SmeltEngine", SmeltEngine::tick, () -> SmeltEngine.stop(failed())),
            new Guard("BlockEngine", () -> BlockEngine.tick(Minecraft.getInstance()), () -> BlockEngine.stop(failed())),
            new Guard("KeyForge", KeyForge::tick, () -> KeyForge.stop(failed())),
            new Guard("LobbyMap", LobbyMap::tick), guard("MasteryBar", MasteryBar::tick), guard("SagaChain", SagaChain::tick),
            guard("SpellWheel", SpellWheel::tick),
            guard("Planets", Planets::tick), guard("PhotoMode", PhotoMode::tick), guard("Busy", Busy::tick), guard("FightAlert", FightAlert::tick),
            new Guard("MoneyTrip", () -> MoneyTrip.tick(Minecraft.getInstance()), MoneyTrip::stop),
            new Guard("MentalTimer", () -> MentalTimer.tick(Minecraft.getInstance()), MentalTimer::stop),
            guard("RiftCall", RiftCall::tick), guard("Dungeons", Dungeons::tick), guard("PartyKeep", PartyKeep::tick),
            guard("RiftTicket", RiftTicket::tick),
            guard("LockKey", LockKey::tick), guard("Follow", Follow::tick), guard("Announce", Announce::tick),
            new Guard("ChatFilter", ChatFilter::tick), guard("Homes", Homes::tick),
            guard("NightKeep", NightKeep::tick), guard("DragonBalls", DragonBalls::tick), guard("HandRefill", HandRefill::tick),
            guard("DropRules", DropRules::tick), guard("ChestSort", ChestSort::tick),
            new Guard("VaultRun", () -> VaultRun.tick(Minecraft.getInstance()), () -> VaultRun.stop(failed())),
            new Guard("Settings", ClientEvents::remember)
    };
    /** Before every frame. */
    private static final Guard[] FRAMES = {
            new Guard("Preview.giveBack", Preview::giveBack),
            new Guard("ViewLock.restore", ViewLock::restore), new Guard("CameraController", CameraController::frame), new Guard("Rift", Rift::frame),
            guard("Zoom", Zoom::frame), guard("SpellWheel.frame", SpellWheel::frame)
    };

    private static void run(Guard[] guards) {
        for (Guard guard : guards) {
            if (!guard.run()) continue;
            LocalPlayer player = Minecraft.getInstance().player;
            if (player != null) player.displayClientMessage(Ui.text("[Zenkai] " + L.t(
                    "One feature stopped after an error (%s). The rest still works. It comes back at the next launch.").formatted(guard.name)),
                    false);
        }
    }

    private static void firstKeys() {
        if (keysRestored) return;
        keysRestored = true;
        restoreKeys();
        rememberKeys();
    }

    /** Often in a menu or right after, rarely in play: comparing all the settings takes a little time. */
    private static void remember() {
        boolean menu = Minecraft.getInstance().screen != null;
        ticks++;
        if (menu ? ticks % 10 != 0 : !menuBefore && ticks % 100 != 0) return;
        menuBefore = menu;
        rememberKeys();
        Settings.get().save();
    }

    private static boolean menuBefore;

    /** Game closing: nothing changed in the last seconds is lost. */
    @SubscribeEvent
    public static void onStop(net.minecraftforge.event.GameShuttingDownEvent event) {
        try {
            rememberKeys();
            Settings.get().save();
        } catch (RuntimeException e) {
            ZenkaiSMPUtilities.LOGGER.warn("Settings not saved at the end", e);
        }
        Disk.flush();
    }

    private static boolean keysRestored;
    private static int ticks, setupWait;

    /** Keys are also kept in our settings, in case options.txt gets replaced. */
    private static void restoreKeys() {
        boolean changed = false;
        for (KeyMapping key : KEYS) {
            String saved = Settings.get().keys.get(key.getName());
            if (saved == null) continue;
            try {
                String[] part = saved.split("\\|");
                key.setKeyModifierAndCode(KeyModifier.valueOf(part[0]), InputConstants.getKey(part[1]));
                changed = true;
            } catch (Exception e) {
                ZenkaiSMPUtilities.LOGGER.warn("Bad saved key {}", saved, e);
            }
        }
        if (giveSpells()) changed = true;
        if (changed) {
            KeyMapping.resetMapping();
            Minecraft.getInstance().options.save();
        }
    }

    /** Only once: the technique wheel used to be unbound. A key already chosen, or a button already taken, does not change. */
    private static boolean giveSpells() {
        Settings s = Settings.get();
        if (s.spellKeyGiven) return false;
        s.spellKeyGiven = true;
        if (!SPELLS.isUnbound()) return false;
        for (KeyMapping other : Minecraft.getInstance().options.keyMappings) {
            if (other != SPELLS && other.getKey().equals(SPELLS.getDefaultKey())) return false;
        }
        SPELLS.setKeyModifierAndCode(KeyModifier.NONE, SPELLS.getDefaultKey());
        return true;
    }

    /** Optional keys: Delete removes them. */
    public static boolean optional(KeyMapping key) {
        return key == LOOK || key == SPELLS || key == MODE || key == NEXT_PRESET || key == NEXT_SPELLS || key == FORMS || key == NEXT_FORM
                || key == FAVORITE || key == CRASH || key == STABLE;
    }

    private static void rememberKeys() {
        Settings s = Settings.get();
        for (KeyMapping key : KEYS) {
            s.keys.put(key.getName(), key.getKeyModifier().name() + "|" + key.saveString());
        }
    }

    private static KeyMapping key(String name, int code) {
        return new KeyMapping("key." + ZenkaiSMPUtilities.ID + "." + name, KeyConflictContext.IN_GAME,
                InputConstants.Type.KEYSYM, code, CATEGORY);
    }

    static void init(IEventBus modBus) {
        modBus.addListener(ClientEvents::registerKeys);
        modBus.addListener(ClientEvents::onReload);
        modBus.addListener(Capes::onModels);
        modBus.addListener(FinerItems::onModels);
        modBus.addListener(FinerItems::onBaked);
        modBus.addListener(Senzuwarma::onModels);
        modBus.addListener(Senzuwarma::onBaked);
        MinecraftForge.EVENT_BUS.register(Senzuwarma.class);
        MinecraftForge.EVENT_BUS.register(ClientEvents.class);
        MinecraftForge.EVENT_BUS.register(HudLayout.class);
        MinecraftForge.EVENT_BUS.register(Rift.class);
        MinecraftForge.EVENT_BUS.register(PhotoMode.class);
        MinecraftForge.EVENT_BUS.register(VaultBack.class);
        MinecraftForge.EVENT_BUS.register(ChatFilter.class);
        MinecraftForge.EVENT_BUS.register(ChatTabs.class);
        MinecraftForge.EVENT_BUS.register(Homes.class);
        MinecraftForge.EVENT_BUS.register(ChatKeep.class);
        MinecraftForge.EVENT_BUS.register(HandRefill.class);
        MinecraftForge.EVENT_BUS.register(MarketButton.class);
        MinecraftForge.EVENT_BUS.register(BuyConfirm.class);
        MinecraftForge.EVENT_BUS.register(SagaButton.class);
        MinecraftForge.EVENT_BUS.register(CharacterMenu.class);
        MinecraftForge.EVENT_BUS.register(SpellWheel.class);
        MinecraftForge.EVENT_BUS.register(Notices.class);
        MinecraftForge.EVENT_BUS.register(FightAlert.class);
        MinecraftForge.EVENT_BUS.register(DragonBalls.class);
        MinecraftForge.EVENT_BUS.register(Heart.class);
        MinecraftForge.EVENT_BUS.register(SmeltEngine.class);
        MinecraftForge.EVENT_BUS.register(Planets.class);
        MinecraftForge.EVENT_BUS.register(BlockEngine.class);
        MinecraftForge.EVENT_BUS.register(ChestBook.class);
        // After ChestBook, which recognises real chests.
        MinecraftForge.EVENT_BUS.register(ChestSort.class);
        MinecraftForge.EVENT_BUS.register(VaultRun.class);
        MinecraftForge.EVENT_BUS.register(KeyForge.class);
        MinecraftForge.EVENT_BUS.register(Forms.class);
        MinecraftForge.EVENT_BUS.register(Favorites.class);
        MinecraftForge.EVENT_BUS.register(LobbyMap.class);
        MinecraftForge.EVENT_BUS.register(ListingBook.class);
        MinecraftForge.EVENT_BUS.register(Busy.class);
        MinecraftForge.EVENT_BUS.register(MoneyTrip.class);
        MinecraftForge.EVENT_BUS.register(Mount.class);
        MinecraftForge.EVENT_BUS.register(Dungeons.class);
        MinecraftForge.EVENT_BUS.register(PartyKeep.class);
        MinecraftForge.EVENT_BUS.register(LockKey.class);
        MinecraftForge.EVENT_BUS.register(Follow.class);
        MinecraftForge.EVENT_BUS.register(PageWheel.class);
        MinecraftForge.EVENT_BUS.register(KiShot.class);
        MinecraftForge.EVENT_BUS.register(Looks.class);
        MinecraftForge.EVENT_BUS.register(CrashKey.class);
    }

    @SubscribeEvent
    public static void onCommands(RegisterClientCommandsEvent event) {
        // On the next tick: the chat closes right after the command and would close the menu too.
        event.getDispatcher().register(Commands.literal(COMMAND).executes(context -> {
            asked = ConfigScreen::new;
            return 1;
        }));
        event.getDispatcher().register(Commands.literal(AUTO).executes(context -> {
            asked = ToolsScreen::new;
            return 1;
        }));
        event.getDispatcher().register(Commands.literal(SMELT).executes(context -> {
            asked = () -> new SmeltScreen(SmeltScreen.SMELT);
            return 1;
        }));
        event.getDispatcher().register(Commands.literal(PLANETS).executes(context -> {
            asked = PlanetScreen::new;
            return 1;
        }));
        event.getDispatcher().register(Commands.literal(BLOCKS).executes(context -> {
            asked = () -> new SmeltScreen(SmeltScreen.BLOCKS);
            return 1;
        }));
        event.getDispatcher().register(Commands.literal(CRAFT).executes(context -> {
            asked = () -> new SmeltScreen(SmeltScreen.RECIPES);
            return 1;
        }));
        // The NPCs of the wheel go through here.
        event.getDispatcher().register(Commands.literal(NPC).then(Commands.argument("id", StringArgumentType.greedyString()).executes(context -> {
            LobbyMap.ask(StringArgumentType.getString(context, "id"));
            return 1;
        })));
        event.getDispatcher().register(Commands.literal(SKINS).executes(context -> {
            asked = () -> new WardrobeScreen(null);
            return 1;
        }));
        // Without a name: the next preset.
        event.getDispatcher().register(Commands.literal(PRESET).executes(context -> {
            Wardrobe.next();
            return 1;
        }).then(Commands.argument("name", StringArgumentType.greedyString()).suggests((context, builder) -> {
            Wardrobe.names().forEach(builder::suggest);
            return builder.buildFuture();
        }).executes(context -> {
            Wardrobe.apply(StringArgumentType.getString(context, "name"));
            return 1;
        })));
        event.getDispatcher().register(Commands.literal(KEYCRAFT).executes(context -> {
            asked = KeyForgeScreen::new;
            return 1;
        }));
        event.getDispatcher().register(Commands.literal(SPELL_PRESET).executes(context -> {
            SpellPresets.next();
            return 1;
        }).then(Commands.argument("name", StringArgumentType.greedyString()).suggests((context, builder) -> {
            SpellPresets.names().forEach(builder::suggest);
            return builder.buildFuture();
        }).executes(context -> {
            SpellPresets.apply(StringArgumentType.getString(context, "name"));
            return 1;
        })));
        // Without a name: the forms menu.
        event.getDispatcher().register(Commands.literal(FORM).executes(context -> {
            asked = () -> new FormScreen(null);
            return 1;
        }).then(Commands.argument("name", StringArgumentType.greedyString()).suggests((context, builder) -> {
            Forms.names().forEach(builder::suggest);
            return builder.buildFuture();
        }).executes(context -> {
            Forms.launch(StringArgumentType.getString(context, "name"));
            return 1;
        })));
        event.getDispatcher().register(Commands.literal(OFF).executes(context -> {
            Quick.off(null);
            return 1;
        }));
        event.getDispatcher().register(Commands.literal(SAGA).executes(context -> {
            SagaChain.toggle();
            return 1;
        }));
    }

    private static void registerKeys(RegisterKeyMappingsEvent event) {
        for (KeyMapping key : KEYS) event.register(key);
    }

    /** Resource pack changed: the font too, perhaps. */
    private static void onReload(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) manager -> {
            Ui.forgetLines();
            KnownFiles.forget();
            ItemImages.forget();
            Warm.forget();
            ListingBook.reload(manager);
        });
    }

    @SubscribeEvent
    public static void onScreen(ScreenEvent.Opening event) {
        Ui.forgetLines();
    }

    /** Resets every key of the mod to its default. */
    public static void resetAllKeys() {
        resetKeys(KEYS);
    }

    /** Resets the given keys to their defaults. */
    public static void resetKeys(KeyMapping... keys) {
        for (KeyMapping key : keys) {
            key.setKeyModifierAndCode(key.getDefaultKeyModifier(), key.getDefaultKey());
        }
        KeyMapping.resetMapping();
        Minecraft.getInstance().options.save();
    }

    /** Called on the press itself, without waiting for the next tick: the view changes immediately. */
    private static void viewKeys() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen != null || mc.player == null) return;
        while (PHOTO.consumeClick()) {
            if (PhotoMode.playing()) PhotoMode.backToPanel();
            else PhotoMode.start();
            if (PhotoMode.active()) return;
        }
        if (PhotoMode.active()) {
            // Character controlled in photo mode: the view must not change.
            while (mc.options.keyTogglePerspective.consumeClick()) { }
            while (FREE.consumeClick()) { }
            return;
        }
        if (!Settings.get().cameraModule) {
            // Mod camera off: F5 stays the game's own.
            if (!Settings.get().gameFreeView) {
                while (FREE.consumeClick()) { }
                return;
            }
        } else while (mc.options.keyTogglePerspective.consumeClick()) FreeLook.cycle();
        while (FREE.consumeClick()) {
            if (Settings.get().freeViewToggle && FreeLook.active()) FreeLook.stop();
            else FreeLook.start();
        }
    }

    @SubscribeEvent
    public static void onKey(InputEvent.Key event) {
        if (event.getAction() == GLFW.GLFW_PRESS && Minecraft.getInstance().options.keyTogglePerspective.matches(event.getKey(), event.getScanCode()))
            ViewLock.pressed();
        viewKeys();
    }

    @SubscribeEvent
    public static void onMouseButton(InputEvent.MouseButton.Post event) {
        if (event.getAction() == GLFW.GLFW_PRESS && Minecraft.getInstance().options.keyTogglePerspective.matchesMouse(event.getButton()))
            ViewLock.pressed();
        viewKeys();
    }

    @SubscribeEvent
    public static void onFrame(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.START) return;
        GlowHoles.clear();
        Minecraft mc = Minecraft.getInstance();
        if (FreeLook.active() && (mc.player == null || mc.player.isDeadOrDying()
                || (!Settings.get().freeViewToggle && (mc.screen != null || !held(FREE))))) FreeLook.stop();
        run(FRAMES);
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.phase == TickEvent.Phase.START) {
            // Safety net: runs before the game reads F5.
            viewKeys();
            FarmFocus.back(mc);
            MoneyTrip.hold(mc);
            return;
        }
        run(TICKS);
        offerSetup(mc);
        offerNews(mc);
        Senzuwarma.offer(mc);
        if (mc.player == null) return;
        if (asked != null) {
            if (mc.screen == null) mc.setScreen(asked.get());
            asked = null;
        }
        while (MENU.consumeClick()) {
            if (mc.screen == null) mc.setScreen(new ConfigScreen());
        }
        if (!held(WHEEL)) WheelScreen.released();
        while (WHEEL.consumeClick()) {
            // Window already behind: this Alt was the one of an Alt+Tab.
            if (mc.screen == null && mc.isWindowActive() && WheelScreen.ready()) mc.setScreen(new WheelScreen(WHEEL, 0));
        }
        while (NEXT_PRESET.consumeClick()) Wardrobe.next();
        while (FAVORITE.consumeClick()) if (mc.screen == null) Favorites.held();
        while (NEXT_FORM.consumeClick()) Forms.cycle();
        while (STABLE.consumeClick()) StableFlight.pressed(mc);
        while (FORMS.consumeClick()) if (mc.screen == null) mc.setScreen(new FormScreen(null));
        while (NEXT_SPELLS.consumeClick()) SpellPresets.next();
        SpellPresets.tick();
        while (MODE.consumeClick()) {
            Settings s = Settings.get();
            if (s.cameraModule) s.mode = (s.mode + 1) % 3;
        }
        // Like shift lock: the body stays turned towards the camera.
        if (Settings.get().alignBody && CameraController.active() && !FreeLook.active()
                && !mc.player.isPassenger()) {
            mc.player.setYBodyRot(mc.player.getYRot());
        }
    }

    /** First time with this version: the setup opens, in the main menu or in game. */
    private static void offerSetup(Minecraft mc) {
        if (Settings.get().setupDone || mc.getOverlay() != null) return;
        boolean menu = mc.level == null && mc.screen != null && AutoJoin.mainMenu(mc.screen);
        boolean game = mc.player != null && mc.screen == null;
        if (!menu && !game) return;
        if (++setupWait < 10) return;
        setupWait = 0;
        // The game language is the initial choice.
        String code = mc.options.languageCode;
        if ("en".equals(Settings.get().language)) {
            // Only when no other language was chosen before.
            for (String known : L.CODES) if (code.startsWith(known + "_")) Settings.get().language = known;
        }
        mc.setScreen(new WelcomeScreen(mc.screen, false));
    }

    /** First connection with a new official version: its news is shown once. */
    private static void offerNews(Minecraft mc) {
        Settings s = Settings.get();
        String current = Features.current();
        boolean again = current.equals(s.seenVersion) && !Features.edition().equals(current) && !Features.edition().equals(s.seenNews);
        if (!s.setupDone || current.equals(s.seenVersion) && !again) return;
        // From the first frame of the world, before the player moves. If a loading screen, a lobby change or a server menu replaces it,
        // it comes back afterwards: only the player marks it as seen.
        if (mc.player == null || mc.screen != null || mc.getOverlay() != null || PhotoMode.active()) return;
        // The test build of 2.3.7 may have been seen: the final one is still announced.
        String seen = again ? "2.3.6" : s.seenVersion == null ? NewsLogic.FIRST : NewsLogic.from(s.seenVersion, current);
        // The screen records the version itself once closed by the player.
        if (Features.news(seen, current).isEmpty()) Features.markSeen();
        else mc.setScreen(new NewsScreen(null, current, seen));
    }

    /** Direct read of the key: works even when it is also used for something else. */
    public static boolean held(KeyMapping mapping) {
        InputConstants.Key key = mapping.getKey();
        long window = Minecraft.getInstance().getWindow().getWindow();
        if (key.getType() == InputConstants.Type.MOUSE) {
            return GLFW.glfwGetMouseButton(window, key.getValue()) == GLFW.GLFW_PRESS;
        }
        // CTRL by default for the zoom: both CTRL keys count.
        if (mapping == ZOOM && key.getValue() == GLFW.GLFW_KEY_LEFT_CONTROL) return Screen.hasControlDown();
        return key.getValue() >= 0 && InputConstants.isKeyDown(window, key.getValue());
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onScroll(InputEvent.MouseScrollingEvent event) {
        if (Minecraft.getInstance().screen != null || event.getDeltaY() == 0 || PhotoMode.active()) return;
        if (SpellWheel.scrolled(event.getDeltaY())) {
            event.setCanceled(true);
            return;
        }
        Settings s = Settings.get();
        double steps = s.invertZoom ? -event.getDeltaY() : event.getDeltaY();
        if (FreeLook.active()) {
            // In free look the wheel zooms directly, without touching the normal zoom. With the zoom key, the mouse turns the head: no
            // zoom at the same time.
            if (!held(ZOOM)) FreeLook.zoom(steps);
        } else {
            if (s.zoomLocked || (s.zoomNeedsCtrl && !held(ZOOM))) return;
            // From first person, always with the key: otherwise the wheel would no longer change slots.
            if (!CameraController.active()) {
                if (!s.zoomFromFirst || steps > 0 || !held(ZOOM) || !CameraController.leaveFirstPerson()) return;
            } else CameraController.zoom(steps, s.zoomFromFirst && held(ZOOM));
        }
        event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onFovEffect(ComputeFovModifierEvent event) {
        event.setNewFovModifier(CameraController.effect(event.getNewFovModifier()));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onFov(ViewportEvent.ComputeFov event) {
        if (!event.usedConfiguredFov()) return;
        // After: the character framing is computed without the zoom, the aim stays centred.
        event.setFOV(Zoom.apply(CameraController.frameFov(event.getFOV())));
    }
}

package fr.zenkaismputilities;

import fr.zenkaismputilities.body.Bodies;
import fr.zenkaismputilities.camera.CameraController;
import fr.zenkaismputilities.camera.FreeLook;
import fr.zenkaismputilities.camera.PhotoMode;
import fr.zenkaismputilities.camera.ViewLock;
import fr.zenkaismputilities.camera.Zoom;
import fr.zenkaismputilities.chat.ChatFilter;
import fr.zenkaismputilities.chat.ChatKeep;
import fr.zenkaismputilities.chat.ChatSave;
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
import fr.zenkaismputilities.combat.StatMax;
import fr.zenkaismputilities.core.Borderless;
import fr.zenkaismputilities.core.Busy;
import fr.zenkaismputilities.core.CrashKey;
import fr.zenkaismputilities.core.Disk;
import fr.zenkaismputilities.core.Guard;
import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.core.UpdateNotice;
import fr.zenkaismputilities.craft.BlockEngine;
import fr.zenkaismputilities.craft.KeyForge;
import fr.zenkaismputilities.craft.SmeltEngine;
import fr.zenkaismputilities.emote.EmotePlay;
import fr.zenkaismputilities.emote.Stunts;
import fr.zenkaismputilities.form.FormBook;
import fr.zenkaismputilities.form.FormScreen;
import fr.zenkaismputilities.form.Forms;
import fr.zenkaismputilities.hud.Announce;
import fr.zenkaismputilities.hud.Banner;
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
import fr.zenkaismputilities.item.SenzuBreak;
import fr.zenkaismputilities.item.Senzuwarma;
import fr.zenkaismputilities.item.VaultBack;
import fr.zenkaismputilities.item.VaultRun;
import fr.zenkaismputilities.market.BuyConfirm;
import fr.zenkaismputilities.market.ListingBook;
import fr.zenkaismputilities.market.MarketButton;
import fr.zenkaismputilities.market.PriceBook;
import fr.zenkaismputilities.market.SellEngine;
import fr.zenkaismputilities.market.VaultSale;
import fr.zenkaismputilities.menu.ConfigScreen;
import fr.zenkaismputilities.quality.Quality;
import fr.zenkaismputilities.remind.Reminders;
import fr.zenkaismputilities.render.GlowHoles;
import fr.zenkaismputilities.render.Warm;
import fr.zenkaismputilities.render.fast.ItemImages;
import fr.zenkaismputilities.render.fast.KnownFiles;
import fr.zenkaismputilities.session.Session;
import fr.zenkaismputilities.session.SleepMode;
import fr.zenkaismputilities.session.SessionPanel;
import fr.zenkaismputilities.session.TimerPanels;
import fr.zenkaismputilities.session.SessionScreen;
import fr.zenkaismputilities.slot.SlotPlay;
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
import fr.zenkaismputilities.wardrobe.Horns;
import fr.zenkaismputilities.wardrobe.Looks;
import fr.zenkaismputilities.wardrobe.Preview;
import fr.zenkaismputilities.wardrobe.Skins;
import fr.zenkaismputilities.wardrobe.Wardrobe;
import fr.zenkaismputilities.wheel.WheelScreen;
import fr.zenkaismputilities.world.DragonBalls;
import fr.zenkaismputilities.world.Planets;
import fr.zenkaismputilities.world.SagaButton;
import fr.zenkaismputilities.world.SagaChain;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraftforge.client.event.ComputeFovModifierEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.GameShuttingDownEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.lwjgl.glfw.GLFW;

public final class ClientEvents {
    private ClientEvents() {}

    private static Guard guard(String name, Consumer<Minecraft> work) {
        return new Guard(name, () -> work.accept(Minecraft.getInstance()));
    }

    private static String failed() {
        return L.t("Stopped: unexpected error");
    }

    /** On every tick, in this order. An error in one stops neither the others nor the game. */
    private static final Guard[] TICKS = {
            guard("Quality", Quality::tick), guard("Trophies", Trophies::tick), guard("ChatSave", ChatSave::tick), guard("Heart", Heart::tick),
                    guard("UpdateNotice", UpdateNotice::tick),
            guard("FarmMenus", FarmFocus::menus), guard("Bodies", Bodies::tick), guard("Looks", Looks::tick), guard("Skins", Skins::tick), guard("Forms", Forms::tick),
            guard("Wardrobe", Wardrobe::tick), guard("SlotPlay", SlotPlay::tick), guard("Warm", Warm::tick), new Guard("ViewLock", ViewLock::tick),
            new Guard("Borderless", Borderless::update),
            new Guard("Keys", ModKeys::first), guard("ServerPack", ServerPack::tick), new Guard("AutoJoin", AutoJoin::tick),
            new Guard("SellEngine", SellEngine::tick, () -> SellEngine.stop(failed())),
            new Guard("VaultSale", VaultSale::tick, VaultSale::stop),
            new Guard("SmeltEngine", SmeltEngine::tick, () -> SmeltEngine.stop(failed())),
            new Guard("BlockEngine", () -> BlockEngine.tick(Minecraft.getInstance()), () -> BlockEngine.stop(failed())),
            new Guard("KeyForge", KeyForge::tick, () -> KeyForge.stop(failed())),
            new Guard("LobbyMap", LobbyMap::tick), guard("MasteryBar", MasteryBar::tick), guard("SagaChain", SagaChain::tick),
            guard("SpellWheel", SpellWheel::tick),
            guard("Planets", Planets::tick), guard("PhotoMode", PhotoMode::tick), guard("Busy", Busy::tick),
            guard("FightAlert", FightAlert::tick),
            new Guard("MoneyTrip", () -> MoneyTrip.tick(Minecraft.getInstance()), MoneyTrip::stop),
            new Guard("MentalTimer", () -> MentalTimer.tick(Minecraft.getInstance()), MentalTimer::stop),
            guard("RiftCall", RiftCall::tick), guard("Dungeons", Dungeons::tick), guard("PartyKeep", PartyKeep::tick),
            guard("RiftTicket", RiftTicket::tick), guard("SenzuBreak", SenzuBreak::tick), guard("Reminders", Reminders::tick), guard("SleepMode", SleepMode::tick),
            guard("LockKey", LockKey::tick), guard("StatMax", StatMax::tick), guard("Follow", Follow::tick), guard("Announce", Announce::tick),
            new Guard("ChatFilter", ChatFilter::tick), guard("Homes", Homes::tick),
            guard("NightKeep", NightKeep::tick), guard("DragonBalls", DragonBalls::tick), guard("HandRefill", HandRefill::tick),
            guard("DropRules", DropRules::tick), guard("ChestSort", ChestSort::tick),
            new Guard("VaultRun", () -> VaultRun.tick(Minecraft.getInstance()), () -> VaultRun.stop(failed())),
            guard("PriceBook", PriceBook::tick), guard("Session", Session::tick),
            guard("Emotes", EmotePlay::tick),
            new Guard("Settings", ClientEvents::remember)
    };
    /** Before every frame. */
    private static final Guard[] FRAMES = {
            new Guard("Preview.giveBack", Preview::giveBack),
            new Guard("Quality.frame", Quality::frame), new Guard("ViewLock.restore", ViewLock::restore), new Guard("CameraController", CameraController::frame),
            new Guard("Rift", Rift::frame),
            guard("Zoom", Zoom::frame), guard("SpellWheel.frame", SpellWheel::frame),
            new Guard("Emotes.frame", EmotePlay::frame)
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

    /** Often in a menu or right after, rarely in play: comparing all the settings takes a little time. */
    private static void remember() {
        boolean menu = Minecraft.getInstance().screen != null;
        ticks++;
        if (menu ? ticks % 10 != 0 : !menuBefore && ticks % 100 != 0) return;
        menuBefore = menu;
        ModKeys.remember();
        Settings.get().save();
    }

    private static boolean menuBefore;

    /** Game closing: nothing changed in the last seconds is lost. */
    @SubscribeEvent
    public static void onStop(GameShuttingDownEvent event) {
        try {
            ModKeys.remember();
            Settings.get().save();
            PriceBook.save();
            Session.save();
            ChatSave.save();
        } catch (RuntimeException e) {
            ZenkaiSMPUtilities.LOGGER.warn("Settings not saved at the end", e);
        }
        Disk.flush();
    }

    private static int ticks;

    static void init(IEventBus modBus) {
        modBus.addListener(ModKeys::register);
        modBus.addListener(ClientEvents::onReload);
        modBus.addListener(SessionPanel::register);
        modBus.addListener(TimerPanels::register);
        modBus.addListener(Capes::onModels);
        modBus.addListener(Horns::onModels);
        modBus.addListener(FinerItems::onModels);
        modBus.addListener(FinerItems::onBaked);
        modBus.addListener(Senzuwarma::onModels);
        modBus.addListener(Senzuwarma::onBaked);
        MinecraftForge.EVENT_BUS.register(Senzuwarma.class);
        MinecraftForge.EVENT_BUS.register(ClientEvents.class);
        MinecraftForge.EVENT_BUS.register(ModCommands.class);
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
        MinecraftForge.EVENT_BUS.register(StatMax.class);
        MinecraftForge.EVENT_BUS.register(SpellWheel.class);
        MinecraftForge.EVENT_BUS.register(Notices.class);
        MinecraftForge.EVENT_BUS.register(FightAlert.class);
        MinecraftForge.EVENT_BUS.register(Banner.class);
        MinecraftForge.EVENT_BUS.register(SleepMode.class);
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
        MinecraftForge.EVENT_BUS.register(FormBook.class);
        MinecraftForge.EVENT_BUS.register(Favorites.class);
        MinecraftForge.EVENT_BUS.register(LobbyMap.class);
        MinecraftForge.EVENT_BUS.register(ListingBook.class);
        MinecraftForge.EVENT_BUS.register(PriceBook.class);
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
        MinecraftForge.EVENT_BUS.register(Stunts.class);
    }

    /** Resource pack changed: the font too, perhaps. */
    private static void onReload(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) manager -> {
            Ui.forgetLines();
            KnownFiles.forget();
            ItemImages.forget();
            Warm.forget();
            EmotePlay.forget();
            ListingBook.reload(manager);
        });
    }

    @SubscribeEvent
    public static void onScreen(ScreenEvent.Opening event) {
        Ui.forgetLines();
    }

    /** Called on the press itself, without waiting for the next tick: the view changes immediately. */
    private static void viewKeys() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen != null || mc.player == null) return;
        while (ModKeys.PHOTO.consumeClick()) {
            if (PhotoMode.playing()) PhotoMode.backToPanel();
            else PhotoMode.start();
            if (PhotoMode.active()) return;
        }
        if (PhotoMode.active()) {
            // Character controlled in photo mode: the view must not change.
            while (mc.options.keyTogglePerspective.consumeClick()) { }
            while (ModKeys.FREE.consumeClick()) { }
            return;
        }
        if (!Settings.get().camera.cameraModule) {
            // Mod camera off: F5 stays the game's own.
            if (!Settings.get().camera.gameFreeView) {
                while (ModKeys.FREE.consumeClick()) { }
                return;
            }
        } else while (mc.options.keyTogglePerspective.consumeClick()) FreeLook.cycle();
        while (ModKeys.FREE.consumeClick()) {
            if (Settings.get().camera.freeViewToggle && FreeLook.active()) FreeLook.stop();
            else FreeLook.start();
        }
    }

    @SubscribeEvent
    public static void onKey(InputEvent.Key event) {
        if (event.getAction() == GLFW.GLFW_PRESS && Minecraft.getInstance().options.keyTogglePerspective.matches(event.getKey(),
                event.getScanCode()))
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
                || (!Settings.get().camera.freeViewToggle && (mc.screen != null || !ModKeys.held(ModKeys.FREE))))) FreeLook.stop();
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
        FirstLaunch.offer(mc);
        Senzuwarma.offer(mc);
        if (mc.player == null) return;
        ModCommands.open(mc);
        while (ModKeys.MENU.consumeClick()) {
            if (mc.screen == null) mc.setScreen(new ConfigScreen());
        }
        if (!ModKeys.held(ModKeys.WHEEL)) WheelScreen.released();
        while (ModKeys.WHEEL.consumeClick()) {
            // Window already behind: this Alt was the one of an Alt+Tab.
            if (mc.screen == null && mc.isWindowActive() && WheelScreen.ready()) mc.setScreen(new WheelScreen(ModKeys.WHEEL, 0));
        }
        while (ModKeys.NEXT_PRESET.consumeClick()) Wardrobe.next();
        while (ModKeys.FAVORITE.consumeClick()) if (mc.screen == null) Favorites.held();
        while (ModKeys.NEXT_FORM.consumeClick()) Forms.cycle();
        while (ModKeys.STABLE.consumeClick()) StableFlight.pressed(mc);
        while (ModKeys.FORMS.consumeClick()) if (mc.screen == null) mc.setScreen(new FormScreen(null));
        while (ModKeys.DASH.consumeClick()) if (mc.screen == null) mc.setScreen(new SessionScreen());
        while (ModKeys.NEXT_SPELLS.consumeClick()) SpellPresets.next();
        SpellPresets.tick();
        while (ModKeys.MODE.consumeClick()) {
            Settings s = Settings.get();
            if (s.camera.cameraModule) s.camera.mode = (s.camera.mode + 1) % 3;
        }
        // Like shift lock: the body stays turned towards the camera.
        if (Settings.get().camera.alignBody && CameraController.active() && !FreeLook.active()
                && !mc.player.isPassenger()) {
            mc.player.setYBodyRot(mc.player.getYRot());
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onScroll(InputEvent.MouseScrollingEvent event) {
        if (Minecraft.getInstance().screen != null || event.getDeltaY() == 0 || PhotoMode.active()) return;
        if (SpellWheel.scrolled(event.getDeltaY())) {
            event.setCanceled(true);
            return;
        }
        Settings s = Settings.get();
        double steps = s.camera.invertZoom ? -event.getDeltaY() : event.getDeltaY();
        if (FreeLook.active()) {
            // In free look the wheel zooms directly, without touching the normal zoom. With the zoom key, the mouse turns the head: no
            // zoom at the same time.
            if (!ModKeys.held(ModKeys.ZOOM)) FreeLook.zoom(steps);
        } else {
            if (s.camera.zoomLocked || (s.camera.zoomNeedsCtrl && !ModKeys.held(ModKeys.ZOOM))) return;
            // From first person, always with the key: otherwise the wheel would no longer change slots.
            if (!CameraController.active()) {
                if (!s.camera.zoomFromFirst || steps > 0 || !ModKeys.held(ModKeys.ZOOM) || !CameraController.leaveFirstPerson()) return;
            } else CameraController.zoom(steps, s.camera.zoomFromFirst && ModKeys.held(ModKeys.ZOOM));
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

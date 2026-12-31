package fr.zenkaismputilities;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.commands.Commands;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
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

import java.util.function.Consumer;
import java.util.function.Supplier;

public final class ClientEvents {
    private ClientEvents() {}

    /** Ouvre le menu du mod, depuis le chat ou la roue. Reste sur ce PC. */
    static final String COMMAND = "zmputils";
    /** Onglets de l'atelier, planètes détruites, arrêt ou reprise de la saga enchaînée, et PNJ de la roue. */
    static final String SMELT = "zmpuautosmelt", BLOCKS = "zmpublocks", CRAFT = "zmpuautocraft",
            PLANETS = "zmpuplanets", SAGA = "zmpusaga", NPC = "zmpunpc", OFF = "zmpuoff",
            SKINS = "zmpuskins", PRESET = "zmpupreset", SPELL_PRESET = "zmpuspells", KEYCRAFT = "zmpukeys", FORM = "zmpuform";
    private static Supplier<Screen> asked;

    private static final String CATEGORY = "key.categories.zenkaismp_utilities";

    static final KeyMapping MENU = key("menu", GLFW.GLFW_KEY_KP_9);
    static final KeyMapping WHEEL = key("wheel", GLFW.GLFW_KEY_LEFT_ALT);
    static final KeyMapping MODE = key("mode", InputConstants.UNKNOWN.getValue());
    /** À tenir pour changer la distance de la caméra à la molette. */
    static final KeyMapping ZOOM = key("zoom", GLFW.GLFW_KEY_LEFT_CONTROL);
    /** Zoom façon OptiFine : sans touche au départ. */
    static final KeyMapping LOOK = key("look", InputConstants.UNKNOWN.getValue());
    /** Roue des techniques : premier bouton sur le côté de la souris, demandé par l'auteur. */
    static final KeyMapping SPELLS = new KeyMapping("key." + ZenkaiSMPUtilities.ID + ".spells", KeyConflictContext.IN_GAME,
            InputConstants.Type.MOUSE, GLFW.GLFW_MOUSE_BUTTON_4, CATEGORY);
    static final KeyMapping FREE = key("freeview", GLFW.GLFW_KEY_RIGHT_ALT);
    static final KeyMapping PHOTO = key("photo", GLFW.GLFW_KEY_F6);
    static final KeyMapping WHEEL_ADD = key("wheeladd", GLFW.GLFW_KEY_KP_ADD);
    static final KeyMapping WHEEL_REMOVE = key("wheelremove", GLFW.GLFW_KEY_KP_SUBTRACT);
    /** Préset de skins suivant : sans touche au départ. */
    static final KeyMapping NEXT_PRESET = key("preset", InputConstants.UNKNOWN.getValue());
    static final KeyMapping NEXT_SPELLS = key("spellpreset", InputConstants.UNKNOWN.getValue());
    /** Présets de forme : sans touche au départ. */
    static final KeyMapping FORMS = key("forms", InputConstants.UNKNOWN.getValue());
    static final KeyMapping NEXT_FORM = key("nextform", InputConstants.UNKNOWN.getValue());
    /** Objet favori : sans touche au départ. */
    static final KeyMapping FAVORITE = new KeyMapping("key." + ZenkaiSMPUtilities.ID + ".favorite", KeyConflictContext.UNIVERSAL,
            InputConstants.UNKNOWN, CATEGORY);
    /** Coupe le vol stable un moment : sans touche au départ. */
    static final KeyMapping STABLE = key("stable", InputConstants.UNKNOWN.getValue());
    /** Ferme le jeu à l'instant : sans touche au départ, pour éviter un appui par erreur. */
    static final KeyMapping CRASH = new KeyMapping("key." + ZenkaiSMPUtilities.ID + ".crash", KeyConflictContext.UNIVERSAL,
            InputConstants.UNKNOWN, CATEGORY);
    private static final KeyMapping[] KEYS = {MENU, WHEEL, MODE, ZOOM, FREE, PHOTO, WHEEL_ADD, WHEEL_REMOVE, LOOK, SPELLS, NEXT_PRESET, NEXT_SPELLS, FORMS, NEXT_FORM, FAVORITE, CRASH, STABLE};

    private static Guard guard(String name, Consumer<Minecraft> work) {
        return new Guard(name, () -> work.accept(Minecraft.getInstance()));
    }

    private static String failed() {
        return L.t("Stopped: unexpected error", "Arrêt : erreur imprévue");
    }

    /** À chaque tick, dans cet ordre. Une erreur dans l'une n'arrête ni les autres, ni le jeu. */
    private static final Guard[] TICKS = {
            guard("Trophies", Trophies::tick), guard("Heart", Heart::tick), guard("FarmMenus", FarmFocus::menus), guard("Looks", Looks::tick), guard("Skins", Skins::tick), guard("Forms", Forms::tick), guard("Wardrobe", Wardrobe::tick), guard("Warm", Warm::tick), new Guard("ViewLock", ViewLock::tick), new Guard("Borderless", Borderless::update),
            new Guard("Keys", ClientEvents::firstKeys), guard("ServerPack", ServerPack::tick), new Guard("AutoJoin", AutoJoin::tick),
            new Guard("SellEngine", SellEngine::tick, () -> SellEngine.stop(failed())), new Guard("SmeltEngine", SmeltEngine::tick, () -> SmeltEngine.stop(failed())),
            new Guard("BlockEngine", () -> BlockEngine.tick(Minecraft.getInstance()), () -> BlockEngine.stop(failed())),
            new Guard("KeyForge", KeyForge::tick, () -> KeyForge.stop(failed())),
            new Guard("LobbyMap", LobbyMap::tick), guard("MasteryBar", MasteryBar::tick), guard("SagaChain", SagaChain::tick), guard("SpellWheel", SpellWheel::tick),
            guard("Planets", Planets::tick), guard("PhotoMode", PhotoMode::tick), guard("Busy", Busy::tick), guard("FightAlert", FightAlert::tick),
            new Guard("MoneyTrip", () -> MoneyTrip.tick(Minecraft.getInstance()), MoneyTrip::stop),
            new Guard("MentalTimer", () -> MentalTimer.tick(Minecraft.getInstance()), MentalTimer::stop),
            guard("RiftCall", RiftCall::tick), guard("Dungeons", Dungeons::tick), guard("PartyKeep", PartyKeep::tick), guard("RiftTicket", RiftTicket::tick),
            guard("LockKey", LockKey::tick), guard("Follow", Follow::tick), guard("Announce", Announce::tick), new Guard("ChatFilter", ChatFilter::tick), guard("Homes", Homes::tick),
            guard("NightKeep", NightKeep::tick), guard("DragonBalls", DragonBalls::tick), guard("HandRefill", HandRefill::tick), guard("DropRules", DropRules::tick), guard("ChestSort", ChestSort::tick), new Guard("VaultRun", () -> VaultRun.tick(Minecraft.getInstance()), () -> VaultRun.stop(failed())), new Guard("Settings", ClientEvents::remember)
    };
    /** Avant chaque image. */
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
                    "One feature stopped after an error (%s). The rest still works. It comes back at the next launch.",
                    "Une fonction s'est arrêtée après une erreur (%s). Le reste marche toujours. Elle revient au prochain lancement.").formatted(guard.name)), false);
        }
    }

    private static void firstKeys() {
        if (keysRestored) return;
        keysRestored = true;
        restoreKeys();
        rememberKeys();
    }

    /** Souvent dans un menu ou juste après, rarement en jeu : comparer tous les réglages prend un peu de temps à chaque fois. */
    private static void remember() {
        boolean menu = Minecraft.getInstance().screen != null;
        ticks++;
        if (menu ? ticks % 10 != 0 : !menuBefore && ticks % 100 != 0) return;
        menuBefore = menu;
        rememberKeys();
        Settings.get().save();
    }

    private static boolean menuBefore;

    /** Fermeture du jeu : rien de changé dans les dernières secondes n'est perdu. */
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

    /** Les touches sont aussi gardées dans nos réglages, au cas où options.txt serait remplacé. */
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

    /** Une seule fois : la roue des techniques était sans touche avant. Une touche déjà choisie, ou un bouton déjà pris, ne change pas. */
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

    /** Touches facultatives : Suppr les enlève. */
    static boolean optional(KeyMapping key) {
        return key == LOOK || key == SPELLS || key == MODE || key == NEXT_PRESET || key == NEXT_SPELLS || key == FORMS || key == NEXT_FORM || key == FAVORITE || key == CRASH || key == STABLE;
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
        modBus.addListener(Skins::onModels);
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
        // Après ChestBook, qui reconnaît les vrais coffres.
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
        // Au tick suivant : le chat se ferme juste après la commande et fermerait aussi le menu.
        event.getDispatcher().register(Commands.literal(COMMAND).executes(context -> {
            asked = ConfigScreen::new;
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
        // Les PNJ de la roue passent par ici.
        event.getDispatcher().register(Commands.literal(NPC).then(Commands.argument("id", StringArgumentType.greedyString()).executes(context -> {
            LobbyMap.ask(StringArgumentType.getString(context, "id"));
            return 1;
        })));
        event.getDispatcher().register(Commands.literal(SKINS).executes(context -> {
            asked = () -> new WardrobeScreen(null);
            return 1;
        }));
        // Sans nom : le préset suivant.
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
        // Sans nom : le menu des formes.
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

    /** Pack de textures changé : la police aussi, peut-être. */
    private static void onReload(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) manager -> {
            Ui.forgetLines();
            KnownFiles.forget();
            Warm.forget();
            ListingBook.reload(manager);
        });
    }

    @SubscribeEvent
    public static void onScreen(ScreenEvent.Opening event) {
        Ui.forgetLines();
    }

    /** Remet toutes les touches du mod à leur valeur d'origine. */
    static void resetAllKeys() {
        resetKeys(KEYS);
    }

    /** Remet les touches données à leur valeur d'origine. */
    static void resetKeys(KeyMapping... keys) {
        for (KeyMapping key : keys) {
            key.setKeyModifierAndCode(key.getDefaultKeyModifier(), key.getDefaultKey());
        }
        KeyMapping.resetMapping();
        Minecraft.getInstance().options.save();
    }

    /** Appelé dès l'appui, sans attendre le tick suivant : le changement de vue est immédiat. */
    private static void viewKeys() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen != null || mc.player == null) return;
        while (PHOTO.consumeClick()) {
            if (PhotoMode.playing()) PhotoMode.backToPanel();
            else PhotoMode.start();
            if (PhotoMode.active()) return;
        }
        if (PhotoMode.active()) {
            // Personnage contrôlé en mode photo : la vue ne doit pas changer.
            while (mc.options.keyTogglePerspective.consumeClick()) { }
            while (FREE.consumeClick()) { }
            return;
        }
        if (!Settings.get().cameraModule) {
            // Caméra du mod désactivée : F5 reste celui du jeu.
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
        if (event.getAction() == GLFW.GLFW_PRESS && Minecraft.getInstance().options.keyTogglePerspective.matches(event.getKey(), event.getScanCode())) ViewLock.pressed();
        viewKeys();
    }

    @SubscribeEvent
    public static void onMouseButton(InputEvent.MouseButton.Post event) {
        if (event.getAction() == GLFW.GLFW_PRESS && Minecraft.getInstance().options.keyTogglePerspective.matchesMouse(event.getButton())) ViewLock.pressed();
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
            // Filet de sécurité : passe avant que le jeu ne lise F5.
            viewKeys();
            FarmFocus.back(mc);
            MoneyTrip.hold(mc);
            return;
        }
        run(TICKS);
        offerSetup(mc);
        offerNews(mc);
        if (mc.player == null) return;
        if (asked != null) {
            if (mc.screen == null) mc.setScreen(asked.get());
            asked = null;
        }
        while (MENU.consumeClick()) {
            if (mc.screen == null) mc.setScreen(new ConfigScreen());
        }
        if (!held(WHEEL)) WheelScreen.spent = false;
        while (WHEEL.consumeClick()) {
            // Fenêtre déjà derrière : cet Alt était celui d'un Alt+Tab.
            if (mc.screen == null && mc.isWindowActive() && !WheelScreen.spent) mc.setScreen(new WheelScreen(WHEEL, 0));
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
        // Comme le shift lock : le corps reste tourné vers la caméra.
        if (Settings.get().alignBody && CameraController.active() && !FreeLook.active()
                && !mc.player.isPassenger()) {
            mc.player.setYBodyRot(mc.player.getYRot());
        }
    }

    /** Première fois avec cette version : la configuration s'ouvre, au menu principal ou en jeu. */
    private static void offerSetup(Minecraft mc) {
        if (Settings.get().setupDone || mc.getOverlay() != null) return;
        boolean menu = mc.level == null && mc.screen != null && AutoJoin.mainMenu(mc.screen);
        boolean game = mc.player != null && mc.screen == null;
        if (!menu && !game) return;
        if (++setupWait < 10) return;
        setupWait = 0;
        // La langue du jeu sert de premier choix.
        String code = mc.options.languageCode;
        if ("en".equals(Settings.get().language)) {
            // Seulement si aucune autre langue n'avait été choisie avant.
            for (String known : L.CODES) if (code.startsWith(known + "_")) Settings.get().language = known;
        }
        mc.setScreen(new SetupScreen(mc.screen));
    }

    /** Première connexion avec une nouvelle version officielle : ses nouveautés s'affichent une fois. */
    private static void offerNews(Minecraft mc) {
        Settings s = Settings.get();
        String current = Features.current();
        boolean again = current.equals(s.seenVersion) && !Features.edition().equals(current) && !Features.edition().equals(s.seenNews);
        if (!s.setupDone || current.equals(s.seenVersion) && !again) return;
        // Dès la première image du monde, avant que le joueur ne bouge. Si un chargement, un changement de lobby ou
        // un menu du serveur remplace l'écran, il revient ensuite : seul le joueur le marque comme vu.
        if (mc.player == null || mc.screen != null || mc.getOverlay() != null || PhotoMode.active()) return;
        // La version d'essai de la 2.3.7 a pu être vue : la définitive s'annonce quand même.
        String seen = again ? "2.3.6" : s.seenVersion == null ? NewsLogic.FIRST : NewsLogic.from(s.seenVersion, current);
        // L'écran note lui-même la version une fois fermé par le joueur.
        if (Features.news(seen, current).isEmpty()) Features.markSeen();
        else mc.setScreen(new NewsScreen(null, current, seen));
    }

    /** Lecture directe de la touche : fonctionne même si elle sert aussi à autre chose. */
    static boolean held(KeyMapping mapping) {
        InputConstants.Key key = mapping.getKey();
        long window = Minecraft.getInstance().getWindow().getWindow();
        if (key.getType() == InputConstants.Type.MOUSE) {
            return GLFW.glfwGetMouseButton(window, key.getValue()) == GLFW.GLFW_PRESS;
        }
        // CTRL par défaut pour le zoom : les deux touches CTRL comptent.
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
            // En vue libre la molette zoome directement, sans toucher au zoom normal.
            // Avec la touche de zoom, la souris tourne la tête : pas de zoom en même temps.
            if (!held(ZOOM)) FreeLook.zoom(steps);
        } else {
            if (s.zoomLocked || (s.zoomNeedsCtrl && !held(ZOOM))) return;
            // Depuis la première personne, toujours avec la touche : sinon la molette ne changerait plus de case.
            if (!CameraController.active()) {
                if (!s.zoomFromFirst || steps > 0 || !held(ZOOM) || !CameraController.leaveFirstPerson()) return;
            } else CameraController.zoom(steps, s.zoomFromFirst && held(ZOOM));
        }
        event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onFov(ViewportEvent.ComputeFov event) {
        if (!event.usedConfiguredFov()) return;
        if (CameraController.active() && CameraController.fovSetting > 0) {
            // Ratio : on garde les effets du jeu (sprint, sous l'eau, etc.).
            double base = Minecraft.getInstance().options.fov().get();
            event.setFOV(event.getFOV() * CameraController.fovSetting / base);
        }
        CameraController.currentFov = event.getFOV();
        // Après : le cadrage du personnage se calcule sans le zoom, la visée reste au centre.
        event.setFOV(Zoom.apply(event.getFOV()));
    }
}

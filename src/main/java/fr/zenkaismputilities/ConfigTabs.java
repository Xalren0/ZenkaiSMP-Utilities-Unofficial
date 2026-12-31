package fr.zenkaismputilities;

/** Le contenu de chaque onglet du menu de réglages, une méthode par onglet. */
abstract class ConfigTabs extends ConfigRows {
    static final int FAVORITES = 10, KEYS = 11, SKINS = 12, COMBAT = 13;
    boolean copied;

    /** Les réglages d'un onglet, dans l'ordre où ils s'affichent. */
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
            case COMBAT -> combat(s);
            default -> about(s);
        }
    }

    private static String stableName(int mode) {
        return switch (mode) {
            case StableFlight.COMBAT -> L.t("Combat only", "Combat seulement");
            case StableFlight.SEARCH -> L.t("Search only", "Recherche seulement");
            default -> L.t("Combat and search", "Combat et recherche");
        };
    }

    private static String followName(int mode) {
        return switch (mode) {
            case Follow.SAFE -> L.t("Skill-safe", "Sauf techniques");
            case Follow.KEY -> "Instant Transmission";
            case Follow.OFF -> L.t("Never", "Jamais");
            default -> L.t("2 right clicks", "2 clics droits");
        };
    }

    private void camera(Settings s) {
        Settings.Profile p = s.profile();
        section(L.t("View", "La vue"));
        toggle(L.t("Mod camera", "Caméra du mod"), s.cameraModule, L.t(
                "OFF: the camera and F5 are exactly those of the game. Lock-on, view lock, free view and zoom still work, with their options below.",
                "NON : la caméra et F5 sont exactement ceux du jeu. Lock-on, verrou de vue, vue libre et zoom marchent toujours, avec leurs options en dessous."),
                () -> {
                    FreeLook.stop();
                    s.cameraModule = !s.cameraModule;
                });
        toggle(L.t("Steady camera", "Caméra sans tremblement"), s.steadyCamera, L.t(
                "The camera no longer moves at each step, nor when you take a hit or charge your ki. Also works without the mod camera.",
                "La caméra ne bouge plus à chaque pas, ni quand tu prends un coup ou charges ton ki. Marche aussi sans la caméra du mod."),
                () -> s.steadyCamera = !s.steadyCamera);
        toggle(L.t("Smooth fights", "Combats sans secousse"), s.smoothFights, L.t(
                "Nothing shakes your view any more: hits, explosions, beam clash, mental training. With the lock-on, the view turns to your target smoothly, even glued to it. Your steps are not changed.",
                "Plus rien ne secoue ta vue : coups, explosions, beam clash, mental training. Avec le lock-on, la vue tourne vers ta cible en douceur, même collé à elle. Tes pas ne changent pas."),
                () -> s.smoothFights = !s.smoothFights);
        if (!s.cameraModule) {
            // Désactivée : les réglages de cadrage n'auraient aucun effet, on les cache. Ceux-ci ne touchent pas aux vues du jeu.
            section(L.t("With the game camera", "Avec la caméra du jeu"));
            toggle(L.t("Never force my F5", "Ne jamais forcer mon F5"), s.gameViewLock, L.t(
                    "Transformations, attacks and scenes no longer push you into third person. Only your F5 key changes the view, and its framing stays the one of the game.",
                    "Transformations, attaques et scènes ne te mettent plus en troisième personne. Seule ta touche F5 change la vue, et son cadrage reste celui du jeu."),
                    () -> s.gameViewLock = !s.gameViewLock);
            toggle(L.t("Free view", "Vue libre"), s.gameFreeView, L.t(
                    "Its key turns around your character, then your view comes back as it was.",
                    "Sa touche tourne autour de ton personnage, puis ta vue revient comme avant."),
                    () -> {
                        FreeLook.stop();
                        s.gameFreeView = !s.gameFreeView;
                    });
            section(L.t("OptiFine zoom", "Zoom OptiFine"));
            opticZoom(s);
            return;
        }
        button("Mode", modeName(s.mode), L.t("Three camera presets. Each keeps its own framing, zoom and FOV.",
                "Trois préréglages de caméra. Chacun garde son cadrage, son zoom et son FOV."),
                () -> s.mode = (s.mode + 1) % 3);
        toggle("Shift lock", s.enabled, L.t(
                "Turns on the mod's third person camera. OFF gives the game's normal back view.",
                "Active la caméra 3e personne du mod. NON : vue de dos normale du jeu."),
                () -> s.enabled = !s.enabled);
        section(L.t("Framing", "Cadrage"));
        slider("Zoom", p.distance, Settings.MIN_DISTANCE, Settings.MAX_DISTANCE,
                L.t("Distance between the camera and your character.", "Distance entre la caméra et le personnage."),
                v -> p.distance = v, v -> String.format("%.1f", v));
        slider(L.t("Lower by", "Vers le bas"), p.screenPos, 0, 0.9,
                L.t("How low your character sits on screen.", "Place le personnage plus ou moins bas à l'écran."),
                v -> p.screenPos = v, Ui::percent);
        slider(L.t("Sideways", "De côté"), p.side, -0.6, 0.6,
                L.t("Moves your character left or right (over the shoulder).",
                        "Décale le personnage à gauche ou à droite (vue par-dessus l'épaule)."),
                v -> p.side = v, Ui::percent);
        slider("FOV", p.fov, 30, 110, L.t("Field of view: higher shows more around you.",
                "Champ de vision : plus haut, on voit plus large."), v -> p.fov = v, Ui::whole);
        section(L.t("Free view and photo", "Vue libre et photo"));
        fold("optic", L.t("OptiFine zoom", "Zoom OptiFine"), () -> opticZoom(s));
        fold("view", L.t("More view options", "Plus d'options de vue"), () -> {
            toggle(L.t("Body follows camera", "Corps aligné"), s.alignBody, L.t(
                    "Your body always faces where the camera looks.",
                    "Le corps reste toujours tourné vers la direction de la caméra."),
                    () -> s.alignBody = !s.alignBody);
            toggle(L.t("F5 view lock", "Verrou vue F5"), s.lockView, L.t(
                    "Stops the game or other mods from changing your view. It is also restored when you come back.",
                    "Empêche le jeu ou d'autres mods de changer ta vue. Elle est aussi reprise à ton retour."),
                    () -> s.lockView = !s.lockView);
            button(L.t("Free view", "Vue libre"), s.freeViewToggle ? L.t("Toggle", "Bascule")
                    : L.t("Hold", "Maintenir"), L.t("Hold: active while the key is down. Toggle: press once to enter, once to leave.",
                    "Maintenir : active tant que la touche est enfoncée. Bascule : un appui pour entrer, un pour sortir."),
                    () -> {
                        FreeLook.stop();
                        s.freeViewToggle = !s.freeViewToggle;
                    });
            slider(L.t("Responsiveness", "Réactivité"), p.smoothing, 2, 30,
                    L.t("How fast the camera reaches new settings. Low is smooth, high is snappy.",
                            "Vitesse des transitions de la caméra. Bas : fluide. Haut : sec."),
                    v -> p.smoothing = v, Ui::whole);
        });
        fold("zoom", L.t("Mouse wheel zoom", "Zoom à la molette"), () -> {
            slider(L.t("Zoom speed", "Vitesse du zoom"), s.zoomStep, 0.05, 0.4,
                    L.t("How much each wheel notch zooms.", "Puissance de chaque cran de molette."),
                    v -> s.zoomStep = v, Ui::percent);
            toggle(L.t("Zoom lock", "Bloquer le zoom"), s.zoomLocked, L.t(
                    "The mouse wheel no longer changes the normal camera zoom.",
                    "La molette ne change plus le zoom de la caméra normale."),
                    () -> s.zoomLocked = !s.zoomLocked);
            toggle(L.t("Zoom needs key", "Zoom avec touche"), s.zoomNeedsCtrl, L.t(
                    "ON: zoom only while the zoom key is held, so the wheel still changes your hotbar slot.",
                    "OUI : zoom seulement avec la touche, la molette continue de changer de case."),
                    () -> s.zoomNeedsCtrl = !s.zoomNeedsCtrl);
            toggle(L.t("Zoom out of first person", "Dézoomer depuis la 1re personne"), s.zoomFromFirst, L.t(
                    "In first person, zoom key + wheel glides out to the mod camera, and back in when you zoom all the way.",
                    "En première personne, touche de zoom + molette recule en douceur vers la caméra du mod, et y revient en zoomant à fond."),
                    () -> s.zoomFromFirst = !s.zoomFromFirst);
            toggle(L.t("Invert zoom", "Inverser le zoom"), s.invertZoom,
                    L.t("Reverses the wheel direction for zooming.", "Inverse le sens de la molette pour le zoom."),
                    () -> s.invertZoom = !s.invertZoom);
        });
        fold("resetCamera", L.t("Reset", "Réinitialiser"), () -> {
            reset(L.t("Reset this mode", "Réinitialiser ce mode"), L.t(
                    "Framing, zoom, FOV and responsiveness of the current mode only.",
                    "Cadrage, zoom, FOV et réactivité du mode actuel seulement."), s::resetCurrent);
            reset(L.t("Reset camera", "Réinit. toute la caméra"), L.t(
                    "All camera options, the three modes, the zoom key and the free view key.",
                    "Toutes les options caméra, les trois modes, les touches de zoom et de vue libre."), () -> {
                FreeLook.stop();
                s.resetCamera();
                ClientEvents.resetKeys(ClientEvents.ZOOM, ClientEvents.FREE, ClientEvents.PHOTO, ClientEvents.LOOK);
            });
        });
    }

    private void hud(Settings s) {
        section(L.t("Layout", "Disposition"));
        button(L.t("Move & resize elements", "Déplacer et redimensionner"), "", L.t(
                "Opens the editor: drag elements, resize them with the wheel.",
                "Ouvre l'éditeur : fais glisser les éléments, change leur taille à la molette."),
                () -> open(new HudEditor()));
        button(L.t("Interface profiles", "Profils d'interface"), "", L.t(
                "Save your interface, send it to a friend as a text, or import one. It fits your screen by itself.",
                "Enregistre ton interface, envoie-la à un ami en texte, ou importe la sienne. Elle s'adapte à ton écran."),
                () -> open(new HudProfileScreen()));
        slider(L.t("All elements size", "Taille de tout"), s.hudScale, 0.5, 2.0,
                L.t("Size of the whole interface at once.", "Taille de toute l'interface d'un coup."),
                v -> s.hudScale = v, Ui::percent);
        slider(L.t("Interface opacity", "Opacité interface"), s.hudOpacity, 0.1, 1.0, L.t(
                "Transparency of the game interface. Each element can also be set in the editor.",
                "Transparence de l'interface du jeu. Chaque élément se règle aussi dans l'éditeur."),
                v -> s.hudOpacity = v, Ui::percent);
        section(L.t("Window", "Fenêtre"));
        toggle("Borderless", s.borderless, L.t("Full screen window without borders: fast Alt+Tab.",
                "Fenêtre plein écran sans bordure : Alt+Tab rapide."), Borderless::toggle);
        toggle(L.t("HDR friendly", "Compatible HDR"), s.borderlessHdr, L.t(
                "With Borderless: keeps Windows HDR by making the window one pixel taller.",
                "Avec Borderless : garde le HDR de Windows grâce à une fenêtre plus haute d'un pixel."),
                () -> s.borderlessHdr = !s.borderlessHdr);
        fold("announce", L.t("On-screen announcements", "Annonces à l'écran"), () -> {
            slider(L.t("Announcement size", "Taille des annonces"), s.announceScale, 0.3, 1.0, L.t(
                    "Big titles of the server, saga cards, regions, invasions, trophies and the fight alert.",
                    "Grands titres du serveur, sagas, régions, invasions, trophées et alerte de combat."),
                    v -> s.announceScale = v, Ui::percent);
            slider(L.t("Announcement opacity", "Opacité des annonces"), s.announceAlpha, 0, 1.0, L.t(
                    "Lower: you see the fight through them. 0% hides them.",
                    "Plus bas : tu vois le combat à travers. 0% les cache."),
                    v -> s.announceAlpha = v, Ui::percent);
            toggle(L.t("Only in combat", "Seulement en combat"), s.announceCombat, L.t(
                    "ON: size and opacity change only during a fight, until 10 seconds after the last hit. OFF: all the time.",
                    "OUI : taille et opacité changent seulement pendant un combat, jusqu'à 10 secondes après le dernier coup. NON : tout le temps."),
                    () -> s.announceCombat = !s.announceCombat);
        });
        fold("elements", L.t("Game elements", "Éléments du jeu"), () -> {
            element(L.t("Chat", "Chat"), HudLayout.CHAT);
            element(L.t("Health hearts", "Cœurs"), "minecraft:player_health");
            element(L.t("Armor bar", "Barre d'armure"), "minecraft:armor_level");
            element(L.t("Food bar", "Faim"), "minecraft:food_level");
            element(L.t("XP bar", "Barre d'XP"), "minecraft:experience_bar");
            toggle(L.t("Mastery bar", "Barre de mastery"), s.masteryBar, L.t(
                    "Your current form and its mastery replace the XP bar. Without a form, the XP bar comes back.",
                    "Ta forme en cours et sa mastery remplacent la barre d'XP. Sans forme, la barre d'XP revient."),
                    () -> s.masteryBar = !s.masteryBar);
            toggle(L.t("Hide my own name", "Cacher mon pseudo"), s.hideOwnName, L.t(
                    "In F5, your name, rank and title no longer show above you. You still see those of other players, and they still see yours.",
                    "En F5, ton pseudo, ton grade et ton titre ne s'affichent plus au-dessus de toi. Tu vois toujours ceux des autres, et eux voient le tien."),
                    () -> s.hideOwnName = !s.hideOwnName);
            toggle(L.t("Players' names", "Pseudos des joueurs"), !s.hideNames, L.t(
                    "The name above every player, you included. Only on your screen.", "Le pseudo au-dessus de tous les joueurs, toi compris. Seulement sur ton écran."),
                    () -> s.hideNames = !s.hideNames);
            toggle(L.t("Players' tags", "Tags des joueurs"), !s.hideTags, L.t(
                    "The rank and the clan above every player. Only on your screen.", "Le grade et le clan au-dessus de tous les joueurs. Seulement sur ton écran."),
                    () -> s.hideTags = !s.hideTags);
            toggle(L.t("Players' titles", "Titres des joueurs"), !s.hideTitles, L.t(
                    "The title under the name of every player. Only on your screen.", "Le titre sous le pseudo de tous les joueurs. Seulement sur ton écran."),
                    () -> s.hideTitles = !s.hideTitles);
            toggle(L.t("Flight icon", "Icône de vol"), !s.hideFlightIcon, L.t(
                    "The small flight icon next to the hotbar.", "La petite icône de vol à côté de la barre 1-9."),
                    () -> s.hideFlightIcon = !s.hideFlightIcon);
        });
        fold("server", L.t("Server elements", "Éléments du serveur"), () -> {
            toggle("Story Quest", !s.hideStoryQuest, L.t("The story quest on the right of the screen.",
                    "La mission d'histoire à droite de l'écran."), () -> s.hideStoryQuest = !s.hideStoryQuest);
            toggle("Side Quest", !s.hideSideQuest, L.t("The side quest on the right of the screen.",
                    "La mission secondaire à droite de l'écran."), () -> s.hideSideQuest = !s.hideSideQuest);
            toggle(L.t("Press O reminder", "Rappel Press O"), !s.hideMissionsHint, L.t(
                    "The message Press O to check your missions. Hidden: it never comes back, only the book stays.",
                    "Le message Press O to check your missions. Masqué : il ne revient jamais, seul le livre reste."),
                    () -> s.hideMissionsHint = !s.hideMissionsHint);
            toggle(L.t("Missions book", "Livre des missions"), !s.hideMissionsBook, L.t(
                    "The book and its key (O) at the bottom right. Hidden: the Press O reminder goes too, but the key still works.",
                    "Le livre et sa touche (O) en bas à droite. Masqué : le rappel Press O part aussi, mais la touche marche toujours."),
                    () -> s.hideMissionsBook = !s.hideMissionsBook);
        });
        fold("hotbar", L.t("Hotbar and chat position", "Place de la barre et du chat"), () -> {
            button(L.t("Hotbar 1-9", "Barre 1-9"), s.hotbarVertical ? L.t("Vertical", "Verticale")
                    : L.t("Horizontal", "Horizontale"), L.t("Lays the item bar flat or standing on the left.",
                    "Barre d'objets à l'horizontale ou debout à gauche."), () -> {
                s.hotbarVertical = !s.hotbarVertical;
                s.layout.remove(HudLayout.HOTBAR);
            });
            button(L.t("Preset: bar left, chat right", "Barre à gauche, chat à droite"), "", L.t(
                    "Ready-made layout: vertical hotbar, chat at the top right.",
                    "Disposition toute prête : barre verticale, chat en haut à droite."), this::preset);
        });
        slider(L.t("Ki weapons", "Armes de ki"), s.kiWeaponView, 0, 100, L.t(
                "How much of your blade, scythe or claw you see in first person. 0 hides it, 100 is normal.",
                "Ce que tu vois de ta lame, faux ou griffe en première personne. 0 : cachée, 100 : normal."),
                v -> s.kiWeaponView = (int) Math.round(v), v -> Math.round(v) + "%");
        section(L.t("Auras", "Auras"));
        toggle(L.t("Hide aura stones", "Cacher les pierres d'aura"), s.hideAuraRocks, L.t(
                "The small stones that auras tear from the ground no longer show. Also in photo mode.",
                "Les petites pierres que les auras arrachent du sol ne s'affichent plus. Aussi dans le mode photo."),
                () -> s.hideAuraRocks = !s.hideAuraRocks);
        toggle(L.t("Hide aura dust", "Cacher la poussière d'aura"), s.hideAuraDust, L.t(
                "The cloud of dust at the feet of every aura no longer shows, yours and those of others. The dust of hits stays.",
                "Le nuage de poussière au pied de toutes les auras ne s'affiche plus, la tienne et celles des autres. La poussière des coups reste."),
                () -> s.hideAuraDust = !s.hideAuraDust);
        toggle(L.t("Hide my aura", "Cacher mon aura"), s.hideOwnAura, L.t(
                "First person only: your own aura, its lightning and its stones no longer cover the screen. You still see those of other players, and yours in F5.",
                "Première personne seulement : ton aura, ses éclairs et ses pierres ne couvrent plus l'écran. Tu vois toujours celles des autres, et la tienne en F5."),
                () -> s.hideOwnAura = !s.hideOwnAura);
        toggle(L.t("Hide my aura in flight", "Cacher mon aura en vol"), s.hideFlightAura, L.t(
                "First person only: the veil of your aura disappears while you fly, and comes back when you land.",
                "Première personne seulement : le voile de ton aura disparaît quand tu voles, et revient quand tu te poses."),
                () -> s.hideFlightAura = !s.hideFlightAura);
        toggle(L.t("Kaioken: no red skin", "Kaioken : sans rouge sur la peau"), s.hideKaiokenTint, L.t(
                "Your skin and hair keep the colors of your form, and the life that Kaioken takes no longer makes you flash red. Real hits still do. Only for you, on your screen.",
                "Ta peau et tes cheveux gardent les couleurs de ta forme, et la vie que prend le Kaioken ne te fait plus clignoter en rouge. Les vrais coups, si. Seulement pour toi, sur ton écran."),
                () -> s.hideKaiokenTint = !s.hideKaiokenTint);
        toggle(L.t("Kaioken: no aura", "Kaioken : sans aura"), s.hideKaiokenAura, L.t(
                "Your Kaioken aura no longer shows, in first and third person. The aura of the form under it stays. Only for you, on your screen.",
                "Ton aura de Kaioken ne s'affiche plus, en première et en troisième personne. L'aura de la forme en dessous reste. Seulement pour toi, sur ton écran."),
                () -> s.hideKaiokenAura = !s.hideKaiokenAura);
        slider(L.t("Flight trails", "Traînées de vol"), s.flightTrail, 0, 100, L.t(
                "The colored trail that auras leave behind in fast flight, yours and those of others. 0 removes it, 100 is normal.",
                "La traînée de couleur que les auras laissent en vol rapide, la tienne et celles des autres. 0 : aucune, 100 : normale."),
                v -> s.flightTrail = (int) Math.round(v), v -> Math.round(v) + "%");
        fold("resetInterface", L.t("Reset", "Réinitialiser"), () -> {
            reset(L.t("Reset interface", "Réinitialiser l'interface"), L.t(
                    "Positions, sizes, hidden elements and erased zones go back to default.",
                    "Positions, tailles, éléments masqués et zones effacées reviennent à l'origine."),
                    s::resetInterface);
            reset(L.t("Reset display", "Réinitialiser l'affichage"), L.t("Window options go back to default.",
                    "Les options de fenêtre reviennent à l'origine."), s::resetDisplay);
        });
    }

    private void wheels(Settings s) {
        section(L.t("Shortcuts", "Raccourcis"));
        button(L.t("Edit shortcuts", "Modifier les raccourcis"), "", L.t(
                "Names, commands and icons of every wheel (8 per wheel).",
                "Noms, commandes et icônes de toutes les roues (8 par roue)."), () -> open(new WheelEditor()));
        button(L.t("Wheel control", "Commande de la roue"), s.wheelClick ? L.t("Click", "Clic") : L.t("Release", "Relâcher"), L.t(
                "Release: hold the key, aim, let go. Click: hold the key and left click, like the server's wheel; letting go only closes it. The mouse wheel changes wheel in both cases.",
                "Relâcher : tiens la touche, vise, relâche. Clic : tiens la touche et fais un clic gauche, comme la roue du serveur ; relâcher la ferme seulement. La molette change de roue dans les deux cas."),
                () -> s.wheelClick = !s.wheelClick);
        toggle(L.t("Better lobby map", "Carte du lobby améliorée"), s.lobbyMapExtras, L.t(
                "On /lobbymap: favorite NPCs, last visited, and NPCs to put on your wheels.",
                "Sur /lobbymap : PNJ favoris, derniers visités, et PNJ à mettre dans tes roues."),
                () -> s.lobbyMapExtras = !s.lobbyMapExtras);
        toggle(L.t("List of my homes", "Liste de mes homes"), s.wheelHomes, L.t(
                "On the Home shortcut, push the cursor out of the wheel: the list of your own homes opens. Release on one to go there.",
                "Sur le raccourci Home, pousse le curseur hors de la roue : la liste de tes homes s'ouvre. Relâche sur l'un d'eux pour y aller."),
                () -> {
                    s.wheelHomes = !s.wheelHomes;
                    if (s.wheelHomes) Homes.refresh();
                });
        if (!s.wheelClick) toggle(L.t("Left click goes back", "Clic gauche : retour"), s.wheelLeftBack, L.t(
                "While the wheel is open, left click shows the previous wheel. On an empty wheel, click a slot to fill it, or the center to go back.",
                "Pendant que la roue est ouverte, le clic gauche montre la roue précédente. Sur une roue vide, clique une part pour la remplir, ou le centre pour revenir."),
                () -> s.wheelLeftBack = !s.wheelLeftBack);
        section(L.t("Look", "Apparence"));
        button(L.t("Wheel style", "Style de roue"), WheelSkin.name(s.wheelStyle), L.t(
                "Three looks: the server's wheel, the mod's first wheel, and the Dragon Balls. Click to see the next one on the left.",
                "Trois styles : la roue du serveur, la première roue du mod et les boules de cristal. Clique pour voir le suivant à gauche."),
                () -> s.wheelStyle = (s.wheelStyle + 1) % WheelSkin.COUNT);
        button(L.t("Wheel colors", "Couleurs de la roue"), WheelSkin.colors(s.wheelColors), L.t(
                "Original, the theme chosen for the menus, or your own colors. Works with the three styles.",
                "D'origine, le thème choisi pour les menus, ou tes propres couleurs. Marche avec les trois styles."),
                () -> s.wheelColors = (s.wheelColors + 1) % 3);
        if (s.wheelColors == 2) button(L.t("Choose my colors", "Choisir mes couleurs"), "", L.t(
                "One color or a gradient. The menus can use it too: Customize > Themes > My colors.",
                "Une couleur ou un dégradé. Les menus peuvent aussi l'utiliser : Personnalisation > Thèmes > Mes couleurs."),
                () -> open(new ColorScreen(this)));
        fold("look", L.t("Size, opacity, sound", "Taille, opacité, son"), () -> {
            slider(L.t("Size", "Taille"), s.wheelRadius, 60, 110, L.t("Radius of the wheels.", "Rayon des roues."),
                    v -> s.wheelRadius = (int) Math.round(v), Ui::whole);
            slider(L.t("Opacity", "Opacité"), s.wheelOpacity, 0.2, 0.9,
                    L.t("How solid the wheel background is.", "Transparence du fond des roues."),
                    v -> s.wheelOpacity = v, Ui::percent);
            slider(L.t("Whole wheel", "Roue entière"), s.wheelAllOpacity, 0.2, 1.0,
                    L.t("Transparency of the whole wheel, icons and text included.",
                            "Transparence de toute la roue, icônes et texte compris."),
                    v -> s.wheelAllOpacity = v, Ui::percent);
            toggle("Animation", s.wheelAnimation, L.t("Small opening animation. OFF: instant.",
                    "Petite animation d'ouverture. NON : instantané."), () -> s.wheelAnimation = !s.wheelAnimation);
            toggle(L.t("Sound", "Son"), s.wheelSound, L.t("The server's wheel sound when it opens or changes.",
                    "Le son de la roue du serveur à l'ouverture et au changement."), () -> s.wheelSound = !s.wheelSound);
        });
        fold("resetWheel", L.t("Reset", "Réinitialiser"), () -> {
            reset(L.t("Reset wheels", "Réinitialiser les roues"), L.t(
                    "Warning: all your wheels are replaced by the two default ones.",
                    "Attention : toutes tes roues sont remplacées par les deux roues d'origine."),
                    () -> {
                        s.resetWheel();
                        ClientEvents.resetKeys(ClientEvents.WHEEL, ClientEvents.WHEEL_ADD, ClientEvents.WHEEL_REMOVE);
                    });
        });
    }

    /** La roue de combat et les présets de sorts. */
    /** Page ouverte dans l'onglet Combat : les sorts, ou les formes. */
    private static boolean formPage;

    private void combat(Settings s) {
        if (collecting == null) rows.add((x, y, w) -> {
            int half = (w - 4) / 2;
            addRenderableWidget(new Ui.Btn(x, y, half, L.t("Spells", "Sorts"), "", () -> page(false)).lit(!formPage));
            addRenderableWidget(new Ui.Btn(x + half + 4, y, half, L.t("Forms", "Formes"), "", () -> page(true)).lit(formPage));
        });
        // La recherche parcourt les deux pages.
        if (formPage || collecting != null) forms();
        if (!formPage || collecting != null) fights(s);
    }

    private void page(boolean forms) {
        formPage = forms;
        rebuildWidgets();
    }

    private void forms() {
        section(L.t("Form presets", "Présets de forme"));
        button(L.t("My form presets", "Mes présets de forme"), "", L.t(
                "A form, a Kaioken, your Ki and a skins preset, together in one click or one key.",
                "Une forme, un Kaioken, ton Ki et un préset de skins, ensemble en un clic ou une touche."), () -> open(new FormScreen(this)));
        for (Forms.Power power : java.util.List.copyOf(Forms.all())) button(power.name, L.t("Launch", "Lancer"), "", () -> Forms.launch(power));
        button(L.t("Base form", "Forme de base"), "", L.t("Leaves the form and the Kaioken. Your Ki does not change.",
                "Quitte la forme et le Kaioken. Le Ki ne change pas."), Forms::base);
        keyRow(L.t("Next form preset", "Préset de forme suivant"), L.t("One key to go from one preset to the next, in the order of the list. Delete removes it.",
                "Une seule touche pour passer d'un préset au suivant, dans l'ordre de la liste. Suppr l'enlève."), ClientEvents.NEXT_FORM);
        keyRow(L.t("Forms menu key", "Touche du menu des formes"), L.t("Opens your form presets. No key at first. Delete: removes the key.",
                "Ouvre tes présets de forme. Aucune touche au départ. Suppr : enlève la touche."), ClientEvents.FORMS);
    }

    private void fights(Settings s) {
        section(L.t("Ki blast", "Ki blast"));
        toggle(L.t("Right click with a senzu", "Clic droit avec un senzu"), s.senzuClick, L.t(
                "A senzu in your left hand: a right click fires a ki blast. Sneak and right click to eat the senzu.",
                "Un senzu en main gauche : un clic droit lance un ki blast. Accroupis-toi et fais un clic droit pour manger le senzu."),
                () -> s.senzuClick = !s.senzuClick);
        section(L.t("Spell presets", "Présets de sorts"));
        button(L.t("My spell presets", "Mes présets de sorts"), "", L.t(
                "Save the spells of your 8 DragonMineZ slots, and equip them all again in one click.",
                "Garde les sorts de tes 8 emplacements DragonMineZ, et rééquipe-les tous en un clic."), () -> open(new SpellPresetScreen(this)));
        for (Settings.SpellPreset preset : SpellPresets.all()) button(preset.name, L.t("Equip", "Équiper"), "", () -> SpellPresets.apply(preset));
        keyRow(L.t("Next spell preset", "Préset de sorts suivant"), L.t("Equips your next spell preset, in order. No key at first. Delete: removes the key.",
                "Équipe ton préset de sorts suivant, dans l'ordre. Aucune touche au départ. Suppr : enlève la touche."), ClientEvents.NEXT_SPELLS);
        section(L.t("Fast spells", "Fast spell"));
        keyRow(L.t("Fast spell key", "Touche du fast spell"), L.t(
                "Hold it, flick the mouse towards a technique: it is cast. Shows the techniques of your 8 DragonMineZ slots. At first, the first side button of the mouse. Delete: no key, wheel off.",
                "Maintiens-la, un petit geste de souris vers une technique : elle part. Montre les techniques de tes 8 emplacements DragonMineZ. Au départ, le premier bouton sur le côté de la souris. Suppr : sans touche, roue désactivée."),
                ClientEvents.SPELLS);
        button(L.t("Fast spell control", "Commande du fast spell"), s.spellClick ? L.t("Click", "Clic") : s.spellInstant ? L.t("Flick", "Geste") : L.t("Release", "Relâcher"), L.t(
                "Flick: the technique starts during the flick, and charges for as long as you hold the key. Release: point at it, stop for an instant, the camera is yours again: walk, aim, and let go of the key to cast. Click: the same, but a left click casts, and holding it charges. Right click: choose again.",
                "Geste : la technique part pendant le geste, et se charge tant que tu tiens la touche. Relâcher : pointe-la, arrête-toi un instant, la caméra est de nouveau à toi : marche, vise, et relâche la touche pour lancer. Clic : pareil, mais le clic gauche lance, et le garder enfoncé charge. Clic droit : choisir de nouveau."),
                () -> {
                    boolean flick = s.spellInstant && !s.spellClick, release = !s.spellInstant && !s.spellClick;
                    s.spellClick = release;
                    s.spellInstant = !flick && !release;
                });
        slider(L.t("Fast spell wheel size", "Taille du fast spell"), s.spellSize, 0.6, 1.5, L.t(
                "At 150%, the wheel takes the whole height of the screen.", "À 150 %, la roue prend toute la hauteur de l'écran."),
                v -> s.spellSize = v, Ui::percent);
        button(L.t("Fast spell style", "Style du fast spell"), WheelSkin.name(s.spellStyle), L.t(
                "The same three looks as the shortcut wheel. Click to see the next one on the left.",
                "Les trois mêmes styles que la roue des raccourcis. Clique pour voir le suivant à gauche."),
                () -> s.spellStyle = (s.spellStyle + 1) % WheelSkin.COUNT);
        button(L.t("Fast spell colors", "Couleurs du fast spell"), s.spellPaint == 0 ? L.t("Each spell", "Chaque sort") : WheelSkin.colors(s.spellPaint), L.t(
                "The color of each spell in DragonMineZ, the theme chosen for the menus, or your own colors.",
                "La couleur de chaque sort dans DragonMineZ, le thème choisi pour les menus, ou tes propres couleurs."),
                () -> s.spellPaint = (s.spellPaint + 1) % 3);
        button(L.t("Color of each spell", "Couleur de chaque sort"), "", L.t(
                "Give any of your spells the color you want on the wheel. The attack itself does not change.",
                "Donne à chacun de tes sorts la couleur que tu veux sur la roue. L'attaque elle-même ne change pas."),
                () -> open(new SpellColorScreen(this)));
        fold("spells", L.t("Flick and opacity", "Geste et opacité"), () -> {
            slider(L.t("Flick length", "Longueur du geste"), s.spellFlick, SpellLogic.MIN_FLICK, SpellLogic.MAX_FLICK, L.t(
                    "How far the mouse moves to reach a spell. Short: faster. Long: a bigger zone, fewer mistakes.",
                    "Distance de la souris pour atteindre un sort. Court : plus rapide. Long : zone plus grande, moins d'erreurs."),
                    v -> s.spellFlick = (int) Math.round(v), Ui::whole);
            slider(L.t("Fast spell wheel opacity", "Opacité du fast spell"), s.spellOpacity, 0.3, 1.0, "",
                    v -> s.spellOpacity = v, Ui::percent);
        });
        if (s.spellPaint == 2) button(L.t("Choose my colors", "Choisir mes couleurs"), "", L.t(
                "One color or a gradient. The menus can use it too: Customize > Themes > My colors.",
                "Une couleur ou un dégradé. Les menus peuvent aussi l'utiliser : Personnalisation > Thèmes > Mes couleurs."),
                () -> open(new ColorScreen(this)));
        fold("resetCombat", L.t("Reset", "Réinitialiser"), () -> reset(L.t("Reset the fast spell wheel", "Réinitialiser le fast spell"),
                L.t("Your presets are kept.", "Tes présets sont gardés."), () -> {
                    s.resetCombat();
                    ClientEvents.resetKeys(ClientEvents.SPELLS);
                }));
    }

    private void automatic(Settings s) {
        section(L.t("Time rifts", "Timerifts"));
        toggle(L.t("Time rift window", "Fenêtre des timerifts"), s.riftPopup, L.t(
                "When a time rift opens, a window says which one and offers to take you there. Never during a fight, a dungeon or the farm auto click.",
                "Quand une timerift ouvre, une fenêtre te dit laquelle et propose de t'y emmener. Jamais pendant un combat, un donjon ou l'autoclick du farm."),
                () -> s.riftPopup = !s.riftPopup);
        toggle(L.t("Confirm rift tickets", "Confirmer les tickets"), s.riftTicketAsk, L.t(
                "In the time rift menu, Use ticket opens a big window first. No ticket is spent until you click Yes.",
                "Dans le menu des timerifts, Use ticket ouvre d'abord une grande fenêtre. Aucun ticket n'est dépensé tant que tu ne cliques pas sur Oui."),
                () -> s.riftTicketAsk = !s.riftTicketAsk);
        toggle(L.t("Back to time rifts", "Retour aux timerifts"), s.riftReturn, L.t(
                "After a cleared time rift and /exit, sends you back to the time rifts.",
                "Après une timerift terminée puis /exit, te renvoie aux timerifts."),
                () -> s.riftReturn = !s.riftReturn);
        toggle(L.t("Automatic /exit", "/exit automatique"), s.riftAutoExit, L.t(
                "Sends /exit for you when a time rift is cleared. Needs Back to time rifts.",
                "Envoie /exit à ta place quand une timerift est terminée. Nécessite Retour aux timerifts."),
                () -> s.riftAutoExit = !s.riftAutoExit);
        section("DMZ party");
        toggle(L.t("Keep my party", "Garder ma party"), s.partyKeep, L.t(
                "Each lobby has its own parties, so yours can vanish after a dungeon or a lobby change. When your teammates are on your lobby again, they are invited back, or their invitation is accepted. Never after someone leaves or is kicked.",
                "Chaque lobby a ses propres partys : la tienne peut donc disparaître après un donjon ou un changement de lobby. Quand tes coéquipiers sont de nouveau sur ton lobby, ils sont réinvités, ou leur invitation est acceptée. Jamais après un départ ou une exclusion."),
                () -> s.partyKeep = !s.partyKeep);
        section(L.t("Dungeons", "Donjons"));
        toggle(L.t("Leave finished dungeons", "Quitter les donjons finis"), s.dungeonExit, L.t(
                "Sends /exit for you once the dungeon is won and its rewards are given. No teleport after that.",
                "Envoie /exit à ta place une fois le donjon gagné et les récompenses données. Aucune téléportation ensuite."),
                () -> s.dungeonExit = !s.dungeonExit);
        slider(L.t("Dungeon exit delay", "Délai de sortie"), s.dungeonExitDelayMs / 1000.0, 0, 5, L.t(
                "Wait between the death of the dungeon boss and /exit. At 0, you leave as soon as the rewards are given.",
                "Attente entre la mort du boss du donjon et /exit. À 0, tu pars dès que les récompenses sont données."),
                v -> s.dungeonExitDelayMs = (int) Math.round(v * 10) * 100, v -> String.format("%.1f s", v));
        toggle(L.t("Join my party", "Rejoindre ma party"), s.dungeonParty, L.t(
                "A member of your DMZ party enters a dungeon and you have its key: you join by yourself, with your key. Never during a fight, a dungeon or a time rift.",
                "Un membre de ta DMZ party entre dans un donjon et tu as sa clé : tu le rejoins tout seul, avec ta clé. Jamais pendant un combat, un donjon ou une timerift."),
                () -> s.dungeonParty = !s.dungeonParty);
        toggle(L.t("Join my clan", "Rejoindre mon clan"), s.dungeonClan, L.t(
                "The same for the dungeons of your clan members. Your key is used each time.",
                "Pareil pour les donjons des membres de ton clan. Ta clé est utilisée à chaque fois."),
                () -> s.dungeonClan = !s.dungeonClan);
        secret(L.t("Dungeon password", "Mot de passe"), s.dungeonCode, L.t(
                "Used to join the private dungeons of your party or clan by yourself, and already typed when you open or join one. Letters and numbers, up to 16. Empty: private dungeons are left alone.",
                "Sert à rejoindre tout seul les donjons privés de ta party ou de ton clan, et il est déjà écrit quand tu en ouvres ou en rejoins un. Lettres et chiffres, 16 au plus. Vide : les donjons privés sont ignorés."),
                Settings.MAX_CODE, DungeonLogic::allowed, v -> {
            s.dungeonCode = DungeonLogic.code(v);
            Dungeons.codeChanged();
        });
        section(L.t("Flight", "Vol"));
        toggle(L.t("Stable flight", "Vol stable"), s.stableFlight, L.t(
                "Your DragonMineZ flight no longer loses height, in search and combat mode. Jump and sneak still go up and down. In search mode you move flat, handy for building; sprint to fly where you look.",
                "Ton vol de DragonMineZ ne perd plus de hauteur, en mode recherche et combat. Sauter et s'accroupir font toujours monter et descendre. En mode recherche tu avances à plat, pratique pour construire ; sprinte pour voler vers ton regard."),
                () -> {
                    s.stableFlight = !s.stableFlight;
                    StableFlight.changed();
                });
        button(L.t("Stable in", "Stable en"), stableName(s.stableMode), L.t(
                "The flight modes where stable flight applies: combat, search, or both. The other one flies as in DragonMineZ.",
                "Les modes de vol où le vol stable agit : combat, recherche, ou les deux. L'autre vole comme dans DragonMineZ."),
                () -> s.stableMode = (s.stableMode + 1) % 3);
        keyRow(L.t("Stable flight key", "Touche du vol stable"), L.t(
                "Turns stable flight off for a moment, without opening this menu. No key at first. Delete: removes the key.",
                "Coupe le vol stable un moment, sans ouvrir ce menu. Aucune touche au départ. Suppr : enlève la touche."), ClientEvents.STABLE);
        toggle(L.t("Hold the flight key", "Maintenir la touche du vol"), s.stableHold, L.t(
                "On: stable flight is off while you hold its key. Off: one press turns it off, the next one turns it back on.",
                "Activé : le vol stable est coupé tant que tu tiens sa touche. Désactivé : un appui le coupe, le suivant le remet."),
                () -> {
                    s.stableHold = !s.stableHold;
                    StableFlight.changed();
                });
        section(L.t("Fights", "Combats"));
        toggle(L.t("Reliable lock-on", "Lock-on fiable"), s.lockKey, L.t(
                "One press of the lock-on key locks and stays locked, even if you aim just beside the target. Hold the key a little longer to unlock. Off: the key works as in DragonMineZ.",
                "Un appui sur la touche du lock-on verrouille et reste verrouillé, même si tu vises juste à côté de la cible. Tiens la touche un peu plus longtemps pour déverrouiller. Désactivé : la touche marche comme dans DragonMineZ."),
                () -> s.lockKey = !s.lockKey);
        toggle(L.t("Next target", "Cible suivante"), s.lockNext, L.t(
                "Already locked, a short press goes to the next target: the closest one in front of you, then the others in turn. Your party is skipped. A longer press unlocks.",
                "Déjà verrouillé, un appui court passe à la cible suivante : la plus proche en face de toi, puis les autres chacune à leur tour. Ta party est ignorée. Un appui plus long déverrouille."),
                () -> s.lockNext = !s.lockNext);
        toggle(L.t("Stay locked", "Lock-on continu"), s.lockKeep, L.t(
                "When an enemy transforms, the lock-on comes back on its new form by itself. When it is defeated, the next enemy is locked. Never a player, and never after you unlock yourself.",
                "Quand un ennemi se transforme, le lock-on revient tout seul sur sa nouvelle forme. Quand il est vaincu, l'ennemi suivant est verrouillé. Jamais un joueur, et jamais après un déverrouillage de ta part."),
                () -> s.lockKeep = !s.lockKeep);
        toggle(L.t("Hold to unlock", "Appui long"), s.lockHold, L.t(
                "On: only a longer press unlocks, so a short press never loses your target. Off: a simple press unlocks when there is no next target. Needs the reliable lock-on.",
                "Activé : seul un appui plus long déverrouille, un appui court ne perd donc jamais ta cible. Désactivé : un simple appui déverrouille s'il n'y a pas de cible suivante. Il faut le lock-on fiable."),
                () -> s.lockHold = !s.lockHold);
        slider(L.t("Hold time", "Durée de l'appui"), s.lockHoldMs / 1000.0, 0.1, 1, L.t(
                "How long to hold the lock-on key to unlock. Only used with Hold to unlock.",
                "Temps pendant lequel tenir la touche du lock-on pour déverrouiller. Ne sert qu'avec l'appui long."),
                v -> s.lockHoldMs = (int) Math.round(v * 20) * 50, v -> String.format("%.2f s", v));
        button(L.t("Follow teleport", "Téléportation Follow"), followName(s.followMode), L.t(
                "The teleport to an enemy you sent flying, on two right clicks. Skill-safe: not while a skill needs right-click spam, like the Neo Tri-Beam. Instant Transmission: that key does it instead, only while an enemy can be followed.",
                "La téléportation vers l'ennemi que tu viens de projeter, en deux clics droits. Sauf techniques : pas pendant celles qui demandent de marteler le clic droit, comme le Neo Tri-Beam. Instant Transmission : cette touche la remplace, seulement quand un ennemi peut être suivi."),
                () -> s.followMode = (s.followMode + 1) % 4);
        toggle(L.t("AZERTY keys", "Touches AZERTY"), KeyLabels.on(), L.t(
                "The keys to press in fights, counters, time rifts, the fusion and training show the letter of your own keyboard: Z instead of W on AZERTY. Only the letter shown changes. On by itself in French (France).",
                "Les touches à presser en combat, pour les contres, les timerifts, la fusion et l'entraînement montrent la lettre de ton clavier : Z au lieu de W en AZERTY. Seule la lettre affichée change. Activé tout seul en français (France)."),
                () -> KeyLabels.set(!KeyLabels.on()));
        toggle(L.t("Fight alert", "Alerte de combat"), s.fightAlert, L.t(
                "A big banner and a sound as soon as you can fight again: Money Tournament and Christmas fights.",
                "Une grande annonce et un son dès que tu peux recombattre : Money Tournament et combats de Noël."),
                () -> s.fightAlert = !s.fightAlert);
        toggle(L.t("Mental training alert", "Alerte mental training"), s.mentalAlert, L.t(
                "The same banner and sound when mental training is available again, about 5 minutes after you enter the black void. If the wait ends while you are still inside, it shows once you are out.",
                "La même annonce et le même son quand le mental training est de nouveau disponible, environ 5 minutes après l'entrée dans le vide noir. Si le délai finit pendant que tu y es encore, elle arrive à ta sortie."),
                () -> s.mentalAlert = !s.mentalAlert);
        toggle(L.t("Restart mental training", "Relancer le mental training"), s.mentalAgain, L.t(
                "As soon as the wait is over, starts it again with the opponents and the difficulty of your last one. Never in a fight, a dungeon, a time rift or a teleport. A message warns you 5 seconds before, with a button to stop.",
                "Dès que l'attente est finie, le relance avec les adversaires et la difficulté de ton dernier. Jamais pendant un combat, un donjon, une timerift ou une téléportation. Un message te prévient 5 secondes avant, avec un bouton pour arrêter."),
                () -> s.mentalAgain = !s.mentalAgain);
        toggle(L.t("Teleport window", "Fenêtre de téléportation"), s.fightPopup, L.t(
                "When your next Money Tournament is ready, a window in the middle of the screen offers to take you to its NPC.",
                "Quand ton prochain Money Tournament est prêt, une fenêtre au milieu de l'écran propose de t'emmener au PNJ."),
                () -> s.fightPopup = !s.fightPopup);
        toggle(L.t("Automatic teleport", "Téléportation automatique"), s.fightTravel, L.t(
                "Goes to the NPC without asking. Your movement keys are held just before and until you arrive, so the teleport is not cancelled.",
                "Va au PNJ sans rien demander. Tes touches de marche sont bloquées juste avant et jusqu'à l'arrivée, pour ne pas annuler la téléportation."),
                () -> s.fightTravel = !s.fightTravel);
        section(L.t("Sagas", "Sagas"));
        toggle(L.t("Saga quests in a row", "Enchaîner les sagas"), s.sagaChain, L.t(
                "Rewards are claimed and the next quest of your saga starts the moment its conditions are met: right biome, right place. Also: the big button in the quest menu, and /zmpusaga.",
                "Les récompenses sont réclamées et la quête suivante de ta saga démarre dès que ses conditions sont remplies : bon biome, bon endroit. Aussi : le gros bouton du menu des quêtes, et /zmpusaga."),
                () -> s.sagaChain = !s.sagaChain);
        toggle(L.t("Button in the quest menu", "Bouton dans le menu des quêtes"), s.sagaButton, L.t(
                "A big ON / OFF button at the top left of the quest menu, for the saga it shows.",
                "Un gros bouton ON / OFF en haut à gauche du menu des quêtes, pour la saga affichée."),
                () -> s.sagaButton = !s.sagaButton);
        section(L.t("Workshop", "Atelier"));
        button(L.t("Smelt, blocks, recipes", "Cuisson, blocs, recettes"), "", L.t(
                "One menu, four tabs: smelt several items in a row, turn ingots into blocks, craft your saved recipes, count your chests. Also: /zmpuautosmelt and /zmpuautocraft.",
                "Un menu, quatre onglets : cuire plusieurs objets à la suite, changer les lingots en blocs, fabriquer tes recettes, compter tes coffres. Aussi : /zmpuautosmelt et /zmpuautocraft."),
                () -> open(new SmeltScreen()));
        toggle(L.t("Automatic blocks", "Blocs automatiques"), s.autoBlocks, L.t(
                "Inventory full, with more than two slots of items that fit into blocks (ingots, raw ores, gems, coal...): they become blocks by themselves. The first slot kept empty by the server option counts as full. Needs /craft (Patroller rank or higher).",
                "Inventaire plein, avec plus de deux cases d'objets qui se rangent en blocs (lingots, minerais bruts, gemmes, charbon...) : ils deviennent des blocs tout seuls. La première case gardée vide par l'option du serveur compte comme pleine. Il faut /craft (grade Patroller ou plus)."),
                () -> {
                    s.autoBlocks = !s.autoBlocks;
                    BlockEngine.retry();
                });
        toggle(L.t("Buttons on crafting tables", "Boutons sur l'établi"), s.blockButton, L.t(
                "On an open crafting table: everything into blocks in one click, and save a recipe. No rank needed.",
                "Sur un établi ouvert : tout en blocs en un clic, et enregistrer une recette. Aucun grade nécessaire."),
                () -> s.blockButton = !s.blockButton);
        toggle(L.t("Button on chests", "Bouton sur les coffres"), s.chestButton, L.t(
                "On an open chest: count its content in your workshop.", "Sur un coffre ouvert : compte son contenu dans ton atelier."),
                () -> s.chestButton = !s.chestButton);
        toggle(L.t("Sort button on chests", "Bouton Ranger sur les coffres"), s.sortButton, L.t(
                "On the right of an open chest, shulker box or vault. One click sorts it.", "À droite d'un coffre, d'une shulker ou d'un vault ouvert. Un clic le range."),
                () -> s.sortButton = !s.sortButton);
        toggle(L.t("Sort chests by themselves", "Ranger les coffres tout seul"), s.chestSort, L.t(
                "Each chest is sorted as soon as you open it. Click in it to take over. The menus of the server are never touched.",
                "Chaque coffre est rangé dès que tu l'ouvres. Clique dedans pour reprendre la main. Les menus du serveur ne sont jamais touchés."),
                () -> s.chestSort = !s.chestSort);
        section("Vaults");
        button(L.t("Auto vault", "Vaults auto"), onOff(s.vaultOn), L.t(
                "The items of your list go into your vaults by themselves, from the first to the last one you have. In the background, whatever you are doing.",
                "Les objets de ta liste vont tout seuls dans tes vaults, du premier au dernier que tu as. En arrière-plan, quoi que tu fasses."),
                () -> open(new DropScreen(DropScreen.VAULT)));
        toggle(L.t("Empty a vault into a chest", "Vider un vault dans un coffre"), s.vaultButton, L.t(
                "On the right of an open chest: choose a vault, one click brings all of it here.", "À droite d'un coffre ouvert : choisis un vault, un clic amène tout ici."),
                () -> s.vaultButton = !s.vaultButton);
        section(L.t("Planets", "Planètes"));
        toggle(L.t("Planet tracker", "Suivi des planètes"), s.planetTracker, L.t(
                "Remembers every planet you destroy and its loot, from one session to the next.",
                "Retient chaque planète que tu détruis et son loot, d'une session à l'autre."),
                () -> s.planetTracker = !s.planetTracker);
        button(L.t("Destroyed planets", "Planètes détruites"), "", L.t(
                "Your history: by planet, by loot, or in order. Also: /zmpuplanets.",
                "Ton historique : par planète, par loot ou dans l'ordre. Aussi : /zmpuplanets."), () -> open(new PlanetScreen()));
        button("Dragon Balls", "", L.t(
                "Where they are, how long before the next summon, and one click to get close. In the planets menu.",
                "Où elles sont, le temps avant la prochaine invocation, et un clic pour s'en approcher. Dans le menu des planètes."), () -> open(new DragonScreen()));
        toggle(L.t("Dragon Ball arrow", "Flèche des Dragon Balls"), s.dragonTrack, L.t(
                "An arrow at the top of the screen points to the closest one, then to the next once it is taken. The list is asked again every 2 minutes.",
                "Une flèche en haut de l'écran montre la plus proche, puis la suivante une fois prise. La liste est redemandée toutes les 2 minutes."), () -> {
            if (s.dragonTrack) DragonBalls.stop();
            else DragonBalls.start();
        });
        section(L.t("Farms", "Farms"));
        toggle(L.t("Farm in the background", "Farm en arrière-plan"), s.farmFocus, L.t(
                "In /farms with the auto click on (B), switch to another window: the pause menu no longer opens and the farm goes on. No more F3+P.",
                "Dans les /farms avec l'autoclick activé (B), passe sur une autre fenêtre : le menu pause ne s'ouvre plus et le farm continue. Plus besoin de F3+P."),
                () -> s.farmFocus = !s.farmFocus);
        section(L.t("Item in hand", "Item en main"));
        toggle(L.t("Refill my hand", "Recharger ma main"), s.handRefill, L.t(
                "The slot you hold shows how many you have in your whole inventory. When the stack runs out, another stack of the same item takes its place. Both hands.",
                "La case tenue montre combien tu en as dans tout ton inventaire. Quand le stack est fini, un autre stack du même item prend sa place. Les deux mains."),
                () -> s.handRefill = !s.handRefill);
        if (s.handRefill) toggle(L.t("Total on the item", "Total sur l'item"), s.handTotal, L.t(
                "ON: the slot you hold shows how many you have in your whole inventory. OFF: only the stack in your hand, and it still refills.",
                "OUI : la case tenue montre combien tu en as dans tout ton inventaire. NON : seulement le stack en main, qui se recharge toujours."),
                () -> s.handTotal = !s.handTotal);
        section(L.t("Night vision", "Vision nocturne"));
        toggle(L.t("Keep /nv after a teleport", "Garder /nv après une téléportation"), s.nightKeep, L.t(
                "When a teleport or a lobby change makes you lose the night vision, sends /nv again until it is back, twice at most. Never in a dungeon, a time rift or a fight.",
                "Quand une téléportation ou un changement de lobby te fait perdre la vision nocturne, renvoie /nv jusqu'à ce qu'elle revienne, deux fois au plus. Jamais en donjon, en timerift ou en combat."),
                () -> s.nightKeep = !s.nightKeep);
        button(L.t("Auto drop", "Jeter tout seul"), "", L.t("The items you never want to keep", "Les objets que tu ne veux jamais garder"), () -> open(new DropScreen()));
        button(L.t("Favorite items", "Objets favoris"), "", L.t("The items you can no longer drop", "Les objets que tu ne peux plus jeter"), () -> open(new DropScreen(DropScreen.KEEP)));
        section("Keycraft");
        button("Keycraft", "", L.t("The /keyforge keys, made from nearby chests", "Les clés de /keyforge, depuis les coffres proches"), () -> open(new KeyForgeScreen()));
        section(L.t("Server menus", "Menus du serveur"));
        toggle(L.t("Wheel changes the page", "Molette pour les pages"), s.pageWheel, L.t(
                "In the server menus with pages (time rifts, shops, fusion...), the mouse wheel goes to the next or previous page.",
                "Dans les menus du serveur à pages (timerifts, boutiques, fusion...), la molette passe à la page suivante ou précédente."),
                () -> s.pageWheel = !s.pageWheel);
        section(L.t("Auction house and vaults", "AH et vaults"));
        toggle(L.t("Auto sell button in /ah", "Bouton Vente auto dans /ah"), s.marketButton, L.t(
                "The Auto sell button at the top left of /ah opens the sell menu.",
                "Le bouton Vente auto, en haut à gauche de /ah, ouvre le menu de vente."),
                () -> s.marketButton = !s.marketButton);
        toggle(L.t("Confirm big purchases", "Confirmer les gros achats"), s.buyAsk, L.t(
                "In /ah, buying a listing at the chosen price or more first asks if you are sure. Nothing is bought until you click Yes.",
                "Dans /ah, acheter une annonce au prix choisi ou plus demande d'abord « Es-tu sûr ? ». Rien n'est acheté tant que tu ne cliques pas sur Oui."),
                () -> s.buyAsk = !s.buyAsk);
        if (s.buyAsk || collecting != null) slider(L.t("Confirm from this price", "Confirmer dès ce prix"), BuyLogic.index(s.buyAskFrom), 0, BuyLogic.LAST, L.t(
                "The same amount as at the top of /ah, where you can also write it.",
                "Le même montant qu'en haut de /ah, où tu peux aussi l'écrire."),
                at -> s.buyAskFrom = BuyLogic.step((int) Math.round(at)),
                at -> BuyLogic.brief(Math.round(at) == BuyLogic.index(s.buyAskFrom) ? s.buyAskFrom : BuyLogic.step((int) Math.round(at))) + " $");
        toggle(L.t("Back to vaults", "Retour aux vaults"), s.vaultBack, L.t(
                "Escape in a vault goes back to the vault menu. Escape again closes it. The inventory key closes right away.",
                "Échap dans un vault revient au menu des vaults. Échap encore le ferme. La touche inventaire ferme directement."),
                () -> s.vaultBack = !s.vaultBack);
        section(L.t("Start", "Démarrage"));
        toggle(L.t("Auto join server", "Connexion auto"), s.autoJoin, L.t(
                "Joins %s as soon as the game starts. Hold Shift at launch to skip.",
                "Rejoint %s dès le lancement du jeu. Maintiens Maj au lancement pour l'éviter.").formatted(AutoJoin.ADDRESS),
                () -> s.autoJoin = !s.autoJoin);
        toggle(L.t("Keep the server pack", "Garder le pack du serveur"), s.keepPack, L.t(
                "Loads the server's textures with the game and keeps them: no more red screen when you join, unless the pack was updated.",
                "Charge les textures du serveur avec le jeu et les garde : plus d'écran rouge à la connexion, sauf si le pack a changé."),
                () -> s.keepPack = !s.keepPack);
        toggle(L.t("Read my trophies", "Lire mes trophées"), s.trophyAuto, L.t(
                "Once per launch, asks the server for your trophies without opening /trophies: your themes are ready.",
                "Une fois par lancement, demande tes trophées au serveur sans ouvrir /trophies : tes thèmes sont prêts."),
                () -> s.trophyAuto = !s.trophyAuto);
        fold("delays", L.t("Delays and loading screen", "Délais et chargement"), () -> {
            toggle(L.t("Loading screen", "Écran de chargement"), s.riftBlack, L.t(
                    "Shows a game loading screen over the spawn during the trip back.",
                    "Affiche un écran de chargement du jeu par-dessus le spawn pendant le retour."),
                    () -> s.riftBlack = !s.riftBlack);
            slider(L.t("Return delay", "Délai de retour"), s.riftDelay() / 1000.0, 0,
                    RiftLogic.MAX_DELAY_MS / 1000.0, L.t(
                            "Optional. Wait between reaching spawn and the warp command. 0 is fastest; raise it if the return fails.",
                            "Optionnel. Attente entre l'arrivée au spawn et la commande. 0 est le plus rapide ; augmente si le retour échoue."),
                    v -> s.riftDelayMs = (int) Math.round(v * 10) * 100, v -> String.format("%.1f s", v));
            slider(L.t("/exit delay", "Délai du /exit"), s.riftExitDelayMs / 1000.0, 0, 5, L.t(
                    "Time rifts: wait between the victory and /exit. Raise it if rewards are missing.",
                    "Timerifts : attente entre la victoire et /exit. Augmente si des récompenses manquent."),
                    v -> s.riftExitDelayMs = (int) Math.round(v * 10) * 100, v -> String.format("%.1f s", v));
            slider(L.t("Pause before a quest", "Pause avant la quête"), s.sagaPause, 0, 30, L.t(
                    "Optional. Time to heal before the next saga quest starts. 0: no wait at all.",
                    "Optionnel. Le temps de te soigner avant que la quête de saga suivante démarre. 0 : aucune attente."),
                    v -> s.sagaPause = (int) Math.round(v), v -> Math.round(v) + " s");
        });
        fold("resetGeneral", L.t("Reset", "Réinitialiser"), () -> {
            reset(L.t("Reset these options", "Réinitialiser cet onglet"), L.t(
                    "Time rift, dungeon, saga, planet, block, alert, auction house, vault and start options.",
                    "Options timerift, donjons, sagas, planètes, blocs, alertes, AH, vaults et démarrage."), s::resetGeneral);
        });
    }

    private void chat(Settings s) {
        section("Chat");
        toggle(L.t("Chat filter", "Filtre du chat"), s.chatFilter, L.t(
                "Replaces swear words and insults with asterisks (*) in the chat. English, Spanish, Portuguese, French.",
                "Remplace les grossièretés et les insultes du chat par des astérisques (*). Anglais, espagnol, portugais, français."),
                () -> s.chatFilter = !s.chatFilter);
        button(L.t("Server announcements", "Annonces du serveur"), AdScreen.count(), L.t(
                "Choose, one by one, the repeated server messages you no longer want in the chat.",
                "Choisis, un par un, les messages répétés du serveur que tu ne veux plus dans le chat."),
                () -> open(new AdScreen(this)));
        toggle(L.t("Sound alert", "Alerte sonore"), s.mentionAlert, L.t(
                "A sound when another player writes your name or one of your words in the chat.",
                "Un son quand un autre joueur écrit ton pseudo ou un de tes mots dans le chat."),
                () -> s.mentionAlert = !s.mentionAlert);
        button(L.t("Words and sound of the alert", "Mots et son de l'alerte"), MentionScreen.state(), L.t(
                "Your name, up to 30 words of your choice, and the sound to play.",
                "Ton pseudo, jusqu'à 30 mots de ton choix, et le son à jouer."),
                () -> open(new MentionScreen(this)));
        button(L.t("Chat tabs", "Onglets du chat"), ChatTabsScreen.count(), L.t(
                "Up to 5 tabs above the open chat. Choose the name and the messages of each one: clan, private messages, party...",
                "Jusqu'à 5 onglets au-dessus du chat ouvert. Choisis le nom et les messages de chacun : clan, messages privés, groupe..."),
                () -> open(new ChatTabsScreen(this)));
        toggle(L.t("Emote bar", "Barre d'émotes"), s.emoteBar, L.t(
                "The server's emotes above the typing line. One click adds one. The most used in the chat come first.",
                "Les émotes du serveur au-dessus de la zone de saisie. Un clic en ajoute une. Les plus utilisées dans le chat sont devant."),
                () -> s.emoteBar = !s.emoteBar);
        if (Emotes.ready()) button(L.t("Edit the emote bar", "Modifier la barre d'émotes"), EmoteScreen.state(), L.t(
                "Your emotes, their order, and how transparent the bar is. Also: right click the bar in the chat.",
                "Tes émotes, leur ordre et la transparence de la barre. Aussi : clic droit sur la barre dans le chat."),
                () -> open(new EmoteScreen(this)));
        slider(L.t("Messages kept", "Messages gardés"), s.chatHistory, Settings.MIN_HISTORY, Settings.MAX_HISTORY, L.t(
                "How far up you can scroll in the chat. The game keeps 100. Lower it on a small PC.",
                "Jusqu'où tu peux remonter dans le chat. Le jeu en garde 100. Baisse-le sur un petit PC."),
                v -> s.chatHistory = (int) Math.round(v / 100) * 100, v -> "" + Math.round(v / 100) * 100);
        toggle(L.t("Time of the messages", "Heure des messages"), s.chatTime, L.t(
                "Shows your local time in front of each message, like [21:45].",
                "Affiche ton heure locale devant chaque message, comme [21:45]."), () -> {
            s.chatTime = !s.chatTime;
            minecraft.gui.getChat().rescaleChat();
        });
        toggle(L.t("Keep the chat between lobbies", "Garder le chat entre les lobbys"), s.keepChat, L.t(
                "Changing lobby or teleporting no longer empties the chat. It also stays if you leave and come back, until you close the game.",
                "Changer de lobby ou te téléporter ne vide plus le chat. Il reste aussi si tu pars et reviens, jusqu'à la fermeture du jeu."),
                () -> s.keepChat = !s.keepChat);
        toggle(L.t("Chat warning banner", "Banderole du chat"), !s.hideChatWarning, L.t(
                "The banner Chat messages can't be verified when you join the server.",
                "La banderole Chat messages can't be verified à l'arrivée sur le serveur."),
                () -> s.hideChatWarning = !s.hideChatWarning);
        section(L.t("Auction house listings", "Mises en vente à l'AH"));
        toggle(L.t("Real item colors", "Vraies couleurs des items"), s.listingColors, L.t(
                "The server writes color codes as letters: dlCharge Crate becomes Charge Crate, in its own colors.",
                "Le serveur écrit les codes couleur en lettres : dlCharge Crate devient Charge Crate, dans ses couleurs."),
                () -> s.listingColors = !s.listingColors);
        toggle(L.t("Group repeated listings", "Grouper les répétitions"), s.listingRepeats, L.t(
                "Same player, same item: one line with a counter (x2, x3...) instead of a full chat. A new line after 30 seconds.",
                "Même joueur, même item : une seule ligne avec un compteur (x2, x3...) au lieu d'un chat rempli. Nouvelle ligne après 30 secondes."),
                () -> s.listingRepeats = !s.listingRepeats);
        button(L.t("Items and price alerts", "Items et alertes de prix"), "", L.t(
                "Choose which listings show in the chat, and get a sound at your price.",
                "Choisis quelles mises en vente s'affichent dans le chat, et reçois un son à ton prix."),
                () -> open(new ListingScreen(false)));
        section(L.t("Ignored players", "Joueurs ignorés"));
        toggle(L.t("Hide their messages", "Cacher leurs messages"), s.ignoreOn, L.t(
                "OFF: their messages come back, but the list and the notes are kept.",
                "NON : leurs messages reviennent, mais la liste et les notes sont gardées."),
                () -> s.ignoreOn = !s.ignoreOn);
        button(L.t("Ignored list", "Liste des ignorés"), "" + s.ignored.size(), L.t(
                "Add or unblock a player, and write a note to remember why.",
                "Ajoute ou débloque un joueur, et écris une note pour te souvenir de la raison."),
                () -> open(new IgnoreScreen()));
        fold("chatMore", L.t("More chat options", "Plus d'options du chat"), () -> {
            toggle(L.t("Show the tabs", "Afficher les onglets"), s.chatTabs, L.t(
                    "OFF: the chat shows everything, without tabs. Your tabs are kept.",
                    "NON : le chat montre tout, sans onglets. Tes onglets sont gardés."), () -> {
                s.chatTabs = !s.chatTabs;
                ChatTabs.select(0);
            });
            button(L.t("Reset the emote order", "Ordre des émotes d'origine"), "", L.t(
                    "The bar follows the emotes written in the chat. This starts over.",
                    "La barre suit les émotes écrites dans le chat. Ceci repart de zéro."), () -> {
                s.emotes.clear();
                s.emotePick = null;
            });
        });
        fold("resetChat", L.t("Reset", "Réinitialiser"), () -> reset(L.t("Reset these options", "Réinitialiser cet onglet"), L.t(
                "Chat filter, server announcements, tabs, emotes, messages kept and warning banner. The ignored list is kept.",
                "Filtre du chat, annonces du serveur, onglets, émotes, messages gardés et banderole. La liste des ignorés est gardée."), s::resetChat));
    }

    private void about(Settings s) {
        section(L.t("Discover", "Découvrir"));
        button(L.t("What's new", "Nouveautés"), "", L.t("The latest version first, then the previous updates.",
                "La dernière version d'abord, puis les mises à jour précédentes."),
                () -> open(new NewsScreen(this, Features.newest())));
        button(L.t("Tutorial", "Tutoriel"), "", L.t("The guide of the mod, page by page.",
                "Le guide du mod, page par page."), () -> open(new TutorialScreen(this)));
        button(L.t("Replay setup", "Revoir la configuration"), "", L.t("The animated first launch guide, to choose again.",
                "Le guide animé du premier lancement, pour refaire tes choix."), () -> open(new SetupScreen(this)));
        section(L.t("The mod", "Le mod"));
        button(L.t("Language", "Langue"), L.NAMES[L.index()],
                L.t("Language of the mod's menus.", "Langue des menus du mod."),
                () -> s.language = L.CODES[(L.index() + 1) % L.CODES.length]);
        fold("resetAll", L.t("Reset", "Réinitialiser"), () -> {
            reset(L.t("Reset ALL the mod", "TOUT réinitialiser"), L.t(
                    "Every option of the mod, its keys, all wheels and the ignored players. Only the language is kept.",
                    "Toutes les options du mod, ses touches, les roues et les joueurs ignorés. Seule la langue est gardée."), () -> {
                FreeLook.stop();
                resetAll(s);
            });
        });
        withLove();
    }

    /** Toutes les touches du mod, au même endroit. */
    private void keys() {
        section(L.t("Menus and wheels", "Menus et roues"));
        keyRow(L.t("Key of this menu", "Touche de ce menu"), L.t("Opens and closes this menu.", "Ouvre et ferme ce menu."), ClientEvents.MENU);
        keyRow(L.t("Shortcut wheel key", "Touche de la roue"), L.t("Key to hold to open the wheel.",
                "Touche à maintenir pour ouvrir la roue."), ClientEvents.WHEEL);
        keyRow(L.t("Fast spell key", "Touche du fast spell"), L.t(
                "Hold it, flick the mouse towards a technique: it is cast. Shows the techniques of your 8 DragonMineZ slots. At first, the first side button of the mouse. Delete: no key, wheel off.",
                "Maintiens-la, un petit geste de souris vers une technique : elle part. Montre les techniques de tes 8 emplacements DragonMineZ. Au départ, le premier bouton sur le côté de la souris. Suppr : sans touche, roue désactivée."),
                ClientEvents.SPELLS);
        keyRow(L.t("Add a wheel", "Ajouter une roue"), L.t(
                "While the wheel is open. 20 wheels maximum. Right click: next wheel.",
                "Pendant que la roue est ouverte. 20 roues maximum. Clic droit : roue suivante."), ClientEvents.WHEEL_ADD);
        keyRow(L.t("Delete a wheel", "Supprimer une roue"), L.t(
                "While the wheel is open. A wheel with shortcuts asks for a second press.",
                "Pendant que la roue est ouverte. Une roue avec des raccourcis demande un second appui."), ClientEvents.WHEEL_REMOVE);
        keyRow(L.t("Next skins preset", "Préset de skins suivant"), L.t("Applies your next preset, in order. No key at first. Delete: removes the key.",
                "Applique ton préset suivant, dans l'ordre. Aucune touche au départ. Suppr : enlève la touche."), ClientEvents.NEXT_PRESET);
        keyRow(L.t("Next spell preset", "Préset de sorts suivant"), L.t("Equips your next spell preset, in order. No key at first. Delete: removes the key.",
                "Équipe ton préset de sorts suivant, dans l'ordre. Aucune touche au départ. Suppr : enlève la touche."), ClientEvents.NEXT_SPELLS);
        keyRow(L.t("Favorite item", "Objet favori"), L.t("Adds or removes the item under the mouse, or the one you hold. A favorite cannot be dropped. No key at first. Delete: removes the key.",
                "Ajoute ou enlève l'objet sous la souris, ou celui que tu tiens. Un favori ne peut pas être jeté. Aucune touche au départ. Suppr : enlève la touche."), ClientEvents.FAVORITE);
        section(L.t("Camera", "Caméra"));
        keyRow(L.t("Camera mode key", "Touche du mode caméra"), L.t("Next camera mode: Cinematic, Combat, Custom. No key at first. Delete: removes the key.",
                "Mode de caméra suivant : Cinématique, Combat, Perso. Aucune touche au départ. Suppr : enlève la touche."), ClientEvents.MODE);
        keyRow(L.t("Zoom key", "Touche de zoom"), L.t("Key to hold while scrolling to zoom. In free view, it turns the head.",
                "Touche à maintenir pendant la molette pour zoomer. En vue libre, elle tourne la tête."), ClientEvents.ZOOM);
        keyRow(L.t("OptiFine zoom key", "Touche du zoom OptiFine"), L.t(
                "Zooms on what you aim at while held, like OptiFine. No key at first. Delete: removes the key.",
                "Zoome sur ce que tu vises tant qu'elle est maintenue, comme OptiFine. Aucune touche au départ. Suppr : enlève la touche."), ClientEvents.LOOK);
        keyRow(L.t("Free view key", "Touche vue libre"), L.t(
                "Look around your character without turning it. The wheel zooms. Hold the zoom key to turn its head.",
                "Regarde autour de ton personnage sans le faire tourner. La molette zoome. Maintiens la touche de zoom pour tourner sa tête."), ClientEvents.FREE);
        keyRow(L.t("Photo mode key", "Touche mode photo"), L.t(
                "Hides the interface and frees the camera for screenshots. Everything comes back on exit.",
                "Cache l'interface et libère la caméra pour les captures. Tout revient à la sortie."), ClientEvents.PHOTO);
        keyRow(L.t("Stable flight key", "Touche du vol stable"), L.t(
                "Turns stable flight off for a moment, without opening this menu. No key at first. Delete: removes the key.",
                "Coupe le vol stable un moment, sans ouvrir ce menu. Aucune touche au départ. Suppr : enlève la touche."), ClientEvents.STABLE);
        section(L.t("Emergency", "Urgence"));
        keyRow(L.t("Close the game now", "Fermer le jeu d'un coup"), L.t("Stops the game at once, without any menu, even in a menu. Also works with a mouse button. No key at first. Delete: removes the key.",
                "Arrête le jeu à l'instant, sans rien demander, même dans un menu. Marche aussi avec un bouton de souris. Aucune touche au départ. Suppr : enlève la touche."), ClientEvents.CRASH);
        fold("resetKeys", L.t("Reset", "Réinitialiser"), () -> reset(L.t("Reset keys", "Réinitialiser les touches"), L.t(
                "Only the keys of this mod go back to default.", "Seules les touches de ce mod reviennent à l'origine."), ClientEvents::resetAllKeys));
    }

    private void resetAll(Settings s) {
        s.resetCamera();
        s.resetInterface();
        s.resetWheel();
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

    /** Les tenues : Skins les dessine et les montre aux autres joueurs du mod. */
    private void skins(Settings s) {
        section(L.t("Preview and presets", "Aperçu et présets"));
        button(L.t("Wardrobe", "Garde-robe"), "", L.t(
                "Try every armor of the server and every halo, cape, aura and /skins on your character, even without owning them. Also: /zmpuskins.",
                "Essaie toutes les armures du serveur et tous les halos, capes, auras et /skins sur ton personnage, même sans les avoir. Aussi : /zmpuskins."),
                () -> open(new WardrobeScreen(this)));
        button(L.t("My presets", "Mes présets"), collecting != null ? "" : String.valueOf(Wardrobe.presets().size()), L.t(
                "Your outfits, saved. One click changes /skins, halo, cape and aura together. Also in the wheel, or with a key.",
                "Tes tenues gardées. Un clic change /skins, halo, cape et aura ensemble. Aussi dans la roue, ou avec une touche."),
                () -> open(WardrobeScreen.presets(this)));
        button(L.t("Preview outfit in photo mode", "Tenue d'aperçu en mode photo"), "", L.t(
                "Your character wears what you tried on, in the world. Press C to walk with it. Only you see it.",
                "Ton personnage porte ce que tu as essayé, dans le monde. Appuie sur C pour marcher avec. Toi seul la vois."), () -> {
            if (minecraft.player == null || Preview.empty()) open(new WardrobeScreen(this));
            else PhotoMode.startDressed();
        });
        section(L.t("Gods of destruction", "Dieux de la destruction"));
        toggle(L.t("Beerus in HD", "Beerus en HD"), s.beerusHd, L.t(
                "The Beerus armor redrawn in HD, on every player. Only you see it.",
                "L'armure de Beerus redessinée en HD, sur tous les joueurs. Toi seul la vois."), () -> s.beerusHd = !s.beerusHd);
        toggle(L.t("Champa instead of Beerus", "Champa au lieu de Beerus"), s.champaSkin, L.t(
                "When you wear the Beerus armor, with a chestplate and leggings on. Players with the mod see it.",
                "Quand tu portes l'armure de Beerus, avec un plastron et des jambières. Les joueurs du mod la voient."), () -> s.champaSkin = !s.champaSkin);
        OutfitPack pack = OutfitPack.ADDED;
        if (pack != null) {
            section(pack.section());
            if (pack.allowed() || collecting != null) button(pack.title(), pack.chosen() == 0 ? onOff(false) : pack.name(pack.chosen()), pack.help(),
                    () -> pack.choose((pack.chosen() + 1) % (pack.count() + 1)));
            else note(pack.locked());
        }
        section(L.t("Other armors", "Autres armures"));
        toggle(L.t("All armors in HD", "Toutes les armures en HD"), s.armorsHd, L.t(
                "The server armors and /skins outfits that were still blurry, redrawn in the style of the others. Only you see it.",
                "Les armures du serveur et les tenues de /skins qui étaient encore floues, redessinées dans le style des autres. Toi seul les vois."), () -> s.armorsHd = !s.armorsHd);
        section("Doctor Doom");
        toggle(L.t("Hide my mask", "Cacher mon masque"), s.doomNoMask, L.t(
                "With a Doom cape: only the cape and the hood stay. Players with the mod see you without the mask too.",
                "Avec une cape de Doom : il ne reste que la cape et la capuche. Les joueurs du mod te voient aussi sans le masque."), () -> s.doomNoMask = !s.doomNoMask);
        section(L.t("Hidden body parts", "Parties du corps cachées"));
        limb(s, LimbLogic.RIGHT_ARM, L.t("Right arm", "Bras droit"));
        limb(s, LimbLogic.LEFT_ARM, L.t("Left arm", "Bras gauche"));
        limb(s, LimbLogic.RIGHT_LEG, L.t("Right leg", "Jambe droite"));
        limb(s, LimbLogic.LEFT_LEG, L.t("Left leg", "Jambe gauche"));
        fold("resetSkins", L.t("Reset", "Réinitialiser"), () -> reset(L.t("Reset skins", "Réinitialiser les skins"), L.t(
                "No outfit, and the Doom mask and hidden body parts come back.", "Plus de tenue ; le masque de Doom et les parties du corps cachées reviennent."), s::resetSkins));
    }

    private void limb(Settings s, int limb, String name) {
        boolean arm = limb == LimbLogic.RIGHT_ARM || limb == LimbLogic.LEFT_ARM;
        String now = switch (LimbLogic.level(s.hiddenLimbs, limb)) {
            case LimbLogic.HALF -> arm ? L.t("Forearm hidden", "Avant-bras caché") : L.t("Lower leg hidden", "Bas de jambe caché");
            case LimbLogic.WHOLE -> L.t("All hidden", "Tout caché");
            default -> L.t("Visible", "Visible");
        };
        button(name, now, L.t(
                "Nothing is drawn on the hidden part: no skin, no armor, no item in that hand. Capes and long coats stay. Players with the mod see it too; your first person view does not change.",
                "Rien ne se voit sur la partie cachée : ni peau, ni armure, ni objet dans cette main. Les capes et les longs manteaux restent. Les joueurs du mod le voient aussi ; ta vue à la première personne ne change pas."),
                () -> Limbs.next(limb));
    }

    /** Le mot de l'auteur : deux lignes de texte par ligne de réglage, pour défiler avec le reste. */
    private void withLove() {
        if (collecting != null) return;
        section(L.t("With love", "Avec amour"));
        words.clear();
        paragraph(L.t("Made with Claude, for the ZenkaiSMP server, to make every day of play a little nicer.",
                "Créé avec Claude, pour le serveur ZenkaiSMP, pour rendre chaque partie un peu plus agréable."), Ui.TEXT);
        paragraph(L.t("A better camera, a HUD your way, and your shortcuts one flick away.",
                "Une meilleure caméra, une interface à ton goût et tes raccourcis à portée de main."), Ui.LABEL);
        paragraph(L.t("Got an idea or a suggestion? Add @Xaalren on Discord and send a DM!",
                "Une idée, une suggestion ? Ajoute @Xaalren sur Discord et envoie un DM !"), Ui.VALUE);
        paragraph(L.t("Thank you for playing with it. Train hard, have fun, and see you on the server!",
                "Merci de l'utiliser. Entraîne-toi bien, amuse-toi et à bientôt sur le serveur !"), Ui.TEXT);
        paragraph(L.t("Want to support? Zeni donations to Off_ (that's me in game) are very welcome. No pressure... but my Saiyan eats a LOT.",
                "Envie de soutenir ? Les dons de zenis à Off_ (c'est moi en jeu, mdr) sont les bienvenus. Aucune obligation... mais mon Saiyan mange BEAUCOUP."), Ui.VALUE);
        paragraph(L.t("Unofficial mod, made by a player", "Mod non officiel, créé par un joueur"), Ui.MUTED);
        for (int i = 0; i < words.size(); i += 2) {
            Words first = words.get(i), second = i + 1 < words.size() ? words.get(i + 1) : null;
            int line = i, lines = words.size();
            rows.add((x, y, w) -> addRenderableOnly((g, mouseX, mouseY, partialTick) -> {
                double broken = Heart.page();
                // Ambiance plus sombre derrière le texte.
                int shade = (int) (0x90 * HeartLogic.fade(broken));
                if (shade > 0) g.fill(x, y - 1, x + w, y + 17, shade << 24);
                kind(g, first, x, y, w, broken, line, lines);
                if (second != null) kind(g, second, x, y + 9, w, broken, line + 1, lines);
            }));
        }
        button(copied ? L.t("Copied! See you on Discord", "Copié ! À vite sur Discord")
                : L.t("Copy my Discord name", "Copier le pseudo Discord"), "", "Discord: Xaalren", () -> {
            minecraft.keyboardHandler.setClipboard("Xaalren");
            copied = true;
        });
    }

    /** Une ligne du mot, raturée quand le cœur est brisé. « Mod non officiel » reste toujours lisible. */
    private void kind(net.minecraft.client.gui.GuiGraphics g, Words words, int x, int y, int w, double broken, int line, int lines) {
        int wide = font.width(words.text()), left = x + (w - wide) / 2;
        boolean stays = words.color() == Ui.MUTED;
        Ui.draw(g, words.text(), left, y, stays ? words.color() : HeartLogic.mix(words.color(), 0xFF6A6570, HeartLogic.fade(broken)));
        if (!stays && broken > 0 && wide > 0) Heart.scribble(g, left - 2, y, wide + 4, line, HeartLogic.scribble(broken, line, lines));
    }

    /** Indépendant de la caméra du mod : visible même si elle est désactivée. */
    private void opticZoom(Settings s) {
        slider(L.t("Strength", "Puissance"), s.zoomPower, Zoom.MIN, Zoom.MAX, L.t("How much closer it looks. OptiFine: 4.",
                "De combien l'image se rapproche. OptiFine : 4."), v -> s.zoomPower = v, v -> String.format("x%.1f", v));
    }

    /** Barre verticale à gauche, chat en haut à droite. */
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

    private static String modeName(int mode) {
        if (mode == 0) return L.t("Cinematic", "Cinématique");
        if (mode == 1) return L.t("Combat", "Combat");
        return L.t("Custom", "Perso");
    }
}

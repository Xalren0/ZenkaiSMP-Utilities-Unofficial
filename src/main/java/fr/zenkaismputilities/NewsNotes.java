package fr.zenkaismputilities;

import java.util.ArrayList;
import java.util.List;

/**
 * Textes du panneau des nouveautés, courts comme ceux du serveur. Marques : *blanc*, _jaune_, ^orange^, ~rose~ ;
 * les parenthèses passent toutes seules en gris foncé.
 */
final class NewsNotes {
    private NewsNotes() {}

    record Section(String version, String title, List<String> lines) {}

    /** Sections des versions données, la plus récente en premier. Une version sans texte écrit à la main vient de Features. */
    static List<Section> of(List<Features.Feature> features) {
        List<Section> all = new ArrayList<>();
        List<String> lines = null;
        String version = null;
        for (Features.Feature f : features) {
            if (!f.since().equals(version)) {
                version = f.since();
                lines = null;
                if (version.equals("2.7")) fights(all, version);
                else if (version.equals("2.6")) repairs(all, version);
                else if (version.equals("2.5")) newest(all, version);
                else if (version.equals("2.4.2")) {
                    latest(all, version);
                    all.add(new Section(version, L.t("Fixes", "Corrections"), List.of(dungeonCommands(), farmWindow(), riftWalk(), tabHistory())));
                }
                else if (version.equals("2.4.1")) wardrobe(all, version);
                else if (version.equals("2.3.8")) skins(all);
                else if (version.equals("2.3.7")) last(all);
                else all.add(new Section(version, L.t("Version %s", "Version %s").formatted(version), lines = new ArrayList<>()));
            }
            if (lines != null) lines.add(L.t("*%s*: %s", "*%s* : %s").formatted(f.title(), NewsLogic.first(f.text())));
        }
        return all;
    }

    /** Tout ce qui est arrivé depuis la 2.4 de CurseForge, rangé par sujet. Même liste que les curseforge/CHANGELOG-2.4.1.md, 2.4.2, 2.5, 2.6 et 2.7. */
    static List<Section> sinceCurse() {
        String v = "2.7";
        List<Section> all = new ArrayList<>();
        all.add(new Section(v, L.t("The big update", "La grosse mise à jour"), List.of(
                L.t("A *wardrobe*, ^skins presets^, a *fast spell wheel*, _HD armors_ and many ~fixes~.",
                        "Une *garde-robe*, des ^présets de skins^, une *roue fast spell*, des _armures HD_ et beaucoup de ~corrections~."))));
        fights(all, v);
        repairs(all, v);
        newest(all, v);
        latest(all, v);
        wardrobe(all, v);
        all.add(new Section(v, L.t("Armors and outfits", "Armures et tenues"), List.of(
                armors(), champa(), mask())));
        spells(all, v);
        all.add(new Section(v, L.t("Fights", "Combats"), List.of(
                L.t("*Lock-on*: one press locks _and stays locked_. A longer press unlocks.", "*Lock-on* : un appui verrouille _et ça reste_. Un appui plus long déverrouille."),
                azerty(), mental())));
        all.add(new Section(v, L.t("Quests, dungeons, time rifts", "Quêtes, donjons, timerifts"), List.of(
                sagas(), party(),
                L.t("*Time rift open*: a window takes you there in _one click_.", "*Timerift ouverte* : une fenêtre t'y emmène en _un clic_."),
                tickets(),
                L.t("*Private dungeons*: write the password only once. (Menu > Automations)", "*Donjons privés* : écris le mot de passe une seule fois. (Menu > Automatismes)"))));
        all.add(new Section(v, L.t("Comfort", "Confort"), List.of(
                drop(),
                L.t("*Mouse wheel*: it changes the page in the server menus, _/farms_ and the dialogues.",
                        "*Molette* : elle change de page dans les menus du serveur, _/farms_ et les dialogues."),
                alert(),
                L.t("*Wheels*: choose by letting go of the key, or with a _click_. (Menu > Wheel)", "*Roues* : choisis en relâchant la touche, ou d'un _clic_. (Menu > Roue)"),
                L.t("*Flight trails*: see them less, or not at all. (Menu > Interface)", "*Traînées de vol* : moins visibles, ou plus du tout. (Menu > Interface)"),
                keybinds())));
        all.add(new Section(v, L.t("Fixes", "Corrections"), List.of(
                L.t("With *shaders*: ~auras~, _/profile_ effects, boss energy balls and galaxy planets look right.",
                        "Avec les *shaders* : ~auras~, effets de _/profile_, boules des boss et planètes de la galaxie s'affichent bien."),
                walls(), panels(), capes(), stuck(),
                L.t("*Farm*: Alt+Tab no longer stops the auto click, even with the wheel on Alt.", "*Farm* : Alt+Tab n'arrête plus l'autoclick, même avec la roue sur Alt."),
                dungeonCommands(), farmWindow(), riftWalk(), tabHistory(),
                L.t("*Automatic blocks* also work with a reserved first slot.", "Les *blocs automatiques* marchent aussi avec la première case réservée."),
                L.t("*Borderless*: the window goes back to its place by itself.", "*Sans bordure* : la fenêtre reprend sa place toute seule."),
                crash())));
        return all;
    }

    private static void wardrobe(List<Section> all, String v) {
        all.add(new Section(v, L.t("Wardrobe", "Garde-robe"), List.of(
                L.t("Try *every armor*, _halo_, _cape_, _aura_ and */skins* of the server on your character. (Menu > Skins)",
                        "Essaie *toutes les armures*, _halos_, _capes_, _auras_ et */skins* du serveur sur ton personnage. (Menu > Skins)"),
                L.t("The outfits of _/dungeonshop_ and _/gemshop_ have their own filter, with their *price*. (Open each shop once)",
                        "Les tenues de _/dungeonshop_ et _/gemshop_ ont leur filtre, avec leur *prix*. (Ouvre chaque boutique une fois)"),
                L.t("^Move with it^: photo mode (F6) keeps the outfit on while you walk. Only you see it.",
                        "^Bouge avec^ : le mode photo (F6) garde la tenue pendant que tu marches. Toi seul la vois."))));
        all.add(new Section(v, L.t("Skins presets", "Présets de skins"), List.of(
                L.t("Save */skins*, _halo_, _cape_ and _aura_ together, and change them all in ^one click^.",
                        "Garde */skins*, _halo_, _cape_ et _aura_ ensemble, et change tout en ^un clic^."),
                L.t("Even faster: a *key*, the *wheel*, or _/zmpupreset_ and the name.",
                        "Encore plus vite : une *touche*, la *roue*, ou _/zmpupreset_ et le nom."))));
    }

    private static void fights(List<Section> all, String v) {
        all.add(new Section(v, L.t("New", "Nouveau"), List.of(
                L.t("*Smooth fights*: nothing _shakes your view_ any more.", "*Combats sans secousse* : plus rien ne _secoue ta vue_."),
                L.t("*Lock-on*: it comes back _by itself_ after a transformation, then goes to the ^next enemy^.", "*Lock-on* : il revient _tout seul_ après une transformation, puis passe à l'^ennemi suivant^."),
                L.t("*Stable flight*: you no longer ^lose height^, handy for _building_. In combat, search or both, with a key to pause it. (Menu > Automations)", "*Vol stable* : tu ne ^perds plus de hauteur^, pratique pour _construire_. En combat, en recherche ou les deux, avec une touche pour le couper. (Menu > Automatismes)"),
                L.t("*Auction house*: a window asks ^Are you sure?^ before a purchase of _100M_ or more. Change the amount at the top of /ah.", "*Hôtel des ventes* : une fenêtre demande ^Es-tu sûr ?^ avant un achat de _100M_ ou plus. Le montant se change en haut de /ah."),
                L.t("*Hidden body parts*: forearm, arm, lower leg or leg, ^nothing is drawn there^, not even the armor. Players with the mod see it. (Menu > Skins)", "*Parties du corps cachées* : avant-bras, bras, bas de jambe ou jambe, ^rien ne s'y voit^, même pas l'armure. Les joueurs du mod le voient. (Menu > Skins)"),
                L.t("*Aura dust*: hide the _cloud of dust_ at the feet of every aura. Off by default. (Menu > Interface)", "*Poussière d'aura* : cache le _nuage de poussière_ au pied de toutes les auras. Désactivé par défaut. (Menu > Interface)"),
                L.t("*Kaioken*: hide the ^red skin^, the _aura_, or both. Off by default. (Menu > Interface)", "*Kaioken* : cache la ^peau rouge^, l'_aura_, ou les deux. Désactivé par défaut. (Menu > Interface)"),
                L.t("*Dragon Balls*: position, ^arrow^, delay and _one click_ to get close. (/zmpuplanets)", "*Dragon Balls* : position, ^flèche^, délai et _un clic_ pour s'en approcher. (/zmpuplanets)"),
                L.t("*Chests*: a _Sort_ button, and one to empty a ^vault^ into them.", "*Coffres* : un bouton _Ranger_, et un autre pour y vider un ^vault^."),
                L.t("*Auto vault*: chosen items go into your vaults _by themselves_, in the background. Off by default. (Menu > Auto menus)", "*Vaults auto* : des objets choisis vont _tout seuls_ dans tes vaults, en arrière-plan. Désactivé par défaut. (Menu > Menus auto)"),
                L.t("*Names, tags, titles*: hide each of them above _every player_. (Menu > Interface)", "*Pseudos, tags, titres* : cache chacun d'eux au-dessus de _tous les joueurs_. (Menu > Interface)"),
                L.t("*Character menu*: all your ~cosmetics~ on it, and a button to turn the _Zenkai card_ off.", "*Menu du personnage* : tous tes ~cosmétiques~ dessus, et un bouton pour couper la _carte Zenkai_."))));
        all.add(new Section(v, L.t("Fixes", "Corrections"), List.of(
                L.t("*Follow teleport*: spamming right click for a skill _no longer triggers it_.", "*Téléportation Follow* : marteler le clic droit pour une technique _ne la déclenche plus_."),
                L.t("*Weapon skins*: on the back for _every weapon_, and in the ^presets^.", "*Skins d'armes* : dans le dos pour _toutes les armes_, et dans les ^présets^."),
                L.t("*Outfits*: other players of the mod see your changes _much sooner_.", "*Tenues* : les autres joueurs du mod voient tes changements _bien plus vite_."),
                L.t("*Presets*: a form or an outfit that shows for the ~first time~ no longer ^freezes the picture^.", "*Présets* : une forme ou une tenue qui s'affiche pour la ~première fois~ ne ^bloque plus l'image^."),
                L.t("*Small PCs*: saves and heavy work run on ^other cores^, for _fewer freezes_.", "*Petits PC* : les sauvegardes et les gros calculs passent sur d'^autres cœurs^, pour _moins de saccades_."),
                L.t("*Flying Nimbus*: you no longer ~fall off~ it by yourself.", "*Nuage magique* : tu n'en ~descends~ plus tout seul."),
                L.t("*Divine, ritual and Blue auras*: no more ~straight cuts~ in the light when players stand _side by side_.", "*Auras divines, ritual et Blue* : plus de ~coupures droites~ dans la lumière quand des joueurs sont _côte à côte_."),
                L.t("*2D auras*: their tips no longer turn ~gray~, above all the red of the *Kaioken*.", "*Auras 2D* : leurs pointes ne virent plus au ~gris~, surtout le rouge du *Kaioken*."),
                L.t("*Angels*: a crowd of them with their aura is much ^lighter^ to draw, with _the same picture_.", "*Angel* : une foule d'Angel avec leur aura est bien plus ^légère^ à dessiner, avec _la même image_."),
                L.t("*3D auras*: ^lighter^, with _exactly the same picture_.", "*Auras 3D* : plus ^légères^, avec _exactement la même image_."),
                L.t("*Mahoraga wheels*: a shader _no longer washes them out_.", "*Roues de Mahoraga* : un shader _ne les délave plus_."),
                L.t("*Farm*: the ^autoclick^ keeps going _in every menu_ and while you write.", "*Farm* : l'^autoclick^ continue _dans tous les menus_ et pendant que tu écris."),
                L.t("*Emote bar*: the ^mouse wheel^ reaches _all of them_.", "*Barre d'émotes* : la ^molette^ les montre _toutes_."),
                L.t("*Your own name*: once hidden, it _stays hidden_.", "*Ton pseudo* : une fois caché, il _reste caché_."))));
    }

    private static void repairs(List<Section> all, String v) {
        all.add(new Section(v, L.t("Forms", "Formes"), List.of(
                L.t("*Form presets*: form, Kaioken, Ki and outfit change ^together^, in one click or _one key_. Menu > Combat > Forms.",
                        "*Présets de forme* : forme, Kaioken, Ki et tenue changent ^ensemble^, en un clic ou _une touche_. Menu > Combat > Formes."))));
        all.add(new Section(v, L.t("Menu and glow", "Menu et contour lumineux"), List.of(
                L.t("*Menu*: the icons no longer sit ~on top of each other~ on some screens and GUI scales.",
                        "*Menu* : les icônes ne sont plus ~l'une sur l'autre~ selon l'écran et l'échelle de l'interface."),
                L.t("*Your order*: drag an icon of the menu ^where you want^, even in another category. The cards of Auto menus move too.",
                        "*Ton ordre* : glisse une icône du menu ^où tu veux^, même dans une autre catégorie. Les cartes de Menus auto se déplacent aussi."),
                L.t("*Glow*: the ~streaks of light~ on outfits seen from the back or the front.",
                        "*Contour lumineux* : les ~traînées de lumière~ sur les tenues vues de dos ou de face."),
                L.t("*Angel aura*: capes are part of the outline, and weapon and wing ~particles~ no longer get a halo.",
                        "*Aura des Angel* : les capes font partie du contour, et les ~particules~ des armes et des ailes n'ont plus de halo."))));
        all.add(new Section(v, L.t("Wardrobe", "Garde-robe"), List.of(
                L.t("Choose the look of the *head*, *chest*, *leggings* and *boots* ^one by one^, over the armor you wear. Players with the mod see it.",
                        "Choisis l'apparence de la *tête*, du *torse*, des *jambières* et des *bottes* ^une par une^, par-dessus l'armure portée. Les joueurs du mod la voient."),
                L.t("A piece unlocks after ^3 minutes^ worn or stored in your vaults, or at once when bought in _/ah_ or _/gemshop_.",
                        "Une pièce se débloque après ^3 minutes^ portée ou rangée dans tes vaults, ou tout de suite si tu l'achètes dans _/ah_ ou _/gemshop_."))));
        all.add(new Section(v, L.t("Ki blast", "Ki blast"), List.of(
                L.t("A *senzu* in your left hand: a ^right click^ fires a ki blast. Turn it on in _Menu > Combat_.",
                        "Un *senzu* en main gauche : un ^clic droit^ lance un ki blast. Active-le dans _Menu > Combat_."),
                L.t("*Alt + right click* works again when the ~wheel~ is on Alt: press both together.",
                        "*Alt + clic droit* remarche quand la ~roue~ est sur Alt : appuie sur les deux ensemble."))));
        all.add(new Section(v, "Distant Horizons", List.of(
                L.t("*Version 3.5.0*: it no longer fills the game log with ~errors~ with the camera of the mod or a *shader*.",
                        "*Version 3.5.0* : il ne remplit plus le journal du jeu d'~erreurs~ avec la caméra du mod ou un *shader*."))));
        all.add(new Section(v, L.t("HD skins", "Skins HD"), List.of(
                L.t("*Weapon on your back*: it now shows its ^skin^, not the base sword.",
                        "*Arme dans le dos* : elle montre maintenant son ^skin^, plus l'épée de base."),
                L.t("*Dark King Crown* and *Thunder Kanabo* in _HD_, in the style of the original, with finer lightning. (Menu > Skins > All armors in HD)",
                        "*Dark King Crown* et *Thunder Kanabo* en _HD_, dans le style d'origine, avec des éclairs plus fins. (Menu > Skins > Toutes les armures en HD)"))));
    }

    private static void newest(List<Section> all, String v) {
        all.add(new Section(v, L.t("Time rifts", "Timerifts"), List.of(
                L.t("From _/exit_ until you arrive, you ^stay still^ under a loading screen that _fades in and out_. The teleport is no longer cancelled.",
                        "Du _/exit_ jusqu'à l'arrivée, tu ^restes immobile^ sous un écran de chargement _en fondu_. La téléportation n'est plus annulée."))));
        all.add(new Section(v, L.t("Night vision", "Vision nocturne"), List.of(
                L.t("*/nv* comes back by itself when a teleport removes it. (Menu > Automations, off by default)",
                        "*/nv* revient tout seul quand une téléportation l'enlève. (Menu > Automatismes, désactivé par défaut)"))));
        all.add(new Section(v, L.t("Glow and outfits", "Contour lumineux et tenues"), List.of(
                L.t("Weapons with *effects* no longer make a ~big square~: the glow follows the blade.", "Les armes à *effets* ne font plus de ~grand carré~ : la lumière suit la lame."),
                L.t("The glow no longer jumps on *collars*, *belts* and *bracelets* when players move.", "La lumière ne saute plus sur les *cols*, *ceintures* et *bracelets* quand on bouge."),
                L.t("*Champa* and *Beerus*: no more ~bar across the chest~ on big bodies.", "*Champa* et *Beerus* : plus de ~barre en travers du torse~ sur les grands corps."))));
        all.add(new Section(v, L.t("Also fixed", "Aussi corrigé"), List.of(
                L.t("*Distant Horizons 3.5.0*: the far terrain shows again, with or without *shaders*.", "*Distant Horizons 3.5.0* : le terrain lointain s'affiche de nouveau, avec ou sans *shaders*."),
                L.t("*Keycraft* makes all the keys you asked for, not only the ~first one~.", "*Keycraft* fabrique toutes les clés demandées, pas seulement la ~première~."),
                L.t("*Item in hand*: you can hide the total and keep the refill. (Menu > Automations)", "*Item en main* : tu peux cacher le total et garder la recharge. (Menu > Automatismes)"))));
    }

    private static void latest(List<Section> all, String v) {
        all.add(new Section(v, L.t("Spell presets", "Présets de sorts"), List.of(
                L.t("Save your *8 spells* and equip them all again in ^one click^. (Menu > Combat)", "Garde tes *8 sorts* et rééquipe-les tous en ^un clic^. (Menu > Combat)"),
                L.t("Also with a *key*, the *wheel*, or _/zmpuspells_ and the name.", "Aussi avec une *touche*, la *roue*, ou _/zmpuspells_ et le nom."))));
        all.add(new Section(v, L.t("Favorite items", "Objets favoris"), List.of(
                L.t("Choose the items you can *no longer drop*, even with Ctrl or outside the menu. (Menu > Auto menus)",
                        "Choisis les objets que tu ne peux *plus jeter*, même avec Ctrl ou hors du menu. (Menu > Menus auto)"))));
        all.add(new Section(v, L.t("Outfits", "Tenues"), List.of(
                L.t("The *kimonos*, *samurai armors* and *Halloween Candlelight* of _/skins_ are now ^in HD^. (Menu > Skins)",
                        "Les *kimonos*, les *armures de samouraï* et la *Halloween Candlelight* de _/skins_ sont ^en HD^. (Menu > Skins)"),
                L.t("More details on *Fused Zamasu*.", "Plus de détails sur *Zamasu fusionné*."),
                L.t("Belts, sides and legs of the outfits ~match better~ when you walk.", "Ceintures, côtés et jambes des tenues ~se suivent mieux~ quand tu marches."))));
        all.add(new Section(v, "Keycraft", List.of(
                L.t("The _/keyforge_ keys are made *by themselves* with your ^nearby chests^. (/zmpukeys)",
                        "Les clés de _/keyforge_ se fabriquent *toutes seules* avec tes ^coffres proches^. (/zmpukeys)"),
                L.t("It can also sell them *one by one* in _/ah_, at your price. (Off by default)",
                        "Il peut aussi les vendre *une par une* à l'_/ah_, à ton prix. (Désactivé par défaut)"))));
    }

    private static String dungeonCommands() {
        return L.t("*Dungeons*: the mod no longer sends a command when you enter.", "*Donjons* : le mod n'envoie plus de commande quand tu entres.");
    }

    private static String farmWindow() {
        return L.t("*Farm*: the Money Tournament window waits for the end of your auto click.",
                "*Farm* : la fenêtre du Money Tournament attend la fin de ton autoclick.");
    }

    private static String riftWalk() {
        return L.t("*Time rifts*: if you move, the return waits until you stand still.", "*Timerifts* : si tu bouges, le retour attend que tu t'arrêtes.");
    }

    private static String tabHistory() {
        return L.t("*Chat tabs*: private messages, clan and your name stay longer in the history.",
                "*Onglets du chat* : messages privés, clan et ton pseudo restent plus longtemps dans l'historique.");
    }

    private static void skins(List<Section> all) {
        String v = "2.3.8";
        all.add(new Section(v, L.t("Skins update", "Mise à jour des skins"), List.of(
                armors(),
                champa(),
                mask())));
        all.add(new Section(v, L.t("Fixes", "Corrections"), List.of(
                capes(),
                L.t("The *mouse wheel* also changes the page in _/farms_, the dialogues and the lessons.",
                        "La *molette* change aussi de page dans _/farms_, les dialogues et les leçons."),
                crash())));
    }

    private static void last(List<Section> all) {
        String v = "2.3.7";
        all.add(new Section(v, L.t("Fast spell update", "Mise à jour fast spell"), List.of(
                L.t("The *fast spell wheel* is here, with ^auto drop^, *pages with the mouse wheel* and many ~fixes~.",
                        "La *roue fast spell* est là, avec ^jeter tout seul^, les *pages à la molette* et beaucoup de ~corrections~."))));
        spells(all, v);
        all.add(new Section(v, L.t("Auto drop", "Jeter tout seul"), List.of(
                drop(),
                L.t("An item that is _renamed_ or _enchanted_ stays with you.", "Un objet _renommé_ ou _enchanté_ reste chez toi."))));
        all.add(new Section(v, L.t("Less waiting", "Moins d'attente"), List.of(
                L.t("*Server menus*: the mouse wheel changes the page.", "*Menus du serveur* : la molette change de page."),
                sagas(),
                mental(),
                party(),
                tickets())));
        all.add(new Section(v, L.t("Keys and chat", "Touches et chat"), List.of(
                keybinds(),
                azerty(),
                alert())));
        all.add(new Section(v, L.t("Fixes", "Corrections"), List.of(
                walls(),
                panels(),
                L.t("No more *unwanted party invitations*, or dungeons joined by mistake.",
                        "Plus d'*invitations de party involontaires*, ni de donjons rejoints par erreur."),
                L.t("No automatic command right after a *teleport* or a *lobby change*.",
                        "Plus de commande automatique juste après une *téléportation* ou un *changement de lobby*."),
                stuck())));
    }

    private static String armors() {
        return L.t("*41 armors* of the server, and *Beerus*, are now in ^HD^. (Menu > Skins)", "*41 armures* du serveur, et *Beerus*, sont maintenant en ^HD^. (Menu > Skins)");
    }

    private static String champa() {
        return L.t("*Champa* instead of Beerus, when you wear his armor.", "*Champa* au lieu de Beerus, quand tu portes son armure.");
    }

    private static String mask() {
        return L.t("*Doom capes*: you can hide the mask and keep the hood.", "*Capes de Doom* : tu peux cacher le masque et garder la capuche.");
    }

    private static String capes() {
        return L.t("~Capes~ no longer go through the *Gambler's Coat*.", "Les ~capes~ ne traversent plus le *Gambler's Coat*.");
    }

    private static String crash() {
        return L.t("The game no longer *closes* when one function of the mod meets an error.",
                        "Le jeu ne se *ferme* plus quand une fonction du mod rencontre une erreur.");
    }

    private static String drop() {
        return L.t("Choose the items you never keep: they are *thrown away by themselves*. (Off by default, Menu > Auto menus)",
                        "Choisis les objets que tu ne gardes jamais : ils sont *jetés tout seuls*. (Désactivé par défaut, Menu > Menus auto)");
    }

    private static String sagas() {
        return L.t("*Sagas*: one _ON / OFF_ button in the quest menu, and each quest starts by itself.",
                        "*Sagas* : un bouton _ON / OFF_ dans le menu des quêtes, et chaque quête démarre toute seule.");
    }

    private static String mental() {
        return L.t("*Mental training*: an alert when it is ready. It can also start again by itself. (Off by default)",
                        "*Mental training* : une alerte quand il est prêt. Il peut aussi repartir tout seul. (Désactivé par défaut)");
    }

    private static String party() {
        return L.t("*DMZ party*: your teammates are invited back after a lobby change.",
                        "*DMZ party* : tes coéquipiers sont réinvités après un changement de lobby.");
    }

    private static String tickets() {
        return L.t("*Time rift tickets*: nothing is spent until you click _Yes_.",
                        "*Tickets de timerift* : rien n'est dépensé tant que tu ne cliques pas sur _Oui_.");
    }

    private static String keybinds() {
        return L.t("*Keybinds*: every key of the mod is in one tab. (Menu > Keybinds)", "*Touches* : toutes celles du mod dans un seul onglet. (Menu > Touches)");
    }

    private static String azerty() {
        return L.t("*AZERTY*: the letters shown in fights match your keyboard.", "*AZERTY* : les lettres affichées en combat sont celles de ton clavier.");
    }

    private static String alert() {
        return L.t("*Chat alert*: a sound when someone writes your name. (Off by default)", "*Alerte du chat* : un son quand on écrit ton pseudo. (Désactivée par défaut)");
    }

    private static String walls() {
        return L.t("~Skills~ stop at the walls: *Neo Tri-Beam*, *Double Kienzan* and all the others.",
                        "Les ~skills~ s'arrêtent aux murs : *Neo Tri-Beam*, *Double Kienzan* et tous les autres.");
    }

    private static String panels() {
        return L.t("~Auras~ are no longer cut out behind text panels.", "Les ~auras~ ne sont plus coupées derrière les panneaux de texte.");
    }

    private static String stuck() {
        return L.t("*Time rifts*: you are no longer stuck after the teleport.", "*Timerifts* : tu n'es plus bloqué après la téléportation.");
    }

    private static void spells(List<Section> all, String v) {
        all.add(new Section(v, L.t("Fast spell wheel", "Roue fast spell"), List.of(
                L.t("Hold _MB4_, the first side button, and flick towards a spell: *it is cast*. (You can change the key)",
                        "Maintiens _MB4_, le premier bouton sur le côté, et un geste vers un sort : *il part*. (Touche modifiable)"),
                L.t("^Release mode^: point at a spell, then *walk and aim freely*. Let go to cast.",
                        "^Mode relâcher^ : pointe un sort, puis *marche et vise librement*. Relâche pour lancer."),
                L.t("*Size*, *three styles* and a color for each spell. (Menu > Combat)",
                        "*Taille*, *trois styles* et une couleur par sort. (Menu > Combat)"))));
    }
}

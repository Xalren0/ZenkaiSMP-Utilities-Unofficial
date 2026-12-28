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
                if (version.equals("2.4.1")) wardrobe(all);
                else if (version.equals("2.3.8")) skins(all);
                else if (version.equals("2.3.7")) last(all);
                else all.add(new Section(version, L.t("Version %s", "Version %s").formatted(version), lines = new ArrayList<>()));
            }
            if (lines != null) lines.add(L.t("*%s*: %s", "*%s* : %s").formatted(f.title(), NewsLogic.first(f.text())));
        }
        return all;
    }

    /** Tout ce qui est arrivé depuis la 2.4 de CurseForge, rangé par sujet. Même liste que curseforge/CHANGELOG-2.4.1.md. */
    static List<Section> sinceCurse() {
        String v = "2.4.1";
        List<Section> all = new ArrayList<>();
        all.add(new Section(v, L.t("The big update", "La grosse mise à jour"), List.of(
                L.t("A *wardrobe*, ^skins presets^, a *fast spell wheel*, _HD armors_ and many ~fixes~.",
                        "Une *garde-robe*, des ^présets de skins^, une *roue fast spell*, des _armures HD_ et beaucoup de ~corrections~."))));
        wardrobe(all);
        all.add(new Section(v, L.t("Armors and outfits", "Armures et tenues"), List.of(
                armors(), zenoh(), champa(), mask())));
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
                L.t("*Automatic blocks* also work with a reserved first slot.", "Les *blocs automatiques* marchent aussi avec la première case réservée."),
                L.t("*Borderless*: the window goes back to its place by itself.", "*Sans bordure* : la fenêtre reprend sa place toute seule."),
                crash())));
        return all;
    }

    private static void wardrobe(List<Section> all) {
        String v = "2.4.1";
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

    private static void skins(List<Section> all) {
        String v = "2.3.8";
        all.add(new Section(v, L.t("Skins update", "Mise à jour des skins"), List.of(
                armors(),
                zenoh(),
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

    private static String zenoh() {
        return L.t("_Zenoh rank_: *nine outfits* to choose from. Players with the mod see yours.",
                        "_Rang Zenoh_ : *neuf tenues* au choix. Les joueurs du mod voient la tienne.");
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
                L.t("*Size*, *three styles* and a color for each spell. (Menu > Wheel)",
                        "*Taille*, *trois styles* et une couleur par sort. (Menu > Roue)"))));
    }
}

package fr.zenkaismputilities;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraftforge.fml.ModList;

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

/**
 * Les fonctions à faire découvrir. Une seule ligne ici suffit pour qu'une nouveauté apparaisse :
 * dans l'écran des nouveautés (selon sa version), dans le tutoriel (si elle a des astuces) et dans
 * la configuration du premier lancement (si elle a un choix).
 */
final class Features {
    private Features() {}

    /** Dessin animé d'une diapo, dans une zone de 296 x 110. */
    interface Picture {
        void draw(GuiGraphics g, int x, int y, double t, double since);
    }

    /** Une astuce : le geste à faire (en jaune), puis ce qu'il fait. */
    record Tip(String action, String text) {}

    /** Valeur réglée par un curseur, de min à max, arrondie à step. */
    record Range(String label, int min, int max, int step, String unit, IntSupplier get, IntConsumer set) {
        int round(double value) {
            return (int) Math.round(value / step) * step;
        }
    }

    /** Plusieurs réponses : un clic passe à la suivante. */
    record Cycle(Supplier<String> name, Runnable next) {}

    /**
     * Choix oui/non ; on et off décrivent en quelques mots l'effet de chaque réponse.
     * Sans dessin, l'interrupteur est dans les nouveautés mais pas dans la première configuration.
     * key : le choix est une touche. screen : le choix a son propre écran. range : c'est une valeur. cycle : plusieurs réponses. Sinon, un interrupteur.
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
     * @param since  version officielle où la fonction arrive ; "0" : là depuis toujours, absente de l'historique
     * @param page   page du tutoriel : les fonctions de même page y sont regroupées
     * @param choice null si rien n'est à choisir au premier lancement
     */
    record Feature(String since, String icon, String title, String text, String page, Choice choice, Tip... tips) {}

    /** Bouton d'un choix qui n'est pas un simple oui/non, ou null. */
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
        return new Ui.Btn(x, y, w, L.t("Choose", "Choisir..."), "",
                () -> Minecraft.getInstance().setScreen(choice.screen().apply(from)));
    }

    /** Recréée à chaque appel, car la langue peut changer : à garder pendant l'affichage d'un écran. */
    static List<Feature> all() {
        Settings s = Settings.get();
        List<Feature> list = new ArrayList<>();
        String fight = L.t("Lock-on and flight", "Lock-on et vol"), loot = L.t("Dragon Balls and chests", "Dragon Balls et coffres");
        String talk = L.t("Chat tabs and emotes", "Onglets et émotes du chat");
        String steady = L.t("Steady camera", "Caméra sans tremblement"), dungeons = L.t("Dungeons", "Donjons"), find = L.t("Find a setting", "Trouver un réglage");
        list.add(new Feature("2.7", "minecraft:feather", L.t("Smooth fights", "Combats sans secousse"),
                L.t("Hits, explosions, beam clashes and mental training no longer shake your view, and the lock-on turns to its target smoothly. Menu > Camera.",
                        "Coups, explosions, beam clash et mental training ne secouent plus ta vue, et le lock-on tourne vers sa cible en douceur. Menu > Caméra."),
                null, null));
        list.add(new Feature("2.7", "minecraft:target", L.t("A lock-on that keeps up", "Un lock-on qui suit le combat"),
                L.t("It comes back by itself on an enemy that transforms, then goes to the next one. Already locked, a short press changes target. Menu > Automations > Fights.",
                        "Il revient tout seul sur un ennemi qui se transforme, puis passe au suivant. Déjà verrouillé, un appui court change de cible. Menu > Automatismes > Combats."),
                fight, null,
                new Tip(L.t("Lock-on key, short press", "Touche du lock-on, appui court"), L.t("Locks, then goes to the next target.", "Verrouille, puis passe à la cible suivante.")),
                new Tip(L.t("Lock-on key, longer press", "Touche du lock-on, appui long"), L.t("Unlocks, and it stays unlocked.", "Déverrouille, et ça reste déverrouillé."))));
        list.add(new Feature("2.7", "minecraft:elytra", L.t("Stable flight", "Vol stable"),
                L.t("Your flight stays at the same height in search and combat mode, handy for building. Jump and sneak still go up and down. Off by default. Menu > Automations > Flight.",
                        "Ton vol reste à la même hauteur en mode recherche et combat, pratique pour construire. Sauter et s'accroupir font toujours monter et descendre. Désactivé par défaut. Menu > Automatismes > Vol."),
                fight, null,
                new Tip(L.t("Automations > Stable flight", "Automatismes > Vol stable"), L.t("You keep your height. Jump and sneak go up and down; sprint to fly where you look.", "Tu gardes ta hauteur. Sauter et s'accroupir montent et descendent ; sprinte pour voler vers ton regard.")),
                new Tip(L.t("Stable flight key", "Touche du vol stable"), L.t("Turns it off for a moment, on a press or while held. You also choose the modes: combat, search or both.", "Le coupe un moment, d'un appui ou en la tenant. Tu choisis aussi les modes : combat, recherche ou les deux."))));
        list.add(new Feature("2.7", "minecraft:gold_block", L.t("Are you sure?", "Es-tu sûr ?"),
                L.t("In /ah, buying a listing at 100M or more now asks first: no more purchase by mistake. Change the amount at the top of the market, with the slider or by writing it.",
                        "Dans /ah, acheter une annonce à 100M ou plus demande d'abord : plus d'achat par erreur. Le montant se change en haut du marché, avec le curseur ou en l'écrivant."),
                L.t("Selling", "La vente"), new Choice(() -> s.buyAsk, v -> s.buyAsk = v),
                new Tip(L.t("Confirm from, at the top of /ah", "Confirmer dès, en haut de /ah"), L.t("Slide it, or write 100M, 1.5B or the full number.", "Fais-le glisser, ou écris 100M, 1.5B ou le nombre entier."))));
        list.add(new Feature("2.7", "minecraft:armor_stand", L.t("Hide a part of your body", "Cacher une partie de ton corps"),
                L.t("Forearm, arm, lower leg or leg, each side on its own: nothing is drawn there, no skin, no armor, no item. Capes and long coats stay. Players with the mod see it too. Menu > Skins.",
                        "Avant-bras, bras, bas de jambe ou jambe, chaque côté à part : rien ne s'y voit, ni peau, ni armure, ni objet. Les capes et les longs manteaux restent. Les joueurs du mod le voient aussi. Menu > Skins."),
                null, null));
        list.add(new Feature("2.7", "minecraft:redstone", L.t("A discreet Kaioken", "Un Kaioken discret"),
                L.t("Two options for your Kaioken: no red on your skin, and no Kaioken aura. The aura of your form stays. Off by default. Menu > Interface > Auras.",
                        "Deux options pour ton Kaioken : plus de rouge sur ta peau, et plus d'aura de Kaioken. L'aura de ta forme reste. Désactivées par défaut. Menu > Interface > Auras."),
                null, null));
        list.add(new Feature("2.7", "minecraft:gunpowder", L.t("Auras without dust", "Auras sans poussière"),
                L.t("Removes the cloud of dust at the feet of every aura, yours and those of others. The dust of hits stays. Off by default. Menu > Interface > Auras.",
                        "Retire le nuage de poussière au pied de toutes les auras, la tienne et celles des autres. La poussière des coups reste. Désactivé par défaut. Menu > Interface > Auras."),
                null, new Choice(() -> s.hideAuraDust, v -> s.hideAuraDust = v)));
        list.add(new Feature("2.7", "minecraft:ender_pearl", L.t("Skills without a surprise teleport", "Des techniques sans téléportation surprise"),
                L.t("Spamming right click for a skill no longer teleports you to the enemy. You choose when the follow teleport works. Menu > Automations > Fights.",
                        "Marteler le clic droit pour une technique ne te téléporte plus sur l'ennemi. Tu choisis quand la téléportation Follow marche. Menu > Automatismes > Combats."),
                null, null));
        list.add(new Feature("2.7", "minecraft:fire_charge", L.t("Dragon Ball tracker", "Traqueur de Dragon Balls"),
                L.t("Where they are, an arrow to the closest one, the time before the next summon, and one click to get close. Planets menu, /zmpuplanets.",
                        "Où elles sont, une flèche vers la plus proche, le temps avant la prochaine invocation, et un clic pour s'en approcher. Menu des planètes, /zmpuplanets."),
                loot, null,
                new Tip("/zmpuplanets", L.t("Last tab: choose a Dragon Ball, follow the arrow, or click to get close.", "Dernier onglet : choisis une Dragon Ball, suis la flèche, ou clique pour t'en approcher."))));
        list.add(new Feature("2.7", "minecraft:chest", L.t("Tidy chests and vaults", "Coffres et vaults rangés"),
                L.t("A Sort button on your chests, a button to empty a vault into the open chest, and if you want, chosen items that go into your vaults by themselves. Menu > Auto menus.",
                        "Un bouton Ranger sur tes coffres, un bouton pour vider un vault dans le coffre ouvert et, si tu veux, des objets choisis qui vont tout seuls dans tes vaults. Menu > Menus auto."),
                loot, null,
                new Tip(L.t("Sort, next to a chest", "Ranger, à côté d'un coffre"), L.t("Puts everything in order. Click again to stop.", "Range tout dans l'ordre. Reclique pour arrêter.")),
                new Tip(L.t("Empty vault, next to a chest", "Vider vault, à côté d'un coffre"), L.t("Pours the vault you choose into the open chest. The arrows change its number.", "Verse le vault choisi dans le coffre ouvert. Les flèches changent son numéro.")),
                new Tip(L.t("Auto menus > Auto vault", "Menus auto > Vaults auto"), L.t("Click the items that must go into your vaults, then turn it on.", "Clique les objets qui doivent aller dans tes vaults, puis active-le."))));
        list.add(new Feature("2.7", "minecraft:name_tag", L.t("Names, tags and titles", "Pseudos, tags et titres"),
                L.t("Hide the name, the rank and clan, or the title above every player, each on its own. Your own name stays hidden when you ask for it. Menu > Interface.",
                        "Cache le pseudo, le grade et le clan, ou le titre au-dessus de tous les joueurs, chacun à part. Ton propre pseudo reste bien caché quand tu le demandes. Menu > Interface."),
                null, null));
        list.add(new Feature("2.7", "minecraft:player_head", L.t("The real you in the character menu", "Ton vrai style dans le menu du personnage"),
                L.t("The /skins, halo, cape and accessories now show on the character of the V menu. A button there turns the Zenkai card off: your character follows the mouse again.",
                        "Les /skins, le halo, la cape et les accessoires se voient enfin sur le personnage du menu V. Un bouton y coupe la carte Zenkai : ton personnage suit de nouveau la souris."),
                null, null));
        list.add(new Feature("2.7", "minecraft:diamond_sword", L.t("Weapon skins everywhere", "Les skins d'armes partout"),
                L.t("Every weapon of /skins shows on the back with its skin, and presets change the weapon skin too. Other players of the mod see a new outfit much sooner.",
                        "Toutes les armes de /skins se voient dans le dos avec leur skin, et les présets changent aussi le skin de l'arme. Les autres joueurs du mod voient une nouvelle tenue bien plus vite."),
                null, null));
        list.add(new Feature("2.7", "minecraft:writable_book", L.t("Play with the chat open", "Jouer avec le chat ouvert"),
                L.t("The farm autoclick keeps going in every menu, and the windows of the mod show up while you write. The emote bar scrolls with the mouse wheel to reach all of them.",
                        "L'autoclick des farms continue dans tous les menus, et les fenêtres du mod s'affichent pendant que tu écris. La barre d'émotes défile avec la molette pour les avoir toutes."),
                null, null));
        list.add(new Feature("2.7", "minecraft:barrier", L.t("Two small comforts", "Deux petits conforts"),
                L.t("With the camera of the mod off, your F5 can still stay locked. And a key you choose closes the game at once. Menu > Camera and menu > Keybinds.",
                        "Caméra du mod désactivée, ton F5 peut quand même rester verrouillé. Et une touche à choisir ferme le jeu d'un coup. Menu > Caméra et menu > Touches."),
                null, null));
        list.add(new Feature("2.7", "minecraft:clock", L.t("Fewer freezes", "Moins de saccades"),
                L.t("The images of your presets are read before you need them, and the mod saves its files on another core. Nothing changes on screen.",
                        "Les images de tes présets sont lues avant que tu en aies besoin, et le mod enregistre ses fichiers sur un autre cœur. Rien ne change à l'écran."),
                null, null));
        list.add(new Feature("2.7", "minecraft:amethyst_shard", L.t("Cleaner auras", "Des auras plus nettes"),
                L.t("The light of divine, ritual and Blue auras is no longer cut in a straight line between two players, and the tips of the 2D auras no longer turn gray. A crowd of Angels with their aura is much lighter to draw.",
                        "La lumière des auras divines, ritual et Blue n'est plus coupée en ligne droite entre deux joueurs, et les pointes des auras 2D ne virent plus au gris. Une foule d'Angel avec leur aura est bien plus légère à dessiner."),
                null, null));
        list.add(new Feature("2.7", "minecraft:glowstone_dust", L.t("Lighter 3D auras", "Des auras 3D plus légères"),
                L.t("Exactly the same picture, less work for the graphics card. The Mahoraga wheels also keep their own light with a shader.",
                        "Exactement la même image, moins de travail pour la carte graphique. Les roues de Mahoraga gardent aussi leur propre lumière avec un shader."),
                null, null));
        list.add(new Feature("2.6", "minecraft:nether_star", L.t("Form presets", "Présets de forme"),
                L.t("Your form, your Kaioken, your Ki and your outfit change together, in one click or with one key per preset. Menu > Combat > Forms.",
                        "Ta forme, ton Kaioken, ton Ki et ta tenue changent ensemble, en un clic ou avec une touche par préset. Menu > Combat > Formes."),
                null, null));
        list.add(new Feature("2.6", "minecraft:compass", L.t("Move the tabs of the menu", "Déplace les onglets du menu"),
                L.t("Drag an icon of the menu to put it where you want, even in another category. The cards of Auto menus move too. Your order is kept.",
                        "Glisse une icône du menu pour la mettre où tu veux, même dans une autre catégorie. Les cartes de Menus auto se déplacent aussi. Ton ordre est gardé."),
                find, null,
                new Tip(L.t("Drag an icon", "Glisse une icône"), L.t("Moves the tab. Original order: Customize > Icons.", "Déplace l'onglet. Ordre d'origine : Personnalisation > Icônes."))));
        list.add(new Feature("2.6", "minecraft:painting", L.t("A menu that fits every screen", "Un menu adapté à tous les écrans"),
                L.t("The icons of the menu no longer overlap, whatever the size of the window and the GUI scale.",
                        "Les icônes du menu ne se chevauchent plus, quelle que soit la taille de la fenêtre et l'échelle de l'interface."),
                null, null));
        list.add(new Feature("2.6", "minecraft:golden_helmet", L.t("Crown and kanabo in HD", "Couronne et kanabo en HD"),
                L.t("The Dark King Crown and the Thunder Kanabo in HD, in the style of the original, on every player. The lightning of the kanabo is finer and also on its sides. Menu > Skins > All armors in HD.",
                        "La Dark King Crown et le Thunder Kanabo en HD, dans le style d'origine, sur tous les joueurs. Les éclairs du kanabo sont plus fins, aussi sur les côtés. Menu > Skins > Toutes les armures en HD."),
                null, null));
        list.add(new Feature("2.6", "minecraft:armor_stand", L.t("Wardrobe piece by piece", "Garde-robe pièce par pièce"),
                L.t("Keep your armor on and choose the look of the head, chest, leggings and boots one by one. Players with the mod see it. A piece unlocks after 3 minutes worn or stored in your vaults and chosen chests, or at once when you buy it in /ah or /gemshop. Menu > Skins > Wardrobe.",
                        "Garde ton armure et choisis l'apparence de la tête, du torse, des jambières et des bottes une par une. Les joueurs du mod la voient. Une pièce se débloque après 3 minutes portée ou rangée dans tes vaults et tes coffres choisis, ou tout de suite si tu l'achètes dans /ah ou /gemshop. Menu > Skins > Garde-robe."),
                null, null));
        list.add(new Feature("2.6", "dragonminez:senzu_bean", L.t("Ki blast in one click", "Ki blast en un clic"),
                L.t("With a senzu in your left hand, a right click fires a ki blast. Turn it on in Menu > Combat. Alt + right click also works again with the wheel on Alt.",
                        "Avec un senzu en main gauche, un clic droit lance un ki blast. Active-le dans Menu > Combat. Alt + clic droit remarche aussi avec la roue sur Alt."),
                null, null));
        list.add(new Feature("2.6", "dragonminez:brave_sword", L.t("Your weapon skin on your back", "Le skin de ton arme dans le dos"),
                L.t("Z Sword, Brave Sword and Power Pole: put away, the weapon keeps its skin. For other players, once you have seen it in their hand.",
                        "Z Sword, Brave Sword et Power Pole : rangée dans le dos, l'arme garde son skin. Pour les autres joueurs, dès que tu l'as vue dans leur main."),
                null, null));
        list.add(new Feature("2.5", "minecraft:clock", L.t("A smoother way back to the time rifts", "Un retour aux timerifts plus doux"),
                L.t("From /exit until you arrive, you stay still under a loading screen that fades in and out, so the teleport is no longer cancelled. Menu > Automations.",
                        "Du /exit jusqu'à l'arrivée, tu restes immobile sous un écran de chargement en fondu : la téléportation n'est plus annulée. Menu > Automatismes."),
                null, null));
        list.add(new Feature("2.5", "minecraft:ender_eye", L.t("Night vision that stays", "Une vision nocturne qui reste"),
                L.t("When a teleport makes you lose /nv, the mod sends it again. Menu > Automations. Off by default.",
                        "Quand une téléportation te fait perdre /nv, le mod la renvoie. Menu > Automatismes. Désactivé par défaut."),
                null, new Choice(() -> s.nightKeep, v -> s.nightKeep = v)));
        list.add(new Feature("2.5", "minecraft:glow_ink_sac", L.t("A clean glow", "Un contour lumineux propre"),
                L.t("The light around a transformed player follows the outfit and the blade. No more big square around weapons with effects.",
                        "La lumière autour d'un joueur transformé suit la tenue et la lame. Plus de grand carré autour des armes à effets."),
                null, null));
        list.add(new Feature("2.4.2", "minecraft:blaze_powder", L.t("Spell presets", "Présets de sorts"),
                L.t("Save the spells of your 8 DragonMineZ slots and equip them all again in one click, with a key or from the wheel. Menu > Combat.",
                        "Garde les sorts de tes 8 emplacements DragonMineZ et rééquipe-les tous en un clic, avec une touche ou depuis la roue. Menu > Combat."),
                null, null));
        list.add(new Feature("2.4.2", "minecraft:nether_star", L.t("Favorite items", "Objets favoris"),
                L.t("Choose the items you can no longer drop, by key, with Ctrl or outside a menu. Auto drop leaves them too. Menu > Auto menus.",
                        "Choisis les objets que tu ne peux plus jeter, avec la touche, avec Ctrl ou hors d'un menu. Jeter tout seul les laisse aussi. Menu > Menus auto."),
                null, null));
        list.add(new Feature("2.4.2", "minecraft:tripwire_hook", "Keycraft",
                L.t("Near your chests, makes the /keyforge keys by itself and, if you want, sells them one by one at your price. Menu > Auto menus, or /zmpukeys.",
                        "Près de tes coffres, fabrique tout seul les clés de /keyforge et, si tu veux, les vend une par une à ton prix. Menu > Menus auto, ou /zmpukeys."),
                null, null));
        list.add(new Feature("2.4.2", "minecraft:golden_chestplate", L.t("Skins in HD", "Skins en HD"),
                L.t("Kimonos, samurai armors and Halloween Candlelight from /skins in HD. Menu > Skins.",
                        "Les kimonos, les armures de samouraï et la Halloween Candlelight de /skins en HD. Menu > Skins."),
                null, null));
        list.add(new Feature("2.4.2", "minecraft:clock", L.t("Fewer interruptions", "Moins d'interruptions"),
                L.t("No more commands sent when you enter a dungeon, no window over your farm, and a calmer return to the time rifts.",
                        "Plus de commandes envoyées en entrant dans un donjon, plus de fenêtre par-dessus ta farm, et un retour aux timerifts plus calme."),
                null, null));
        list.add(new Feature("2.4.1", "minecraft:leather_chestplate", L.t("Wardrobe", "Garde-robe"),
                L.t("Try every armor of the server, and every halo, cape, aura and /skins, on your own character, even without owning them. Menu > Skins.",
                        "Essaie toutes les armures du serveur, et tous les halos, capes, auras et /skins, sur ton personnage, même sans les avoir. Menu > Skins."),
                L.t("Wardrobe", "Garde-robe"), null,
                new Tip(L.t("Skins tab > Wardrobe", "Onglet Skins > Garde-robe"), L.t("Click to try, drag the character to turn it, scroll on it to zoom. Only you see it.",
                        "Clique pour essayer, glisse sur le personnage pour le tourner, molette pour zoomer. Toi seul le vois.")),
                new Tip(L.t("Walk with it", "Marche avec"), L.t("Move (F6) opens photo mode with the outfit on. Press C to control your character.",
                        "Bouger (F6) ouvre le mode photo avec la tenue. Appuie sur C pour contrôler ton personnage.")),
                new Tip(L.t("Presets", "Présets"), L.t("Save the accessories, halo, cape and aura together, and put them back in one click, with a key, or from the wheel.",
                        "Garde ensemble les accessoires, le halo, la cape et l'aura, et remets-les en un clic, avec une touche, ou depuis la roue."))));
        list.add(new Feature("2.4.1", "minecraft:chest", L.t("Skins presets", "Présets de skins"),
                L.t("Save your outfits and change everything at once: /skins, halo, cape and aura. Menu > Skins > My presets.",
                        "Garde tes tenues et change tout d'un coup : /skins, halo, cape et aura. Menu > Skins > Mes présets."),
                null, null));
        list.add(new Feature("2.3.8", "minecraft:armor_stand", L.t("Armors in HD", "Armures en HD"),
                L.t("41 armors of the server that were still blurry, and Beerus, are redrawn in the style of the others. Menu > Skins.",
                        "41 armures du serveur encore floues, et celle de Beerus, sont redessinées dans le style des autres. Menu > Skins."),
                null, new Choice(() -> s.armorsHd, v -> s.armorsHd = v)));
        list.add(new Feature("2.3.7", "minecraft:fire_charge", L.t("Spell wheel", "Roue des sorts"),
                L.t("One key instead of eight: hold it, flick the mouse towards a technique, and it is cast. The wheel shows by itself the techniques of your 8 DragonMineZ slots, their colors and their cooldowns.",
                        "Une touche au lieu de huit : maintiens-la, un petit geste de souris vers un sort, et il part. La roue montre toute seule les sorts de tes 8 emplacements DragonMineZ, leurs couleurs et leur temps de recharge."),
                L.t("Fast spells", "Fast spell"), new Choice(() -> !ClientEvents.SPELLS.isUnbound(), v -> { },
                L.t("Your key, to hold in a fight", "Ta touche, à maintenir en combat"),
                L.t("Choose a key, or leave it off", "Choisis une touche, ou laisse sans"), SetupArt::spells, ClientEvents.SPELLS, null),
                new Tip(L.t("Hold, flick", "Maintiens, un geste"), L.t("The technique starts during the flick. Keep holding to charge it: the camera is yours again to aim.",
                        "Le sort part pendant le geste. Garde la touche tenue pour le charger : la caméra est de nouveau à toi pour viser.")),
                new Tip(L.t("Release without moving", "Relâche sans bouger"), L.t("Nothing is cast.", "Rien ne part.")),
                new Tip(L.t("Wheel tab > Fast spells", "Onglet Roue > Fast spell"), L.t("Flick, release or click, size and opacity. Its key: Keybinds tab.", "Geste, relâcher ou clic, taille et opacité. Sa touche : onglet Touches.")),
                new Tip(L.t("Release: move and aim", "Relâcher : bouge et vise"), L.t("Point at a spell and stop for an instant. The camera is yours again: walk, aim, let go to cast. Right click: choose again.",
                        "Pointe un sort et arrête-toi un instant. La caméra est de nouveau à toi : marche, vise, relâche pour lancer. Clic droit : choisir de nouveau.")),
                new Tip(L.t("Your colors", "Tes couleurs"), L.t("Three styles, the colors of the wheel, and a color for each spell.", "Trois styles, les couleurs de la roue, et une couleur pour chaque sort."))));
        list.add(new Feature("2.3.7", "minecraft:paper", L.t("No more wasted tickets", "Plus de tickets gâchés"),
                L.t("Using a ticket to force a time rift now opens a big window first. No ticket is spent until you click Yes.",
                        "Utiliser un ticket pour forcer une timerift ouvre maintenant une grande fenêtre. Aucun ticket n'est dépensé tant que tu ne cliques pas sur Oui."),
                null, new Choice(() -> s.riftTicketAsk, v -> s.riftTicketAsk = v)));
        list.add(new Feature("2.3.7", "minecraft:player_head", L.t("Your DMZ party stays", "Ta DMZ party reste"),
                L.t("Party lost after a dungeon or a lobby change? As soon as your teammates are on your lobby, the mod invites them back, or accepts their invitation. Best if they have the mod too.",
                        "Party perdue après un donjon ou un changement de lobby ? Dès que tes coéquipiers sont sur ton lobby, le mod les réinvite, ou accepte leur invitation. Encore mieux s'ils ont le mod aussi."),
                null, new Choice(() -> s.partyKeep, v -> s.partyKeep = v)));
        list.add(new Feature("2.3.7", "minecraft:compass", L.t("Release or click", "Relâcher ou cliquer"),
                L.t("Choose how your wheels work: let go of the key, or click like on the server's wheel. The mouse wheel goes from one wheel to the next, spell wheel included.",
                        "Choisis comment tes roues marchent : en relâchant la touche, ou au clic comme la roue du serveur. La molette passe d'une roue à l'autre, roue des sorts comprise."),
                null, new Choice(new Cycle(() -> s.wheelClick ? L.t("Click", "Clic") : L.t("Release", "Relâcher"), () -> s.wheelClick = !s.wheelClick))));
        list.add(new Feature("2.3.7", "minecraft:golden_sword", L.t("Sagas without waiting", "Sagas sans attendre"),
                L.t("A big ON / OFF button in the quest menu. Once on, each quest of the saga starts the moment you enter the right biome or place, and a refusal of the server no longer stops anything.",
                        "Un gros bouton ON / OFF dans le menu des quêtes. Une fois activé, chaque quête de la saga démarre dès que tu entres dans le bon biome ou au bon endroit, et un refus du serveur n'arrête plus rien."),
                L.t("Sagas", "Sagas"), new Choice(() -> s.sagaChain, v -> s.sagaChain = v),
                new Tip(L.t("Quest menu, top left", "Menu des quêtes, en haut à gauche"), L.t("Show the saga you want, click Auto saga, close the menu and go.",
                        "Affiche la saga voulue, clique sur Saga auto, ferme le menu et pars.")),
                new Tip(L.t("Quest failed or cancelled", "Quête ratée ou annulée"), L.t("It does not start again by itself: restart it, or press the button again.",
                        "Elle ne repart pas toute seule : relance-la, ou appuie de nouveau sur le bouton."))));
        list.add(new Feature("2.3.7", "minecraft:ender_eye", L.t("Mental training alert", "Alerte mental training"),
                L.t("No more watching the clock: a banner and a sound tell you when mental training is available again, like for the Money Tournament. On by default.",
                        "Plus besoin de surveiller l'heure : une annonce et un son te disent quand le mental training est de nouveau disponible, comme pour le Money Tournament. Activé par défaut."),
                null, new Choice(() -> s.mentalAlert, v -> s.mentalAlert = v)));
        list.add(new Feature("2.3.7", "minecraft:clock", L.t("Mental training again", "Mental training relancé"),
                L.t("As soon as the wait is over, it can start again by itself, with the same opponents and the same difficulty. Never in a fight, a dungeon, a time rift or a teleport. Off by default.",
                        "Dès que l'attente est finie, il peut repartir tout seul, avec les mêmes adversaires et la même difficulté. Jamais pendant un combat, un donjon, une timerift ou une téléportation. Désactivé par défaut."),
                null, new Choice(() -> s.mentalAgain, v -> s.mentalAgain = v)));
        list.add(new Feature("2.3.7", "minecraft:tripwire_hook", L.t("All the keys together", "Toutes les touches ensemble"),
                L.t("Every key of the mod is now in one place: Menu > Keybinds. The fast spell wheel now opens with the first side button of the mouse.",
                        "Toutes les touches du mod sont au même endroit : Menu > Touches. La roue des sorts s'ouvre maintenant avec le premier bouton sur le côté de la souris."),
                null, null));
        list.add(new Feature("2.3.7", "minecraft:hopper", L.t("Auto drop", "Jeter tout seul"),
                L.t("Pick the items you never want to keep: they are thrown on the ground by themselves. Same name, same look, same enchantments: a renamed or enchanted item stays with you. Menu > Auto menus. Off by default.",
                        "Choisis les objets que tu ne veux jamais garder : ils sont jetés au sol tout seuls. Même nom, même apparence, mêmes enchantements : un objet renommé ou enchanté reste chez toi. Menu > Menus auto. Désactivé par défaut."),
                null, new Choice(() -> s.dropOn, v -> s.dropOn = v)));
        list.add(new Feature("2.3.7", "minecraft:book", L.t("Wheel changes the page", "Molette pour les pages"),
                L.t("In the server menus with pages (time rifts, shops, fusion...), the mouse wheel goes to the next or previous page.",
                        "Dans les menus du serveur à pages (timerifts, boutiques, fusion...), la molette passe à la page suivante ou précédente."),
                null, new Choice(() -> s.pageWheel, v -> s.pageWheel = v)));
        list.add(new Feature("2.3.7", "minecraft:lever", L.t("AZERTY keys", "Touches AZERTY"),
                L.t("When a fight, a counter, a time rift or the fusion asks for keys, the letters now match your keyboard: Z Q S D instead of W A S D. Menu > Automations > Fights. On by itself in French (France), off otherwise.",
                        "Quand un combat, un contre, une timerift ou la fusion demande des touches, les lettres sont maintenant celles de ton clavier : Z Q S D au lieu de W A S D. Menu > Automatismes > Combats. Activé tout seul en français (France), désactivé sinon."),
                null, new Choice(KeyLabels::on, KeyLabels::set)));
        list.add(new Feature("2.3.7", "minecraft:bell", L.t("Chat sound alert", "Alerte sonore du chat"),
                L.t("A sound when another player writes your name in the chat, or one of the words you choose.",
                        "Un son quand un autre joueur écrit ton pseudo dans le chat, ou un des mots que tu choisis."),
                "Chat", new Choice(() -> s.mentionAlert, v -> s.mentionAlert = v),
                new Tip(L.t("Chat tab > Words and sound of the alert", "Onglet Chat > Mots et son de l'alerte"), L.t("Up to 30 words, and the sound of your choice.",
                        "Jusqu'à 30 mots, et le son de ton choix."))));
        list.add(new Feature("2.3.6", "minecraft:target", L.t("Reliable lock-on", "Lock-on fiable"),
                L.t("One press locks the target and keeps it. A slightly longer press unlocks. Aiming beside the enemy is enough, and it stays locked when it moves or hides for a moment. Menu > Automations > Fights.",
                        "Un appui verrouille la cible et la garde. Un appui un peu plus long déverrouille. Viser à côté de l'ennemi suffit, et il reste verrouillé quand il bouge ou se cache un instant. Menu > Automatismes > Combats."),
                null, new Choice(() -> s.lockKey, v -> s.lockKey = v)));
        list.add(new Feature("2.3.6", "minecraft:amethyst_shard", L.t("Boss effects with shaders", "Effets des boss avec les shaders"),
                L.t("With Photon, the energy balls and halos of bosses, like Super 17, were solid shapes. They are see-through again.",
                        "Avec Photon, les boules d'énergie et les halos des boss, comme Super 17, étaient des formes pleines. Ils redeviennent transparents."),
                null, null));
        list.add(new Feature("2.3.6", "minecraft:name_tag", L.t("Private dungeons", "Donjons privés"),
                L.t("Write the dungeon password once: Join my party and Join my clan then work with private dungeons, and it is already typed when you open one. Menu > Automations > Dungeons.",
                        "Écris le mot de passe une fois : Rejoindre ma party et Rejoindre mon clan marchent alors avec les donjons privés, et il est déjà rempli quand tu en ouvres un. Menu > Automatismes > Donjons."),
                null, null));
        list.add(new Feature("2.3.6", "minecraft:gold_block", L.t("Blocks with a reserved slot", "Blocs avec une case réservée"),
                L.t("Automatic blocks now also start when Reserve First Hotbar Slot keeps your first slot empty, and that slot stays empty.",
                        "Les blocs automatiques démarrent aussi quand Reserve First Hotbar Slot garde ta première case vide, et cette case reste vide."),
                null, null));
        list.add(new Feature("2.3.6", "minecraft:wheat", L.t("Farm and Alt+Tab", "Farm et Alt+Tab"),
                L.t("With the wheel on Alt, switching to another window no longer stops the farm auto click.",
                        "Avec la roue sur Alt, passer sur une autre fenêtre n'arrête plus l'autoclick du farm."),
                null, null));
        list.add(new Feature("2.3.5", "minecraft:blaze_powder", L.t("Auras fixed with shaders", "Auras réparées avec les shaders"),
                L.t("With any shader, your aura and its flight trail stay on your character, auras no longer flash white, and the wings, discs and other effects of /profile no longer turn into black or solid shapes.",
                        "Avec tous les shaders, ton aura et sa traînée de vol restent sur ton personnage, les auras ne clignotent plus en blanc, et les ailes, disques et autres effets de /profile ne deviennent plus des formes noires ou pleines."),
                null, null));

        list.add(new Feature("2.3.5", "minecraft:firework_rocket", L.t("Lighter flight trails", "Traînées de vol plus discrètes"),
                L.t("Auras leave a colored trail in fast flight. Choose how much of it you see, down to none. Menu > Interface > Flight trails.",
                        "Les auras laissent une traînée de couleur en vol rapide. Choisis ce que tu en vois, jusqu'à rien. Menu > Interface > Traînées de vol."),
                null, new Choice(new Range(L.t("Opacity", "Opacité"), 0, 100, 1, "%", () -> s.flightTrail, v -> s.flightTrail = v))));
        list.add(new Feature("2.3.5", "minecraft:spyglass", L.t("Galaxy planets with shaders", "Planètes de la galaxie avec les shaders"),
                L.t("In the galaxy, shaders hid, cut or washed out the planets. They now keep their real colors and shape with any shader.",
                        "Dans la galaxie, les shaders cachaient, coupaient ou délavaient les planètes. Elles gardent maintenant leurs vraies couleurs et leur forme avec tous les shaders."),
                null, null));
        list.add(new Feature("2.3.5", "minecraft:clock", L.t("Time rift open", "Timerift ouverte"),
                L.t("When a time rift opens, a window says which one and offers to take you there. Never during a fight, a dungeon or the farm auto click.",
                        "Quand une timerift ouvre, une fenêtre te dit laquelle et propose de t'y emmener. Jamais pendant un combat, un donjon ou l'autoclick du farm."),
                null, new Choice(() -> s.riftPopup, v -> s.riftPopup = v)));
        list.add(new Feature("2.3.5", "minecraft:nether_star", L.t("Search and favorites", "Recherche et favoris"),
                L.t("A search bar at the top of the settings finds any of them, in every tab. The star in front of a setting puts it in the new Favorites tab, with a button that stops every automatic trip at once.",
                        "Une barre de recherche en haut des réglages les trouve tous, dans tous les onglets. L'étoile devant un réglage le met dans le nouvel onglet Favoris, avec un bouton qui coupe d'un coup tous les trajets automatiques."),
                find, null,
                new Tip(L.t("Search a setting...", "Chercher un réglage..."), L.t("Type a word: the settings found can be changed right there.", "Écris un mot : les réglages trouvés se changent sur place.")),
                new Tip(L.t("Click a star", "Clique une étoile"), L.t("Adds the setting to Favorites, or removes it.", "Ajoute le réglage aux Favoris, ou le retire.")),
                new Tip("/zmpuoff", L.t("Stops every automatic trip, even in a hurry.", "Coupe tous les trajets automatiques, même dans l'urgence."))));
        list.add(new Feature("2.3.5", "minecraft:item_frame", L.t("Interface profiles", "Profils d'interface"),
                L.t("Save your interface, send it to a friend as a text, or import one. It fits your screen by itself.",
                        "Enregistre ton interface, envoie-la à un ami en texte, ou importe la sienne. Elle s'adapte à ton écran."),
                L.t("Profiles", "Profils"), null,
                new Tip(L.t("Export mine", "Exporter le mien"), L.t("Copies a text: paste it on Discord.", "Copie un texte : colle-le sur Discord.")),
                new Tip(L.t("Import", "Importer"), L.t("Copy a friend's text, then click Import.", "Copie le texte d'un ami, puis clique Importer.")),
                new Tip(L.t("Undo last change", "Annuler le changement"), L.t("Your previous interface comes back.", "Ton interface d'avant revient."))));
        list.add(new Feature("2.3.5", "minecraft:tripwire_hook", L.t("Join the dungeons of your party", "Rejoins les donjons de ta party"),
                L.t("When a member of your DMZ party enters a dungeon and you have its key, you join too. Another option does it for your clan. Your key is used. Off by default, Automations > Dungeons.",
                        "Quand un membre de ta DMZ party entre dans un donjon et que tu as sa clé, tu le rejoins. Une autre option le fait pour ton clan. Ta clé est utilisée. Désactivé par défaut, Automatismes > Donjons."),
                dungeons, new Choice(() -> s.dungeonParty, v -> s.dungeonParty = v),
                new Tip(L.t("Join my party, Join my clan", "Rejoindre ma party, mon clan"), L.t("Only with the key in your inventory, and never during a fight.", "Seulement avec la clé dans ton inventaire, et jamais pendant un combat.")),
                new Tip(L.t("Dungeon password", "Mot de passe"), L.t("Private dungeons too, once you wrote their password in the same place.", "Les donjons privés aussi, une fois leur mot de passe écrit au même endroit.")),
                new Tip(L.t("[Turn off]", "[Désactiver]"), L.t("Click it in the chat after an automatic trip.", "Clique-le dans le chat après un trajet automatique."))));
        list.add(new Feature("2.3.5", "minecraft:iron_door", L.t("Leave finished dungeons", "Quitter les donjons finis"),
                L.t("Dungeon won, rewards given: /exit is sent for you, and you stay where the server puts you. Off by default.",
                        "Donjon gagné, récompenses données : /exit part à ta place, et tu restes là où le serveur te dépose. Désactivé par défaut."),
                null, new Choice(() -> s.dungeonExit, v -> s.dungeonExit = v)));
        list.add(new Feature("2.3.5", "minecraft:clock", L.t("Time in the chat", "L'heure dans le chat"),
                L.t("Your local time in front of each message. Off by default, Chat tab.", "Ton heure locale devant chaque message. Désactivé par défaut, onglet Chat."),
                null, new Choice(() -> s.chatTime, v -> {
                    s.chatTime = v;
                    Minecraft.getInstance().gui.getChat().rescaleChat();
                })));
        list.add(new Feature("2.3.5", "minecraft:gold_block", L.t("Back to the Money Tournament", "Retour au Money Tournament"),
                L.t("When your next fight is ready, a window in the middle of the screen takes you to its NPC in one click. A second option, off by default, goes there without asking.",
                        "Quand ton prochain combat est prêt, une fenêtre au milieu de l'écran t'emmène au PNJ en un clic. Une seconde option, désactivée par défaut, y va sans rien demander."),
                null, new Choice(() -> s.fightPopup, v -> s.fightPopup = v)));
        list.add(new Feature("2.3", "minecraft:ender_eye", steady,
                L.t("The camera no longer moves at each step, nor when you take a hit or charge your ki. In first and third person, with or without the mod camera. Scripted scenes keep their movement.",
                        "La caméra ne bouge plus à chaque pas, ni quand tu prends un coup ou charges ton ki. En première et troisième personne, avec ou sans la caméra du mod. Les cinématiques gardent leurs mouvements."),
                steady, new Choice(() -> s.steadyCamera, v -> s.steadyCamera = v,
                L.t("The view stays still when you walk or get hit", "La vue reste fixe quand tu marches ou prends un coup"),
                L.t("The view moves with your steps and the hits", "La vue bouge avec tes pas et les coups"), SetupArt::steady),
                new Tip(steady, L.t("Off by default. Camera tab. Your Minecraft options are not changed.",
                        "Désactivée par défaut. Onglet Caméra. Tes options Minecraft ne changent pas."))));
        String listings = L.t("Auction house listings", "Mises en vente à l'AH");
        list.add(new Feature("2.3", "minecraft:bell", L.t("Listings you can read", "Des annonces de vente lisibles"),
                L.t("Items put up for sale show their real colors in the chat, without the stray letters. Same player, same item: one line with a counter (x2, x3...) for 30 seconds, instead of a full chat.",
                        "Les objets mis en vente ont leurs vraies couleurs dans le chat, sans les lettres en trop. Même joueur, même objet : une seule ligne avec un compteur (x2, x3...) pendant 30 secondes, au lieu d'un chat rempli."),
                listings, new Choice(() -> s.listingRepeats, v -> s.listingRepeats = v),
                new Tip("x2, x3...", L.t("The same listing again: only its counter grows.", "La même annonce qui revient : seul son compteur monte."))));
        list.add(new Feature("2.3", "minecraft:gold_ingot", L.t("Your listings, your prices", "Tes annonces, tes prix"),
                L.t("In the Sell menu, Listings tab: choose which items show in the chat when someone lists them, and a price for one item. A sound rings as soon as one is listed at that price or less.",
                        "Dans le menu Vente, onglet Annonces : choisis quels objets s'affichent dans le chat quand quelqu'un les met en vente, et un prix à l'unité. Un son retentit dès qu'un est mis en vente à ce prix ou moins."),
                listings, new Choice(() -> false, v -> { }, null, null, null, null, from -> new ListingScreen(false)),
                new Tip(L.t("Sell > Listings", "Vente > Annonces"), L.t("Click an item to hide it from the chat or set a price alert.", "Clique un objet pour le cacher du chat ou créer une alerte de prix.")),
                new Tip(L.t("Search a word", "Cherche un mot"), L.t("The first card covers every name with that word.", "La première carte vaut pour tous les noms avec ce mot."))));
        list.add(new Feature("2.3", "minecraft:wheat", L.t("Farm in the background", "Farm en arrière-plan"),
                L.t("In /farms with the auto click on (B), you can switch to another window: the pause menu no longer opens and the farm goes on. No more F3+P. Only there.",
                        "Dans les /farms avec l'autoclick activé (B), tu peux passer sur une autre fenêtre : le menu pause ne s'ouvre plus et le farm continue. Plus besoin de F3+P. Seulement là-bas."),
                null, new Choice(() -> s.farmFocus, v -> s.farmFocus = v)));
        list.add(new Feature("2.3", "minecraft:cobblestone", L.t("Auras without stones", "Auras sans pierres"),
                L.t("Removes the small stones that rise from the ground around the auras. Also in the photo mode panel. Off by default.",
                        "Retire les petites pierres qui montent du sol autour des auras. Aussi dans le panneau du mode photo. Désactivé par défaut."),
                null, new Choice(() -> s.hideAuraRocks, v -> s.hideAuraRocks = v)));
        list.add(new Feature("2.3", "minecraft:glowstone_dust", L.t("A clear view in first person", "La vue dégagée en première personne"),
                L.t("Your own aura no longer covers your screen in first person. Others keep theirs, and third person does not change. A second option does it only while you fly. Menu > Interface > Auras.",
                        "Ta propre aura ne couvre plus ton écran en première personne. Les autres gardent la leur, et la troisième personne ne change pas. Une seconde option le fait seulement en vol. Menu > Interface > Auras."),
                null, new Choice(() -> s.hideOwnAura, v -> s.hideOwnAura = v)));
        list.add(new Feature("2.3", "minecraft:shield", L.t("Both hands refill", "Les deux mains se rechargent"),
                L.t("The off hand now does it too: it shows your total, and the next stack comes when the last one runs out.",
                        "La main secondaire le fait aussi : elle affiche ton total, et le stack suivant arrive quand le dernier est fini."),
                null, new Choice(() -> s.handRefill, v -> s.handRefill = v)));
        list.add(new Feature("2.3", "minecraft:sugar", L.t("Smoother in a crowd", "Plus fluide dans la foule"),
                L.t("Places full of players, like the spawn, take much less work to draw, above all with shaders: characters, hair, capes, worn items, aura particles. Nothing is removed: the picture stays the same. Automatic, nothing to set.",
                        "Les endroits pleins de joueurs, comme le spawn, demandent bien moins de travail à afficher, surtout avec des shaders : personnages, cheveux, capes, objets portés, particules des auras. Rien n'est retiré : l'image reste la même. Automatique, rien à régler."),
                null, null));
        list.add(new Feature("2.3", "minecraft:name_tag", L.t("A clearer name", "Un nom plus clair"),
                L.t("The mod is now called ZenkaiSMP Utilities (Unofficial): it is made by a player, not by the server. Your settings, wheels and keys are kept.",
                        "Le mod s'appelle maintenant ZenkaiSMP Utilities (Unofficial) : il est fait par un joueur, pas par le serveur. Tes réglages, tes roues et tes touches sont gardés."),
                null, null));
        list.add(new Feature("2.2.5", "minecraft:netherite_hoe", L.t("Smaller ki weapons", "Armes de ki moins gênantes"),
                L.t("In first person, your ki blade, scythe or claw can hide the screen: choose its size, down to hidden. Only for you, others see it as usual. Menu > Interface > Ki weapons.",
                        "En première personne, ta lame, ta faux ou ta griffe de ki peut cacher l'écran : choisis sa taille, jusqu'à la cacher. Seulement pour toi, les autres la voient comme avant. Menu > Interface > Armes de ki."),
                null, new Choice(new Range(L.t("Size", "Taille"), 0, 100, 1, "%", () -> s.kiWeaponView, v -> s.kiWeaponView = v))));
        list.add(new Feature("2.2.5", "dragonminez:senzu_bean", L.t("Your hand refills itself", "Ta main se recharge toute seule"),
                L.t("Two stacks of senzus? Your hand shows 128. And when a stack runs out, the next one comes to your hand. Not if you drop it or put it away yourself.",
                        "Deux stacks de senzus ? Ta main affiche 128. Et dès qu'un stack est fini, le suivant arrive en main. Pas si tu le jettes ou le ranges toi-même."),
                L.t("Item in hand", "Item en main"), new Choice(() -> s.handRefill, v -> s.handRefill = v,
                L.t("The next stack comes to your hand", "Le stack suivant arrive dans ta main"),
                L.t("You take the next stack yourself", "Tu prends le stack suivant toi-même"), SetupArt::refill),
                new Tip(L.t("Refill my hand", "Recharger ma main"), L.t("On by default. Automations tab.", "Activé par défaut. Onglet Automatismes."))));
        list.add(new Feature("2.2.5", "minecraft:writable_book", L.t("The chat follows you", "Le chat te suit"),
                L.t("Changing lobby or teleporting no longer empties the chat. It also stays if you leave and come back, until you close the game.",
                        "Changer de lobby ou te téléporter ne vide plus le chat. Il reste aussi si tu pars et reviens, jusqu'à la fermeture du jeu."),
                talk, new Choice(() -> s.keepChat, v -> s.keepChat = v)));
        list.add(new Feature("2.2", "minecraft:hopper", L.t("All the auto menus in one place", "Tous les menus auto au même endroit"),
                L.t("The Sell icon of the mod menu becomes Auto menus: sell, smelt, blocks, recipes, chests and planets. Auto craft and Planets also join your wheel.",
                        "L'icône Vente du menu du mod devient Menus auto : vente, cuisson, blocs, recettes, coffres et planètes. Auto craft et Planets rejoignent aussi ta roue."),
                L.t("Workshop", "Atelier"), null,
                new Tip(L.t("Auto menus", "Menus auto"), L.t("In the mod menu, under Tools. One click opens each menu.", "Dans le menu du mod, sous Outils. Un clic ouvre chaque menu."))));
        list.add(new Feature("2.2", "minecraft:experience_bottle", L.t("Mastery bar", "Barre de mastery"),
                L.t("Your current form and its mastery replace the XP bar, live. Without a form, the XP bar comes back.",
                        "Ta forme en cours et sa mastery remplacent la barre d'XP, en direct. Sans forme, la barre d'XP revient."),
                L.t("Interface", "Interface"), new Choice(() -> s.masteryBar, v -> s.masteryBar = v,
                L.t("The bar shows your form and its mastery", "La barre montre ta forme et sa mastery"),
                L.t("The bar shows your experience", "La barre montre ton expérience"), SetupArt::mastery),
                new Tip(L.t("Mastery bar", "Barre de mastery"), L.t("Off by default. Interface tab, Game elements. It moves and resizes with the XP bar.",
                        "Désactivée par défaut. Onglet Interface, Éléments du jeu. Elle se déplace et se redimensionne avec la barre d'XP."))));
        list.add(new Feature("2.2", "minecraft:crafting_table", L.t("Your saved recipes", "Tes recettes enregistrées"),
                L.t("Save any recipe from a crafting table, server ones included. Your workshop then crafts it in any quantity, and each account has its own list.",
                        "Enregistre n'importe quelle recette depuis un établi, même celles du serveur. Ton atelier la fabrique ensuite en toute quantité, et chaque compte a sa liste."),
                L.t("Workshop", "Atelier"), new Choice(() -> s.blockButton, v -> s.blockButton = v),
                new Tip(L.t("Save this recipe", "Enregistrer la recette"), L.t("Place the recipe on a crafting table, then click the button above it.",
                        "Pose la recette sur un établi, puis clique le bouton au-dessus.")),
                new Tip("/zmpuautocraft", L.t("Third tab of the workshop. Auto crafts a recipe when your inventory is full.",
                        "Troisième onglet de l'atelier. Auto fabrique une recette quand ton inventaire est plein."))));
        list.add(new Feature("2.2", "minecraft:chest", L.t("Your chests in the workshop", "Tes coffres dans l'atelier"),
                L.t("Choose the chests of your base: the workshop counts their materials with yours, and shows how many of each recipe you could craft.",
                        "Choisis les coffres de ta base : l'atelier compte leurs matériaux avec les tiens, et montre combien de fois chaque recette est faisable."),
                L.t("Workshop", "Atelier"), new Choice(() -> s.chestButton, v -> s.chestButton = v),
                new Tip(L.t("Count in the workshop", "Compter dans l'atelier"), L.t("Open a chest, then click the button above it. Its content is read again each time you open it.",
                        "Ouvre un coffre, puis clique le bouton au-dessus. Son contenu est relu à chaque fois que tu l'ouvres.")),
                new Tip(L.t("Chests", "Coffres"), L.t("Fourth tab of the workshop: all your materials, and where they are. To craft, take them with you.",
                        "Quatrième onglet de l'atelier : tous tes matériaux, et où ils sont. Pour fabriquer, prends-les sur toi."))));
        list.add(new Feature("2.2", "minecraft:name_tag", L.t("Hide my own name", "Cacher mon pseudo"),
                L.t("In F5, your name, rank and title no longer show above you. You still see those of other players, and they still see yours.",
                        "En F5, ton pseudo, ton grade et ton titre ne s'affichent plus au-dessus de toi. Tu vois toujours ceux des autres, et eux voient le tien."),
                L.t("Interface", "Interface"), new Choice(() -> s.hideOwnName, v -> s.hideOwnName = v),
                new Tip(L.t("Hide my own name", "Cacher mon pseudo"), L.t("Off by default. Interface tab, Game elements.", "Désactivé par défaut. Onglet Interface, Éléments du jeu."))));
        list.add(new Feature("2.2", "minecraft:filled_map", L.t("Better lobby map", "Carte du lobby améliorée"),
                L.t("/lobbymap joins your wheel. On the map: favorite NPCs and last visited in the bottom bar, one click to teleport. Any NPC can go on a wheel.",
                        "/lobbymap rejoint ta roue. Sur la carte : PNJ favoris et derniers visités dans le bandeau du bas, un clic pour te téléporter. Chaque PNJ peut aller dans une roue."),
                L.t("Lobby map", "Carte du lobby"), new Choice(() -> s.lobbyMapExtras, v -> s.lobbyMapExtras = v),
                new Tip(L.t("The star", "L'étoile"), L.t("In the list of the map: adds the NPC to your favorites.", "Dans la liste de la carte : ajoute le PNJ à tes favoris.")),
                new Tip(L.t("Add to the wheel", "Ajouter à la roue"), L.t("Click an NPC: the button is under the question. The wheel then takes you there directly.",
                        "Clique un PNJ : le bouton est sous la question. La roue t'y emmène ensuite directement."))));
        list.add(new Feature("2.2", "minecraft:iron_block", L.t("Ingots into blocks", "Lingots en blocs"),
                L.t("The smelt menu becomes a workshop. The switch: when your inventory is full, ingots, raw ores, gems, coal... become blocks by themselves. Needs /craft, from the Patroller rank. Without it: a button on crafting tables.",
                        "Le menu de cuisson devient un atelier. L'interrupteur : quand ton inventaire est plein, lingots, minerais bruts, gemmes, charbon... deviennent des blocs tout seuls. Il faut /craft, dès le grade Patroller. Sans lui : un bouton sur l'établi."),
                L.t("Workshop", "Atelier"), new Choice(() -> s.autoBlocks, v -> {
            s.autoBlocks = v;
            BlockEngine.retry();
        }, L.t("Full inventory: ingots become blocks", "Inventaire plein : les lingots deviennent des blocs"),
                L.t("You make your blocks yourself", "Tu fais tes blocs toi-même"), SetupArt::blocks),
                new Tip("/zmpublocks", L.t("Choose how many blocks to make, like for smelting.", "Choisis combien de blocs faire, comme pour la cuisson.")),
                new Tip(L.t("Automatic blocks", "Blocs automatiques"), L.t("Off by default. Automations tab, or the Blocks tab.", "Désactivé par défaut. Onglet Automatismes, ou onglet Blocs."))));
        list.add(new Feature("2.2", "minecraft:ender_eye", L.t("Destroyed planets", "Planètes détruites"),
                L.t("Every planet you destroy is kept, with its loot, from one session to the next. /zmpuplanets shows it by planet, by loot or in order: today, 7 days, 30 days or everything.",
                        "Chaque planète que tu détruis est retenue, avec son loot, d'une session à l'autre. /zmpuplanets les montre par planète, par loot ou dans l'ordre : aujourd'hui, 7 jours, 30 jours ou tout."),
                L.t("Planets", "Planètes"), new Choice(() -> s.planetTracker, v -> s.planetTracker = v,
                L.t("Planets and loot are counted for you", "Planètes et loots sont comptés pour toi"),
                L.t("Nothing is counted", "Rien n'est compté"), SetupArt::planets),
                new Tip("/zmpuplanets", L.t("Your history. Also: Automations > Destroyed planets.", "Ton historique. Aussi : Automatismes > Planètes détruites.")),
                new Tip(L.t("Click a planet or a loot", "Clique une planète ou un loot"), L.t("Its totals open on the right.", "Ses totaux s'ouvrent à droite."))));
        list.add(new Feature("2.2", "minecraft:compass", L.t("Three wheels to choose from", "Trois roues au choix"),
                L.t("The server's wheel, the mod's first wheel, and a new one: the seven Dragon Balls. All three can take the colors of your menu theme, or your own.",
                        "La roue du serveur, la première roue du mod, et une nouvelle : les sept boules de cristal. Les trois peuvent prendre les couleurs de ton thème, ou les tiennes."),
                null, new Choice(wheelStyle())));
        list.add(new Feature("2.2", "minecraft:red_bed", L.t("Your homes in the wheel", "Tes homes dans la roue"),
                L.t("Aim at the Home shortcut and keep pushing outwards: the list of your own homes opens. Release on one to go there. It follows /sethome and /delhome.",
                        "Vise le raccourci Home et continue vers l'extérieur : la liste de tes homes à toi s'ouvre. Relâche sur l'un d'eux pour y aller. Elle suit /sethome et /delhome."),
                null, new Choice(() -> s.wheelHomes, v -> {
            s.wheelHomes = v;
            if (v) Homes.refresh();
        })));
        list.add(new Feature("2.2", "minecraft:magenta_dye", L.t("Your own colors", "Tes propres couleurs"),
                L.t("One color or a gradient, for the menus and for the wheels. Customize > Themes > My colors.",
                        "Une couleur ou un dégradé, pour les menus et pour les roues. Personnalisation > Thèmes > Mes couleurs."),
                null, new Choice(() -> false, v -> { }, null, null, null, null, ColorScreen::new)));
        list.add(new Feature("2.2", "minecraft:item_frame", L.t("An editor out of your way", "Un éditeur qui ne gêne plus"),
                L.t("Interface editor: drag its panel by the title, resize it by the corner, or fold it. Elements now have real names and a list to pick from.",
                        "Éditeur d'interface : déplace son panneau par le titre, change sa taille par le coin, ou replie-le. Les éléments ont maintenant de vrais noms et une liste."),
                null, null));
        list.add(new Feature("2.2", "minecraft:glass", L.t("See what you move", "Vois ce que tu déplaces"),
                L.t("An element that is not on screen, like the beam clash, gets an example at its place: set it up before the fight. The editor also tells you when it shows.",
                        "Un élément absent de l'écran, comme le duel de rayons, a un exemple à sa place : règle-le avant le combat. L'éditeur te dit aussi quand il s'affiche."),
                null, new Choice(() -> s.editorPreview, v -> s.editorPreview = v)));
        list.add(new Feature("2.2", "minecraft:spyglass", L.t("Zoom out of first person", "Dézoomer depuis la 1re personne"),
                L.t("In first person, zoom key + wheel glides out to the mod camera, and back in when you zoom all the way. Opening the menu no longer changes your view.",
                        "En première personne, touche de zoom + molette recule en douceur jusqu'à la caméra du mod, et y revient quand tu zoomes à fond. Ouvrir le menu ne change plus ta vue."),
                null, new Choice(() -> s.zoomFromFirst, v -> s.zoomFromFirst = v)));
        list.add(new Feature("2.2", "minecraft:lectern", L.t("Chat tabs", "Onglets du chat"),
                L.t("Open the chat: tabs appear above it. All shows everything, the second one only your clan, your private messages and your DMZ party. Up to 5 tabs, each with your choice of messages.",
                        "Ouvre le chat : des onglets apparaissent au-dessus. Tout montre tout, le deuxième seulement ton clan, tes messages privés et ton groupe DMZ. Jusqu'à 5 onglets, chacun avec les messages de ton choix."),
                talk, new Choice(() -> s.chatTabs, v -> {
            s.chatTabs = v;
            if (Minecraft.getInstance().level != null) ChatTabs.select(0);
        }, L.t("Click a tab above the open chat", "Clique un onglet au-dessus du chat ouvert"),
                L.t("A single chat, with everything", "Un seul chat, avec tout"), SetupArt::tabs),
                new Tip(L.t("Open the chat, click a tab", "Ouvre le chat, clique un onglet"), L.t("+ adds one. Right click: its name and its messages.",
                        "+ en ajoute un. Clic droit : son nom et ses messages."))));
        list.add(new Feature("2.2", "minecraft:poppy", L.t("Emote bar", "Barre d'émotes"),
                L.t("The server's emotes, just above the typing line: one click and it is in your message. The bar follows the ones players use the most.",
                        "Les émotes du serveur, juste au-dessus de la zone de saisie : un clic et elle est dans ton message. La barre suit celles que les joueurs utilisent le plus."),
                talk, new Choice(() -> s.emoteBar, v -> s.emoteBar = v,
                L.t("One click adds the emote", "Un clic ajoute l'émote"),
                L.t("You type its code yourself", "Tu écris son code toi-même"), SetupArt::emotes),
                new Tip(L.t("Emote bar", "Barre d'émotes"), L.t("Click one to add it. Hover: its code.", "Clique une émote pour l'ajouter. Survole : son code.")),
                new Tip(L.t("Right click the bar, or +", "Clic droit sur la barre, ou +"), L.t("Choose your emotes, drag them in your order, and set the opacity.",
                        "Choisis tes émotes, glisse-les dans ton ordre, et règle l'opacité."))));
        list.add(new Feature("2.2", "minecraft:paper", L.t("Copy the chat", "Copier le chat"),
                L.t("Drag the mouse over the open chat to select text, then Ctrl+C or the Copy button. Links and names still work with a simple click.",
                        "Glisse la souris sur le chat ouvert pour choisir du texte, puis Ctrl+C ou le bouton Copier. Les liens et les pseudos marchent toujours d'un simple clic."),
                talk, null,
                new Tip(L.t("Drag over the chat", "Glisse sur le chat"), L.t("Selects text. Ctrl+C copies it.", "Choisit du texte. Ctrl+C le copie."))));
        list.add(new Feature("2.2", "minecraft:bookshelf", L.t("Longer chat history", "Historique du chat plus long"),
                L.t("Scroll much further up: 1000 messages instead of 100. From 100 to 3000 in the Chat tab, lower on a small PC.",
                        "Remonte beaucoup plus haut : 1000 messages au lieu de 100. De 100 à 3000 dans l'onglet Chat, moins sur un petit PC."),
                talk, new Choice(new Range("", Settings.MIN_HISTORY, Settings.MAX_HISTORY, 100, "", () -> s.chatHistory, v -> s.chatHistory = v)),
                new Tip(L.t("Messages kept", "Messages gardés"), L.t("Chat tab: how far up you can scroll.", "Onglet Chat : jusqu'où tu peux remonter."))));
        list.add(new Feature("2.1", "minecraft:item_frame", L.t("Simpler menus", "Menus plus simples"),
                L.t("Three families: Visual, Tools, Social and info. The usual settings come first, and a click on an arrow opens the advanced ones. All your settings are kept.",
                        "Trois familles : Visuel, Outils, Social et infos. Les réglages courants d'abord, et un clic sur une flèche ouvre les plus poussés. Tous tes réglages sont gardés."),
                null, null));
        list.add(new Feature("2.1", "minecraft:book", L.t("Update history", "Historique des mises à jour"),
                L.t("Keep scrolling here: the previous updates are listed below, from the newest to the oldest.",
                        "Continue de descendre ici : les mises à jour précédentes sont dessous, de la plus récente à la plus ancienne."),
                null, null));
        list.add(new Feature("2.1", "minecraft:brush", L.t("Menu themes", "Thèmes des menus"),
                L.t("Each Legendary trophy of /trophies unlocks a theme for all the mod's menus: same background, same frame. The mod reads yours by itself when you join.",
                        "Chaque trophée Legendary de /trophies débloque un thème pour tous les menus du mod : même fond, même cadre. Le mod lit les tiens tout seul à ta connexion."),
                L.t("Customize", "Personnalisation"), new Choice(Theme::on, v -> { },
                L.t("Your theme is on every menu", "Ton thème est sur tous les menus"),
                L.t("Unlocked by your Legendary trophies", "Débloqués par tes trophées Legendary"), SetupArt::themes, null, CustomScreen::new),
                new Tip(L.t("Customize tab > Themes", "Onglet Personnalisation > Thèmes"),
                        L.t("Pick an unlocked theme. A padlock shows what to do to earn it.",
                                "Choisis un thème débloqué. Un cadenas montre comment le gagner.")),
                new Tip("/trophies", L.t("No need to open it: your trophies are read once at each launch.",
                        "Pas besoin de l'ouvrir : tes trophées sont lus une fois à chaque lancement."))));
        list.add(new Feature("2.1", "minecraft:bell", L.t("Your sounds and icons", "Tes sons et tes icônes"),
                L.t("Choose the sounds of the wheel, the clicks and the fight alert, with a preview and a volume slider. Click any icon of the menu or of your wheels to change it.",
                        "Choisis les sons de la roue, des clics et de l'alerte de combat, avec écoute et volume. Clique une icône du menu ou de tes roues pour la changer."),
                L.t("Customize", "Personnalisation"), new Choice(() -> false, v -> { }, null, null, null, null, CustomScreen::new),
                new Tip(L.t("Sounds", "Sons"), L.t("A name chooses the sound, the speaker only plays it.",
                        "Un nom choisit le son, le haut-parleur le fait seulement écouter.")),
                new Tip(L.t("Icons", "Icônes"), L.t("Click one, then pick another in the small window.",
                        "Clique une icône, puis choisis-en une autre dans la petite fenêtre."))));
        list.add(new Feature("2.1", "minecraft:golden_sword", L.t("Saga quests in a row", "Enchaîner les sagas"),
                L.t("Start a saga quest once. The mod then claims the rewards and starts the next quest for you, until the end of the saga. You only fight.",
                        "Démarre une quête de saga une fois. Le mod réclame ensuite les récompenses et lance la quête suivante, jusqu'à la fin de la saga. Tu n'as plus qu'à combattre."),
                L.t("Sagas", "Sagas"), new Choice(() -> s.sagaChain, v -> s.sagaChain = v,
                L.t("The next quest starts by itself", "La quête suivante démarre toute seule"),
                L.t("You open the quest menu each time", "Tu ouvres le menu des quêtes à chaque fois"), SetupArt::saga),
                new Tip(L.t("Automations tab > Saga quests in a row", "Onglet Automatismes > Enchaîner les sagas"),
                        L.t("Turn it on, start a saga quest, and play. Also in the quest menu: the big Auto saga button.",
                                "Active, démarre une quête de saga, et joue. Aussi dans le menu des quêtes : le gros bouton Saga auto.")),
                new Tip("/zmpusaga", L.t("Stops the saga, or resumes it.", "Arrête la saga, ou la reprend."))));
        list.add(new Feature("2.1", "minecraft:furnace", L.t("Auto smelt", "Cuisson auto"),
                L.t("/zmpuautosmelt opens a menu with everything you can smelt. Choose stacks or exact quantities: each item is taken in hand and smelted with /smelt. Needs a rank with /smelt.",
                        "/zmpuautosmelt ouvre un menu avec tout ce que tu peux cuire. Choisis des stacks ou une quantité précise : chaque objet est pris en main et cuit avec /smelt. Il faut un grade avec /smelt."),
                L.t("Workshop", "Atelier"), null,
                new Tip(L.t("Second wheel", "Deuxième roue"), L.t("Auto smelt is already there, one click away.",
                        "Auto smelt y est déjà, à un clic.")),
                new Tip("/zmpuautosmelt", L.t("- and + choose how much, a click on a card gives the exact quantity.",
                        "- et + choisissent combien, un clic sur une carte donne la quantité précise."))));
        list.add(new Feature("2.1", "minecraft:clock", L.t("No more pack loading", "Fini le chargement du pack"),
                L.t("The server's texture pack is loaded with the game and stays loaded when you leave and come back. The red loading screen only returns when the pack is updated.",
                        "Le pack de textures du serveur se charge avec le jeu et reste chargé quand tu pars et reviens. L'écran rouge ne revient que si le pack a été mis à jour."),
                L.t("Start", "Démarrage"), new Choice(() -> s.keepPack, v -> s.keepPack = v),
                new Tip(L.t("Automations tab > Keep the server pack", "Onglet Automatismes > Garder le pack du serveur"),
                        L.t("On by default. The main menu keeps the server's textures; solo worlds and other servers do not.",
                                "Activé par défaut. Le menu principal garde les textures du serveur ; le solo et les autres serveurs, non."))));
        list.add(new Feature("2.1", "minecraft:compass", L.t("The server's wheel", "La roue du serveur"),
                L.t("Your wheels now look and sound like the server's (X key), and you can have 20 of them. The switch: left click shows the previous wheel.",
                        "Tes roues ont maintenant l'allure et le son de celle du serveur (touche X), et tu peux en avoir 20. L'interrupteur : le clic gauche montre la roue précédente."),
                null, new Choice(() -> s.wheelLeftBack, v -> s.wheelLeftBack = v)));
        list.add(new Feature("2.1", "minecraft:spyglass", L.t("OptiFine zoom", "Zoom OptiFine"),
                L.t("Hold a key to see far away. It has no key yet: choose yours (Keybinds tab). Strength: Camera tab.",
                        "Maintiens une touche pour voir au loin. Elle n'a pas encore de touche : choisis la tienne (onglet Touches). Puissance : onglet Caméra."),
                L.t("OptiFine zoom", "Zoom OptiFine"), new Choice(() -> !ClientEvents.LOOK.isUnbound(), v -> { },
                L.t("Hold your key to see far away", "Maintiens ta touche pour voir au loin"),
                L.t("Choose a key, or leave it off", "Choisis une touche, ou laisse sans"), SetupArt::zoom, ClientEvents.LOOK, null),
                new Tip(L.t("Camera tab > OptiFine zoom", "Onglet Caméra > Zoom OptiFine"),
                        L.t("Choose the key. While held, what you aim at comes closer.",
                                "Choisis la touche. Tant qu'elle est maintenue, ce que tu vises se rapproche.")),
                new Tip(L.t("Strength", "Puissance"), L.t("From x2 to x10, just below the key.",
                        "De x2 à x10, juste sous la touche."))));
        list.add(new Feature("2.1", "minecraft:painting", L.t("Discreet announcements", "Annonces discrètes"),
                L.t("The big on-screen announcements become small and see-through during a fight. Exact size and opacity: Interface tab.",
                        "Les grandes annonces à l'écran deviennent petites et transparentes en combat. Taille et opacité précises : onglet Interface."),
                L.t("Alerts", "Alertes"), new Choice(() -> s.announceScale < 1 || s.announceAlpha < 1, v -> {
            // Déjà activé : garder la taille et l'opacité choisies dans le menu.
            if (v && (s.announceScale < 1 || s.announceAlpha < 1)) return;
            s.announceScale = v ? 0.6 : 1;
            s.announceAlpha = v ? 0.4 : 1;
        }, L.t("Small and see-through in combat", "Petites et transparentes en combat"),
                L.t("Always big, even in combat", "Toujours grandes, même en combat"), SetupArt::announce),
                new Tip(L.t("On-screen announcements", "Annonces à l'écran"), L.t("Interface tab: size, opacity, only in combat or always.",
                        "Onglet Interface : taille, opacité, en combat ou tout le temps."))));
        list.add(new Feature("2.1", "minecraft:oak_sign", L.t("Clean chat", "Chat propre"),
                L.t("Hide the repeated server messages, each with its own switch: clans, gem shop, dungeons... Nothing is hidden until you choose.",
                        "Cache les messages répétés du serveur, chacun avec son interrupteur : clans, gem shop, donjons... Rien n'est caché tant que tu ne choisis pas."),
                "Chat", new Choice(() -> !s.hiddenAds.isEmpty(), v -> { },
                L.t("The announcements you chose are hidden", "Les annonces choisies sont cachées"),
                L.t("Choose what you no longer want to see", "Choisis ce que tu ne veux plus voir"), SetupArt::ads, null, AdScreen::new),
                new Tip(L.t("Server announcements", "Annonces du serveur"), L.t("Chat tab: one switch for each kind of message.",
                        "Onglet Chat : un interrupteur par type de message."))));
        list.add(new Feature("0", "minecraft:glass_pane", "Borderless",
                L.t("Full screen window without borders: fast Alt+Tab.",
                        "Fenêtre plein écran sans bordure : Alt+Tab rapide."),
                null, new Choice(() -> s.borderless, Borderless::set,
                L.t("Full screen, and fast Alt+Tab", "Plein écran, et Alt+Tab rapide"),
                L.t("The game's normal window", "La fenêtre normale du jeu"), SetupArt::borderless)));
        list.add(new Feature("2.0", "minecraft:bell", L.t("Fight alert", "Alerte de combat"),
                L.t("A big banner and a sound as soon as you can fight again: Money Tournament and Christmas fights.",
                        "Une grande annonce et un son dès que tu peux recombattre : Money Tournament et combats de Noël."),
                L.t("Alerts", "Alertes"), new Choice(() -> s.fightAlert, v -> s.fightAlert = v,
                L.t("You are told as soon as the wait is over", "Tu es prévenu dès la fin de l'attente"),
                L.t("You watch the time yourself", "Tu surveilles l'heure toi-même"), SetupArt::alert),
                new Tip("Money Tournament", L.t("After a fight, the mod counts the wait for you, even in a menu.",
                        "Après un combat, le mod compte l'attente pour toi, même dans un menu.")),
                new Tip(L.t("No Christmas fight left?", "Plus de combat de Noël ?"), L.t("No alert until your next fight.",
                        "Pas d'alerte jusqu'à ton prochain combat.")),
                new Tip(L.t("Fight alert", "Alerte de combat"), L.t("Automations tab: turn it on or off.",
                        "Onglet Automatismes : active ou désactive."))));
        list.add(new Feature("2.0", "minecraft:spyglass", L.t("Move in photo mode", "Bouger en mode photo"),
                L.t("Move it (C) keeps the camera still while you walk, attack or play an animation. The photo key brings the camera back.",
                        "Le bouger (C) garde la caméra en place pendant que tu marches, attaques ou joues une animation. La touche photo rend la caméra."),
                null, null));
        list.add(new Feature("2.0", "minecraft:ender_eye", L.t("Turn your head in free view", "Tourner la tête en vue libre"),
                L.t("Hold the zoom key and move the mouse: only the head turns, on your screen. The wheel alone still zooms.",
                        "Maintiens la touche de zoom et bouge la souris : seule la tête tourne, sur ton écran. La molette seule zoome toujours."),
                null, null));
        list.add(new Feature("2.0", "minecraft:gold_ingot", L.t("New sell menu", "Nouveau menu de vente"),
                L.t("It now looks like the server market: cards, search, sorting, and items picked from your inventory.",
                        "Il ressemble maintenant au marché du serveur : cartes, recherche, tri, et objets choisis dans ton inventaire."),
                L.t("Selling", "La vente"), null,
                new Tip(L.t("Auto menus > Sell > Add an item", "Menus auto > Vente > Ajouter un objet"),
                        L.t("Click an item, choose the lot size, type the price.",
                                "Clique un objet, choisis la taille du lot, écris le prix.")),
                new Tip(L.t("- and + on a card", "- et + sur une carte"),
                        L.t("How many lots to sell. Hold Shift for none or all.",
                                "Le nombre de lots à vendre. Avec Maj : aucun ou tous.")),
                new Tip(L.t("Click a card", "Clique une carte"),
                        L.t("Change its price, compare the description or forget it.",
                                "Change son prix, compare la description ou oublie l'objet."))));
        list.add(new Feature("2.0", "minecraft:gold_block", L.t("Auto sell from the auction house", "Vente auto depuis l'AH"),
                L.t("The Auto sell button at the top left of /ah opens the sell menu.",
                        "Le bouton Vente auto, en haut à gauche de /ah, ouvre le menu de vente."),
                L.t("Selling", "La vente"), new Choice(() -> s.marketButton, v -> s.marketButton = v),
                new Tip(L.t("Auto sell button in /ah", "Bouton Vente auto dans /ah"),
                        L.t("Opens the sell menu. Back returns to the auction house.",
                                "Ouvre le menu de vente. Retour ramène à l'hôtel des ventes."))));
        list.add(new Feature("2.0", "minecraft:writable_book", L.t("Chat filter", "Filtre du chat"),
                L.t("Replaces swear words and insults with asterisks (*) in the chat. English, Spanish, Portuguese, French.",
                        "Remplace les grossièretés et les insultes du chat par des astérisques (*). Anglais, espagnol, portugais, français."),
                "Chat", new Choice(() -> s.chatFilter, v -> s.chatFilter = v,
                L.t("Swear words become *****", "Les grossièretés deviennent *****"),
                L.t("The chat is left as it is", "Le chat reste tel quel"), SetupArt::chat),
                new Tip(L.t("Chat filter", "Filtre du chat"), L.t("Chat tab: swear words become asterisks.",
                        "Onglet Chat : les grossièretés deviennent des astérisques."))));
        list.add(new Feature("2.0", "minecraft:player_head", L.t("Ignored players", "Joueurs ignorés"),
                L.t("Their messages no longer appear. Use the Chat tab or type /ignore NAME, and add a note to remember why.",
                        "Leurs messages n'apparaissent plus. Passe par l'onglet Chat ou tape /ignore PSEUDO, et ajoute une note pour te souvenir de la raison."),
                "Chat", new Choice(() -> s.ignoreOn, v -> s.ignoreOn = v),
                new Tip(L.t("/ignore NAME", "/ignore PSEUDO"), L.t("Hides all the messages of this player.",
                        "Cache tous les messages de ce joueur.")),
                new Tip(L.t("Chat tab > Ignored list", "Onglet Chat > Liste des ignorés"), L.t("Pick a player, write a note, unblock.",
                        "Choisis un joueur, écris une note, débloque."))));
        list.add(new Feature("2.0", "minecraft:nether_star", L.t("Menu from the wheel", "Le menu depuis la roue"),
                L.t("/zmputils opens the mod menu, from the chat or a wheel. A shortcut was added to your wheel if it had room.",
                        "/zmputils ouvre le menu du mod, depuis le chat ou une roue. Un raccourci a été ajouté à ta roue s'il y avait de la place."),
                null, null));
        String clean = L.t("Cleaner screen", "Écran épuré");
        list.add(new Feature("2.0", "minecraft:paper", L.t("Hide the chat warning", "Masquer l'alerte du chat"),
                L.t("No more Chat messages can't be verified banner when you join.",
                        "Plus de banderole Chat messages can't be verified à ton arrivée."),
                clean, new Choice(() -> s.hideChatWarning, v -> s.hideChatWarning = v),
                new Tip(L.t("Chat tab > Chat warning banner", "Onglet Chat > Banderole du chat"),
                        L.t("Hidden by default. You can bring it back.", "Masquée par défaut. Tu peux la remettre."))));
        list.add(new Feature("2.0", "minecraft:map", L.t("Hide the quests", "Masquer les missions"),
                L.t("Removes Story Quest and Side Quest from the right of the screen.",
                        "Enlève Story Quest et Side Quest de la droite de l'écran."),
                clean, new Choice(() -> s.hideStoryQuest && s.hideSideQuest, v -> s.hideStoryQuest = s.hideSideQuest = v),
                new Tip("Story Quest / Side Quest", L.t("Interface tab: hide one or both.",
                        "Onglet Interface : masque l'une ou les deux."))));
        list.add(new Feature("2.0", "minecraft:book", L.t("Hide the Press O reminder", "Masquer le rappel Press O"),
                L.t("Press O to check your missions never comes back. The book stays.",
                        "Press O to check your missions ne revient plus jamais. Le livre reste."),
                clean, new Choice(() -> s.hideMissionsHint, v -> s.hideMissionsHint = v),
                new Tip(L.t("Press O reminder", "Rappel Press O"), L.t("Interface tab: hide it for good.",
                        "Onglet Interface : masque-le pour de bon."))));
        list.add(new Feature("2.0", "minecraft:knowledge_book", L.t("Hide the missions book", "Masquer le livre des missions"),
                L.t("Removes the book and its key (O) from the bottom right of the screen. The key still opens your missions.",
                        "Enlève le livre et sa touche (O) en bas à droite de l'écran. La touche ouvre toujours tes missions."),
                clean, new Choice(() -> s.hideMissionsBook, v -> s.hideMissionsBook = v,
                L.t("No more book, the O key still works", "Plus de livre, la touche O marche toujours"),
                L.t("The book stays at the bottom right", "Le livre reste en bas à droite"), SetupArt::book),
                new Tip(L.t("Missions book", "Livre des missions"), L.t("Interface tab: hide the book and its key (O).",
                        "Onglet Interface : masque le livre et sa touche (O)."))));
        // La 1.3, d'après l'annonce de l'auteur. Pas de trace écrite des versions d'avant.
        list.add(new Feature("1.3", "minecraft:ender_chest", L.t("Back to vaults", "Retour aux vaults"),
                L.t("Escape in a vault goes back to the vault menu.", "Échap dans un vault revient au menu des vaults."),
                null, new Choice(() -> s.vaultBack, v -> s.vaultBack = v)));
        list.add(new Feature("1.3", "minecraft:clock", L.t("Time rift loading screen", "Écran de chargement des timerifts"),
                L.t("A game loading screen replaces the black screen during the trip back to the time rifts.",
                        "Un écran de chargement du jeu remplace l'écran noir pendant le retour aux timerifts."),
                null, new Choice(() -> s.riftBlack, v -> s.riftBlack = v)));
        list.add(new Feature("1.3", "minecraft:compass", L.t("More wheels", "Plus de roues"),
                L.t("Up to 8 wheels at the time: + adds one, - deletes it, right click shows the next one.",
                        "Jusqu'à 8 roues à l'époque : + en ajoute une, - la supprime, le clic droit montre la suivante."), null, null));
        list.add(new Feature("1.3", "minecraft:spyglass", L.t("Photo mode", "Mode photo"),
                L.t("Hides the interface and frees the camera for your screenshots. F6 by default.",
                        "Cache l'interface et libère la caméra pour tes captures. F6 par défaut."), null, null));
        list.add(new Feature("1.3", "minecraft:gold_ingot", L.t("Sell in a row", "Vente en série"),
                L.t("Sells a whole inventory of keys at the auction house, one lot after the other.",
                        "Vend tout un inventaire de clés à l'hôtel des ventes, un lot après l'autre."), null, null));
        list.add(new Feature("1.3", "minecraft:nether_star", L.t("Setup guide", "Guide de configuration"),
                L.t("An animated guide at the first launch, to choose your options.",
                        "Un guide animé au premier lancement, pour choisir tes options."), null, null));
        list.add(new Feature("1.3", "minecraft:writable_book", L.t("Spanish and Portuguese", "Espagnol et portugais"),
                L.t("The mod speaks two more languages.", "Le mod parle deux langues de plus."), null, null));
        return list;
    }

    /** Style des roues, aussi dans la première configuration. */
    static Cycle wheelStyle() {
        Settings s = Settings.get();
        return new Cycle(() -> WheelSkin.name(s.wheelStyle), () -> s.wheelStyle = (s.wheelStyle + 1) % WheelSkin.COUNT);
    }

    /** Fonctions avec un choix dessiné, pour la configuration du premier lancement. */
    static List<Feature> choices() {
        List<Feature> list = all();
        list.removeIf(f -> f.choice() == null || f.choice().picture() == null);
        return list;
    }

    /** Astuces du tutoriel, regroupées par page. */
    static Map<String, List<Feature>> pages() {
        Map<String, List<Feature>> pages = new LinkedHashMap<>();
        for (Feature f : all()) {
            if (f.page() != null && f.tips().length > 0) pages.computeIfAbsent(f.page(), k -> new ArrayList<>()).add(f);
        }
        return pages;
    }

    /** Nouveautés arrivées après la version "seen", jusqu'à "upTo" compris. */
    static List<Feature> news(String seen, String upTo) {
        List<Feature> list = all();
        list.removeIf(f -> !NewsLogic.isNew(f.since(), seen, upTo));
        return list;
    }

    /** Version la plus récente de la liste, même si elle n'est pas encore sortie. */
    static String newest() {
        String newest = NewsLogic.FIRST;
        for (Feature f : all()) if (NewsLogic.compare(f.since(), newest) > 0) newest = f.since();
        return newest;
    }

    /** Toutes les nouveautés jusqu'à "upTo" compris, de la version la plus récente à la plus ancienne. */
    static List<Feature> history(String upTo) {
        List<Feature> list = news("0", upTo);
        list.sort((a, b) -> NewsLogic.compare(b.since(), a.since()));
        return list;
    }

    /** Comme current(), sauf pour la 2.3.7 : des joueurs ont déjà vu les nouveautés de son essai, sous le même numéro. */
    static String edition() {
        return current().equals("2.3.7") ? "2.3.7 final" : current();
    }

    static void markSeen() {
        Settings.get().seenVersion = current();
        Settings.get().seenNews = edition();
    }

    private static String current;

    /** Version installée du mod. */
    static String current() {
        if (current == null) {
            String found = ModList.get().getModContainerById(ZenkaiSMPUtilities.ID)
                    .map(mod -> mod.getModInfo().getVersion().toString()).orElse("");
            current = NewsLogic.valid(found) ? found : NewsLogic.FIRST;
        }
        return current;
    }
}

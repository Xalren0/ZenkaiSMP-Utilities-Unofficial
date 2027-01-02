package fr.zenkaismputilities.menu;

import fr.zenkaismputilities.core.L;
import java.util.ArrayList;
import java.util.List;

/**
 * Texts of the news panel, short like those of the server. Marks: *white*, _yellow_, ^orange^, ~pink~; parentheses turn dark grey by
 * themselves.
 */
public final class NewsNotes {
    private NewsNotes() {}

    public record Section(String version, String title, List<String> lines) {}

    /** Sections of the given versions, the most recent first. A version without a handwritten text comes from Features. */
    static List<Section> of(List<Features.Feature> features) {
        List<Section> all = new ArrayList<>();
        List<String> lines = null;
        String version = null;
        for (Features.Feature f : features) {
            if (!f.since().equals(version)) {
                version = f.since();
                lines = null;
                if (version.equals("3.1")) board(all, version);
                else if (version.equals("3.0")) looks(all, version);
                else if (version.equals("2.7")) fights(all, version);
                else if (version.equals("2.6")) repairs(all, version);
                else if (version.equals("2.5")) newest(all, version);
                else if (version.equals("2.4.2")) {
                    latest(all, version);
                    all.add(new Section(version, L.t("Fixes"), List.of(dungeonCommands(), farmWindow(), riftWalk(), tabHistory())));
                }
                else if (version.equals("2.4.1")) wardrobe(all, version);
                else if (version.equals("2.3.8")) skins(all);
                else if (version.equals("2.3.7")) last(all);
                else all.add(new Section(version, L.t("Version %s").formatted(version), lines = new ArrayList<>()));
            }
            if (lines != null) lines.add(L.t("*%s*: %s").formatted(f.title(), NewsLogic.first(f.text())));
        }
        return all;
    }

    /**
     * Everything that arrived since the 2.4 of CurseForge, sorted by topic. Same list as the curseforge/CHANGELOG-2.4.1.md, 2.4.2, 2.5,
     * 2.6, 2.7 and 3.0.
     */
    public static List<Section> sinceCurse() {
        String v = "3.0";
        List<Section> all = new ArrayList<>();
        all.add(new Section(v, L.t("The big update"), List.of(
                L.t("A *wardrobe*, ^skins presets^, a *fast spell wheel*, _HD armors_ and many ~fixes~."))));
        looks(all, v);
        fights(all, v);
        repairs(all, v);
        newest(all, v);
        latest(all, v);
        wardrobe(all, v);
        all.add(new Section(v, L.t("Armors and outfits"), List.of(
                armors(), champa(), mask())));
        spells(all, v);
        all.add(new Section(v, L.t("Fights"), List.of(
                L.t("*Lock-on*: one press locks _and stays locked_. A longer press unlocks."),
                azerty(), mental())));
        all.add(new Section(v, L.t("Quests, dungeons, time rifts"), List.of(
                sagas(), party(),
                L.t("*Time rift open*: a window takes you there in _one click_."),
                tickets(),
                L.t("*Private dungeons*: write the password only once. (Menu > Adventure > Dungeons)"))));
        all.add(new Section(v, L.t("Comfort"), List.of(
                drop(),
                L.t("*Mouse wheel*: it changes the page in the server menus, _/farms_ and the dialogues."),
                alert(),
                L.t("*Wheels*: choose by letting go of the key, or with a _click_. (Menu > Settings > Shortcut wheel)"),
                L.t("*Flight trails*: see them less, or not at all. (Menu > View & screen > Auras)"),
                keybinds())));
        all.add(new Section(v, L.t("Fixes"), List.of(
                L.t("With *shaders*: ~auras~, _/profile_ effects, boss energy balls and galaxy planets look right."),
                walls(), panels(), capes(), stuck(),
                L.t("*Farm*: Alt+Tab no longer stops the auto click, even with the wheel on Alt."),
                dungeonCommands(), farmWindow(), riftWalk(), tabHistory(),
                L.t("*Automatic blocks* also work with a reserved first slot."),
                L.t("*Borderless*: the window goes back to its place by itself."),
                crash())));
        return all;
    }

    private static void wardrobe(List<Section> all, String v) {
        all.add(new Section(v, L.t("Wardrobe"), List.of(
                L.t("Try *every armor*, _halo_, _cape_, _aura_ and */skins* of the server on your character. (Menu > My style > Wardrobe)"),
                L.t("The outfits of _/dungeonshop_ and _/gemshop_ have their own filter, with their *price*. (Open each shop once)"),
                L.t("^Move with it^: photo mode (F6) keeps the outfit on while you walk. Only you see it."))));
        all.add(new Section(v, L.t("Skins presets"), List.of(
                L.t("Save */skins*, _halo_, _cape_ and _aura_ together, and change them all in ^one click^."),
                L.t("Even faster: a *key*, the *wheel*, or _/zmpupreset_ and the name."))));
    }

    private static void board(List<Section> all, String v) {
        all.add(new Section(v, L.t("New"), List.of(
                L.t("*Emotes*: wave, sit, dance, ^39 of them^, and the players who have the 3.1 _see yours live_. (On your wheel, or /zmpuemote)"),
                L.t("*Tattoos and beard*: ^48 tattoos and scars^, beards and moustaches, in the _place, size and color_ you want. Height, width and shoulders too. Players who have the 3.1 see them. (Menu > My style, or /zmpubody)"),
                L.t("*Photo mode*: stop time, choose ^the hour and the weather^, and strike _the pose of an attack_."),
                L.t("*Fluid or Pretty*: ^more FPS^ or a _prettier game_ in one click, as your PC allows. One button puts your settings back. (Menu > View & screen, or /zmpuquality)"),
                L.t("*First wheel*: ^new shortcuts^ for everyone. Yours is now the _second one_, and a button of the wheel editor puts your old wheels back."),
                L.t("*Auto menus*: the ^ON / OFF switches^ can be _clicked_ right there. (/zmpuauto)"),
                L.t("*Dashboard*: what _comes next_, what you ^earn per hour^, and your last 7 days. (Menu > Adventure > Dashboard, or /zmpudash)"),
                L.t("*Usual prices*: hover an item to see what it _really sells for_. The mod learns from the market you see."),
                L.t("*Bargains*: a listing far below its usual price gets a ^green mark^ in the chat."),
                L.t("*Guide*: new here? _Say what you want to do_. Tips, some shared by players on Discord, all the useful commands, and the ^rules of the server^. (Golden button of the menu, /zmputips, /help or /rules)"),
                L.t("*Sleep mode*: farm behind another window with your ^PC free^, and see the _orbs you gained_. (Button at the bottom right of the menu, Escape to stop)"),
                L.t("*Stats to the max*: in the character menu, hold ^Shift^ and click the ~red +~ of a stat. It goes up _as far as your TP allow_."),
                L.t("*Glowstone and quartz*: now in the ^Blocks tab^ of the workshop, _when you choose them_."),
                L.t("*Form appearance*: ^Ultimate^ is in the list. The hair of Super Saiyan 2, and _nothing else_ changes."),
                L.t("*The chat of last time*: close the game, and your messages are ^still there^ when you come back. Only on your PC. (Menu > Chat > History and time)"),
                L.t("*Enough Senzu Beans?* A window asks before a time rift or the Money Tournament when you have ^fewer than 16^. You choose the number. (Menu > Adventure > Time rifts)"),
                L.t("*TIME TO EAT A SENZUWARMA!* Every ^two hours^ in a row, a reminder to stretch and drink some water. (Menu > Settings)"),
                L.t("*First person sound*: in F5, you hear everything ^as loud as in first person^. Off by default. (Menu > View & screen)"),
                L.t("*See-through menus*: you _see the game_ behind them, and you choose ^how much^. (Menu > My style > Themes)"),
                L.t("*Auto vault*: an item can have ^its own vault^, and it starts from _one item_ or from ^real full stacks^, as you choose."),
                L.t("*Form presets*: the Ki can go down to ^0%^."))));
        all.add(new Section(v, L.t("Fixes"), List.of(
                L.t("*Blocks by themselves*: with a full inventory, the loot of a planet no longer ~falls into space~."),
                L.t("*Hakaishin*: your ^arm^ shows again in _first person_."),
                L.t("*New PC*: presets, chests, recipes and planets ^follow your Minecraft folder^."))));
    }

    private static void looks(List<Section> all, String v) {
        all.add(new Section(v, L.t("New"), List.of(
                L.t("*New menu*: ^seven Dragon Balls^, one per theme, and each feature with _all its settings on one page_."),
                L.t("*Auto menus*: selling, workshop, chests, vaults, ^all in one place^. On the home page, on your wheel, or with _/zmpuauto_."),
                L.t("*Senzuwarma*: your Senzu Bean becomes a ^shawarma^. Five to choose from, and the others _see yours_. (Menu > My style > Senzuwarma)"),
                L.t("*HD wardrobe*: armors, capes, hats, accessories and weapons of the server, _all redrawn_."),
                L.t("*Doom hood down*: it rests on your back, with or without the ^mask^. (Menu > My style > Doctor Doom capes)"),
                L.t("*Male Majins*: they can wear _hair_ too. Players who have the 3.0 see it."),
                L.t("*Form appearance*: the strength of one form, the ^body of another^. The aura stays the _real one_. (Menu > Combat > Form presets)"),
                L.t("*Your aura choices*: red skin, Kaioken aura, dust and stones, the others now see you ^as you chose^."),
                L.t("*New versions*: one line in the chat when an update is out. (Menu > Settings > News and help)"),
                L.t("*Profiles*: ^Simple, Combat or Complete^, in one click. (Menu > Settings > Profile)"),
                L.t("*Report a bug*: a text ready to paste on Discord. (Menu > Settings > Report a bug)"))));
        all.add(new Section(v, L.t("Fixes"), List.of(
                L.t("*Combat camera*: no more ~quick zooms~ near the ground, nor when you _hit while running_."),
                L.t("*King Vegeta*: his cape no longer ~flickers~."),
                L.t("*Time rift return*: going _home_ after a victory no longer ~sends you back~ to the rifts."))));
    }

    private static void fights(List<Section> all, String v) {
        all.add(new Section(v, L.t("New"), List.of(
                L.t("*Smooth fights*: nothing _shakes your view_ any more."),
                L.t("*Lock-on*: it comes back _by itself_ after a transformation, then goes to the ^next enemy^."),
                L.t("*Stable flight*: you no longer ^lose height^, handy for _building_. In combat, search or both, with a key to pause it. (Menu > Combat > Stable flight)"),
                L.t("*Auction house*: a window asks ^Are you sure?^ before a purchase of _100M_ or more. Change the amount at the top of /ah."),
                L.t("*Hidden body parts*: forearm, arm, lower leg or leg, ^nothing is drawn there^, not even the armor. Players with the mod see it. (Menu > My style > Hidden body parts)"),
                L.t("*Aura dust*: hide the _cloud of dust_ at the feet of your aura. Off by default. (Menu > View & screen > Auras)"),
                L.t("*Kaioken*: hide the ^red skin^, the _aura_, or both. Off by default. (Menu > View & screen > Auras)"),
                L.t("*Dragon Balls*: position, ^arrow^, delay and _one click_ to get close. (/zmpuplanets)"),
                L.t("*Chests*: a _Sort_ button, and one to empty a ^vault^ into them."),
                L.t("*Auto vault*: chosen items go into your vaults _by themselves_, in the background. Off by default. (Menu > Items & money > Vaults)"),
                L.t("*Names, tags, titles*: hide each of them above _every player_. (Menu > View & screen > Names, tags and titles)"),
                L.t("*Character menu*: all your ~cosmetics~ on it, and a button to turn the _Zenkai card_ off."))));
        all.add(new Section(v, L.t("Fixes"), List.of(
                L.t("*Follow teleport*: spamming right click for a skill _no longer triggers it_."),
                L.t("*Weapon skins*: on the back for _every weapon_, and in the ^presets^."),
                L.t("*Outfits*: other players of the mod see your changes _much sooner_."),
                L.t("*Presets*: a form or an outfit that shows for the ~first time~ no longer ^freezes the picture^."),
                L.t("*Small PCs*: saves and heavy work run on ^other cores^, for _fewer freezes_."),
                L.t("*Flying Nimbus*: you no longer ~fall off~ it by yourself."),
                L.t("*Divine, ritual and Blue auras*: no more ~straight cuts~ in the light when players stand _side by side_."),
                L.t("*2D auras*: their tips no longer turn ~gray~, above all the red of the *Kaioken*."),
                L.t("*Angels*: a crowd of them with their aura is much ^lighter^ to draw, with _the same picture_."),
                L.t("*3D auras*: ^lighter^, with _exactly the same picture_."),
                L.t("*Mahoraga wheels*: a shader _no longer washes them out_."),
                L.t("*Farm*: the ^autoclick^ keeps going _in every menu_ and while you write."),
                L.t("*Emote bar*: the ^mouse wheel^ reaches _all of them_."),
                L.t("*Your own name*: once hidden, it _stays hidden_."))));
    }

    private static void repairs(List<Section> all, String v) {
        all.add(new Section(v, L.t("Forms"), List.of(
                L.t("*Form presets*: form, Kaioken, Ki and outfit change ^together^, in one click or _one key_. Menu > Combat > Form presets."))));
        all.add(new Section(v, L.t("Menu and glow"), List.of(
                L.t("*Menu*: the icons no longer sit ~on top of each other~ on some screens and GUI scales."),
                L.t("*Your order*: drag an icon of the menu ^where you want^, even in another category. The cards of Auto menus move too."),
                L.t("*Glow*: the ~streaks of light~ on outfits seen from the back or the front."),
                L.t("*Angel aura*: capes are part of the outline, and weapon and wing ~particles~ no longer get a halo."))));
        all.add(new Section(v, L.t("Wardrobe"), List.of(
                L.t("Choose the look of the *head*, *chest*, *leggings* and *boots* ^one by one^, over the armor you wear. Players with the mod see it."),
                L.t("A piece unlocks after ^3 minutes^ worn or stored in your vaults, or at once when bought in _/ah_ or _/gemshop_."))));
        all.add(new Section(v, L.t("Ki blast"), List.of(
                L.t("A *senzu* in your left hand: a ^right click^ fires a ki blast. Turn it on in _Menu > Combat > Ki blast on right click_."),
                L.t("*Alt + right click* works again when the ~wheel~ is on Alt: press both together."))));
        all.add(new Section(v, "Distant Horizons", List.of(
                L.t("*Version 3.5.0*: it no longer fills the game log with ~errors~ with the camera of the mod or a *shader*."))));
        all.add(new Section(v, L.t("HD skins"), List.of(
                L.t("*Weapon on your back*: it now shows its ^skin^, not the base sword."),
                L.t("*Dark King Crown* and *Thunder Kanabo* in _HD_, in the style of the original, with finer lightning. (Menu > My style > HD skins)"))));
    }

    private static void newest(List<Section> all, String v) {
        all.add(new Section(v, L.t("Time rifts"), List.of(
                L.t("From _/exit_ until you arrive, you ^stay still^ under a loading screen that _fades in and out_. The teleport is no longer cancelled."))));
        all.add(new Section(v, L.t("Night vision"), List.of(
                L.t("*/nv* comes back by itself when a teleport removes it. (Menu > Adventure > Keep /nv after a teleport, off by default)"))));
        all.add(new Section(v, L.t("Glow and outfits"), List.of(
                L.t("Weapons with *effects* no longer make a ~big square~: the glow follows the blade."),
                L.t("The glow no longer jumps on *collars*, *belts* and *bracelets* when players move."),
                L.t("*Champa* and *Beerus*: no more ~bar across the chest~ on big bodies."))));
        all.add(new Section(v, L.t("Also fixed"), List.of(
                L.t("*Distant Horizons 3.5.0*: the far terrain shows again, with or without *shaders*."),
                L.t("*Keycraft* makes all the keys you asked for, not only the ~first one~."),
                L.t("*Item in hand*: you can hide the total and keep the refill. (Menu > Items & money > Refill my hand)"))));
    }

    private static void latest(List<Section> all, String v) {
        all.add(new Section(v, L.t("Spell presets"), List.of(
                L.t("Save your *8 spells* and equip them all again in ^one click^. (Menu > Combat > Spell presets)"),
                L.t("Also with a *key*, the *wheel*, or _/zmpuspells_ and the name."))));
        all.add(new Section(v, L.t("Favorite items"), List.of(
                L.t("Choose the items you can *no longer drop*, even with Ctrl or outside the menu. (Menu > Items & money > Favorite items)"))));
        all.add(new Section(v, L.t("Outfits"), List.of(
                L.t("The *kimonos*, *samurai armors* and *Halloween Candlelight* of _/skins_ are now ^in HD^. (Menu > My style > HD skins)"),
                L.t("More details on *Fused Zamasu*."),
                L.t("Belts, sides and legs of the outfits ~match better~ when you walk."))));
        all.add(new Section(v, "Keycraft", List.of(
                L.t("The _/keyforge_ keys are made *by themselves* with your ^nearby chests^. (/zmpukeys)"),
                L.t("It can also sell them *one by one* in _/ah_, at your price. (Off by default)"))));
    }

    private static String dungeonCommands() {
        return L.t("*Dungeons*: the mod no longer sends a command when you enter.");
    }

    private static String farmWindow() {
        return L.t("*Farm*: the Money Tournament window waits for the end of your auto click.");
    }

    private static String riftWalk() {
        return L.t("*Time rifts*: if you move, the return waits until you stand still.");
    }

    private static String tabHistory() {
        return L.t("*Chat tabs*: private messages, clan and your name stay longer in the history.");
    }

    private static void skins(List<Section> all) {
        String v = "2.3.8";
        all.add(new Section(v, L.t("Skins update"), List.of(
                armors(),
                champa(),
                mask())));
        all.add(new Section(v, L.t("Fixes"), List.of(
                capes(),
                L.t("The *mouse wheel* also changes the page in _/farms_, the dialogues and the lessons."),
                crash())));
    }

    private static void last(List<Section> all) {
        String v = "2.3.7";
        all.add(new Section(v, L.t("Fast spell update"), List.of(
                L.t("The *fast spell wheel* is here, with ^auto drop^, *pages with the mouse wheel* and many ~fixes~."))));
        spells(all, v);
        all.add(new Section(v, L.t("Auto drop"), List.of(
                drop(),
                L.t("An item that is _renamed_ or _enchanted_ stays with you."))));
        all.add(new Section(v, L.t("Less waiting"), List.of(
                L.t("*Server menus*: the mouse wheel changes the page."),
                sagas(),
                mental(),
                party(),
                tickets())));
        all.add(new Section(v, L.t("Keys and chat"), List.of(
                keybinds(),
                azerty(),
                alert())));
        all.add(new Section(v, L.t("Fixes"), List.of(
                walls(),
                panels(),
                L.t("No more *unwanted party invitations*, or dungeons joined by mistake."),
                L.t("No automatic command right after a *teleport* or a *lobby change*."),
                stuck())));
    }

    private static String armors() {
        return L.t("*41 armors* of the server, and *Beerus*, are now in ^HD^. (Menu > My style > HD skins)");
    }

    private static String champa() {
        return L.t("*Champa* instead of Beerus, when you wear his armor.");
    }

    private static String mask() {
        return L.t("*Doom capes*: you can hide the mask and keep the hood.");
    }

    private static String capes() {
        return L.t("~Capes~ no longer go through the *Gambler's Coat*.");
    }

    private static String crash() {
        return L.t("The game no longer *closes* when one function of the mod meets an error.");
    }

    private static String drop() {
        return L.t("Choose the items you never keep: they are *thrown away by themselves*. (Off by default, Menu > Items & money > Auto drop)");
    }

    private static String sagas() {
        return L.t("*Sagas*: one _ON / OFF_ button in the quest menu, and each quest starts by itself.");
    }

    private static String mental() {
        return L.t("*Mental training*: an alert when it is ready. It can also start again by itself. (Off by default)");
    }

    private static String party() {
        return L.t("*DMZ party*: your teammates are invited back after a lobby change.");
    }

    private static String tickets() {
        return L.t("*Time rift tickets*: nothing is spent until you click _Yes_.");
    }

    private static String keybinds() {
        return L.t("*Keybinds*: every key of the mod is in one place. (Menu > Settings > Keybinds)");
    }

    private static String azerty() {
        return L.t("*AZERTY*: the letters shown in fights match your keyboard.");
    }

    private static String alert() {
        return L.t("*Chat alert*: a sound when someone writes your name. (Off by default)");
    }

    private static String walls() {
        return L.t("~Skills~ stop at the walls: *Neo Tri-Beam*, *Double Kienzan* and all the others.");
    }

    private static String panels() {
        return L.t("~Auras~ are no longer cut out behind text panels.");
    }

    private static String stuck() {
        return L.t("*Time rifts*: you are no longer stuck after the teleport.");
    }

    private static void spells(List<Section> all, String v) {
        all.add(new Section(v, L.t("Fast spell wheel"), List.of(
                L.t("Hold _MB4_, the first side button, and flick towards a spell: *it is cast*. (You can change the key)"),
                L.t("^Release mode^: point at a spell, then *walk and aim freely*. Let go to cast."),
                L.t("*Size*, *three styles* and a color for each spell. (Menu > Combat > Fast spell)"))));
    }
}

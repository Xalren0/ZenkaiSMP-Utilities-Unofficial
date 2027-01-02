package fr.zenkaismputilities.tips;

import com.mojang.brigadier.tree.RootCommandNode;
import fr.zenkaismputilities.core.L;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraftforge.client.ClientCommandHandler;

/** The useful commands, in plain words. The server has no /help: this page takes its place. */
final class ServerCommands {
    private ServerCommands() {}

    /** use: what is written after the slash, with its blanks between < >. ready: a click sends it; otherwise it goes into the chat. */
    record Line(String group, String use, String text, boolean ready) {
        String name() {
            return use.split(" ")[0];
        }

        /** What goes into the chat: the command up to its first blank. */
        String draft() {
            int blank = use.indexOf('<');
            return "/" + (blank < 0 ? use : use.substring(0, blank));
        }
    }

    /** A click only opens a page: what teleports, pays or starts something is left to the player. */
    private static Line page(String group, String use, String text) {
        return new Line(group, use, text, true);
    }

    private static Line write(String group, String use, String text) {
        return new Line(group, use, text, false);
    }

    /** Does the server know it? It gives the list of its commands on arrival. In a solo world, everything is shown. */
    static boolean exists(String command) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.hasSingleplayerServer()) return true;
        String name = command.split(" ")[0];
        RootCommandNode<?> root = player.connection.getCommands().getRoot();
        return root.getChildren().isEmpty() || root.getChild(name) != null || ClientCommandHandler.getDispatcher().getRoot().getChild(name) != null;
    }

    static List<Line> all() {
        List<Line> all = new ArrayList<>();
        String go = L.t("Travel");
        all.add(page(go, "warps", L.t("The list of places you can go to.")));
        all.add(write(go, "warp <place>", L.t("Takes you to a place of that list.")));
        all.add(write(go, "spawn", L.t("Back to the spawn.")));
        all.add(write(go, "sethome <name>", L.t("Saves the spot where you stand.")));
        all.add(write(go, "home <name>", L.t("Takes you back to a saved spot.")));
        all.add(page(go, "homes", L.t("The list of your saved spots.")));
        all.add(write(go, "rtp", L.t("Somewhere random in the Overworld, to settle down.")));
        all.add(write(go, "tpa <player>", L.t("Asks a player to let you come to them.")));
        String money = L.t("Money and items");
        all.add(page(money, "market", L.t("What the other players sell.")));
        all.add(write(money, "market sell <price>", L.t("Sells the item in your hand.")));
        all.add(page(money, "market stash", L.t("What you bought, and what did not sell.")));
        all.add(page(money, "shop", L.t("Crate keys, skins, claim blocks and outfits, for gems.")));
        all.add(page(money, "kits", L.t("Free items, again after a delay.")));
        all.add(page(money, "daily", L.t("The free reward of the day.")));
        all.add(page(money, "vault", L.t("Your own chests, from anywhere.")));
        all.add(write(money, "pay <player> <amount>", L.t("Gives money to a player.")));
        all.add(page(money, "baltop", L.t("The richest players.")));
        String grow = L.t("Your character");
        all.add(page(grow, "farm", L.t("The farms, to collect TP orbs.")));
        all.add(write(grow, "limitbreak", L.t("Goes past the limit of your stats. It asks for money and materials.")));
        all.add(page(grow, "masters", L.t("The techniques of the Masters.")));
        all.add(page(grow, "divinetraining", L.t("The training of the day for divine forms.")));
        all.add(page(grow, "trophies", L.t("Your trophies, and their rewards to claim.")));
        all.add(page(grow, "dragonballs", L.t("The Dragon Balls that are in the world.")));
        all.add(page(grow, "skins", L.t("The skins you own.")));
        all.add(page(grow, "profile", L.t("Your page, seen by the other players.")));
        all.add(page(grow, "leaderboards", L.t("The best players of the server.")));
        all.add(page(grow, "playtime", L.t("How long you have played.")));
        String fight = L.t("Fights");
        all.add(page(fight, "dungeon", L.t("The dungeons, and those you can join.")));
        all.add(write(fight, "exit", L.t("Leaves a dungeon or a time rift.")));
        all.add(page(fight, "bosses", L.t("The bosses, and what summons them.")));
        all.add(write(fight, "challenge <player>", L.t("Asks a player for a duel.")));
        String others = L.t("With the others");
        all.add(write(others, "msg <player> <message>", L.t("A private message.")));
        all.add(page(others, "clan", L.t("Your clan, or how to join one.")));
        all.add(write(others, "dmzparty invite <player>", L.t("Invites a player to your party.")));
        all.add(page(others, "update", L.t("What is new on the server.")));
        all.add(page(others, "help", L.t("This list. It comes from the mod.")));
        if (Rules.known()) all.add(page(others, "rules", L.t("The rules of the server. This page comes from the mod.")));
        String mod = L.t("With this mod");
        all.add(page(mod, "zmputils", L.t("The menu of the mod.")));
        all.add(page(mod, "zmpudash", L.t("What is ready now, and what you earn.")));
        all.add(page(mod, "zmpuauto", L.t("Sell, smelt, craft, tidy up: all the automatic menus.")));
        all.add(page(mod, "zmpuplanets", L.t("Destroyed planets and Dragon Balls.")));
        all.add(page(mod, "zmpuskins", L.t("Try every armor and cosmetic.")));
        all.add(write(mod, "zmpuoff", L.t("Stops the automatic trips at once.")));
        all.removeIf(line -> !exists(line.use()));
        return all;
    }
}

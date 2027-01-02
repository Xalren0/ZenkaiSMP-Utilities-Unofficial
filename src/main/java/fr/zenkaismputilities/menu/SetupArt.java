package fr.zenkaismputilities.menu;

import fr.zenkaismputilities.ModKeys;
import fr.zenkaismputilities.chat.Emotes;
import fr.zenkaismputilities.combat.FightAlert;
import fr.zenkaismputilities.combat.FightLogic;
import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.hud.HudAlpha;
import fr.zenkaismputilities.hud.MasteryBar;
import fr.zenkaismputilities.spell.Spell;
import fr.zenkaismputilities.spell.SpellView;
import fr.zenkaismputilities.ui.Theme;
import fr.zenkaismputilities.ui.Ui;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import static fr.zenkaismputilities.ui.Sketch.*;

/** One animated drawing per option: it shows what the current setting does. 296 x 110 area from (x, y). */
public final class SetupArt {
    private SetupArt() {}

    /** He walks, then takes a hit: without the option, the picture jumps at each step and tilts on the hit. */
    static void steady(GuiGraphics g, int x, int y, double t, double since) {
        boolean on = Settings.get().camera.steadyCamera;
        double cycle = since % 4.0;
        boolean hit = cycle > 3.0 && cycle < 3.4;
        int jumpX = on ? 0 : hit ? (int) (Math.sin(since * 60) * 6) : (int) Math.round(Math.sin(since * 5) * 3);
        int jumpY = on ? 0 : hit ? 3 : (int) Math.round(Math.abs(Math.sin(since * 5)) * -5);
        int left = x + 60 + jumpX, top = y + 10 + jumpY;
        scene(g, left, top, 176, 92, (int) (since * 24));
        fighter(g, left + 88, top + 86 - (int) Math.round(Math.abs(Math.sin(since * 5)) * 2), 4, BACK);
        crosshair(g, left + 88, top + 30);
        if (hit) g.renderOutline(left, top, 176, 92, 0xFFE03020);
    }

    /** The same view twice: near and light on one side, far and detailed on the other. */
    static void quality(GuiGraphics g, int x, int y, double t, double since) {
        scene(g, x + 8, y + 10, 134, 84, 0);
        g.fill(x + 8, y + 10, x + 142, y + 52, 0xB0B8C4D0);
        fighter(g, x + 75, y + 90, 4, BACK);
        scene(g, x + 154, y + 10, 134, 84, 0);
        int glow = (int) (70 + 30 * Math.sin(t * 2)) << 24 | 0xFFC060;
        g.fillGradient(x + 154, y + 10, x + 288, y + 94, glow, 0);
        fighter(g, x + 221, y + 90, 4, BACK);
        Ui.center(g, L.t("Fluid"), x + 75, y + 98, Ui.VALUE);
        Ui.center(g, L.t("Pretty"), x + 221, y + 98, Ui.VALUE);
    }

    /** The held stack runs out; with the option, the total is shown and the spare stack comes to hand. */
    static void refill(GuiGraphics g, int x, int y, double t, double since) {
        boolean on = Settings.get().item.handRefill;
        double cycle = since % 5.0;
        int left = Math.max(0, 3 - (int) cycle), hx = x + 138, hy = y + 74, bx = x + 198, by = y + 20;
        double move = on ? ease(Math.max(0, Math.min(1, (cycle - 3) / 0.4))) : 0;
        for (int i = 0; i < 9; i++) slot(g, x + 58 + i * 20, hy - 2, i == 4);
        for (int i = 0; i < 9; i++) slot(g, x + 58 + i * 20, by - 2, false);
        if (left > 0) stack(g, hx, hy, on ? left + 64 : left);
        stack(g, bx + (int) ((hx - bx) * move), by + (int) ((hy - by) * move), 64);
    }

    /** A screen: the game in a window, or borderless and the other window comes in front with Alt+Tab. */
    static void borderless(GuiGraphics g, int x, int y, double t, double since) {
        boolean on = Settings.get().general.borderless;
        int sx = x + 78, sy = y + 6, w = 140, h = 84;
        g.fill(sx - 4, sy - 4, sx + w + 4, sy + h + 4, 0xFF3A3632);
        g.fill(sx + w / 2 - 8, sy + h + 4, sx + w / 2 + 8, sy + h + 10, 0xFF3A3632);
        g.fill(sx + w / 2 - 22, sy + h + 10, sx + w / 2 + 22, sy + h + 13, 0xFF6A6460);
        g.fillGradient(sx, sy, sx + w, sy + h, 0xFF283C64, 0xFF141C30);
        if (on) {
            scene(g, sx, sy, w, h, (int) (Math.sin(t) * 16));
            fighter(g, sx + w / 2, sy + h - 6, 3, BACK);
        } else {
            g.fill(sx, sy + h - 7, sx + w, sy + h, 0xFF101418);
            g.fill(sx + 16, sy + 8, sx + w - 16, sy + 16, 0xFFD8D4D0);
            g.fill(sx + w - 23, sy + 10, sx + w - 19, sy + 14, 0xFFD02818);
            scene(g, sx + 16, sy + 16, w - 32, h - 30, (int) (Math.sin(t) * 12));
            fighter(g, sx + w / 2, sy + h - 18, 2, BACK);
        }
        double cycle = since % 3.2;
        boolean away = on && cycle > 1.2 && cycle < 2.4;
        if (away) {
            g.fill(sx + 30, sy + 14, sx + w - 30, sy + 62, 0xFFE8E4E0);
            g.fill(sx + 30, sy + 14, sx + w - 30, sy + 22, 0xFF5865F2);
            for (int i = 0; i < 4; i++) g.fill(sx + 36, sy + 28 + i * 8, sx + 70 + i * 13 % 30, sy + 31 + i * 8, 0xFF9C96B4);
        }
        boolean press = on && (cycle > 1.1 && cycle < 1.35 || cycle > 2.3 && cycle < 2.55);
        keycap(g, "Alt", x + 36, y + 38, press);
        keycap(g, "Tab", x + 36, y + 66, press);
    }

    /** Three chat lines; the swear word is shown with symbols. */
    static void chat(GuiGraphics g, int x, int y, double t, double since) {
        boolean on = Settings.get().chat.chatFilter;
        g.fill(x + 40, y + 14, x + 256, y + 96, 0xA0000000);
        String[] names = {"Goku", "Vegeta", "Goku"};
        int[] colors = {0xFFFFA030, 0xFF60A0FF, 0xFFFFA030};
        for (int i = 0; i < names.length; i++) {
            if (since < 0.3 + i * 0.5) break;
            int ly = y + 24 + i * 23, lx = x + 50;
            Ui.draw(g, names[i] + ":", lx, ly, colors[i]);
            lx += Ui.width(names[i] + ":") + 5;
            if (i == 1) {
                String word = on ? "*****" : "@#$%!";
                int shake = on ? 0 : (int) Math.round(Math.sin(t * 24));
                Ui.draw(g, word, lx + shake, ly, on ? Ui.MUTED : 0xFFF04030);
            } else {
                Ui.draw(g, i == 0 ? "Kamehameha!!!" : "GG", lx, ly, Ui.TEXT);
            }
        }
    }

    /** The time reaches zero; the banner comes down when it is active. */
    static void alert(GuiGraphics g, int x, int y, double t, double since) {
        double cycle = since % 5.0;
        int left = Math.max(0, 3 - (int) cycle);
        disc(g, x + 148, y + 86, 17, left == 0 ? Ui.ORANGE : 0xFF3A3632);
        disc(g, x + 148, y + 86, 14, 0xFF161412);
        Ui.center(g, "0:0" + left, x + 148, y + 82, left == 0 ? Ui.VALUE : Ui.TEXT);
        if (!Settings.get().combat.fightAlert || cycle < 3) return;
        double k = ease(Math.min(1, (cycle - 3) / 0.3));
        FightAlert.banner(g, FightLogic.MONEY, x + 148, y + (int) (-64 + 68 * k), 1f, t);
    }

    /** The corner of the screen: the book and its key, which disappear when the option is active. */
    static void book(GuiGraphics g, int x, int y, double t, double since) {
        scene(g, x + 58, y + 8, 180, 94, (int) (Math.sin(t) * 16));
        fighter(g, x + 128, y + 98, 4, BACK);
        int bx = x + 200, by = y + 26;
        if (!Settings.get().hud.hideMissionsBook) {
            g.fill(bx, by, bx + 30, by + 60, 0xB0202430);
            g.fill(bx + 5, by + 5, bx + 25, by + 25, 0xFF000000);
            g.fill(bx + 6, by + 6, bx + 24, by + 24, 0xFFA8440C);
            g.fill(bx + 6, by + 6, bx + 9, by + 24, 0xFF7A2E08);
            disc(g, bx + 15, by + 15, 4, 0xFFFFC020);
            g.fill(bx + 21, by + 13, bx + 25, by + 17, 0xFFFFC020);
            keycap(g, "O", bx + 15, by + 43, false);
        } else {
            double k = Math.min(1, since / 0.6);
            if (k < 1) g.renderOutline(bx, by, 30, 60, (int) (200 * (1 - k)) << 24 | 0xFFC04D);
        }
    }

    /** The warrior in the distance comes closer as long as the key is held. */
    static void zoom(GuiGraphics g, int x, int y, double t, double since) {
        double cycle = since % 3.0;
        boolean held = cycle > 1.0 && cycle < 2.6;
        double k = cycle < 1.0 ? 0 : cycle < 1.2 ? ease((cycle - 1.0) / 0.2) : cycle < 2.6 ? 1 : 1 - ease(Math.min(1, (cycle - 2.6) / 0.2));
        g.enableScissor(x + 84, y + 6, x + 284, y + 104);
        g.pose().pushPose();
        g.pose().translate(x + 184, y + 55, 0);
        float zoom = (float) (1 + 2.5 * k);
        g.pose().scale(zoom, zoom, 1f);
        scene(g, -100, -49, 200, 98, 0);
        fighter(g, 0, 16, 2, FRONT);
        g.pose().popPose();
        g.disableScissor();
        crosshair(g, x + 184, y + 55);
        keycap(g, key(ModKeys.LOOK), x + 42, y + 55, held);
    }

    private static List<Spell> samples;

    /** The real wheel, with sample techniques: the dot goes to a slice, which lights up. */
    static void spells(GuiGraphics g, int x, int y, double t, double since) {
        double cycle = since % 1.6;
        scene(g, x + 84, y + 6, 200, 98, 0);
        wheel(g, x + 184, y + 55, since);
        keycap(g, key(ModKeys.SPELLS), x + 42, y + 55, cycle > 0.2 && cycle < 1.2);
    }

    public static void wheel(GuiGraphics g, int cx, int cy, double since) {
        if (samples == null) {
            String[] names = {"Kamehameha", "Kienzan", "Big Bang", "Masenko", "Makankosappo", "Genkidama"};
            int[] colors = {0x4FB8FF, 0xFFE14A, 0x9FE8FF, 0xFFC23C, 0xC06BFF, 0x6FF0FF};
            List<Spell> list = new ArrayList<>();
            for (int i = 0; i < names.length; i++) list.add(new Spell(i, "", names[i], colors[i]));
            samples = list;
        }
        double cycle = since % 1.6, k = Math.max(0, Math.min(1, (cycle - 0.5) / 0.15));
        int wanted = (int) (since / 1.6) * 2 % 6;
        double angle = Math.toRadians(wanted * 60 - 90);
        boolean gone = cycle > 0.75;
        g.pose().pushPose();
        g.pose().translate(cx, cy, 0);
        g.pose().scale(0.56f, 0.56f, 1f);
        if (cycle < 1.2) SpellView.draw(g, samples, k > 0.4 ? wanted : -1, 1, Math.cos(angle) * k, Math.sin(angle) * k, gone, 0);
        g.pose().popPose();
    }

    /** The themes go by: one thumbnail highlighted, and its portrait with a warrior. */
    static void themes(GuiGraphics g, int x, int y, double t, double since) {
        int count = Theme.ALL.size() - 1, lit = 1 + (int) (since / 1.2) % (count - 1), size = 34;
        Theme.portrait(g, lit, x + 12, y + 5, 60);
        fighter(g, x + 42, y + 92, 3, FRONT);
        for (int i = 1; i < count; i++) {
            int cx = x + 88 + (i - 1) % 5 * 40, cy = y + 16 + (i - 1) / 5 * 41;
            Theme.card(g, i, cx, cy, size);
            if (i == lit) g.renderOutline(cx - 2, cy - 2, size + 4, size + 4, Ui.ORANGE_LIGHT);
        }
    }

    /** Planets explode one after another; with tracking, each one is added to the list with its loot. */
    static void planets(GuiGraphics g, int x, int y, double t, double since) {
        String[] looks = {"lava", "gelo", "esmeralda"}, loots = {"minecraft:raw_iron", "minecraft:coal", "minecraft:diamond"};
        double cycle = since % 7.5;
        int now = (int) (cycle / 2);
        g.fill(x + 12, y + 6, x + 152, y + 104, 0xFF0A0814);
        for (int i = 0; i < 26; i++) g.fill(x + 14 + i * 53 % 135, y + 8 + i * 37 % 93, x + 15 + i * 53 % 135, y + 9 + i * 37 % 93,
                0xFFB8B8D0);
        double part = cycle % 2;
        int cx = x + 92, cy = y + 52;
        if (now < 3 && part < 1.1) {
            g.pose().pushPose();
            g.pose().translate(cx - 24, cy - 24, 0);
            g.pose().scale(3f, 3f, 1f);
            Ui.drawIcon(g, "zenkaismp:textures/galaxy/gps_d_" + looks[now] + ".png", 0, 0);
            g.pose().popPose();
            if (part > 0.6) line(g, x + 14, y + 100, x + 14 + (int) ((cx - x - 20) * Math.min(1, (part - 0.6) / 0.4)),
                    y + 100 - (int) ((y + 92 - cy) * Math.min(1, (part - 0.6) / 0.4)), 5, 0xFF60D0FF);
        } else if (now < 3 && part < 1.7) {
            double k = (part - 1.1) / 0.6;
            int alpha = (int) (255 * (1 - k)) << 24;
            if (k < 0.95) {
                disc(g, cx, cy, (int) (16 + 28 * k), alpha | 0xFF9030);
                disc(g, cx, cy, (int) (10 + 18 * k), alpha | 0xFFF0B0);
            }
        }
        boolean on = Settings.get().world.planetTracker;
        int done = on ? Math.min(3, cycle % 2 > 1.4 ? now + 1 : now) : 0;
        for (int i = 0; i < 3; i++) {
            int by = y + 14 + i * 28;
            g.fill(x + 164, by, x + 284, by + 24, i < done ? Ui.ORANGE : Ui.LINE);
            g.fill(x + 165, by + 1, x + 283, by + 23, 0xFF1C1914);
            if (i >= done) continue;
            Ui.drawIcon(g, "zenkaismp:textures/galaxy/gps_d_" + looks[i] + ".png", x + 170, by + 4);
            Ui.center(g, "x1", x + 204, by + 8, Ui.VALUE);
            Ui.drawIcon(g, loots[i], x + 226, by + 4);
            Ui.center(g, new String[]{"470", "728", "60"}[i], x + 262, by + 8, Ui.TEXT);
        }
    }

    /** Bar at the bottom of the screen: experience, or mastery going up. */
    static void mastery(GuiGraphics g, int x, int y, double t, double since) {
        double part = since % 6.0 / 6;
        int bx = x + 57, by = y + 62;
        if (Settings.get().hud.masteryBar) MasteryBar.bars(g, bx, by, List.of(new MasteryBar.Form("Super Saiyan", 62 + part * 30, 100)));
        else {
            g.fill(bx, by, bx + 182, by + 5, 0xFF12110F);
            g.fill(bx + 1, by + 1, bx + 1 + (int) (180 * part), by + 4, 0xFF80FF20);
            Ui.center(g, "42", bx + 91, by - 7, 0xFF80FF20);
        }
        for (int i = 0; i < 9; i++) {
            g.fill(bx + i * 20 + 1, by + 9, bx + i * 20 + 20, by + 28, Ui.LINE);
            g.fill(bx + i * 20 + 2, by + 10, bx + i * 20 + 19, by + 27, 0xFF1C1914);
        }
    }

    /** An inventory fills with ingots; with the option, they pack into blocks. */
    static void blocks(GuiGraphics g, int x, int y, double t, double since) {
        double cycle = since % 5.0;
        int full = (int) Math.min(18, cycle * 9);
        boolean packed = Settings.get().craft.autoBlocks && cycle > 2.6;
        for (int i = 0; i < 18; i++) {
            int sx = x + 58 + i % 6 * 30, sy = y + 12 + i / 6 * 30;
            boolean kept = i < 3;
            g.fill(sx, sy, sx + 28, sy + 28, packed && kept ? Ui.ORANGE : Ui.LINE);
            g.fill(sx + 1, sy + 1, sx + 27, sy + 27, 0xFF1C1914);
            if (packed) {
                if (kept) Ui.drawIcon(g, new String[]{"minecraft:iron_block", "minecraft:gold_block", "minecraft:diamond_block"}[i], sx + 6, sy + 6);
            } else if (i < full) Ui.drawIcon(g, new String[]{"minecraft:iron_ingot", "minecraft:gold_ingot", "minecraft:diamond"}[i % 3],
                    sx + 6, sy + 6);
        }
    }

    /** The Quest Tree: quests are ticked one after another, or only one without the option. */
    static void saga(GuiGraphics g, int x, int y, double t, double since) {
        double cycle = since % 7.0;
        int done = Settings.get().world.sagaChain ? (int) Math.min(5, cycle) : cycle < 1 ? 0 : 1;
        for (int i = 0; i < 5; i++) {
            int bx = x + 26 + i * 55, by = y + 38;
            if (i < 4) g.fill(bx + 24, by + 11, bx + 55, by + 13, i < done ? Ui.ORANGE : Ui.LINE);
            boolean now = i == done && (Settings.get().world.sagaChain || i == 0);
            g.fill(bx, by, bx + 24, by + 24, i <= done && (i < done || now) ? Ui.ORANGE : Ui.LINE);
            g.fill(bx + 1, by + 1, bx + 23, by + 23, now ? Ui.ORANGE_DARK : 0xFF1C1914);
            if (i < done) line(g, bx + 6, by + 12, bx + 10, by + 16, 2, 0xFFB0D78C);
            if (i < done) line(g, bx + 10, by + 16, bx + 18, by + 7, 2, 0xFFB0D78C);
            if (i >= done) Ui.center(g, now ? "" + (i + 1) : "?", bx + 12, by + 8, now ? Ui.TEXT : Ui.MUTED);
        }
        if (!Settings.get().world.sagaChain && done == 1) Ui.center(g, "Claim rewards > Next chapter > Start quest", x + 148,
                y + 82, Ui.MUTED);
    }

    /** A fight, with the banner at the chosen size and opacity. */
    static void announce(GuiGraphics g, int x, int y, double t, double since) {
        Settings s = Settings.get();
        scene(g, x + 30, y + 4, 236, 102, (int) (Math.sin(t * 3) * 8));
        int hit = (int) (Math.abs(Math.sin(t * 6)) * 8);
        fighter(g, x + 118 + hit, y + 98, 4, BACK);
        fighter(g, x + 184 + hit, y + 98, 4, FRONT);
        if (s.hud.announceAlpha < 0.02) return;
        HudAlpha.begin(g, s.hud.announceAlpha);
        FightAlert.banner(g, FightLogic.MONEY, x + 148, y + 8, (float) s.hud.announceScale, t);
        HudAlpha.end(g);
    }

    /** The chat: announcements disappear as soon as one kind is hidden. */
    static void ads(GuiGraphics g, int x, int y, double t, double since) {
        g.fill(x + 20, y + 8, x + 276, y + 102, 0xA0000000);
        String[] lines = {"Goku: Kamehameha!!!", "[ZenkaiSMP] CLANS", "[ZenkaiSMP] GEM SHOP", "Vegeta: GG"};
        boolean clean = !Settings.get().chat.hiddenAds.isEmpty();
        int row = 0;
        for (int i = 0; i < lines.length; i++) {
            boolean ad = i == 1 || i == 2;
            if (ad && clean) continue;
            Ui.draw(g, lines[i], x + 30, y + 18 + row++ * 21, ad ? Ui.ORANGE : Ui.TEXT);
        }
    }

    /** The chat and its tabs: the second one only keeps the clan and private messages. */
    static void tabs(GuiGraphics g, int x, int y, double t, double since) {
        boolean on = Settings.get().chat.chatTabs, second = on && since % 4.0 > 2.0;
        g.fill(x + 20, y + 24, x + 276, y + 102, 0xA0000000);
        String[] lines = {"Goku: Kamehameha!!!", "[CC] Gohan: hi clan!", "[ZenkaiSMP] KITS", "Trunks > You: 1v1?"};
        int row = 0;
        for (int i = 0; i < lines.length; i++) {
            if (second && i % 2 == 0) continue;
            Ui.draw(g, lines[i], x + 30, y + 31 + row++ * 17, i % 2 == 0 ? Ui.TEXT : Ui.VALUE);
        }
        if (!on) return;
        String[] names = {L.t("All"), L.t("Clan and DMs")};
        for (int i = 0, left = x + 20; i < 2; i++) {
            int wide = Ui.width(names[i]) + 16;
            boolean lit = second == (i == 1);
            g.fill(left, y + 7, left + wide, y + 22, lit ? Ui.ORANGE : Ui.LINE);
            g.fill(left + 1, y + 8, left + wide - 1, y + 20, lit ? Ui.HOVER : Ui.INNER);
            Ui.center(g, names[i], left + wide / 2, y + 10, lit ? Ui.VALUE : Ui.LABEL);
            if (lit) pointer(g, left + wide / 2 + 6, y + 14);
            left += wide + 3;
        }
    }

    /** The input area: the clicked emote goes into the message, otherwise its code is typed. */
    static void emotes(GuiGraphics g, int x, int y, double t, double since) {
        List<Emotes.Emote> list = Emotes.top(12);
        g.fill(x + 20, y + 74, x + 276, y + 92, 0xA0000000);
        String word = "GG ";
        Ui.draw(g, word, x + 28, y + 79, Ui.TEXT);
        int end = x + 30 + Ui.width(word);
        if (!Settings.get().chat.emoteBar || list.isEmpty()) {
            Ui.draw(g, ":wilted_flower:".substring(0, (int) Math.min(15, since % 4.0 * 6)), end, y + 79, Ui.VALUE);
            return;
        }
        int lit = (int) (since / 1.2) % list.size();
        g.fill(x + 20, y + 40, x + 26 + list.size() * 20, y + 64, Ui.LINE);
        g.fill(x + 21, y + 41, x + 25 + list.size() * 20, y + 63, Ui.INNER);
        for (int i = 0; i < list.size(); i++) {
            int left = x + 23 + i * 20;
            if (i == lit) g.fill(left, y + 42, left + 20, y + 62, Ui.ORANGE_DARK);
            Ui.emote(g, list.get(i).glyph(), left + 5, y + 48);
        }
        Ui.emote(g, list.get(lit).glyph(), end, y + 79);
        pointer(g, x + 35 + lit * 20, y + 54);
    }
}

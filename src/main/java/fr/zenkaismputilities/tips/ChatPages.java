package fr.zenkaismputilities.tips;

import fr.zenkaismputilities.ModCommands;
import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.ui.Ui;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;

/**
 * /help and /rules in the chat, laid out like the announcements of the server: a bold title, short colored lines, and air around them.
 * Only this player sees them, nothing is sent.
 */
public final class ChatPages {
    private ChatPages() {}

    private static MutableComponent part(String text, ChatFormatting... style) {
        return Ui.text(text).withStyle(style);
    }

    private static void say(Component line) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) mc.player.displayClientMessage(line, false);
    }

    private static void blank() {
        say(Ui.text(" "));
    }

    private static MutableComponent title(String name) {
        return part("[", ChatFormatting.DARK_GRAY).append(part("ZenkaiSMP", ChatFormatting.GOLD, ChatFormatting.BOLD))
                .append(part("] ", ChatFormatting.DARK_GRAY)).append(part(name, ChatFormatting.YELLOW, ChatFormatting.BOLD));
    }

    /** The words are those of the Discord; only the colors and the dots are ours. */
    public static void rules() {
        blank();
        say(title("RULES"));
        boolean first = true, intro = true;
        for (String line : Rules.text()) {
            if (line.isEmpty()) continue;
            if (line.startsWith("#")) {
                // The first title is the one above.
                if (!first) {
                    blank();
                    say(part(line.substring(1).strip(), ChatFormatting.GOLD, ChatFormatting.BOLD));
                    intro = false;
                }
                first = false;
            } else if (line.startsWith(Rules.PENALTY)) {
                say(part(Rules.PENALTY, ChatFormatting.RED, ChatFormatting.ITALIC)
                        .append(part(line.substring(Rules.PENALTY.length()), ChatFormatting.GRAY).withStyle(style -> style.withItalic(false))));
            } else if (intro) say(part(line, ChatFormatting.GRAY));
            else say(part("\u2022 ", ChatFormatting.DARK_GRAY).append(part(line, ChatFormatting.WHITE)));
        }
        blank();
        say(part(L.t("Copied from the Discord on %s. Only the Discord counts.").formatted(Rules.date()), ChatFormatting.DARK_GRAY,
                ChatFormatting.ITALIC));
        blank();
    }

    /** One subject per page: the whole list at once would push everything else out of the chat. */
    public static void help(int asked) {
        List<ServerCommands.Line> all = ServerCommands.all();
        List<String> groups = all.stream().map(ServerCommands.Line::group).distinct().toList();
        int page = Math.max(1, Math.min(groups.size(), asked));
        String group = groups.get(page - 1);
        blank();
        say(title(L.t("HELP")).append(part(" - ", ChatFormatting.DARK_GRAY)).append(part(group, ChatFormatting.GOLD, ChatFormatting.BOLD)));
        for (ServerCommands.Line line : all) {
            if (!line.group().equals(group)) continue;
            say(part("/" + line.use(), ChatFormatting.YELLOW).withStyle(style -> style
                    .withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, line.draft()))
                    .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Ui.text(L.t("Click: writes it in your chat.")))))
                    .append(part(" - ", ChatFormatting.DARK_GRAY)).append(part(line.text(), ChatFormatting.WHITE)));
        }
        blank();
        say(turn("\u00ab " + L.t("Previous"), page - 1, page > 1).append(part("   " + page + " / " + groups.size() + "   ", ChatFormatting.GRAY))
                .append(turn(L.t("Next") + " \u00bb", page + 1, page < groups.size())));
        blank();
    }

    private static MutableComponent turn(String text, int page, boolean there) {
        if (!there) return part(text, ChatFormatting.DARK_GRAY);
        String command = "/" + ModCommands.HELP + " " + page;
        return part(text, ChatFormatting.GREEN, ChatFormatting.BOLD).withStyle(style -> style
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, command))
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Ui.text(command))));
    }

    /** Link clicked in the chat: the game would send it to the server. */
    public static boolean clicked(String command) {
        if (!command.startsWith(ModCommands.HELP + " ")) return false;
        try {
            help(Integer.parseInt(command.substring(ModCommands.HELP.length() + 1)));
            return true;
        } catch (NumberFormatException e) {
            return false;
        }
    }
}

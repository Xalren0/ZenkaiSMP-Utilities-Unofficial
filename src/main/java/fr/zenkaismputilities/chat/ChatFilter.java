package fr.zenkaismputilities.chat;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.arguments.StringArgumentType;
import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.market.ListingBook;
import fr.zenkaismputilities.market.MarketLogic;
import fr.zenkaismputilities.ui.Sfx;
import fr.zenkaismputilities.ui.Ui;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.client.event.RegisterClientCommandsEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/** Messages of ignored players, masked words and the /ignore command. Everything stays on this PC. */
public final class ChatFilter {
    private ChatFilter() {}

    /** Last: Rift reads the server announcement before any change. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onChat(ClientChatReceivedEvent event) {
        if (event instanceof ClientChatReceivedEvent.System system && system.isOverlay()) return;
        Settings s = Settings.get();
        boolean hidden = advert(event, s);
        MarketLogic.Listing listing = event.isSystem() ? MarketLogic.read(event.getMessage().getString()) : null;
        if (listing != null) {
            if (ListingBook.receive(event, listing, hidden)) event.setCanceled(true);
            return;
        }
        if (hidden) {
            event.setCanceled(true);
            return;
        }
        if (s.chat.ignoreOn && !s.chat.ignored.isEmpty() && fromIgnored(event)) {
            event.setCanceled(true);
            return;
        }
        // Before the censorship: a chosen word may be a masked word.
        if (s.chat.mentionAlert) alert(event.getMessage().getString(), s);
        Emotes.learn(event.getMessage().getString());
        if (s.chat.chatFilter) event.setMessage(censor(event.getMessage()));
    }

    private static final AdLogic.Reader ADS = new AdLogic.Reader();
    /** Held blank line: it may announce a hidden tip, otherwise it comes back at once. */
    private static Component held;
    private static long heldAt;

    /** True when the line must not be shown. */
    private static boolean advert(ClientChatReceivedEvent event, Settings s) {
        if (s.chat.hiddenAds.isEmpty() || !event.isSystem()) {
            release();
            return false;
        }
        long now = System.currentTimeMillis();
        AdLogic.Verdict verdict = ADS.read(event.getMessage().getString(), now, s.chat.hiddenAds::contains);
        if (verdict == AdLogic.Verdict.DROP) held = null;
        else release();
        if (verdict == AdLogic.Verdict.HOLD) {
            held = event.getMessage();
            heldAt = now;
        }
        return verdict != AdLogic.Verdict.SHOW;
    }

    private static void release() {
        if (held == null) return;
        Component line = held;
        held = null;
        Minecraft.getInstance().gui.getChat().addMessage(line);
    }

    public static void tick() {
        if (held != null && System.currentTimeMillis() - heldAt > 250) release();
    }

    private static long alertedAt;

    private static void alert(String line, Settings s) {
        long now = System.currentTimeMillis();
        if (now - alertedAt < MentionLogic.QUIET_MS) return;
        if (!MentionLogic.alerts(line, Minecraft.getInstance().getUser().getName(), s.chat.mentionName, s.chat.mentionWords)) return;
        alertedAt = now;
        Sfx.play(Sfx.Slot.MENTION);
    }

    private static boolean fromIgnored(ClientChatReceivedEvent event) {
        if (find(ChatLogic.sender(event.getMessage().getString())) != null) return true;
        if (event.isSystem() || event.getSender() == null) return false;
        String id = event.getSender().toString();
        for (ChatSettings.Ignored i : Settings.get().chat.ignored) if (id.equals(i.uuid)) return true;
        return false;
    }

    /** Same text, same colours, same links: only the forbidden letters change. */
    public static Component censor(Component message) {
        String before = message.getString(), after = ChatLogic.censor(before);
        if (after.equals(before)) return message;
        MutableComponent out = Component.empty();
        int[] at = {0};
        message.visit((style, part) -> {
            out.append(Component.literal(after.substring(at[0], at[0] += part.length())).withStyle(style));
            return Optional.empty();
        }, Style.EMPTY);
        return out;
    }

    /** Replaces the characters between from and to with name and leaves the rest alone: symbol font, links, colours. */
    public static Component replace(Component message, int from, int to, String name) {
        MutableComponent out = Component.empty();
        int[] at = {0};
        message.visit((style, part) -> {
            int start = at[0], end = at[0] += part.length();
            String before = part.substring(0, Math.max(0, Math.min(part.length(), from - start)));
            String after = part.substring(Math.max(0, Math.min(part.length(), to - start)));
            String text = before + (from >= start && from < end ? name : "") + after;
            if (!text.isEmpty()) out.append(Component.literal(text).withStyle(style));
            return Optional.empty();
        }, Style.EMPTY);
        return out;
    }

    /** Counter of a repeated announcement: its colour heats up with the number. */
    public static Component count(Component message, int times) {
        ChatFormatting color = times < 4 ? ChatFormatting.YELLOW : times < 10 ? ChatFormatting.GOLD : ChatFormatting.RED;
        return Component.empty().append(message).append(" ").append(Ui.text("x" + times).withStyle(color, ChatFormatting.BOLD));
    }

    static ChatSettings.Ignored find(String name) {
        if (name != null) {
            for (ChatSettings.Ignored i : Settings.get().chat.ignored) if (i.name.equalsIgnoreCase(name)) return i;
        }
        return null;
    }

    /** Players of the tab list, without oneself, in alphabetical order. */
    static List<PlayerInfo> online() {
        List<PlayerInfo> list = new ArrayList<>();
        Minecraft mc = Minecraft.getInstance();
        if (mc.getConnection() == null) return list;
        for (PlayerInfo info : mc.getConnection().getListedOnlinePlayers()) {
            String name = info.getProfile().getName();
            // Some lines of the tab list are only decoration.
            if (ChatLogic.validName(name) && !isSelf(name)) list.add(info);
        }
        list.sort(Comparator.comparing(info -> info.getProfile().getName(), String.CASE_INSENSITIVE_ORDER));
        return list;
    }

    public static boolean isSelf(String name) {
        return name.equalsIgnoreCase(Minecraft.getInstance().getUser().getName());
    }

    /** False when the name is invalid, already ignored or one's own. A player missing from the tab list is accepted. */
    static boolean ignore(String name) {
        if (!ChatLogic.validName(name) || isSelf(name) || find(name) != null) return false;
        UUID id = null;
        for (PlayerInfo info : online()) {
            GameProfile profile = info.getProfile();
            if (!profile.getName().equalsIgnoreCase(name)) continue;
            name = profile.getName();
            id = profile.getId();
        }
        // Most recent first: its note is visible right away.
        Settings.get().chat.ignoreOn = true;
        Settings.get().chat.ignored.add(0, new ChatSettings.Ignored(name, id == null ? null : id.toString()));
        Settings.get().save();
        Heart.ignored(name);
        return true;
    }

    @SubscribeEvent
    public static void onCommands(RegisterClientCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("ignore")
                .then(Commands.argument("player", StringArgumentType.word())
                        .suggests((context, builder) -> SharedSuggestionProvider.suggest(
                                online().stream().map(info -> info.getProfile().getName()), builder))
                        .executes(context -> {
                            String name = StringArgumentType.getString(context, "player");
                            String answer;
                            if (ignore(name)) answer = L.t("%s is now ignored. Note and unblock: mod menu > Chat > Ignored players.");
                            else if (find(name) != null) answer = L.t("%s is already ignored.");
                            else answer = L.t("%s cannot be ignored.");
                            context.getSource().sendSuccess(() -> Ui.text(answer.formatted(name)), false);
                            return 1;
                        })));
    }
}

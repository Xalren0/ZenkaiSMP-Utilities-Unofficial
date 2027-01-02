package fr.zenkaismputilities.chat;

import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.mixin.ChatAccess;
import fr.zenkaismputilities.ui.Ui;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.client.GuiMessage;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;

/**
 * Local time in front of chat messages. It is only added to the displayed lines: the message kept by the game does not change, so
 * filters, tabs and grouped announcements still read the server text.
 */
public final class ChatTime {
    private ChatTime() {}

    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm"), DAY = DateTimeFormatter.ofPattern("dd/MM HH:mm");
    /** Per message object: two messages with the same text each have their own time. */
    private static final Map<Component, Long> TIMES = new IdentityHashMap<>();

    /** Recorded even when the option is off: on turning it on, messages already there have their time. */
    public static void stamp(Component message) {
        stamp(message, System.currentTimeMillis());
    }

    /** Time of a message that comes back from the saved chat. */
    static void stamp(Component message, long at) {
        if (TIMES.size() > Settings.get().chat.chatHistory * 3) forget();
        TIMES.put(message, at);
    }

    static long at(Component message, long otherwise) {
        return TIMES.getOrDefault(message, otherwise);
    }

    static String full(long at) {
        return DAY.format(Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()));
    }

    /** Forgets messages that left the history. */
    private static void forget() {
        Set<Component> kept = Collections.newSetFromMap(new IdentityHashMap<>());
        for (GuiMessage message : ((ChatAccess) Minecraft.getInstance().gui.getChat()).zenkaismp$messages())
            kept.add(message.content());
        TIMES.keySet().removeIf(message -> !kept.contains(message));
    }

    /** The message as displayed. */
    public static FormattedText shown(FormattedText message) {
        Long at = Settings.get().chat.chatTime && message instanceof Component ? TIMES.get(message) : null;
        // An empty line only gives air to the next one.
        if (at == null || message.getString().isBlank()) return message;
        // A message of another day says which one.
        boolean today = LocalDate.now().equals(LocalDate.ofInstant(Instant.ofEpochMilli(at), ZoneId.systemDefault()));
        String clock = today ? CLOCK.format(Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault())) : full(at);
        return Component.empty().append(Ui.text("[" + clock + "] ").withStyle(ChatFormatting.DARK_GRAY)).append((Component) message);
    }
}

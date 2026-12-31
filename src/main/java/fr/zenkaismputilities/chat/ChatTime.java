package fr.zenkaismputilities.chat;

import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.ui.Ui;
import java.time.Instant;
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

    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm");
    /** Per message object: two messages with the same text each have their own time. */
    private static final Map<Component, Long> TIMES = new IdentityHashMap<>();

    /** Recorded even when the option is off: on turning it on, messages already there have their time. */
    public static void stamp(Component message) {
        if (TIMES.size() > Settings.get().chatHistory * 3) forget();
        TIMES.put(message, System.currentTimeMillis());
    }

    /** Forgets messages that left the history. */
    private static void forget() {
        Set<Component> kept = Collections.newSetFromMap(new IdentityHashMap<>());
        for (GuiMessage message : ((fr.zenkaismputilities.mixin.ChatAccess) Minecraft.getInstance().gui.getChat()).zenkaismp$messages())
            kept.add(message.content());
        TIMES.keySet().removeIf(message -> !kept.contains(message));
    }

    /** The message as displayed. */
    public static FormattedText shown(FormattedText message) {
        Long at = Settings.get().chatTime && message instanceof Component ? TIMES.get(message) : null;
        if (at == null) return message;
        String clock = CLOCK.format(Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()));
        return Component.empty().append(Ui.text("[" + clock + "] ").withStyle(ChatFormatting.DARK_GRAY)).append((Component) message);
    }
}

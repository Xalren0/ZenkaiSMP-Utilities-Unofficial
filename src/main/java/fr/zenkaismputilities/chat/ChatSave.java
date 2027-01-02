package fr.zenkaismputilities.chat;

import fr.zenkaismputilities.core.Disk;
import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.mixin.ChatAccess;
import fr.zenkaismputilities.ui.Ui;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.GuiMessage;
import net.minecraft.client.GuiMessageTag;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * The chat of ZenkaiSMP comes back after the game was closed. One file per account, on this PC only, never sent anywhere: private
 * messages are in there, so it has a limit (SavedChat) and the player can erase it.
 */
public final class ChatSave {
    private ChatSave() {}

    /** In ticks. A crash loses this much at most. */
    private static final int EVERY = 60 * 20;
    /** Older than the 10 seconds during which a closed chat shows a message. */
    private static final int OLD = 400;
    private static int ticks;
    private static boolean restored;
    /** Line between the two sessions: never saved. */
    private static Component mark;
    /** What the file already holds. */
    private static GuiMessage newest;
    private static int count = -1;

    private record Kept(Component message, boolean server, long at) {}

    private static Path file() {
        return Disk.home("chat-" + Minecraft.getInstance().getUser().getProfileId() + ".jsonl");
    }

    public static boolean on() {
        return Settings.get().chat.keepChat && Settings.get().chat.saveChat;
    }

    static boolean isMark(Component message) {
        return message == mark;
    }

    /** First arrival since the launch: the messages of last time go above those of today. */
    static void restore(Minecraft mc, List<GuiMessage> messages) {
        if (restored) return;
        restored = true;
        if (!on()) return;
        long now = System.currentTimeMillis();
        List<SavedChat.Row> rows = Disk.read(file(), text -> SavedChat.read(text, now, Settings.get().chat.chatHistory));
        if (rows == null) return;
        int tick = mc.gui.getGuiTicks();
        List<GuiMessage> old = new ArrayList<>();
        long last = 0;
        for (SavedChat.Row row : rows) {
            MutableComponent message;
            try {
                message = Component.Serializer.fromJson(row.text());
            } catch (RuntimeException e) {
                continue;
            }
            if (message == null) continue;
            if (last == 0) last = row.at();
            ChatTime.stamp(message, row.at());
            old.add(new GuiMessage(tick - OLD - (int) ((now - row.at()) / 50), message, null, row.server() ? GuiMessageTag.system() : null));
        }
        if (old.isEmpty()) return;
        mark = Ui.text(L.t("Chat of last time, until %s").formatted(ChatTime.full(last))).withStyle(ChatFormatting.DARK_GRAY);
        messages.add(new GuiMessage(tick - OLD, mark, null, null));
        messages.addAll(old);
    }

    public static void tick(Minecraft mc) {
        if (++ticks % EVERY == 0 && mc.level != null) save();
    }

    /** Only the list is copied here: the texts are written by the other thread. */
    public static void save() {
        if (!restored || !ChatKeep.on() || !on()) return;
        List<GuiMessage> messages = ((ChatAccess) Minecraft.getInstance().gui.getChat()).zenkaismp$messages();
        GuiMessage first = messages.isEmpty() ? null : messages.get(0);
        if (first == newest && messages.size() == count) return;
        newest = first;
        count = messages.size();
        long now = System.currentTimeMillis();
        List<Kept> kept = new ArrayList<>(count);
        for (GuiMessage message : messages)
            if (!isMark(message.content())) kept.add(new Kept(message.content(), message.tag() != null, ChatTime.at(message.content(), now)));
        Path file = file();
        int most = Settings.get().chat.chatHistory;
        Disk.later("chat", () -> write(file, kept, now, most));
    }

    private static void write(Path file, List<Kept> kept, long now, int most) {
        List<SavedChat.Row> rows = new ArrayList<>(kept.size());
        for (Kept message : kept) {
            try {
                rows.add(new SavedChat.Row(message.at, message.server, Component.Serializer.toJson(message.message)));
            } catch (RuntimeException e) {
                // A content of another mod that cannot be written: the others stay.
            }
        }
        String text = SavedChat.write(rows, now, most);
        if (text.isEmpty()) Disk.delete(file);
        else Disk.write(file, text);
    }

    /** The file, and the chat of the screen: it would be saved again otherwise. */
    public static void erase() {
        ChatKeep.forget();
        Minecraft.getInstance().gui.getChat().clearMessages(false);
        off();
    }

    /** The option is turned off: nothing stays on the disk. */
    public static void off() {
        newest = null;
        count = -1;
        restored = true;
        Path file = file();
        Disk.later("chat", () -> Disk.delete(file));
    }
}

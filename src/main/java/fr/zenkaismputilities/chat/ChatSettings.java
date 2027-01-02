package fr.zenkaismputilities.chat;

import fr.zenkaismputilities.core.Kept;
import fr.zenkaismputilities.core.Section;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Chat: filters, tabs, emotes, ignored players, alerts. */
public final class ChatSettings extends Section {
    /** Chat tabs of the player's choice, on top of All. */
    public static final int MAX_TABS = 4, MAX_TAB_NAME = 16;
    public static final int MIN_HISTORY = 100, MAX_HISTORY = 3000;
    public static final int MAX_NOTE = 100;
    public static final int MAX_EMOTES = 60;
    public static final double MIN_EMOTE_OPACITY = 0.1;

    /** Ignored player: the uuid is missing when they were not in the tab list. */
    public static final class Ignored {
        public String name, uuid, note = "";

        public Ignored() {}

        public Ignored(String name, String uuid) {
            this.name = name;
            this.uuid = uuid;
        }
    }

    /** Chat tab. name null: original name, in the player's language. kinds: names of TabLogic.Kind. */
    public static final class ChatTab {
        public String name;
        public List<String> kinds = new ArrayList<>();

        public ChatTab() {}

        public ChatTab(String name, String... kinds) {
            this.name = name;
            this.kinds.addAll(List.of(kinds));
        }
    }

    /** Masks swear words with asterisks. */
    public boolean chatFilter = true;
    /** Kinds of server announcements hidden from the chat (AdLogic). Empty: everything is shown. */
    public List<String> hiddenAds = new ArrayList<>();
    /** Messages kept in the chat (100 in the game). */
    public int chatHistory = 1000;
    /** The chat stays after a lobby change. */
    public boolean keepChat = true;
    /** And after the game was closed (ChatSave). Written on this PC only. */
    public boolean saveChat = true;
    /** Local time in front of each message (ChatTime). */
    public boolean chatTime;
    /** Tabs above the open chat, and emote bar above the input. */
    public boolean chatTabs = true, emoteBar = true;
    public List<ChatTab> tabs = defaultTabs();
    /** Emotes seen in the chat, and how many times: the most common ones are in the bar. */
    public Map<String, Integer> emotes = new HashMap<>();
    /** Emotes of the bar chosen by the player, in their order; null: the most used ones. */
    public List<String> emotePick;
    public double emoteOpacity = 1;
    /** Switch of the ignore list: false shows their messages again without emptying the list. */
    public boolean ignoreOn = true;
    public List<Ignored> ignored = new ArrayList<>();
    /** Sound when another player writes the player's name (mentionName) or one of the chosen words. */
    public boolean mentionAlert, mentionName = true;
    @Kept
    public List<String> mentionWords = new ArrayList<>();
    /** "Chat messages can't be verified" banner of the game. */
    public boolean hideChatWarning = true;

    @Override
    public void sanitize() {
        if (hiddenAds == null) hiddenAds = new ArrayList<>();
        hiddenAds.removeIf(id -> !AdLogic.known(id));
        chatHistory = clamp(chatHistory, MIN_HISTORY, MAX_HISTORY);
        if (tabs == null) tabs = defaultTabs();
        tabs.removeIf(Objects::isNull);
        cut(tabs, MAX_TABS);
        for (ChatTab tab : tabs) {
            if (tab.kinds == null) tab.kinds = new ArrayList<>();
            tab.kinds.removeIf(kind -> TabLogic.kind(kind) == null);
            if (tab.name != null && tab.name.length() > MAX_TAB_NAME) tab.name = tab.name.substring(0, MAX_TAB_NAME);
        }
        if (emotes == null) emotes = new HashMap<>();
        emotes.values().removeIf(n -> n == null || n <= 0);
        if (emotePick != null) emotePick = new ArrayList<>(emotePick.stream().filter(id -> id != null && id.length() <= 60)
                .distinct().limit(MAX_EMOTES).toList());
        emoteOpacity = clamp(emoteOpacity, MIN_EMOTE_OPACITY, 1);
        if (ignored == null) ignored = new ArrayList<>();
        ignored.removeIf(i -> i == null || !ChatLogic.validName(i.name));
        for (Ignored i : ignored) {
            if (i.note == null) i.note = "";
            if (i.note.length() > MAX_NOTE) i.note = i.note.substring(0, MAX_NOTE);
        }
        mentionWords = MentionLogic.clean(mentionWords);
    }

    private static List<ChatTab> defaultTabs() {
        List<ChatTab> list = new ArrayList<>();
        list.add(new ChatTab(null, "CLAN", "CLAN_NEWS", "DM", "PARTY"));
        return list;
    }
}

package fr.zenkaismputilities;

import net.minecraft.ChatFormatting;
import net.minecraft.client.GuiMessage;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;

/**
 * Heure locale devant les messages du chat. Elle n'est ajoutée qu'aux lignes affichées : le message gardé par le jeu ne change
 * pas, donc les filtres, les onglets et le regroupement des annonces lisent toujours le texte du serveur.
 */
public final class ChatTime {
    private ChatTime() {}

    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm");
    /** Par message lui-même : deux messages au texte identique ont chacun leur heure. */
    private static final Map<Component, Long> TIMES = new IdentityHashMap<>();

    /** Notée même quand l'option est coupée : en l'activant, les messages déjà là ont leur heure. */
    public static void stamp(Component message) {
        if (TIMES.size() > Settings.get().chatHistory * 3) forget();
        TIMES.put(message, System.currentTimeMillis());
    }

    /** Oublie les messages sortis de l'historique. */
    private static void forget() {
        Set<Component> kept = Collections.newSetFromMap(new IdentityHashMap<>());
        for (GuiMessage message : ((fr.zenkaismputilities.mixin.ChatAccess) Minecraft.getInstance().gui.getChat()).zenkaismp$messages()) kept.add(message.content());
        TIMES.keySet().removeIf(message -> !kept.contains(message));
    }

    /** Le message tel qu'il s'affiche. */
    public static FormattedText shown(FormattedText message) {
        Long at = Settings.get().chatTime && message instanceof Component ? TIMES.get(message) : null;
        if (at == null) return message;
        String clock = CLOCK.format(Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()));
        return Component.empty().append(Ui.text("[" + clock + "] ").withStyle(ChatFormatting.DARK_GRAY)).append((Component) message);
    }
}

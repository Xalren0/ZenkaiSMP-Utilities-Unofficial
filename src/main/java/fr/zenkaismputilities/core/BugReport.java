package fr.zenkaismputilities.core;

import fr.zenkaismputilities.menu.Features;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.versions.forge.ForgeVersion;

/**
 * Text of "Report a bug", that the player pastes on Discord: nothing is sent. Only versions, switches, numbers and error names: no name, no
 * server, no path, no command and no password, as every setting that is a text or a list is left out.
 */
public final class BugReport {
    private BugReport() {}

    /** A Discord message holds 2000 characters. */
    static final int MOST = 1_900;
    private static final int DEPTH = 6;
    private static final String[] MODS = {"dragonminez", "zenkaiextra", "geckolib", "oculus", "embeddium", "rubidium", "distanthorizons"};

    public static String text() {
        List<String> lines = new ArrayList<>();
        lines.add("ZenkaiSMP Utilities " + Features.current() + ", Minecraft " + SharedConstants.getCurrentVersion().getName() + ", Forge "
                + ForgeVersion.getVersion());
        Runtime memory = Runtime.getRuntime();
        lines.add("Java " + System.getProperty("java.version") + ", " + System.getProperty("os.name") + ", "
                + (memory.maxMemory() >> 20) + " MB, " + memory.availableProcessors() + " threads");
        StringBuilder mods = new StringBuilder("Mods:");
        for (String id : MODS) ModList.get().getModContainerById(id).ifPresent(mod ->
                mods.append(' ').append(id).append(' ').append(mod.getModInfo().getVersion()).append(','));
        lines.add(mods.substring(0, mods.length() - 1));
        lines.add("Screen: " + screen());
        List<String> stopped = Guard.stopped();
        lines.add("Stopped features: " + (stopped.isEmpty() ? "none" : String.join(", ", stopped)));
        lines.addAll(error(Guard.lastName(), Guard.lastError()));
        lines.add("Changed settings: " + String.join(", ", changes(Settings.get(), Settings.fresh())));
        return fit(lines);
    }

    private static String screen() {
        var window = Minecraft.getInstance().getWindow();
        return window.getWidth() + "x" + window.getHeight() + ", scale " + (int) window.getGuiScale() + ", language " + Settings.get().language;
    }

    /** Name of the error and where it comes from. Its message is left out: it may quote anything. */
    static List<String> error(String feature, Throwable error) {
        List<String> lines = new ArrayList<>();
        if (error == null) {
            lines.add("Last error: none since the launch");
            return lines;
        }
        lines.add("Last error: " + feature);
        for (int cause = 0; error != null && cause < 2; cause++, error = error.getCause()) {
            lines.add(error.getClass().getName());
            StackTraceElement[] stack = error.getStackTrace();
            for (int i = 0; i < Math.min(DEPTH, stack.length); i++)
                lines.add("  " + stack[i].getClassName() + "." + stack[i].getMethodName() + ":" + stack[i].getLineNumber());
        }
        return lines;
    }

    /** Switches and numbers that differ from a new install. */
    static List<String> changes(Object now, Object fresh) {
        List<String> all = new ArrayList<>();
        for (Field field : now.getClass().getDeclaredFields()) {
            if (!field.getType().isPrimitive() || !Modifier.isPublic(field.getModifiers()) || Modifier.isStatic(field.getModifiers())) continue;
            try {
                Object value = field.get(now);
                if (!Objects.equals(value, field.get(fresh))) all.add(field.getName() + "=" + value);
            } catch (IllegalAccessException e) {
                // Not readable: left out.
            }
        }
        if (all.isEmpty()) all.add("none");
        return all;
    }

    /** In a code block, cut before the limit of Discord. */
    static String fit(List<String> lines) {
        String text = String.join("\n", lines).replace("`", "'");
        if (text.length() > MOST) text = text.substring(0, MOST) + "...";
        return "```\n" + text + "\n```";
    }
}

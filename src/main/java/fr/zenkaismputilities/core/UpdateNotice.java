package fr.zenkaismputilities.core;

import fr.zenkaismputilities.ModCommands;
import fr.zenkaismputilities.ZenkaiSMPUtilities;
import fr.zenkaismputilities.menu.Features;
import fr.zenkaismputilities.menu.NewsLogic;
import fr.zenkaismputilities.ui.Ui;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.VersionChecker;
import net.minecraftforge.forgespi.language.IModInfo;

/**
 * One chat line when a newer version is on CurseForge. Forge itself reads the version number, on its own thread, from the address
 * written in mods.toml (versionCheck in fml.toml turns it off): the mod opens no connection and never downloads anything. A jar without
 * that address stays silent.
 */
public final class UpdateNotice {
    private UpdateNotice() {}

    public static final String PAGE = "https://www.curseforge.com/minecraft/mc-mods/zenkaismp-utilities-unofficial";
    /** After the welcome messages of the server. */
    private static final int WAIT = 200;

    private static int waited;
    private static boolean told;

    private static IModInfo info() {
        return ModList.get().getModContainerById(ZenkaiSMPUtilities.ID).map(mod -> mod.getModInfo()).orElse(null);
    }

    /** False for a jar that does not know where to look. */
    public static boolean possible() {
        IModInfo info = info();
        return info != null && info.getUpdateURL().isPresent();
    }

    /** Number of the newer version, or null: up to date, not known yet, or no answer. */
    public static String newer() {
        if (!possible()) return null;
        VersionChecker.CheckResult result = VersionChecker.getResult(info());
        return result.target() == null ? null : newer(result.target().toString(), Features.current());
    }

    /** The answer comes from outside: anything that is not a plain, larger version number is ignored. */
    static String newer(String found, String current) {
        return NewsLogic.valid(found) && NewsLogic.compare(found, current) > 0 ? found : null;
    }

    public static void tick(Minecraft mc) {
        if (told || mc.player == null || mc.screen != null || ++waited < WAIT) return;
        told = true;
        String version = Settings.get().general.updateNotice ? newer() : null;
        if (version == null) return;
        mc.player.displayClientMessage(Ui.text("[Zenkai] " + L.t("Version %s of the mod is out, you have %s.")
                .formatted(version, Features.current()) + " ")
                .append(link("[CurseForge]", ChatFormatting.GREEN, ClickEvent.Action.OPEN_URL, PAGE)).append(" ")
                .append(link(L.t("[Turn off]"), ChatFormatting.RED, ClickEvent.Action.RUN_COMMAND,
                "/" + ModCommands.OFF + " " + Quick.UPDATE)),
                false);
    }

    private static Component link(String text, ChatFormatting color, ClickEvent.Action action, String value) {
        return Ui.text(text).withStyle(style -> style.withColor(color).withClickEvent(new ClickEvent(action, value))
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Ui.text(value))));
    }
}

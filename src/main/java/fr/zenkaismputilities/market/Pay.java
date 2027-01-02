package fr.zenkaismputilities.market;

import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.ui.Ui;
import net.minecraft.client.Minecraft;

/** Short amounts in /pay: the server receives the whole number. */
public final class Pay {
    private Pay() {}

    /** Command to send in place of this one, null to leave it alone, or PayLogic.REFUSED: nothing leaves, and the player knows why. */
    public static String instead(String command) {
        if (!Settings.get().market.payShort) return null;
        String full = PayLogic.full(command);
        var player = Minecraft.getInstance().player;
        if (PayLogic.REFUSED.equals(full) && player != null)
            player.displayClientMessage(Ui.text("[Zenkai] " + L.t("/pay not sent: this amount is not clear. Write 10m, 1.5b or the whole number.")),
                    false);
        return full;
    }
}

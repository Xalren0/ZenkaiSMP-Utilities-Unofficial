package fr.zenkaismputilities.render;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.zenkaismputilities.core.Settings;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.world.entity.player.Player;

/** Size of ki weapons seen in first person: 100 = normal, 0 = hidden. */
public final class KiView {
    private KiView() {}

    public static float scale() {
        return Settings.get().effects.kiWeaponView / 100f;
    }

    /** True when it is the player's weapon, seen through their eyes. A preview in a menu keeps the normal size. */
    public static boolean own(Player player) {
        Minecraft mc = Minecraft.getInstance();
        return player == mc.player && mc.options.getCameraType().isFirstPerson()
                && (mc.screen == null || mc.screen instanceof ChatScreen);
    }

    /** Shrinks towards the hand, given in the weapon's own space. */
    public static void shrink(PoseStack pose, float x, float y, float z) {
        float s = scale();
        pose.translate(x, y, z);
        pose.scale(s, s, s);
        pose.translate(-x, -y, -z);
    }
}

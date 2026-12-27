package fr.zenkaismputilities;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.world.entity.player.Player;

/** Taille des armes de ki vues en première personne : 100 = normal, 0 = cachées. */
public final class KiView {
    private KiView() {}

    public static float scale() {
        return Settings.get().kiWeaponView / 100f;
    }

    /** Vrai si c'est l'arme du joueur, vue par ses yeux. Un aperçu dans un menu garde la taille normale. */
    public static boolean own(Player player) {
        Minecraft mc = Minecraft.getInstance();
        return player == mc.player && mc.options.getCameraType().isFirstPerson()
                && (mc.screen == null || mc.screen instanceof ChatScreen);
    }

    /** Rétrécit vers la main, donnée dans le repère de l'arme. */
    public static void shrink(PoseStack pose, float x, float y, float z) {
        float s = scale();
        pose.translate(x, y, z);
        pose.scale(s, s, s);
        pose.translate(-x, -y, -z);
    }
}

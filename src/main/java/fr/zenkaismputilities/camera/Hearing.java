package fr.zenkaismputilities.camera;

import fr.zenkaismputilities.core.Settings;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;

/**
 * Third person: sounds heard from the head of the player, as in first person. The game listens from the camera, so everything around
 * the player gets quieter when it moves back. Left and right still follow the screen: only the place changes, not the direction.
 */
public final class Hearing {
    private Hearing() {}

    /** Head of the player, null when the game decides. Sound mods read it from their own threads. */
    private static volatile Vec3 head;

    /** At each image, just before the game places its ears. */
    public static Vec3 listen(Camera camera) {
        Minecraft mc = Minecraft.getInstance();
        head = Settings.get().camera.hearFromHead && camera.isDetached() && mc.player != null && camera.getEntity() == mc.player
                ? mc.player.getEyePosition(mc.getFrameTime()) : null;
        return at(camera);
    }

    /** For the sound mods, which ask the camera themselves. */
    public static Vec3 at(Camera camera) {
        Vec3 place = head;
        return place != null ? place : camera.getPosition();
    }
}

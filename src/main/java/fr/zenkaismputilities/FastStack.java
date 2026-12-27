package fr.zenkaismputilities;

import com.mojang.blaze3d.systems.RenderSystem;
import org.lwjgl.system.MemoryStack;

/**
 * MemoryStack.stackPush() cherche sa pile dans une table du fil, à chaque face dessinée. Celle du fil du jeu est toujours
 * la même : elle est gardée ici.
 */
public final class FastStack {
    private static Thread owner;
    private static MemoryStack mine;

    private FastStack() {}

    /** Même pile et même effet que MemoryStack.stackPush(). */
    public static MemoryStack push() {
        if (Thread.currentThread() == owner) return mine.push();
        if (owner == null && RenderSystem.isOnRenderThread()) {
            mine = MemoryStack.stackGet();
            owner = Thread.currentThread();
        }
        return MemoryStack.stackPush();
    }
}

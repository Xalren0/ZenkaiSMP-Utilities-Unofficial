package fr.zenkaismputilities.render.fast;

import com.mojang.blaze3d.systems.RenderSystem;
import org.lwjgl.system.MemoryStack;

/**
 * MemoryStack.stackPush() looks up its stack in a thread table, for each face drawn. The one of the game thread is always the same: it is
 * kept here.
 */
public final class FastStack {
    private static Thread owner;
    private static MemoryStack mine;

    private FastStack() {}

    /** Same stack and same effect as MemoryStack.stackPush(). */
    public static MemoryStack push() {
        if (Thread.currentThread() == owner) return mine.push();
        if (owner == null && RenderSystem.isOnRenderThread()) {
            mine = MemoryStack.stackGet();
            owner = Thread.currentThread();
        }
        return MemoryStack.stackPush();
    }
}

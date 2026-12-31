package fr.zenkaismputilities.render;

import net.minecraft.client.renderer.RenderType;

/** The same drawing, hidden behind blocks. */
public final class SolidType extends RenderType {
    public SolidType(RenderType from) {
        super("zenkaismp_solid", from.format(), from.mode(), from.bufferSize(), false, false, () -> {
            from.setupRenderState();
            ShaderView.solidBlocks();
        }, from::clearRenderState);
    }
}

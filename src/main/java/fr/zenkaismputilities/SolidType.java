package fr.zenkaismputilities;

import net.minecraft.client.renderer.RenderType;

/** Le même dessin, caché derrière les blocs. */
public final class SolidType extends RenderType {
    public SolidType(RenderType from) {
        super("zenkaismp_solid", from.format(), from.mode(), from.bufferSize(), false, false, () -> {
            from.setupRenderState();
            ShaderView.solidBlocks();
        }, from::clearRenderState);
    }
}

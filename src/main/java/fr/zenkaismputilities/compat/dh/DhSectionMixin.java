package fr.zenkaismputilities.compat.dh;

import fr.zenkaismputilities.render.DhLimit;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;

/** Gives DhLimit the place and state of a Distant Horizons terrain section. */
@Pseudo
@Mixin(targets = "com.seibel.distanthorizons.core.render.QuadTree.LodRenderSection", remap = false)
public abstract class DhSectionMixin implements DhLimit.Section {
    @Shadow(remap = false) @Final public long pos;

    @Shadow(remap = false) public abstract boolean canRender();

    @Override
    public boolean zenkaismp$ready() {
        return canRender();
    }

    @Override
    public long zenkaismp$pos() {
        return pos;
    }
}

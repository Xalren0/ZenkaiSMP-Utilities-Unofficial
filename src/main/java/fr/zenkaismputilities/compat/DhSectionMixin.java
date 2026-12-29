package fr.zenkaismputilities.compat;

import fr.zenkaismputilities.DhLimit;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;

/** Donne à DhLimit la place et l'état d'un morceau de terrain de Distant Horizons. */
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

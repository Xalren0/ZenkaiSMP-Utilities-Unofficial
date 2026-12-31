package fr.zenkaismputilities.compat.fast;

import fr.zenkaismputilities.render.fast.CapeWork;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;

/** A cape is never read again while another core is computing it. */
@Pseudo
@Mixin(targets = "com.nonopichy.yggdrasilremake.client.zenkai.capas.CapaEstado", remap = false)
public abstract class CapeStateMixin implements CapeWork.State {
    @Unique private CapeWork zenkaismp$work;

    @Override
    public CapeWork zenkaismp$cape() {
        return zenkaismp$work;
    }

    @Override
    public void zenkaismp$cape(CapeWork work) {
        zenkaismp$work = work;
    }
}

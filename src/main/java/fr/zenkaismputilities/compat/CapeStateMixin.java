package fr.zenkaismputilities.compat;

import fr.zenkaismputilities.CapeWork;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;

/** Une cape n'est jamais relue pendant qu'un autre cœur la calcule. */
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

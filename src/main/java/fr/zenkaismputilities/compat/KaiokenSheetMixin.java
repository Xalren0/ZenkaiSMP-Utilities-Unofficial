package fr.zenkaismputilities.compat;

import fr.zenkaismputilities.KaiokenView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Fiche du personnage : lecture directe pour KaiokenView, et couleur de ses éclairs et de sa bordure d'aura. */
@Pseudo
@Mixin(targets = "com.dragonminez.common.stats.character.Character", remap = false)
public abstract class KaiokenSheetMixin implements KaiokenView.Sheet {
    @Shadow(remap = false)
    public abstract boolean hasActiveStackForm();

    @Shadow(remap = false)
    public abstract String getActiveStackFormGroup();

    @Shadow(remap = false)
    public abstract String getSelectedStackFormGroup();

    @Override
    public boolean zenkaismp$stack() {
        return hasActiveStackForm();
    }

    @Override
    public String zenkaismp$group() {
        return getActiveStackFormGroup();
    }

    @Override
    public String zenkaismp$selectedGroup() {
        return getSelectedStackFormGroup();
    }

    @Redirect(method = "getActiveAuraColor", at = @At(value = "INVOKE", target = "Lcom/dragonminez/common/stats/character/Character;hasActiveStackForm()Z"), require = 0, remap = false)
    private boolean zenkaismp$color(@Coerce Object sheet) {
        return KaiokenView.auraStack(sheet, null);
    }
}

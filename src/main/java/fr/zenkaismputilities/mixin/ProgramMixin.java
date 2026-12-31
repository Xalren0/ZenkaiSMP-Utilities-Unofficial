package fr.zenkaismputilities.mixin;

import com.mojang.blaze3d.shaders.Program;
import fr.zenkaismputilities.AuraBlend;
import fr.zenkaismputilities.AuraMesh;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Texte de chaque shader, juste avant sa compilation (AuraMesh, AuraBlend). */
@Mixin(Program.class)
public abstract class ProgramMixin {
    @ModifyArg(method = "compileShaderInternal", require = 0, at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/preprocessor/GlslPreprocessor;process(Ljava/lang/String;)Ljava/util/List;"))
    private static String zenkaismp$lighter(String source) {
        return AuraBlend.smoother(AuraMesh.lighter(source));
    }
}

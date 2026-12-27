package fr.zenkaismputilities.mixin;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.font.FontSet;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.function.Function;

/** Accès aux polices chargées, pour écrire avec celle du serveur là où le jeu impose la sienne. */
@Mixin(Font.class)
public interface FontAccessor {
    @Accessor("fonts")
    Function<ResourceLocation, FontSet> zenkaismp$fonts();
}

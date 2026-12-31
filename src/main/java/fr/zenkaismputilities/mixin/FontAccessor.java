package fr.zenkaismputilities.mixin;

import java.util.function.Function;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.font.FontSet;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Access to the loaded fonts, to write with the server's where the game imposes its own. */
@Mixin(Font.class)
public interface FontAccessor {
    @Accessor("fonts")
    Function<ResourceLocation, FontSet> zenkaismp$fonts();
}

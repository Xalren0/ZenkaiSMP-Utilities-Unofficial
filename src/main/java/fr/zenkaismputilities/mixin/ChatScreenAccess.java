package fr.zenkaismputilities.mixin;

import net.minecraft.client.gui.components.CommandSuggestions;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ChatScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Zone de saisie du chat et liste de suggestions du jeu. */
@Mixin(ChatScreen.class)
public interface ChatScreenAccess {
    @Accessor("input")
    EditBox zenkaismp$input();

    @Accessor("commandSuggestions")
    CommandSuggestions zenkaismp$suggestions();
}

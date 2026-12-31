package fr.zenkaismputilities.mixin;

import net.minecraft.client.gui.components.CommandSuggestions;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ChatScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Input area of the chat and suggestion list of the game. */
@Mixin(ChatScreen.class)
public interface ChatScreenAccess {
    @Accessor("input")
    EditBox zenkaismp$input();

    @Accessor("commandSuggestions")
    CommandSuggestions zenkaismp$suggestions();
}

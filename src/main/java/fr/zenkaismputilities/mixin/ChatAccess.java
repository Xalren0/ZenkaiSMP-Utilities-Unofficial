package fr.zenkaismputilities.mixin;

import net.minecraft.client.GuiMessage;
import net.minecraft.client.gui.components.ChatComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

import java.util.List;

/** Lignes affichées par le chat et place de la souris, pour sélectionner du texte. */
@Mixin(ChatComponent.class)
public interface ChatAccess {
    @Accessor("trimmedMessages")
    List<GuiMessage.Line> zenkaismp$lines();

    @Accessor("allMessages")
    List<GuiMessage> zenkaismp$messages();

    @Accessor("chatScrollbarPos")
    int zenkaismp$scroll();

    @Invoker("getLineHeight")
    int zenkaismp$lineHeight();

    @Invoker("screenToChatX")
    double zenkaismp$chatX(double x);

    @Invoker("screenToChatY")
    double zenkaismp$chatY(double y);
}

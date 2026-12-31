package fr.zenkaismputilities.mixin;

import java.util.List;
import net.minecraft.client.GuiMessage;
import net.minecraft.client.gui.components.ChatComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Lines displayed by the chat and place of the mouse, to select text. */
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

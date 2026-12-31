package fr.zenkaismputilities.mixin;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Held attack, which the game no longer calls as soon as a screen is open (FarmFocus). */
@Mixin(Minecraft.class)
public interface AttackAccess {
    @Invoker("continueAttack")
    void zenkaismp$attack(boolean held);
}

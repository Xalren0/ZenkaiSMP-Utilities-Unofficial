package fr.zenkaismputilities.mixin;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Attaque tenue, que le jeu n'appelle plus dès qu'un écran est ouvert (FarmFocus). */
@Mixin(Minecraft.class)
public interface AttackAccess {
    @Invoker("continueAttack")
    void zenkaismp$attack(boolean held);
}

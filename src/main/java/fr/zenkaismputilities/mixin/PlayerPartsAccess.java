package fr.zenkaismputilities.mixin;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Skin parts of a player, which the game passes on to everyone (Skins). */
@Mixin(Player.class)
public interface PlayerPartsAccess {
    @Accessor("DATA_PLAYER_MODE_CUSTOMISATION")
    static EntityDataAccessor<Byte> zenkaismp$parts() {
        throw new AssertionError();
    }
}

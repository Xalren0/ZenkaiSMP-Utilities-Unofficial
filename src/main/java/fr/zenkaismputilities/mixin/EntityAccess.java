package fr.zenkaismputilities.mixin;

import java.util.List;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Collision computed by the game, from blocks already found. */
@Mixin(Entity.class)
public interface EntityAccess {
    @Invoker("collideWithShapes")
    static Vec3 zenkaismp$collide(Vec3 move, AABB box, List<VoxelShape> shapes) {
        throw new AssertionError();
    }
}

package fr.zenkaismputilities.mixin;

import fr.zenkaismputilities.render.fast.FreeMove;
import java.util.List;
import net.minecraft.client.particle.Particle;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** The blocks a particle may hit are looked up by FreeMove. */
@Mixin(Particle.class)
public abstract class ParticleMixin {
    @Redirect(method = "move", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Entity;collideBoundingBox(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/AABB;Lnet/minecraft/world/level/Level;Ljava/util/List;)Lnet/minecraft/world/phys/Vec3;"))
    private Vec3 zenkaismp$free(Entity none, Vec3 move, AABB box, Level level, List<VoxelShape> others) {
        if (none == null && others.isEmpty()) {
            List<VoxelShape> shapes = FreeMove.around(level, box, move);
            if (shapes != null) return shapes.isEmpty() ? move : EntityAccess.zenkaismp$collide(move, box, shapes);
        }
        return Entity.collideBoundingBox(none, move, box, level, others);
    }
}

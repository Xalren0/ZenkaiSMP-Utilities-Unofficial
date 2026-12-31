package fr.zenkaismputilities.compat.fast;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.DefaultedVertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import fr.zenkaismputilities.render.fast.CrowdBuffer;
import fr.zenkaismputilities.render.fast.CrowdWork;
import fr.zenkaismputilities.render.fast.FastVertex;
import fr.zenkaismputilities.render.fast.LateWork;
import fr.zenkaismputilities.render.fast.QuadSort;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import org.lwjgl.system.MemoryUtil;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Reserves places in a buffer, and waits for them to be filled before any read or move. */
@Mixin(BufferBuilder.class)
public abstract class CrowdBufferMixin extends DefaultedVertexConsumer implements CrowdBuffer {
    @Shadow private ByteBuffer buffer;
    @Shadow private int vertices;
    @Shadow private int nextElementByte;
    @Shadow private int elementIndex;
    @Shadow private boolean building;
    @Shadow private VertexFormat format;
    @Shadow private VertexFormat.Mode mode;
    @Unique private final List<CrowdWork> zenkaismp$list = new ArrayList<>(0);
    @Unique private final List<LateWork> zenkaismp$later = new ArrayList<>(0);
    @Unique private final List<QuadSort> zenkaismp$orders = new ArrayList<>(0);
    @Unique private boolean zenkaismp$wide;

    @Shadow private void ensureCapacity(int size) {}

    @Override
    public boolean zenkaismp$ready() {
        BufferBuilder self = (BufferBuilder) (Object) this;
        if (!building || elementIndex != 0 || defaultColorSet || mode != VertexFormat.Mode.QUADS) return false;
        zenkaismp$wide = FastVertex.handles(self, format, mode);
        return zenkaismp$wide ? FastVertex.between(self) : format == DefaultVertexFormat.NEW_ENTITY;
    }

    @Override
    public long zenkaismp$reserve(int quads) {
        if (!zenkaismp$later.isEmpty()) LateWork.flush(zenkaismp$later);
        return zenkaismp$append(quads);
    }

    @Override
    public List<LateWork> zenkaismp$late() {
        return zenkaismp$later;
    }

    @Override
    public long zenkaismp$append(int quads) {
        int size = format.getVertexSize();
        ensureCapacity((quads * 4 + 1) * size);
        long at = MemoryUtil.memAddress0(buffer) + nextElementByte;
        nextElementByte += quads * 4 * size;
        vertices += quads * 4;
        return at;
    }

    @Override
    public boolean zenkaismp$extended() {
        return zenkaismp$wide;
    }

    @Override
    public List<CrowdWork> zenkaismp$works() {
        return zenkaismp$list;
    }

    @Override
    public List<QuadSort> zenkaismp$sorts() {
        return zenkaismp$orders;
    }

    @Unique
    private void zenkaismp$wait() {
        if (!zenkaismp$later.isEmpty()) LateWork.flush(zenkaismp$later);
        if (!zenkaismp$list.isEmpty()) CrowdWork.await(zenkaismp$list);
    }

    @Inject(method = "ensureCapacity", at = @At("HEAD"))
    private void zenkaismp$beforeMove(int size, CallbackInfo ci) {
        if (!zenkaismp$later.isEmpty()) LateWork.flush(zenkaismp$later);
        if (nextElementByte + size <= buffer.capacity()) return;
        if (!zenkaismp$list.isEmpty()) CrowdWork.await(zenkaismp$list);
        if (!zenkaismp$orders.isEmpty()) QuadSort.await(zenkaismp$orders);
    }

    /** Any other write goes after what is pending. */
    @Inject(method = {"vertex(FFFFFFFFFIIFFF)V", "putFloat"}, at = @At("HEAD"))
    private void zenkaismp$beforeWrite(CallbackInfo ci) {
        if (!zenkaismp$later.isEmpty()) LateWork.flush(zenkaismp$later);
    }

    @Inject(method = "setQuadSorting", at = @At("HEAD"))
    private void zenkaismp$beforeSort(VertexSorting sorting, CallbackInfo ci) {
        zenkaismp$wait();
    }

    @Inject(method = "bufferSlice", at = @At("HEAD"))
    private void zenkaismp$beforeRead(int from, int to, CallbackInfoReturnable<ByteBuffer> cir) {
        zenkaismp$wait();
        if (!zenkaismp$orders.isEmpty()) QuadSort.await(zenkaismp$orders);
    }

    @Inject(method = "discard", at = @At("HEAD"))
    private void zenkaismp$beforeClear(CallbackInfo ci) {
        zenkaismp$wait();
        if (!zenkaismp$orders.isEmpty()) QuadSort.await(zenkaismp$orders);
    }

    @Inject(method = {"end", "endOrDiscardIfEmpty"}, at = @At("HEAD"))
    private void zenkaismp$beforeEnd(CallbackInfoReturnable<BufferBuilder.RenderedBuffer> cir) {
        zenkaismp$wait();
    }

    @Inject(method = "isCurrentBatchEmpty", at = @At("HEAD"))
    private void zenkaismp$beforeCount(CallbackInfoReturnable<Boolean> cir) {
        if (!zenkaismp$later.isEmpty()) LateWork.flush(zenkaismp$later);
    }
}

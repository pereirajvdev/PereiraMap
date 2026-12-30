package cn.net.rms.confluxmap.mixin;

import cn.net.rms.confluxmap.server.ChunkTimingService;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

//#if MC>=260100
@Mixin(targets = "net.minecraft.world.level.chunk.LevelChunk$BoundTickingBlockEntity")
//#else
//$$ @Mixin(targets = "net.minecraft.world.chunk.WorldChunk$DirectBlockEntityTickInvoker")
//#endif
public abstract class BlockEntityTimingMixin {
    @Shadow @Final private BlockEntity blockEntity;
    @Unique private long confluxmap$start;

    @Inject(method = "tick", at = @At("HEAD"))
    private void confluxmap$beginTick(final CallbackInfo ci) {
        confluxmap$start = 0;
        if (blockEntity.isRemoved() || !blockEntity.hasLevel()) return;
        if (blockEntity.getLevel() instanceof final ServerLevel world) {
            final var samples = ChunkTimingService.samples(world);
            if (samples != null) {
                confluxmap$start = samples.start(blockEntity.getBlockPos().getX() >> 4, blockEntity.getBlockPos().getZ() >> 4);
            }
        }
    }

    @Inject(method = "tick", at = @At("RETURN"))
    private void confluxmap$endTick(final CallbackInfo ci) {
        if (confluxmap$start == 0) return;
        final long elapsed = System.nanoTime() - confluxmap$start;
        confluxmap$start = 0;
        if (blockEntity.getLevel() instanceof final ServerLevel world) {
            final var samples = ChunkTimingService.samples(world);
            if (samples != null) {
                samples.record(blockEntity.getBlockPos().getX() >> 4, blockEntity.getBlockPos().getZ() >> 4, elapsed);
            }
        }
    }
}

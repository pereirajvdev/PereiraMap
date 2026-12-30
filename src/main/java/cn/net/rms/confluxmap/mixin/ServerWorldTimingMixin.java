package cn.net.rms.confluxmap.mixin;

import cn.net.rms.confluxmap.server.ChunkTimingService;
import net.minecraft.world.entity.Entity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerLevel.class)
public abstract class ServerWorldTimingMixin {
    @Inject(method = "tickChunk", at = @At("HEAD"))
    private void confluxmap$beginChunk(final LevelChunk chunk, final int speed, final CallbackInfo ci) {
        final var samples = ChunkTimingService.samples((ServerLevel) (Object) this);
        if (samples != null) {
            samples.beginChunk(chunk.getPos().getMinBlockX() >> 4, chunk.getPos().getMinBlockZ() >> 4);
        }
    }

    @Inject(method = "tickChunk", at = @At("RETURN"))
    private void confluxmap$endChunk(final LevelChunk chunk, final int speed, final CallbackInfo ci) {
        final var samples = ChunkTimingService.samples((ServerLevel) (Object) this);
        if (samples != null) {
            samples.endChunk(chunk.getPos().getMinBlockX() >> 4, chunk.getPos().getMinBlockZ() >> 4);
        }
    }

    // Passenger ticks are already included in the root vehicle's call.
    //#if MC>=260100
    @Inject(method = "tickNonPassenger", at = @At("HEAD"))
    //#else
    //$$ @Inject(method = "tickEntity", at = @At("HEAD"))
    //#endif
    private void confluxmap$beginEntity(final Entity entity, final CallbackInfo ci) {
        final var samples = ChunkTimingService.samples((ServerLevel) (Object) this);
        if (samples != null) {
            samples.beginEntity(entity.blockPosition().getX() >> 4, entity.blockPosition().getZ() >> 4);
        }
    }

    //#if MC>=260100
    @Inject(method = "tickNonPassenger", at = @At("RETURN"))
    //#else
    //$$ @Inject(method = "tickEntity", at = @At("RETURN"))
    //#endif
    private void confluxmap$endEntity(final Entity entity, final CallbackInfo ci) {
        final var samples = ChunkTimingService.samples((ServerLevel) (Object) this);
        if (samples != null) {
            samples.endEntity();
        }
    }
}

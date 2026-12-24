package dev.kittenaddons.mixin;

import dev.kittenaddons.BloodRushTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ClientLevel.class)
abstract class BloodRushChunkMixin {
    @Inject(method = "setServerVerifiedBlockState", at = @At("RETURN"))
    private void kittenAddons$queueServerGap(BlockPos pos, BlockState state, int flags, CallbackInfo result) {
        BloodRushTracker.blockChanged((ClientLevel) (Object) this, pos);
    }

    @Inject(method = "setBlock", at = @At("RETURN"))
    private void kittenAddons$queueGap(BlockPos pos, BlockState state, int flags, int recursion,
                                     CallbackInfoReturnable<Boolean> result) {
        if (result.getReturnValue()) BloodRushTracker.blockChanged((ClientLevel) (Object) this, pos);
    }
}

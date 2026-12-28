package com.flavor_immersed_daily_mari.mixin;

import com.flavor_immersed_daily_mari.SeaweedSand;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BubbleColumnBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BubbleColumnBlock.class)
abstract class BubbleColumnMixin {
    @Inject(method = "getColumnState", at = @At("HEAD"), cancellable = true)
    private static void mari$column(BlockState below, CallbackInfoReturnable<BlockState> cir) {
        if (SeaweedSand.supportsColumn(below))
            cir.setReturnValue(Blocks.BUBBLE_COLUMN.defaultBlockState().setValue(BubbleColumnBlock.DRAG_DOWN, false));
    }

    @Inject(method = "canSurvive", at = @At("HEAD"), cancellable = true)
    private void mari$support(BlockState state, LevelReader level, BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        if (SeaweedSand.supportsColumn(level.getBlockState(pos.below()))) cir.setReturnValue(true);
    }
}

package com.futuremcadditional.block;

import java.util.Random;

import com.futuremcadditional.registry.ModBlocks;

import net.minecraft.block.state.IBlockState;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** Очоцвіт: уночі розплющується (світне "око"), удень закривається. Перемикається на випадкових тиках. */
public class BlockEyeblossom extends BlockSimpleFlower {
    private final boolean open;

    public BlockEyeblossom(boolean open) {
        super(BlockCandle.box(5, 0, 5, 11, 11, 11));
        this.open = open;
        this.setTickRandomly(true);
    }

    @Override
    public void updateTick(World world, BlockPos pos, IBlockState state, Random rand) {
        super.updateTick(world, pos, state, rand);
        if (world.getBlockState(pos).getBlock() != this || !world.provider.isSurfaceWorld()) {
            return;
        }
        boolean night = world.calculateSkylightSubtracted(1.0F) >= 4; // як World.isDaytime(), але без запізнення на тік
        if (night != this.open) {
            world.setBlockState(pos, (this.open ? ModBlocks.CLOSED_EYEBLOSSOM : ModBlocks.OPEN_EYEBLOSSOM).getDefaultState(), 3);
            world.playSound(null, pos, com.futuremcadditional.registry.ModSounds.get(this.open ? "block.eyeblossom.close" : "block.eyeblossom.open"), SoundCategory.BLOCKS, 1.0F, 1.0F);
        }
    }
}

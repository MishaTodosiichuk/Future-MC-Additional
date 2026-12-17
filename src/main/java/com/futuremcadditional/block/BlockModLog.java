package com.futuremcadditional.block;

import net.minecraft.block.SoundType;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;

/** Колода / деревина: тримає листя (інакше воно опадає) і рахується деревом для інших модів. */
public class BlockModLog extends ModPillar {
    public BlockModLog(MapColor color) {
        super(Material.WOOD, color, SoundType.WOOD);
    }

    @Override
    public boolean canSustainLeaves(IBlockState state, IBlockAccess world, BlockPos pos) {
        return true;
    }

    @Override
    public boolean isWood(IBlockAccess world, BlockPos pos) {
        return true;
    }

    /** Як BlockLog: зламана колода просить листя навколо перевірити, чи є ще опора. */
    @Override
    public void breakBlock(net.minecraft.world.World world, BlockPos pos, IBlockState state) {
        if (world.isAreaLoaded(pos.add(-5, -5, -5), pos.add(5, 5, 5))) {
            for (BlockPos p : BlockPos.getAllInBoxMutable(pos.add(-4, -4, -4), pos.add(4, 4, 4))) {
                IBlockState s = world.getBlockState(p);
                if (s.getBlock().isLeaves(s, world, p)) {
                    s.getBlock().beginLeavesDecay(s, world, p.toImmutable());
                }
            }
        }
        super.breakBlock(world, pos, state);
    }
}

package com.futuremcadditional.block;

import java.util.Random;

import net.minecraft.block.BlockTorch;
import net.minecraft.block.SoundType;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/** Мідний факел (26.x): як звичайний, але з зеленим полум'ям. Не окиснюється. */
public class BlockCopperTorch extends BlockTorch {
    public BlockCopperTorch() {
        this.setSoundType(SoundType.WOOD);
        this.setLightLevel(0.9375F);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void randomDisplayTick(IBlockState state, World world, BlockPos pos, Random rand) {
        EnumFacing f = state.getValue(FACING);
        double x = pos.getX() + 0.5D, y = pos.getY() + 0.7D, z = pos.getZ() + 0.5D;
        if (f.getAxis().isHorizontal()) {
            EnumFacing o = f.getOpposite();
            x += 0.27D * o.getFrontOffsetX();
            y += 0.22D;
            z += 0.27D * o.getFrontOffsetZ();
        }
        world.spawnParticle(EnumParticleTypes.SMOKE_NORMAL, x, y, z, 0, 0, 0);
        com.futuremcadditional.FutureMCAdditional.proxy.spawnCopperFlame(world, x, y, z);
    }
}

package com.futuremcadditional.block;

import net.minecraft.block.Block;
import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyDirection;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.Mirror;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** Дерев'яний блок, повернутий лицем до гравця. */
public abstract class BlockFacingWood extends Block {
    public static final PropertyDirection FACING = BlockHorizontal.FACING;

    protected BlockFacingWood() {
        super(Material.WOOD);
        this.setSoundType(SoundType.WOOD);
    }

    @Override
    public IBlockState getStateForPlacement(World world, BlockPos pos, EnumFacing facing, float hitX, float hitY, float hitZ,
                                            int meta, EntityLivingBase placer) {
        return this.getDefaultState().withProperty(FACING, placer.getHorizontalFacing().getOpposite());
    }

    @Override
    public IBlockState withRotation(IBlockState state, Rotation rot) {
        return state.withProperty(FACING, rot.rotate(state.getValue(FACING)));
    }

    @Override
    public IBlockState withMirror(IBlockState state, Mirror mirrorIn) {
        return state.withRotation(mirrorIn.toRotation(state.getValue(FACING)));
    }

    /**
     * Позиція точки натиску вздовж лицьової грані: +0.5 = лівий край (для гравця), -0.5 = правий.
     */
    protected static double alongFront(EnumFacing front, float hitX, float hitZ) {
        EnumFacing left = front.rotateY();
        return (hitX - 0.5D) * left.getFrontOffsetX() + (hitZ - 0.5D) * left.getFrontOffsetZ();
    }
}

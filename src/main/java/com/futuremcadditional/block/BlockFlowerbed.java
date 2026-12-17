package com.futuremcadditional.block;

import java.util.Random;

import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyDirection;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.Item;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.Mirror;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * Пласка рослина з 1-4 частин, повернута до гравця (польові квіти, опале листя).
 * ПКМ таким самим предметом додає ще одну частину (ItemStackableBlock).
 */
public abstract class BlockFlowerbed extends BlockModBush {
    public static final PropertyDirection FACING = BlockHorizontal.FACING;

    private final AxisAlignedBB box;

    protected BlockFlowerbed(Material material, SoundType sound, AxisAlignedBB box) {
        super(material, sound);
        this.box = box;
        this.setDefaultState(this.blockState.getBaseState().withProperty(FACING, EnumFacing.NORTH).withProperty(this.amount(), 1));
    }

    /** Властивість кількості (має повертати статичну константу: викликається ще з конструктора Block). */
    public abstract PropertyInteger amount();

    @Override
    protected BlockStateContainer createBlockState() {
        return new BlockStateContainer(this, FACING, this.amount());
    }

    @Override
    public IBlockState getStateFromMeta(int meta) {
        return this.getDefaultState().withProperty(FACING, EnumFacing.getHorizontal(meta & 3))
                .withProperty(this.amount(), ((meta >> 2) & 3) + 1);
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        return state.getValue(FACING).getHorizontalIndex() | ((state.getValue(this.amount()) - 1) << 2);
    }

    @Override
    public IBlockState getStateForPlacement(World world, BlockPos pos, EnumFacing facing, float hitX, float hitY,
                                            float hitZ, int meta, EntityLivingBase placer) {
        EnumFacing f = placer != null ? placer.getHorizontalFacing().getOpposite() : EnumFacing.NORTH;
        return this.getDefaultState().withProperty(FACING, f);
    }

    @Override
    @SuppressWarnings("deprecation")
    public IBlockState withRotation(IBlockState state, Rotation rot) {
        return state.withProperty(FACING, rot.rotate(state.getValue(FACING)));
    }

    @Override
    @SuppressWarnings("deprecation")
    public IBlockState withMirror(IBlockState state, Mirror mirror) {
        return state.withRotation(mirror.toRotation(state.getValue(FACING)));
    }

    @Override
    @SuppressWarnings("deprecation")
    public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
        return this.box;
    }

    @Override
    public Item getItemDropped(IBlockState state, Random rand, int fortune) {
        return Item.getItemFromBlock(this);
    }

    @Override
    public int quantityDropped(IBlockState state, int fortune, Random random) {
        return state.getValue(this.amount());
    }

    @Override
    public int damageDropped(IBlockState state) {
        return 0;
    }
}

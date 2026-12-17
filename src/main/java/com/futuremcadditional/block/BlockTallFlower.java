package com.futuremcadditional.block;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.BlockDoublePlant;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/** Висока квітка з двох блоків (глечикова рослина). Ставиться на землю / траву; випадає лише з нижньої половини. */
public class BlockTallFlower extends Block {
    public static final PropertyEnum<BlockDoublePlant.EnumBlockHalf> HALF = BlockDoublePlant.HALF;
    private static final AxisAlignedBB AABB = BlockCandle.box(3, 0, 3, 13, 16, 13);

    public BlockTallFlower() {
        super(Material.PLANTS);
        this.setSoundType(SoundType.PLANT);
        this.setDefaultState(this.blockState.getBaseState().withProperty(HALF, BlockDoublePlant.EnumBlockHalf.LOWER));
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return new BlockStateContainer(this, HALF);
    }

    @Override
    @SuppressWarnings("deprecation")
    public IBlockState getStateFromMeta(int meta) {
        return this.getDefaultState().withProperty(HALF, (meta & 1) != 0 ? BlockDoublePlant.EnumBlockHalf.UPPER
                : BlockDoublePlant.EnumBlockHalf.LOWER);
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        return state.getValue(HALF) == BlockDoublePlant.EnumBlockHalf.UPPER ? 1 : 0;
    }

    public static boolean isUpper(IBlockState s) {
        return s.getValue(HALF) == BlockDoublePlant.EnumBlockHalf.UPPER;
    }

    @Override
    public boolean canPlaceBlockAt(World world, BlockPos pos) {
        BlockPos below = pos.down();
        return world.getBlockState(pos).getBlock().isReplaceable(world, pos) && world.isAirBlock(pos.up())
                && !world.getBlockState(pos).getMaterial().isLiquid()
                && BlockModBush.isGrassSoil(world, below, world.getBlockState(below));
    }

    @Override
    public void onBlockPlacedBy(World world, BlockPos pos, IBlockState state, EntityLivingBase placer, ItemStack stack) {
        world.setBlockState(pos.up(), this.getDefaultState().withProperty(HALF, BlockDoublePlant.EnumBlockHalf.UPPER), 3);
    }

    /** Ставить обидві половини (для посіву, що доріс). */
    public void placeAt(World world, BlockPos lower, int flags) {
        world.setBlockState(lower, this.getDefaultState(), flags);
        world.setBlockState(lower.up(), this.getDefaultState().withProperty(HALF, BlockDoublePlant.EnumBlockHalf.UPPER), flags);
    }

    private boolean canStay(World world, BlockPos pos, IBlockState state) {
        if (isUpper(state)) {
            IBlockState b = world.getBlockState(pos.down());
            return b.getBlock() == this && !isUpper(b);
        }
        IBlockState a = world.getBlockState(pos.up());
        BlockPos below = pos.down();
        return a.getBlock() == this && isUpper(a) && BlockModBush.isGrassSoil(world, below, world.getBlockState(below));
    }

    @Override
    @SuppressWarnings("deprecation")
    public void neighborChanged(IBlockState state, World world, BlockPos pos, Block blockIn, BlockPos fromPos) {
        if (!this.canStay(world, pos, state)) {
            world.destroyBlock(pos, !isUpper(state));
        }
    }

    /** Ламаєш верхню половину гравцем — нижня ламається без дропу у творчому режимі, з дропом у виживанні. */
    @Override
    public void onBlockHarvested(World world, BlockPos pos, IBlockState state, EntityPlayer player) {
        if (isUpper(state)) {
            BlockPos lower = pos.down();
            if (world.getBlockState(lower).getBlock() == this) {
                if (player.capabilities.isCreativeMode) {
                    world.setBlockToAir(lower);
                } else {
                    world.destroyBlock(lower, true);
                }
            }
        }
        super.onBlockHarvested(world, pos, state, player);
    }

    @Override
    public Item getItemDropped(IBlockState state, Random rand, int fortune) {
        return isUpper(state) ? Items.AIR : Item.getItemFromBlock(this);
    }

    @Override
    public ItemStack getItem(World worldIn, BlockPos pos, IBlockState state) {
        return new ItemStack(this);
    }

    @Override
    @SuppressWarnings("deprecation")
    public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
        return AABB;
    }

    @Override
    @SuppressWarnings("deprecation")
    public AxisAlignedBB getCollisionBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
        return NULL_AABB;
    }

    @Override
    @SuppressWarnings("deprecation")
    public boolean isOpaqueCube(IBlockState state) {
        return false;
    }

    @Override
    @SuppressWarnings("deprecation")
    public boolean isFullCube(IBlockState state) {
        return false;
    }

    @Override
    public boolean isReplaceable(IBlockAccess worldIn, BlockPos pos) {
        return false;
    }

    @Override
    @SuppressWarnings("deprecation")
    public BlockFaceShape getBlockFaceShape(IBlockAccess world, IBlockState state, BlockPos pos, EnumFacing face) {
        return BlockFaceShape.UNDEFINED;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public BlockRenderLayer getBlockLayer() {
        return BlockRenderLayer.CUTOUT;
    }

    @Override
    public Block.EnumOffsetType getOffsetType() {
        return Block.EnumOffsetType.NONE;
    }
}

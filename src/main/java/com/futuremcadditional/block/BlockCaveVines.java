package com.futuremcadditional.block;

import java.util.Random;

import com.futuremcadditional.registry.ModBlocks;

import net.minecraft.block.Block;
import net.minecraft.block.IGrowable;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.NonNullList;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Печерні ліани (один блок замість ванільних cave_vines + cave_vines_plant): нижній блок ланцюга — "кінчик"
 * (TIP, обчислюється). Зі світлоягодами (BERRIES, у метаданих) світять на 14; ягоди збираються правим кліком,
 * кістяне борошно їх додає. Кінчик сам росте донизу (до 25 блоків), по ліанах можна лазити.
 */
public class BlockCaveVines extends Block implements IGrowable {
    public static final PropertyBool BERRIES = PropertyBool.create("berries");
    public static final PropertyBool TIP = PropertyBool.create("tip");
    private static final AxisAlignedBB AABB = BlockCandle.box(1, 0, 1, 15, 16, 15);
    private static final int MAX_LENGTH = 25;
    private static final float GROW_CHANCE = 0.1F;
    private static final float BERRY_CHANCE = 0.11F;

    public BlockCaveVines() {
        super(Material.VINE, MapColor.GREEN);
        this.setSoundType(SoundType.PLANT);
        this.setTickRandomly(true);
        this.setDefaultState(this.blockState.getBaseState().withProperty(BERRIES, false).withProperty(TIP, true));
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return new BlockStateContainer(this, BERRIES, TIP);
    }

    @Override
    @SuppressWarnings("deprecation")
    public IBlockState getStateFromMeta(int meta) {
        return this.getDefaultState().withProperty(BERRIES, (meta & 1) != 0);
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        return state.getValue(BERRIES) ? 1 : 0;
    }

    @Override
    @SuppressWarnings("deprecation")
    public IBlockState getActualState(IBlockState state, IBlockAccess world, BlockPos pos) {
        return state.withProperty(TIP, world.getBlockState(pos.down()).getBlock() != this);
    }

    @Override
    @SuppressWarnings("deprecation")
    public int getLightValue(IBlockState state) {
        return state.getValue(BERRIES) ? 14 : 0;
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
    public boolean isLadder(IBlockState state, IBlockAccess world, BlockPos pos, EntityLivingBase entity) {
        return true;
    }

    // ---------------- опора ----------------

    public boolean canStay(IBlockAccess world, BlockPos pos) {
        BlockPos above = pos.up();
        IBlockState s = world.getBlockState(above);
        return s.getBlock() == this || s.getBlockFaceShape(world, above, EnumFacing.DOWN) == BlockFaceShape.SOLID;
    }

    @Override
    public boolean canPlaceBlockAt(World world, BlockPos pos) {
        return super.canPlaceBlockAt(world, pos) && !world.getBlockState(pos).getMaterial().isLiquid() && this.canStay(world, pos);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void neighborChanged(IBlockState state, World world, BlockPos pos, Block blockIn, BlockPos fromPos) {
        if (!this.canStay(world, pos)) {
            world.destroyBlock(pos, true); // ягоди випадають, як у ванілі
        }
    }

    // ---------------- ягоди ----------------

    @Override
    public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player, EnumHand hand,
                                    EnumFacing facing, float hitX, float hitY, float hitZ) {
        if (!state.getValue(BERRIES)) {
            return false;
        }
        if (!world.isRemote) {
            spawnAsEntity(world, pos, new ItemStack(ModBlocks.GLOW_BERRIES));
            world.setBlockState(pos, state.withProperty(BERRIES, false), 2);
        }
        world.playSound(player, pos, com.futuremcadditional.registry.ModSounds.get("block.cave_vines.pick_berries"), SoundCategory.BLOCKS, 1.0F,
                0.8F + world.rand.nextFloat() * 0.4F);
        return true;
    }

    @Override
    public Item getItemDropped(IBlockState state, Random rand, int fortune) {
        return Items.AIR;
    }

    @Override
    public void getDrops(NonNullList<ItemStack> drops, IBlockAccess world, BlockPos pos, IBlockState state, int fortune) {
        if (state.getValue(BERRIES)) {
            drops.add(new ItemStack(ModBlocks.GLOW_BERRIES));
        }
    }

    @Override
    public ItemStack getPickBlock(IBlockState state, RayTraceResult target, World world, BlockPos pos, EntityPlayer player) {
        return new ItemStack(ModBlocks.GLOW_BERRIES);
    }

    // ---------------- ріст ----------------

    private int lengthAbove(World world, BlockPos pos) {
        int n = 1;
        BlockPos p = pos;
        while (n <= MAX_LENGTH && world.getBlockState(p.up()).getBlock() == this) {
            p = p.up();
            n++;
        }
        return n;
    }

    @Override
    public void updateTick(World world, BlockPos pos, IBlockState state, Random rand) {
        BlockPos below = pos.down();
        if (rand.nextFloat() < GROW_CHANCE && world.isAirBlock(below) && this.lengthAbove(world, pos) < MAX_LENGTH) {
            world.setBlockState(below, this.getDefaultState().withProperty(BERRIES, rand.nextFloat() < BERRY_CHANCE), 2);
        }
    }

    @Override
    public boolean canGrow(World world, BlockPos pos, IBlockState state, boolean isClient) {
        return !state.getValue(BERRIES);
    }

    @Override
    public boolean canUseBonemeal(World world, Random rand, BlockPos pos, IBlockState state) {
        return true;
    }

    @Override
    public void grow(World world, Random rand, BlockPos pos, IBlockState state) {
        world.setBlockState(pos, state.withProperty(BERRIES, true), 2);
    }

    // ---------------- рендер ----------------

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
    @SuppressWarnings("deprecation")
    public BlockFaceShape getBlockFaceShape(IBlockAccess world, IBlockState state, BlockPos pos, EnumFacing face) {
        return BlockFaceShape.UNDEFINED;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public BlockRenderLayer getBlockLayer() {
        return BlockRenderLayer.CUTOUT;
    }
}

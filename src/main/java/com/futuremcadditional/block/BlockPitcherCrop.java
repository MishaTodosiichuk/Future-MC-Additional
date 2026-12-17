package com.futuremcadditional.block;

import java.util.Random;

import com.futuremcadditional.registry.ModBlocks;

import net.minecraft.block.Block;
import net.minecraft.block.BlockDoublePlant;
import net.minecraft.block.IGrowable;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Посів глечикової рослини на ріллі: стадії 0-3 (з 3-ї — два блоки), далі розпускається у глечикову рослину.
 * Ріст — на випадкових тиках при світлі від 9, кістяне борошно додає стадію.
 */
public class BlockPitcherCrop extends Block implements IGrowable {
    public static final PropertyInteger AGE = PropertyInteger.create("age", 0, 3);
    public static final PropertyEnum<BlockDoublePlant.EnumBlockHalf> HALF = BlockDoublePlant.HALF;
    private static final AxisAlignedBB[] AABB = { BlockCandle.box(5, 0, 5, 11, 3, 11), BlockCandle.box(3, 0, 3, 13, 5, 13),
            BlockCandle.box(3, 0, 3, 13, 11, 13), BlockCandle.box(3, 0, 3, 13, 16, 13) };

    public BlockPitcherCrop() {
        super(Material.PLANTS);
        this.setSoundType(SoundType.PLANT);
        this.setTickRandomly(true);
        this.setDefaultState(this.blockState.getBaseState().withProperty(AGE, 0).withProperty(HALF, BlockDoublePlant.EnumBlockHalf.LOWER));
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return new BlockStateContainer(this, AGE, HALF);
    }

    @Override
    @SuppressWarnings("deprecation")
    public IBlockState getStateFromMeta(int meta) {
        return this.getDefaultState().withProperty(AGE, meta & 3)
                .withProperty(HALF, (meta & 4) != 0 ? BlockDoublePlant.EnumBlockHalf.UPPER : BlockDoublePlant.EnumBlockHalf.LOWER);
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        return state.getValue(AGE) | (upper(state) ? 4 : 0);
    }

    private static boolean upper(IBlockState s) {
        return s.getValue(HALF) == BlockDoublePlant.EnumBlockHalf.UPPER;
    }

    private IBlockState lowerState(int age) {
        return this.getDefaultState().withProperty(AGE, age);
    }

    @Override
    public boolean canPlaceBlockAt(World world, BlockPos pos) {
        return world.getBlockState(pos).getBlock().isReplaceable(world, pos) && world.getBlockState(pos.down()).getBlock() == Blocks.FARMLAND;
    }

    private boolean canStay(World world, BlockPos pos, IBlockState state) {
        if (upper(state)) {
            IBlockState b = world.getBlockState(pos.down());
            return b.getBlock() == this && !upper(b) && b.getValue(AGE) >= 3;
        }
        if (world.getBlockState(pos.down()).getBlock() != Blocks.FARMLAND) {
            return false;
        }
        if (state.getValue(AGE) >= 3) {
            IBlockState a = world.getBlockState(pos.up());
            return a.getBlock() == this && upper(a);
        }
        return true;
    }

    @Override
    @SuppressWarnings("deprecation")
    public void neighborChanged(IBlockState state, World world, BlockPos pos, Block blockIn, BlockPos fromPos) {
        if (!this.canStay(world, pos, state)) {
            world.destroyBlock(pos, !upper(state));
        }
    }

    // ---- ріст ----

    /** Наступна стадія для нижньої половини; true — якщо щось змінилося. */
    private boolean advance(World world, BlockPos lower) {
        IBlockState s = world.getBlockState(lower);
        if (s.getBlock() != this || upper(s)) {
            return false;
        }
        int age = s.getValue(AGE);
        if (age < 2) {
            world.setBlockState(lower, this.lowerState(age + 1), 2);
            return true;
        }
        if (!world.isAirBlock(lower.up()) && world.getBlockState(lower.up()).getBlock() != this) {
            return false; // нема місця для верхньої половини
        }
        if (age == 2) {
            world.setBlockState(lower, this.lowerState(3), 2);
            world.setBlockState(lower.up(), this.lowerState(3).withProperty(HALF, BlockDoublePlant.EnumBlockHalf.UPPER), 2);
        } else {
            ((BlockTallFlower) ModBlocks.PITCHER_PLANT).placeAt(world, lower, 2);
        }
        return true;
    }

    @Override
    public void updateTick(World world, BlockPos pos, IBlockState state, Random rand) {
        if (upper(state) || !world.isAreaLoaded(pos, 1)) {
            return;
        }
        boolean chance = rand.nextInt(5) == 0;
        if (world.getLightFromNeighbors(pos.up()) >= 9 && ForgeHooks.onCropsGrowPre(world, pos, state, chance)) {
            if (this.advance(world, pos)) {
                ForgeHooks.onCropsGrowPost(world, pos, state, world.getBlockState(pos));
            }
        }
    }

    private BlockPos lower(BlockPos pos, IBlockState state) {
        return upper(state) ? pos.down() : pos;
    }

    @Override
    public boolean canGrow(World world, BlockPos pos, IBlockState state, boolean isClient) {
        return true;
    }

    @Override
    public boolean canUseBonemeal(World world, Random rand, BlockPos pos, IBlockState state) {
        return true;
    }

    @Override
    public void grow(World world, Random rand, BlockPos pos, IBlockState state) {
        this.advance(world, this.lower(pos, state));
    }

    // ---- випадіння ----
    @Override
    public Item getItemDropped(IBlockState state, Random rand, int fortune) {
        return upper(state) ? Items.AIR : ModBlocks.PITCHER_POD;
    }

    @Override
    public void onBlockHarvested(World world, BlockPos pos, IBlockState state, EntityPlayer player) {
        if (upper(state) && world.getBlockState(pos.down()).getBlock() == this) {
            world.destroyBlock(pos.down(), !player.capabilities.isCreativeMode);
        }
        super.onBlockHarvested(world, pos, state, player);
    }

    @Override
    public ItemStack getItem(World worldIn, BlockPos pos, IBlockState state) {
        return new ItemStack(ModBlocks.PITCHER_POD);
    }

    // ---- форма та рендер ----
    @Override
    @SuppressWarnings("deprecation")
    public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
        return upper(state) ? BlockCandle.box(3, 0, 3, 13, 15, 13) : AABB[state.getValue(AGE)];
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

package com.futuremcadditional.block;

import java.util.Random;

import com.futuremcadditional.registry.ModBlocks;

import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.EnumPushReaction;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyDirection;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Enchantments;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.NonNullList;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/** Аметистові бруньки й друза (26.x): ростуть на будь-якій грані, світяться; друза дає уламки. */
public class BlockAmethystCluster extends Block {
    public static final PropertyDirection FACING = PropertyDirection.create("facing");
    private final AxisAlignedBB[] boxes = new AxisAlignedBB[6];
    private final boolean cluster;

    public BlockAmethystCluster(int height, int offset, int light, boolean cluster) {
        super(Material.GLASS);
        this.cluster = cluster;
        this.setSoundType(SoundType.GLASS);
        this.setLightLevel(light / 15.0F);
        this.setDefaultState(this.blockState.getBaseState().withProperty(FACING, EnumFacing.UP));
        double o = offset / 16.0D, h = height / 16.0D, e = 1.0D - o;
        this.boxes[EnumFacing.UP.getIndex()] = new AxisAlignedBB(o, 0, o, e, h, e);
        this.boxes[EnumFacing.DOWN.getIndex()] = new AxisAlignedBB(o, 1 - h, o, e, 1, e);
        this.boxes[EnumFacing.NORTH.getIndex()] = new AxisAlignedBB(o, o, 1 - h, e, e, 1);
        this.boxes[EnumFacing.SOUTH.getIndex()] = new AxisAlignedBB(o, o, 0, e, e, h);
        this.boxes[EnumFacing.EAST.getIndex()] = new AxisAlignedBB(0, o, o, h, e, e);
        this.boxes[EnumFacing.WEST.getIndex()] = new AxisAlignedBB(1 - h, o, o, 1, e, e);
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return new BlockStateContainer(this, FACING);
    }

    @Override
    public IBlockState getStateFromMeta(int meta) {
        return this.getDefaultState().withProperty(FACING, EnumFacing.getFront(meta & 7));
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        return state.getValue(FACING).getIndex();
    }

    @Override
    public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
        return this.boxes[state.getValue(FACING).getIndex()];
    }

    @Override
    public boolean isOpaqueCube(IBlockState state) {
        return false;
    }

    @Override
    public boolean isFullCube(IBlockState state) {
        return false;
    }

    @Override
    public BlockFaceShape getBlockFaceShape(IBlockAccess world, IBlockState state, BlockPos pos, EnumFacing face) {
        return BlockFaceShape.UNDEFINED;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public BlockRenderLayer getBlockLayer() {
        return BlockRenderLayer.CUTOUT;
    }

    @Override
    public EnumPushReaction getMobilityFlag(IBlockState state) {
        return EnumPushReaction.DESTROY;
    }

    // ---- опора: блок позаду ----
    private static boolean supported(World world, BlockPos pos, EnumFacing facing) {
        BlockPos back = pos.offset(facing.getOpposite());
        return world.getBlockState(back).isSideSolid(world, back, facing);
    }

    @Override
    public boolean canPlaceBlockOnSide(World world, BlockPos pos, EnumFacing side) {
        return super.canPlaceBlockAt(world, pos) && supported(world, pos, side);
    }

    @Override
    public IBlockState getStateForPlacement(World world, BlockPos pos, EnumFacing facing, float hitX, float hitY, float hitZ,
                                            int meta, EntityLivingBase placer, EnumHand hand) {
        return this.getDefaultState().withProperty(FACING, facing);
    }

    @Override
    public void neighborChanged(IBlockState state, World world, BlockPos pos, Block blockIn, BlockPos fromPos) {
        if (!supported(world, pos, state.getValue(FACING))) {
            world.destroyBlock(pos, true);
        }
    }

    // ---- дроп: друза — 4 уламки кіркою (з удачею), інакше 2; бруньки — лише шовковим дотиком ----
    @Override
    public void getDrops(NonNullList<ItemStack> drops, IBlockAccess world, BlockPos pos, IBlockState state, int fortune) {
        if (this.cluster) {
            drops.add(new ItemStack(ModBlocks.AMETHYST_SHARD, 2));
        }
    }

    @Override
    public void harvestBlock(World world, EntityPlayer player, BlockPos pos, IBlockState state, TileEntity te, ItemStack stack) {
        if (this.cluster && !world.isRemote && EnchantmentHelper.getEnchantmentLevel(Enchantments.SILK_TOUCH, stack) == 0
                && stack.getItem().getToolClasses(stack).contains("pickaxe")) {
            player.addStat(net.minecraft.stats.StatList.getBlockStats(this));
            player.addExhaustion(0.005F);
            int fortune = EnchantmentHelper.getEnchantmentLevel(Enchantments.FORTUNE, stack);
            int mult = fortune > 0 ? Math.max(0, world.rand.nextInt(fortune + 2) - 1) + 1 : 1;
            spawnAsEntity(world, pos, new ItemStack(ModBlocks.AMETHYST_SHARD, 4 * mult));
            return;
        }
        super.harvestBlock(world, player, pos, state, te, stack);
    }

    @Override
    public boolean canSilkHarvest(World world, BlockPos pos, IBlockState state, EntityPlayer player) {
        return true;
    }

    @Override
    public int quantityDropped(Random random) {
        return 0;
    }
}

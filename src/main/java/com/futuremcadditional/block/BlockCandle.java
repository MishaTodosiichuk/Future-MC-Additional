package com.futuremcadditional.block;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.EnumPushReaction;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Свічка: 1-4 у блоці (ПКМ свічкою того ж кольору додає ще одну).
 * Запалюється кресалом або вогняним зарядом, гаситься ПКМ порожньою рукою.
 * Світло 3 / 6 / 9 / 12 залежно від кількості, як у ванілі.
 */
public class BlockCandle extends Block {
    public static final PropertyInteger CANDLES = PropertyInteger.create("candles", 1, 4);
    public static final PropertyBool LIT = PropertyBool.create("lit");

    private static final AxisAlignedBB[] AABB = {
            box(7, 0, 7, 9, 6, 9), box(5, 0, 6, 11, 6, 9), box(5, 0, 6, 10, 6, 11), box(5, 0, 5, 11, 6, 10) };
    /** Положення ґнотів (звідки йде полум'я) для 1-4 свічок, як у ванілі. */
    private static final double[][][] WICKS = {
            { { 0.5, 0.5, 0.5 } },
            { { 0.375, 0.44, 0.5 }, { 0.625, 0.5, 0.44 } },
            { { 0.5, 0.313, 0.625 }, { 0.375, 0.44, 0.5 }, { 0.56, 0.5, 0.44 } },
            { { 0.44, 0.313, 0.56 }, { 0.625, 0.44, 0.56 }, { 0.375, 0.44, 0.375 }, { 0.56, 0.5, 0.375 } } };

    private Block cake;

    public BlockCandle() {
        super(Material.CIRCUITS);
        this.setSoundType(SoundType.CLOTH);
        this.setDefaultState(this.blockState.getBaseState().withProperty(CANDLES, 1).withProperty(LIT, false));
    }

    public static AxisAlignedBB box(double x1, double y1, double z1, double x2, double y2, double z2) {
        return new AxisAlignedBB(x1 / 16, y1 / 16, z1 / 16, x2 / 16, y2 / 16, z2 / 16);
    }

    public void setCake(Block cake) {
        this.cake = cake;
    }

    /** Торт з цією свічкою. */
    public Block getCake() {
        return this.cake;
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return new BlockStateContainer(this, CANDLES, LIT);
    }

    @Override
    public IBlockState getStateFromMeta(int meta) {
        return this.getDefaultState().withProperty(CANDLES, (meta & 3) + 1).withProperty(LIT, (meta & 4) != 0);
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        return (state.getValue(CANDLES) - 1) | (state.getValue(LIT) ? 4 : 0);
    }

    @Override
    @SuppressWarnings("deprecation")
    public int getLightValue(IBlockState state) {
        return state.getValue(LIT) ? 3 * state.getValue(CANDLES) : 0;
    }

    @Override
    @SuppressWarnings("deprecation")
    public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
        return AABB[state.getValue(CANDLES) - 1];
    }

    @Override
    public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player, EnumHand hand,
                                    EnumFacing facing, float hitX, float hitY, float hitZ) {
        ItemStack stack = player.getHeldItem(hand);
        if (!state.getValue(LIT)) {
            if (!isIgniter(stack) || !player.canPlayerEdit(pos, facing, stack)) {
                return false;
            }
            useIgniter(world, pos, player, stack);
            if (!world.isRemote) {
                world.setBlockState(pos, state.withProperty(LIT, true), 3);
            }
            return true;
        }
        if (stack.isEmpty() && hand == EnumHand.MAIN_HAND && player.canPlayerEdit(pos, facing, stack)) {
            extinguish(world, pos, player, WICKS[state.getValue(CANDLES) - 1]);
            if (!world.isRemote) {
                world.setBlockState(pos, state.withProperty(LIT, false), 3);
            }
            return true;
        }
        return false;
    }

    // ---------------- спільне для свічок і тортів зі свічкою ----------------

    static boolean isIgniter(ItemStack stack) {
        return stack.getItem() == Items.FLINT_AND_STEEL || stack.getItem() == Items.FIRE_CHARGE;
    }

    static void useIgniter(World world, BlockPos pos, EntityPlayer player, ItemStack stack) {
        if (stack.getItem() == Items.FLINT_AND_STEEL) {
            world.playSound(player, pos, SoundEvents.ITEM_FLINTANDSTEEL_USE, SoundCategory.BLOCKS, 1.0F,
                    world.rand.nextFloat() * 0.4F + 0.8F);
            if (!world.isRemote) {
                stack.damageItem(1, player);
            }
        } else {
            world.playSound(player, pos, SoundEvents.ITEM_FIRECHARGE_USE, SoundCategory.BLOCKS, 1.0F,
                    (world.rand.nextFloat() - world.rand.nextFloat()) * 0.2F + 1.0F);
            if (!world.isRemote && !player.capabilities.isCreativeMode) {
                stack.shrink(1);
            }
        }
    }

    static void extinguish(World world, BlockPos pos, EntityPlayer player, double[][] wicks) {
        world.playSound(player, pos, com.futuremcadditional.registry.ModSounds.get("block.candle.extinguish"), SoundCategory.BLOCKS, 1.0F, 1.0F);
        for (double[] w : wicks) {
            world.spawnParticle(EnumParticleTypes.SMOKE_NORMAL, pos.getX() + w[0], pos.getY() + w[1], pos.getZ() + w[2],
                    0.0D, 0.1D, 0.0D);
        }
    }

    @SideOnly(Side.CLIENT)
    static void flames(World world, BlockPos pos, Random rand, double[][] wicks) {
        for (double[] w : wicks) {
            double x = pos.getX() + w[0], y = pos.getY() + w[1], z = pos.getZ() + w[2];
            float f = rand.nextFloat();
            if (f < 0.3F) {
                world.spawnParticle(EnumParticleTypes.SMOKE_NORMAL, x, y, z, 0.0D, 0.0D, 0.0D);
                if (f < 0.17F && com.futuremcadditional.ModConfig.ambientSounds) { // потріскування, як у 26.4 (AbstractCandleBlock.addParticlesAndSound)
                    world.playSound(x + 0.5D, y + 0.5D, z + 0.5D, com.futuremcadditional.registry.ModSounds.get("block.candle.ambient"),
                            SoundCategory.BLOCKS, 1.0F + rand.nextFloat(), rand.nextFloat() * 0.7F + 0.3F, false);
                }
            }
            world.spawnParticle(EnumParticleTypes.FLAME, x, y, z, 0.0D, 0.0D, 0.0D);
        }
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void randomDisplayTick(IBlockState state, World world, BlockPos pos, Random rand) {
        if (state.getValue(LIT)) {
            flames(world, pos, rand, WICKS[state.getValue(CANDLES) - 1]);
        }
    }

    // ---------------- опора / випадіння ----------------

    /** Свічка стоїть на твердому верху або на "стовпчику" (паркан, мур), як у ванілі. */
    private static boolean canStandOn(IBlockAccess world, BlockPos below) {
        BlockFaceShape shape = world.getBlockState(below).getBlockFaceShape(world, below, EnumFacing.UP);
        return shape != BlockFaceShape.UNDEFINED && shape != BlockFaceShape.BOWL;
    }

    @Override
    public boolean canPlaceBlockAt(World world, BlockPos pos) {
        return super.canPlaceBlockAt(world, pos) && !world.getBlockState(pos).getMaterial().isLiquid()
                && canStandOn(world, pos.down());
    }

    @Override
    @SuppressWarnings("deprecation")
    public void neighborChanged(IBlockState state, World world, BlockPos pos, Block blockIn, BlockPos fromPos) {
        if (!canStandOn(world, pos.down())) {
            this.dropBlockAsItem(world, pos, state, 0);
            world.setBlockToAir(pos);
        }
    }

    @Override
    public Item getItemDropped(IBlockState state, Random rand, int fortune) {
        return Item.getItemFromBlock(this);
    }

    @Override
    public int quantityDropped(IBlockState state, int fortune, Random random) {
        return state.getValue(CANDLES);
    }

    @Override
    public int damageDropped(IBlockState state) {
        return 0;
    }

    @Override
    @SuppressWarnings("deprecation")
    public EnumPushReaction getMobilityFlag(IBlockState state) {
        return EnumPushReaction.DESTROY;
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

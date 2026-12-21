package com.futuremcadditional.block;

import java.util.Random;

import com.futuremcadditional.registry.ModBlocks;

import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.NonNullList;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Квітковий горщик із рослиною мода. Список рослин ванільного горщика сталий, тож, як і в 26.x, кожна рослина — окремий
 * блок: ним стає порожній ванільний горщик (див. ModEvents.onPotPlant), а вийнята рослина повертає ванільний.
 */
public class BlockPotted extends Block {
    private static final AxisAlignedBB BOX = BlockCandle.box(5, 0, 5, 11, 6, 11);
    private final Block plant;

    public BlockPotted(Block plant) {
        super(Material.CIRCUITS);
        this.plant = plant;
        this.setSoundType(SoundType.STONE);
        this.setTickRandomly(plant instanceof BlockEyeblossom);
    }

    public Block getPlant() {
        return this.plant;
    }

    @Override
    public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player, EnumHand hand,
                                    EnumFacing facing, float hitX, float hitY, float hitZ) {
        ItemStack out = new ItemStack(this.plant);
        if (!world.isRemote) {
            world.setBlockState(pos, Blocks.FLOWER_POT.getDefaultState(), 3);
            if (player.getHeldItem(hand).isEmpty()) {
                player.setHeldItem(hand, out);
            } else if (!player.addItemStackToInventory(out)) {
                player.dropItem(out, false);
            }
        }
        return true;
    }

    /** Очоцвіт у горщику теж розплющується вночі й заплющується вдень. */
    @Override
    public void randomTick(World world, BlockPos pos, IBlockState state, Random rand) {
        if (!world.provider.isSurfaceWorld()) {
            return;
        }
        boolean open = this.plant == ModBlocks.OPEN_EYEBLOSSOM, night = world.calculateSkylightSubtracted(1.0F) >= 4;
        if (night != open) {
            world.setBlockState(pos, ModBlocks.POTTED.get(open ? ModBlocks.CLOSED_EYEBLOSSOM : ModBlocks.OPEN_EYEBLOSSOM).getDefaultState(), 3);
            world.playSound(null, pos, com.futuremcadditional.registry.ModSounds.get(open ? "block.eyeblossom.close" : "block.eyeblossom.open"),
                    SoundCategory.BLOCKS, 1.0F, 1.0F);
        }
    }

    @Override
    public void getDrops(NonNullList<ItemStack> drops, IBlockAccess world, BlockPos pos, IBlockState state, int fortune) {
        drops.add(new ItemStack(Items.FLOWER_POT));
        drops.add(new ItemStack(this.plant));
    }

    @Override
    public Item getItemDropped(IBlockState state, Random rand, int fortune) {
        return Items.FLOWER_POT;
    }

    @Override
    public boolean canSilkHarvest(World world, BlockPos pos, IBlockState state, EntityPlayer player) {
        return false;
    }

    @Override
    public ItemStack getItem(World world, BlockPos pos, IBlockState state) {
        return new ItemStack(this.plant);
    }

    private static boolean supported(World world, BlockPos pos) {
        IBlockState below = world.getBlockState(pos.down());
        return below.isTopSolid() || below.getBlockFaceShape(world, pos.down(), EnumFacing.UP) == BlockFaceShape.SOLID;
    }

    @Override
    public boolean canPlaceBlockAt(World world, BlockPos pos) {
        return super.canPlaceBlockAt(world, pos) && supported(world, pos);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void neighborChanged(IBlockState state, World world, BlockPos pos, Block block, BlockPos from) {
        if (!supported(world, pos)) {
            this.dropBlockAsItem(world, pos, state, 0);
            world.setBlockToAir(pos);
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
        return BOX;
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

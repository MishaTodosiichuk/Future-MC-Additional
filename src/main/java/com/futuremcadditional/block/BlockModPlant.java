package com.futuremcadditional.block;

import java.util.Collections;
import java.util.List;
import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.IGrowable;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.common.IShearable;

/**
 * Суха трава (низька / висока) і кущ. Як і у ванілі, випадають лише від ножиць або шовкового дотику;
 * кістяне борошно розсаджує поруч ще одну таку ж рослину.
 */
public class BlockModPlant extends BlockModBush implements IShearable, IGrowable {
    private final AxisAlignedBB box;
    private final boolean dry;
    private final boolean replaceable;

    /** @param dry росте й на піску / теракоті */
    public BlockModPlant(AxisAlignedBB box, boolean dry, boolean replaceable) {
        super(Material.PLANTS, SoundType.PLANT);
        this.box = box;
        this.dry = dry;
        this.replaceable = replaceable;
    }

    /**
     * Суха трава в пустелі: шум вітру, як AmbientDesertBlockSoundsPlayer.playAmbientDryGrassSounds у 26.4
     * (1/200 за тік відображення, під травою два блоки піску чи теракоти; звучить у гравця, без загасання).
     */
    @Override
    @net.minecraftforge.fml.relauncher.SideOnly(net.minecraftforge.fml.relauncher.Side.CLIENT)
    public void randomDisplayTick(IBlockState state, World world, BlockPos pos, Random rand) {
        if ((this == com.futuremcadditional.registry.ModBlocks.SHORT_DRY_GRASS || this == com.futuremcadditional.registry.ModBlocks.TALL_DRY_GRASS)
                && rand.nextInt(200) == 0 && com.futuremcadditional.ModConfig.ambientSounds
                && desertGround(world.getBlockState(pos.down())) && desertGround(world.getBlockState(pos.down(2)))) {
            com.futuremcadditional.FutureMCAdditional.proxy.playAtPlayer(
                    com.futuremcadditional.registry.ModSounds.get("block.dry_grass.ambient"), net.minecraft.util.SoundCategory.AMBIENT);
        }
    }

    /** Тег triggers_ambient_desert_dry_vegetation_block_sounds: пісок (і червоний), теракота. */
    private static boolean desertGround(IBlockState state) {
        Block b = state.getBlock();
        return b == Blocks.SAND || b == Blocks.HARDENED_CLAY || b == Blocks.STAINED_HARDENED_CLAY;
    }

    @Override
    protected boolean canPlaceOn(IBlockAccess world, BlockPos below, IBlockState state) {
        Block b = state.getBlock();
        if (this.dry && (b == Blocks.SAND || b == Blocks.HARDENED_CLAY || b == Blocks.STAINED_HARDENED_CLAY)) {
            return true;
        }
        return isGrassSoil(world, below, state);
    }

    @Override
    @SuppressWarnings("deprecation")
    public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
        return this.box.offset(state.getOffset(source, pos));
    }

    @Override
    public Block.EnumOffsetType getOffsetType() {
        return Block.EnumOffsetType.XZ;
    }

    @Override
    public boolean isReplaceable(IBlockAccess world, BlockPos pos) {
        return this.replaceable;
    }

    @Override
    public Item getItemDropped(IBlockState state, Random rand, int fortune) {
        return Items.AIR;
    }

    @Override
    public boolean canSilkHarvest(World world, BlockPos pos, IBlockState state, EntityPlayer player) {
        return true;
    }

    @Override
    public boolean isShearable(ItemStack item, IBlockAccess world, BlockPos pos) {
        return true;
    }

    @Override
    public List<ItemStack> onSheared(ItemStack item, IBlockAccess world, BlockPos pos, int fortune) {
        return Collections.singletonList(new ItemStack(this));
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
        for (int i = 0; i < 8; i++) {
            BlockPos p = pos.add(rand.nextInt(5) - 2, rand.nextInt(3) - 1, rand.nextInt(5) - 2);
            if (world.isAirBlock(p) && this.canPlaceBlockAt(world, p)) {
                world.setBlockState(p, this.getDefaultState(), 3);
                return;
            }
        }
    }
}

package com.futuremcadditional.block;

import java.util.Random;

import com.futuremcadditional.registry.ModBlocks;

import net.minecraft.block.Block;
import net.minecraft.block.BlockDoublePlant;
import net.minecraft.block.BlockTallGrass;
import net.minecraft.block.IGrowable;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.common.EnumPlantType;
import net.minecraftforge.common.IPlantable;

/**
 * Мох / блідий мох. Кістяне борошно поширює мох на камінь і землю навколо
 * та вирощує килимки й траву (як у ванілі 1.17+).
 */
public class BlockMoss extends Block implements IGrowable {
    private final boolean pale;

    public BlockMoss(boolean pale) {
        super(Material.GRASS, pale ? MapColor.SILVER : MapColor.GREEN);
        this.pale = pale;
        this.setSoundType(SoundType.PLANT);
    }

    private Block carpet() {
        return this.pale ? ModBlocks.PALE_MOSS_CARPET : ModBlocks.MOSS_CARPET;
    }

    @Override
    public boolean canSustainPlant(IBlockState state, IBlockAccess world, BlockPos pos, EnumFacing direction, IPlantable plantable) {
        EnumPlantType type = plantable.getPlantType(world, pos.offset(direction));
        return type == EnumPlantType.Plains || super.canSustainPlant(state, world, pos, direction, plantable);
    }

    // ---- кістяне борошно ----
    @Override
    public boolean canGrow(World world, BlockPos pos, IBlockState state, boolean isClient) {
        return world.isAirBlock(pos.up());
    }

    @Override
    public boolean canUseBonemeal(World world, Random rand, BlockPos pos, IBlockState state) {
        return true;
    }

    @Override
    public void grow(World world, Random rand, BlockPos pos, IBlockState state) {
        final int r = 3;
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                boolean edgeX = Math.abs(dx) == r, edgeZ = Math.abs(dz) == r;
                if (edgeX && edgeZ) {
                    continue; // кути
                }
                if ((edgeX || edgeZ) && rand.nextFloat() > 0.6F) {
                    continue; // нерівний край плями
                }
                for (int dy = 1; dy >= -1; dy--) {
                    BlockPos p = pos.add(dx, dy, dz);
                    IBlockState s = world.getBlockState(p);
                    if ((s.getBlock() == this || this.isReplaceable(s)) && world.isAirBlock(p.up())) {
                        world.setBlockState(p, this.getDefaultState(), 2);
                        if (rand.nextFloat() < 0.3F) {
                            this.placeVegetation(world, rand, p.up());
                        }
                        break;
                    }
                }
            }
        }
    }

    private boolean isReplaceable(IBlockState s) {
        Block b = s.getBlock();
        return b == Blocks.STONE || b == Blocks.DIRT || b == Blocks.GRASS || b == Blocks.MYCELIUM
                || b == ModBlocks.DEEPSLATE || b == ModBlocks.TUFF
                || (this.pale && b == ModBlocks.MOSS_BLOCK);
    }

    private void placeVegetation(World world, Random rand, BlockPos pos) {
        int roll = rand.nextInt(this.pale ? 60 : 85);
        if (roll < 25) {
            world.setBlockState(pos, this.carpet().getDefaultState(), 2);
        } else if (roll < 75) {
            world.setBlockState(pos, Blocks.TALLGRASS.getDefaultState()
                    .withProperty(BlockTallGrass.TYPE, BlockTallGrass.EnumType.GRASS), 2);
        } else if (world.isAirBlock(pos.up())) {
            Blocks.DOUBLE_PLANT.placeAt(world, pos, BlockDoublePlant.EnumPlantType.GRASS, 2);
        }
    }
}

package com.futuremcadditional.item;

import com.futuremcadditional.block.BlockCoralWallFan;
import com.futuremcadditional.block.BlockWaterloggable;
import com.futuremcadditional.block.WaterPlants;

import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/** Віяло коралу: на верх блоку — звичайне, на бік блоку — настінне. */
public class ItemCoralFan extends ItemBlock {
    private final Block wallFan;

    public ItemCoralFan(Block floorFan, Block wallFan) {
        super(floorFan);
        this.wallFan = wallFan;
    }

    private BlockPos wallTarget(World world, BlockPos pos, EnumFacing facing) {
        if (!facing.getAxis().isHorizontal()) {
            return null;
        }
        BlockPos target = world.getBlockState(pos).getBlock().isReplaceable(world, pos) ? pos : pos.offset(facing);
        if (!world.getBlockState(target).getBlock().isReplaceable(world, target)
                || !BlockCoralWallFan.hasSupport(world, target, facing)) {
            return null;
        }
        return target;
    }

    @Override
    public EnumActionResult onItemUse(EntityPlayer player, World world, BlockPos pos, EnumHand hand, EnumFacing facing,
                                      float hitX, float hitY, float hitZ) {
        if (!facing.getAxis().isHorizontal()) {
            return super.onItemUse(player, world, pos, hand, facing, hitX, hitY, hitZ);
        }
        BlockPos target = this.wallTarget(world, pos, facing);
        ItemStack stack = player.getHeldItem(hand);
        if (target == null || !player.canPlayerEdit(target, facing, stack)) {
            return EnumActionResult.FAIL;
        }
        IBlockState state = this.wallFan.getDefaultState().withProperty(BlockCoralWallFan.FACING, facing)
                .withProperty(BlockWaterloggable.WATERLOGGED, WaterPlants.isWaterSource(world.getBlockState(target)));
        if (world.setBlockState(target, state, 11)) {
            SoundType sound = this.wallFan.getSoundType(state, world, target, player);
            world.playSound(player, target, sound.getPlaceSound(), SoundCategory.BLOCKS,
                    (sound.getVolume() + 1.0F) / 2.0F, sound.getPitch() * 0.8F);
            stack.shrink(1);
        }
        return EnumActionResult.SUCCESS;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public boolean canPlaceBlockOnSide(World world, BlockPos pos, EnumFacing side, EntityPlayer player, ItemStack stack) {
        if (side.getAxis().isHorizontal()) {
            return this.wallTarget(world, pos, side) != null;
        }
        return super.canPlaceBlockOnSide(world, pos, side, player, stack);
    }
}

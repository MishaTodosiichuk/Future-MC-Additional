package com.futuremcadditional.item;

import com.futuremcadditional.registry.ModBlocks;

import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.block.BlockBed;
import net.minecraft.block.SoundType;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** Кладе солом'яне ліжко за тими самими правилами, що й ванільне (ItemBed ставить лише Blocks.BED). */
public class ItemStrawBed extends Item {
    @Override
    public EnumActionResult onItemUse(EntityPlayer player, World world, BlockPos pos, EnumHand hand, EnumFacing side, float hitX, float hitY, float hitZ) {
        if (world.isRemote) {
            return EnumActionResult.SUCCESS;
        }
        if (side != EnumFacing.UP) {
            return EnumActionResult.FAIL;
        }
        BlockPos foot = world.getBlockState(pos).getBlock().isReplaceable(world, pos) ? pos : pos.up();
        EnumFacing facing = player.getHorizontalFacing();
        BlockPos head = foot.offset(facing);
        ItemStack stack = player.getHeldItem(hand);
        if (!player.canPlayerEdit(foot, side, stack) || !player.canPlayerEdit(head, side, stack) || !fits(world, foot) || !fits(world, head)) {
            return EnumActionResult.FAIL;
        }
        IBlockState state = ModBlocks.STRAW_BED.getDefaultState().withProperty(BlockBed.FACING, facing);
        world.setBlockState(foot, state.withProperty(BlockBed.PART, BlockBed.EnumPartType.FOOT), 10);
        world.setBlockState(head, state.withProperty(BlockBed.PART, BlockBed.EnumPartType.HEAD), 10);
        world.notifyNeighborsRespectDebug(foot, ModBlocks.STRAW_BED, false);
        world.notifyNeighborsRespectDebug(head, ModBlocks.STRAW_BED, false);
        SoundType sound = ModBlocks.STRAW_BED.getSoundType(state, world, foot, player);
        world.playSound(null, foot, sound.getPlaceSound(), SoundCategory.BLOCKS, (sound.getVolume() + 1.0F) / 2.0F, sound.getPitch() * 0.8F);
        if (player instanceof EntityPlayerMP) {
            CriteriaTriggers.PLACED_BLOCK.trigger((EntityPlayerMP) player, foot, stack);
        }
        stack.shrink(1);
        return EnumActionResult.SUCCESS;
    }

    private static boolean fits(World world, BlockPos pos) {
        return world.getBlockState(pos).getBlock().isReplaceable(world, pos) && world.getBlockState(pos.down()).isTopSolid();
    }
}

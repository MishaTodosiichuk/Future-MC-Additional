package com.futuremcadditional.item;

import com.futuremcadditional.entity.EntityGlowItemFrame;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** Світляна рамка (1.17): як ItemHangingEntity для рамки, але ставить EntityGlowItemFrame. */
public class ItemGlowItemFrame extends Item {
    @Override
    public EnumActionResult onItemUse(EntityPlayer player, World world, BlockPos pos, EnumHand hand, EnumFacing facing,
                                      float hitX, float hitY, float hitZ) {
        ItemStack stack = player.getHeldItem(hand);
        BlockPos at = pos.offset(facing);
        if (!facing.getAxis().isHorizontal() || !player.canPlayerEdit(at, facing, stack)) {
            return EnumActionResult.FAIL;
        }
        EntityGlowItemFrame frame = new EntityGlowItemFrame(world, at, facing);
        if (frame.onValidSurface()) {
            if (!world.isRemote) {
                frame.playPlaceSound();
                world.spawnEntity(frame);
            }
            stack.shrink(1);
        }
        return EnumActionResult.SUCCESS;
    }
}

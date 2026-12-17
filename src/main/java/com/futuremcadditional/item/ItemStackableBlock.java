package com.futuremcadditional.item;

import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.properties.PropertyInteger;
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

/** Предмет блоку з кількох штук (морський огірок, свічка): ПКМ по такому ж блоку додає ще одну. */
public class ItemStackableBlock extends ItemBlock {
    private final PropertyInteger count;
    private final int max;

    public ItemStackableBlock(Block block, PropertyInteger count) {
        super(block);
        this.count = count;
        this.max = count.getAllowedValues().stream().mapToInt(Integer::intValue).max().getAsInt();
    }

    @Override
    public EnumActionResult onItemUse(EntityPlayer player, World world, BlockPos pos, EnumHand hand, EnumFacing facing,
                                      float hitX, float hitY, float hitZ) {
        BlockPos target = this.findStack(world, pos, facing);
        if (target != null) {
            ItemStack stack = player.getHeldItem(hand);
            IBlockState state = world.getBlockState(target);
            if (!player.canPlayerEdit(target, facing, stack)) {
                return EnumActionResult.FAIL;
            }
            world.setBlockState(target, state.withProperty(this.count, state.getValue(this.count) + 1), 3);
            SoundType sound = this.block.getSoundType(state, world, target, player);
            world.playSound(player, target, sound.getPlaceSound(), SoundCategory.BLOCKS,
                    (sound.getVolume() + 1.0F) / 2.0F, sound.getPitch() * 0.8F);
            stack.shrink(1);
            return EnumActionResult.SUCCESS;
        }
        return super.onItemUse(player, world, pos, hand, facing, hitX, hitY, hitZ);
    }

    /**
     * Клієнт перевіряє це ще до onItemUse: без цього ПКМ по огірку відхилявся
     * (над блоком немає твердої опори) і додати другу штуку було неможливо.
     */
    @Override
    @SideOnly(Side.CLIENT)
    public boolean canPlaceBlockOnSide(World world, BlockPos pos, EnumFacing side, EntityPlayer player, ItemStack stack) {
        return this.findStack(world, pos, side) != null || super.canPlaceBlockOnSide(world, pos, side, player, stack);
    }

    private BlockPos findStack(World world, BlockPos pos, EnumFacing facing) {
        for (BlockPos p : new BlockPos[] { pos, pos.offset(facing) }) {
            IBlockState s = world.getBlockState(p);
            if (s.getBlock() == this.block && s.getValue(this.count) < this.max) {
                return p;
            }
        }
        return null;
    }
}

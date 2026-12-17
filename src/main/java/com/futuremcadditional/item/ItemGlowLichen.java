package com.futuremcadditional.item;

import com.futuremcadditional.block.BlockGlowLichen;

import net.minecraft.block.SoundType;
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

/** Світлолишайник кладеться на грань блоку, по якій клікнули; у ту ж клітинку можна додати ще грані. */
public class ItemGlowLichen extends ItemBlock {
    public ItemGlowLichen(BlockGlowLichen block) {
        super(block);
    }

    /** {позиція, грань} куди лягне лишайник, або null. */
    private Object[] target(World world, BlockPos pos, EnumFacing side) {
        BlockGlowLichen lichen = (BlockGlowLichen) this.block;
        if (world.getBlockState(pos).getBlock() == lichen && lichen.canAddFace(world, pos, side.getOpposite())) {
            return new Object[] { pos, side.getOpposite() };
        }
        if (world.getBlockState(pos).getBlock() != lichen && world.getBlockState(pos).getBlock().isReplaceable(world, pos)) {
            for (EnumFacing f : EnumFacing.values()) {
                if (lichen.canAddFace(world, pos, f)) {
                    return new Object[] { pos, f };
                }
            }
        }
        BlockPos p = pos.offset(side);
        return lichen.canAddFace(world, p, side.getOpposite()) ? new Object[] { p, side.getOpposite() } : null;
    }

    @Override
    public EnumActionResult onItemUse(EntityPlayer player, World world, BlockPos pos, EnumHand hand, EnumFacing facing,
                                      float hitX, float hitY, float hitZ) {
        ItemStack stack = player.getHeldItem(hand);
        Object[] t = this.target(world, pos, facing);
        if (stack.isEmpty() || t == null || !player.canPlayerEdit((BlockPos) t[0], facing, stack)) {
            return EnumActionResult.FAIL;
        }
        BlockPos p = (BlockPos) t[0];
        if (!world.isRemote) {
            ((BlockGlowLichen) this.block).addFace(world, p, (EnumFacing) t[1]);
        }
        SoundType sound = this.block.getSoundType(this.block.getDefaultState(), world, p, player);
        world.playSound(player, p, sound.getPlaceSound(), SoundCategory.BLOCKS, (sound.getVolume() + 1.0F) / 2.0F, sound.getPitch() * 0.8F);
        if (!player.capabilities.isCreativeMode) {
            stack.shrink(1);
        }
        return EnumActionResult.SUCCESS;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public boolean canPlaceBlockOnSide(World world, BlockPos pos, EnumFacing side, EntityPlayer player, ItemStack stack) {
        return this.target(world, pos, side) != null;
    }
}

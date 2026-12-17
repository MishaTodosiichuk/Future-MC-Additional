package com.futuremcadditional.item;

import com.futuremcadditional.block.BlockCaveVines;

import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** Світлоягоди: їжа (2 / 0.1), а клік по блоку, під яким є місце, садить печерні ліани. */
public class ItemGlowBerries extends ItemFood {
    private final BlockCaveVines vines;

    public ItemGlowBerries(BlockCaveVines vines) {
        super(2, 0.1F, false);
        this.vines = vines;
    }

    @Override
    public EnumActionResult onItemUse(EntityPlayer player, World world, BlockPos pos, EnumHand hand, EnumFacing facing,
                                      float hitX, float hitY, float hitZ) {
        ItemStack stack = player.getHeldItem(hand);
        BlockPos target = world.getBlockState(pos).getBlock().isReplaceable(world, pos) ? pos : pos.offset(facing);
        if (!world.getBlockState(target).getBlock().isReplaceable(world, target) || !this.vines.canPlaceBlockAt(world, target)
                || !player.canPlayerEdit(target, facing, stack)) {
            return EnumActionResult.PASS; // далі — звичайне поїдання
        }
        if (!world.isRemote) {
            world.setBlockState(target, this.vines.getDefaultState(), 3);
        }
        SoundType sound = this.vines.getSoundType(this.vines.getDefaultState(), world, target, player);
        world.playSound(player, target, sound.getPlaceSound(), SoundCategory.BLOCKS, (sound.getVolume() + 1.0F) / 2.0F,
                sound.getPitch() * 0.8F);
        if (!player.capabilities.isCreativeMode) {
            stack.shrink(1);
        }
        return EnumActionResult.SUCCESS;
    }

    /** Для перевірок інших модів, що шукають блок за предметом. */
    public Block getBlock() {
        return this.vines;
    }
}

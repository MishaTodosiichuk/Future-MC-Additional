package com.futuremcadditional.item;

import com.futuremcadditional.block.BlockCeilingHangingSign;
import com.futuremcadditional.block.BlockWallHangingSign;
import com.futuremcadditional.tileentity.TileEntityModSign;

import net.minecraft.block.Block;
import net.minecraft.block.BlockStandingSign;
import net.minecraft.block.BlockWallSign;
import net.minecraft.block.SoundType;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;

/**
 * Предмет таблички. Звичайна: верх блоку -> на підлогу, бік -> на стіну.
 * Висяча: низ блоку -> під стелю, бік -> на стіну (на перекладині).
 */
public class ItemModSign extends Item {
    private final Block standing;
    private final Block wall;
    private final boolean hanging;

    public ItemModSign(Block standing, Block wall, boolean hanging) {
        this.standing = standing;
        this.wall = wall;
        this.hanging = hanging;
        this.setMaxStackSize(16);
    }

    @Override
    public EnumActionResult onItemUse(EntityPlayer player, World world, BlockPos pos, EnumHand hand, EnumFacing facing,
                                      float hitX, float hitY, float hitZ) {
        IBlockState clicked = world.getBlockState(pos);
        boolean replaceClicked = clicked.getBlock().isReplaceable(world, pos);
        BlockPos target;
        EnumFacing face = facing;
        if (replaceClicked) {
            target = pos;
            face = this.hanging ? EnumFacing.DOWN : EnumFacing.UP;
        } else {
            target = pos.offset(facing);
        }
        ItemStack stack = player.getHeldItem(hand);
        if (!world.getBlockState(target).getBlock().isReplaceable(world, target) || !player.canPlayerEdit(target, face, stack)) {
            return EnumActionResult.FAIL;
        }

        int rot16 = MathHelper.floor((double) ((180.0F + player.rotationYaw) * 16.0F / 360.0F) + 0.5D) & 15;
        IBlockState state;
        if (!this.hanging) {
            if (face == EnumFacing.DOWN) {
                return EnumActionResult.FAIL;
            }
            if (face == EnumFacing.UP) {
                if (!world.getBlockState(target.down()).getMaterial().isSolid()) {
                    return EnumActionResult.FAIL;
                }
                state = this.standing.getDefaultState().withProperty(BlockStandingSign.ROTATION, rot16);
            } else {
                if (!world.getBlockState(target.offset(face.getOpposite())).getMaterial().isSolid()) {
                    return EnumActionResult.FAIL;
                }
                state = this.wall.getDefaultState().withProperty(BlockWallSign.FACING, face);
            }
        } else {
            if (face == EnumFacing.UP) {
                return EnumActionResult.FAIL;
            }
            if (face == EnumFacing.DOWN) {
                if (!world.getBlockState(target.up()).getMaterial().isSolid()) {
                    return EnumActionResult.FAIL;
                }
                if (!BlockCeilingHangingSign.isAttachedTo(world, target)) {
                    rot16 = ((rot16 + 2) / 4 * 4) & 15; // під повним блоком лише 4 напрямки
                }
                state = this.standing.getDefaultState().withProperty(BlockCeilingHangingSign.ROTATION, rot16);
            } else {
                if (!world.getBlockState(target.offset(face.getOpposite())).getMaterial().isSolid()) {
                    return EnumActionResult.FAIL;
                }
                // табличка перпендикулярна до стіни, лицем до гравця
                float yaw = player.rotationYaw * 0.017453292F;
                double lookX = -MathHelper.sin(yaw);
                double lookZ = MathHelper.cos(yaw);
                EnumFacing look = face.getAxis() == EnumFacing.Axis.X
                        ? (lookZ > 0 ? EnumFacing.SOUTH : EnumFacing.NORTH)
                        : (lookX > 0 ? EnumFacing.EAST : EnumFacing.WEST);
                state = this.wall.getDefaultState().withProperty(BlockWallHangingSign.FACING, look.getOpposite());
            }
        }

        if (world.isRemote) {
            return EnumActionResult.SUCCESS;
        }
        world.setBlockState(target, state, 11);
        SoundType sound = state.getBlock().getSoundType(state, world, target, player);
        world.playSound(null, target, sound.getPlaceSound(), SoundCategory.BLOCKS,
                (sound.getVolume() + 1.0F) / 2.0F, sound.getPitch() * 0.8F);
        TileEntity te = world.getTileEntity(target);
        if (te instanceof TileEntityModSign && !ItemBlock.setTileEntityNBT(world, player, target, stack)) {
            ((TileEntityModSign) te).setPlayer(player);
            // інакше пакет «відкрити редактор» приходить раніше за сам блок: клієнт створює ванільну
            // табличку й показує її замість нашої (найпомітніше у висячої)
            if (player instanceof net.minecraft.entity.player.EntityPlayerMP) {
                ((net.minecraft.entity.player.EntityPlayerMP) player).connection.sendPacket(
                        new net.minecraft.network.play.server.SPacketBlockChange(world, target));
                net.minecraft.network.play.server.SPacketUpdateTileEntity pkt = te.getUpdatePacket();
                if (pkt != null) {
                    ((net.minecraft.entity.player.EntityPlayerMP) player).connection.sendPacket(pkt);
                }
            }
            player.openEditSign((TileEntityModSign) te);
        }
        stack.shrink(1);
        return EnumActionResult.SUCCESS;
    }
}

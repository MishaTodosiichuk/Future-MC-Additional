package com.futuremcadditional.block;

import com.futuremcadditional.FutureMCAdditional;
import com.futuremcadditional.registry.ModBlocks;
import com.futuremcadditional.sign.SignLook;
import com.futuremcadditional.sign.VanillaSignLook;
import com.futuremcadditional.tileentity.TileEntityModSign;

import net.minecraft.block.BlockStandingSign;
import net.minecraft.block.BlockWallSign;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntitySign;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/** Взаємодія з табличками як у 1.20: обидва боки, барвник, світляний мішок, віск (соти). */
@Mod.EventBusSubscriber(modid = FutureMCAdditional.MODID)
public final class SignHelper {

    /** ПКМ по табличці мода: предмет — фарбування/віск, порожня рука — редагування того боку, на який дивишся. */
    public static boolean activate(World world, BlockPos pos, EntityPlayer player, EnumHand hand) {
        // у пригодницькому режимі (allowEdit == false) таблички не змінюються;
        // захист спавну й приватні зони сервер/моди перевіряють ще до виклику onBlockActivated
        if (!player.capabilities.allowEdit) {
            return false;
        }
        TileEntity te = world.getTileEntity(pos);
        if (!(te instanceof TileEntityModSign)) {
            return false;
        }
        TileEntityModSign sign = (TileEntityModSign) te;
        boolean back = !isFront(world.getBlockState(pos), pos, player);
        ItemStack held = player.getHeldItem(hand);
        if (!player.canPlayerEdit(pos, EnumFacing.UP, held)) {
            return false;
        }
        if (!held.isEmpty()) {
            Boolean r = applyItem(world, pos, player, held, sign, back);
            return r != null && r;
        }
        if (sign.isWaxed()) {
            if (world.isRemote) {
                FutureMCAdditional.proxy.spawnGlow(world, pos, 0);
            }
            return true; // навощену табличку не редагують
        }
        if (world.isRemote) {
            return true;
        }
        EntityPlayer editing = sign.getPlayer();
        if (editing != null && editing != player && sign.getIsEditable()) {
            return true; // зараз її редагує інший гравець
        }
        sign.unswap();
        if (back) {
            sign.swapForBack();
        }
        sign.setPlayer(player);
        if (player instanceof EntityPlayerMP) {
            // спершу клієнт має отримати тексти (обміняні для зворотного боку), потім — екран редагування
            ((EntityPlayerMP) player).connection.sendPacket(sign.getUpdatePacket());
        }
        player.openEditSign(sign);
        return true;
    }

    /** Чи гравець перед лицьовим боком таблички. */
    private static boolean isFront(IBlockState state, BlockPos pos, EntityPlayer player) {
        double a = Math.toRadians(-textYaw(state));
        double nx = Math.sin(a), nz = Math.cos(a); // нормаль лицьового боку (так само повертає рендерер)
        double dx = player.posX - (pos.getX() + 0.5D), dz = player.posZ - (pos.getZ() + 0.5D);
        return nx * dx + nz * dz >= 0.0D;
    }

    /** Кут повороту тексту навколо Y (як у рендерерах табличок). */
    static float textYaw(IBlockState state) {
        if (state.getBlock() instanceof BlockCeilingHangingSign) {
            return state.getValue(BlockCeilingHangingSign.ROTATION) * 22.5F;
        }
        if (state.getBlock() instanceof BlockWallHangingSign) {
            return state.getValue(BlockWallHangingSign.FACING).getHorizontalAngle();
        }
        if (state.getBlock() instanceof BlockStandingSign) {
            return state.getValue(BlockStandingSign.ROTATION) * 22.5F;
        }
        if (state.getBlock() instanceof BlockWallSign) {
            return state.getValue(BlockWallSign.FACING).getHorizontalAngle();
        }
        return 0.0F;
    }

    /**
     * Як у 1.20: соти — віск; світляний мішок — текст світиться; барвник — колір тексту. У 1.12 чорнильний мішок і
     * чорний барвник — один предмет: він спершу гасить світіння, а вже потім фарбує в чорний.
     *
     * @return null — предмет до табличок не стосується; false — нічого не змінилось; true — застосовано
     */
    private static Boolean applyItem(World world, BlockPos pos, EntityPlayer player, ItemStack held, SignLook look, boolean back) {
        boolean wax = Copper.isWax(held);
        boolean glowSac = held.getItem() == ModBlocks.GLOW_INK_SAC;
        if (!wax && !glowSac && held.getItem() != Items.DYE) {
            return null;
        }
        if (look.isWaxed()) {
            if (world.isRemote) {
                FutureMCAdditional.proxy.spawnGlow(world, pos, 0);
            }
            return true;
        }
        EnumDyeColor color = look.getColor(back);
        boolean glow = look.isGlowing(back);
        if (glowSac) {
            glow = true;
        } else if (!wax) {
            EnumDyeColor c = EnumDyeColor.byDyeDamage(held.getMetadata());
            if (c == EnumDyeColor.BLACK && glow) {
                glow = false;
            } else {
                color = c;
            }
        }
        if (!wax && color == look.getColor(back) && glow == look.isGlowing(back)) {
            return false; // нічого не зміниться — предмет не витрачаємо
        }
        if (!world.isRemote) {
            look.setLook(back, color, glow, wax);
            world.playSound(null, pos, wax || glowSac ? SoundEvents.ENTITY_SLIME_SQUISH : SoundEvents.ENTITY_ITEMFRAME_ADD_ITEM,
                    SoundCategory.BLOCKS, 1.0F, wax ? 1.2F : 1.0F);
            if (!player.capabilities.isCreativeMode) {
                held.shrink(1);
            }
        } else if (wax) {
            FutureMCAdditional.proxy.spawnGlow(world, pos, 0);
        }
        return true;
    }

    /** Ванільні таблички й таблички Future MC: барвник, світляний мішок, віск (лише лицьовий бік). */
    @SubscribeEvent(priority = net.minecraftforge.fml.common.eventhandler.EventPriority.LOW)
    public static void onRightClick(PlayerInteractEvent.RightClickBlock event) {
        if (com.futuremcadditional.event.Protection.denied(event)) {
            return;
        }
        World world = event.getWorld();
        TileEntity te = world.getTileEntity(event.getPos());
        if (!(te instanceof TileEntitySign) || te instanceof TileEntityModSign || event.getItemStack().isEmpty()) {
            return;
        }
        VanillaSignLook look = te.getCapability(VanillaSignLook.CAP, null);
        EntityPlayer player = event.getEntityPlayer();
        if (look == null || !player.capabilities.allowEdit
                || !player.canPlayerEdit(event.getPos(), event.getFace() == null ? EnumFacing.UP : event.getFace(), event.getItemStack())) {
            return;
        }
        Boolean r = applyItem(world, event.getPos(), player, event.getItemStack(), look, false);
        if (r != null && r) {
            event.setCanceled(true);
            event.setCancellationResult(EnumActionResult.SUCCESS);
        }
    }

    private SignHelper() {}
}

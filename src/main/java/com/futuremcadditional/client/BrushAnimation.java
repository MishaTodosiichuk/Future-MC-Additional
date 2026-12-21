package com.futuremcadditional.client;

import com.futuremcadditional.item.ItemBrush;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms.TransformType;
import net.minecraft.util.EnumHandSide;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.MathHelper;
import net.minecraftforge.client.event.RenderSpecificHandEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/**
 * Помахи щіткою від першої особи (FirstPersonHandsAndItemsRenderer.applyBrushTransform у 26.4). У 1.12 немає
 * анімації BRUSH, тож руку з щіткою, якою чистять, малюємо самі замість ванільної.
 */
public final class BrushAnimation {
    private BrushAnimation() {}

    @SubscribeEvent
    public static void onRenderHand(RenderSpecificHandEvent event) {
        EntityPlayerSP player = Minecraft.getMinecraft().player;
        if (player == null || !(event.getItemStack().getItem() instanceof ItemBrush) || !player.isHandActive()
                || player.getItemInUseCount() <= 0 || player.getActiveHand() != event.getHand()) {
            return;
        }
        event.setCanceled(true);
        EnumHandSide side = event.getHand() == EnumHand.MAIN_HAND ? player.getPrimaryHand() : player.getPrimaryHand().opposite();
        boolean right = side == EnumHandSide.RIGHT;
        float left = player.getItemInUseCount() % 10 - event.getPartialTicks() + 1.0F;
        // один повний помах (туди й назад) за 10 тіків, від -90° до 60°
        float angle = -15.0F + 75.0F * MathHelper.cos((1.0F - left / 10.0F) * 2.0F * (float) Math.PI);
        GlStateManager.pushMatrix();
        // звичайне місце руки (ItemRenderer.transformSideFirstPerson)
        GlStateManager.translate(right ? 0.56F : -0.56F, -0.52F - 0.6F * event.getEquipProgress(), -0.72F);
        if (right) {
            GlStateManager.translate(-0.25F, 0.22F, 0.35F);
            GlStateManager.rotate(-80.0F, 1.0F, 0.0F, 0.0F);
            GlStateManager.rotate(90.0F, 0.0F, 1.0F, 0.0F);
            GlStateManager.rotate(angle, 1.0F, 0.0F, 0.0F);
        } else {
            GlStateManager.translate(0.1F, 0.83F, 0.35F);
            GlStateManager.rotate(-80.0F, 1.0F, 0.0F, 0.0F);
            GlStateManager.rotate(-90.0F, 0.0F, 1.0F, 0.0F);
            GlStateManager.rotate(angle, 1.0F, 0.0F, 0.0F);
            GlStateManager.translate(-0.3F, 0.22F, 0.35F);
        }
        Minecraft.getMinecraft().getItemRenderer().renderItemSide(player, event.getItemStack(),
                right ? TransformType.FIRST_PERSON_RIGHT_HAND : TransformType.FIRST_PERSON_LEFT_HAND, !right);
        GlStateManager.popMatrix();
    }
}

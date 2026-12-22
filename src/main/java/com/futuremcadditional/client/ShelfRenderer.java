package com.futuremcadditional.client;

import com.futuremcadditional.block.BlockShelf;
import com.futuremcadditional.tileentity.TileEntityShelf;

import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;

/** Малює 3 предмети на полиці. */
public class ShelfRenderer extends TileEntitySpecialRenderer<TileEntityShelf> {

    @Override
    public void render(TileEntityShelf te, double x, double y, double z, float partialTicks, int destroyStage, float alpha) {
        if (te.getWorld() == null) {
            return;
        }
        IBlockState state = te.getWorld().getBlockState(te.getPos());
        if (!(state.getBlock() instanceof BlockShelf)) {
            return;
        }
        EnumFacing facing = state.getValue(BlockShelf.FACING);
        boolean begun = false;
        for (int i = 0; i < te.size(); i++) {
            ItemStack stack = te.getStack(i);
            if (stack.isEmpty()) {
                continue;
            }
            if (!begun) { // стан GL — один раз на полицю, а не на кожен предмет
                begun = true;
                GlStateManager.pushAttrib();
                RenderHelper.enableStandardItemLighting();
            }
            GlStateManager.pushMatrix();
            GlStateManager.translate(x + 0.5D, y + 0.5D, z + 0.5D);
            GlStateManager.rotate(180.0F - facing.getHorizontalAngle(), 0.0F, 1.0F, 0.0F);
            // для полиці, що дивиться на північ: слот 0 — схід (+X), задня стінка — +Z
            GlStateManager.translate((1 - i) * 0.3125D, 0.0D, 0.25D);
            GlStateManager.scale(0.3F, 0.3F, 0.3F);
            Minecraft.getMinecraft().getRenderItem().renderItem(stack, ItemCameraTransforms.TransformType.FIXED);
            GlStateManager.popMatrix();
        }
        if (begun) {
            RenderHelper.disableStandardItemLighting();
            GlStateManager.popAttrib();
        }
    }
}

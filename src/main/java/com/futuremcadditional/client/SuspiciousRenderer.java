package com.futuremcadditional.client;

import com.futuremcadditional.block.BlockSuspicious;
import com.futuremcadditional.tileentity.TileEntitySuspicious;

import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;

/** Предмет, що проступає з підозрілого блока під час розчищення (BrushableBlockRenderer у 26.4). */
public class SuspiciousRenderer extends TileEntitySpecialRenderer<TileEntitySuspicious> {
    @Override
    public void render(TileEntitySuspicious te, double x, double y, double z, float partialTicks, int destroyStage, float alpha) {
        ItemStack item = te.getItem();
        EnumFacing dir = te.getHitDirection();
        if (item.isEmpty() || dir == null || te.getWorld() == null) {
            return;
        }
        IBlockState state = te.getWorld().getBlockState(te.getPos());
        if (!(state.getBlock() instanceof BlockSuspicious)) {
            return;
        }
        int dust = state.getValue(BlockSuspicious.DUSTED);
        if (dust <= 0) {
            return;
        }
        float off = dust / 10.0F * 0.75F;
        float tx = 0.5F, ty = 0.0F, tz = 0.5F;
        switch (dir) {
            case EAST: tx = 0.73F + off; break;
            case WEST: tx = 0.25F - off; break;
            case UP: ty = 0.25F + off; break;
            case DOWN: ty = -0.23F - off; break;
            case NORTH: tz = 0.25F - off; break;
            default: tz = 0.73F + off; break; // SOUTH
        }
        GlStateManager.pushMatrix();
        GlStateManager.translate(x + tx, y + 0.5D + ty, z + tz);
        boolean eastWest = dir == EnumFacing.EAST || dir == EnumFacing.WEST;
        GlStateManager.rotate(75.0F + (eastWest ? 90 : 0) + 11, 0.0F, 1.0F, 0.0F);
        GlStateManager.scale(0.5F, 0.5F, 0.5F);
        // світло з боку, який розчищають (усередині блока темно)
        int light = te.getWorld().getCombinedLight(te.getPos().offset(dir), 0);
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, light & 0xFFFF, light >> 16);
        RenderHelper.enableStandardItemLighting();
        Minecraft.getMinecraft().getRenderItem().renderItem(item, ItemCameraTransforms.TransformType.FIXED);
        RenderHelper.disableStandardItemLighting();
        GlStateManager.popMatrix();
    }
}

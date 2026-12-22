package com.futuremcadditional.client;

import java.util.List;

import com.futuremcadditional.block.BlockCeilingHangingSign;
import com.futuremcadditional.block.BlockHangingSignBase;
import com.futuremcadditional.block.BlockWallHangingSign;
import com.futuremcadditional.block.ModStandingSign;
import com.futuremcadditional.block.ModWallSign;
import com.futuremcadditional.registry.ModBlocks;
import com.futuremcadditional.tileentity.TileEntityModSign;

import net.minecraft.block.Block;
import net.minecraft.block.BlockStandingSign;
import net.minecraft.block.BlockWallSign;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiUtilRenderComponents;
import net.minecraft.client.gui.inventory.GuiEditSign;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.util.text.ITextComponent;

/**
 * Малює текст на табличках мода. Саму табличку малює блокова модель з 26.4,
 * а в екрані редагування (де блокова модель не видна) — також і модель.
 */
public class ModSignRenderer extends TileEntitySpecialRenderer<TileEntityModSign> {

    @Override
    public void render(TileEntityModSign te, double x, double y, double z, float partialTicks, int destroyStage, float alpha) {
        if (te.getWorld() == null) {
            return;
        }
        IBlockState state = te.getWorld().getBlockState(te.getPos());
        Block block = state.getBlock();
        boolean hanging = block instanceof BlockHangingSignBase;
        if (!hanging && !(block instanceof ModStandingSign) && !(block instanceof ModWallSign)) {
            return;
        }
        // GuiEditSign викликає рендер саме з такими координатами
        boolean gui = x == -0.5D && y == -0.75D && z == -0.5D
                && Minecraft.getMinecraft().currentScreen instanceof GuiEditSign;
        if (!gui && !SignTextDrawer.inTextRange((x + 0.5D) * (x + 0.5D) + (y + 0.5D) * (y + 0.5D) + (z + 0.5D) * (z + 0.5D))) {
            return; // саму табличку малює блокова модель
        }

        GlStateManager.pushMatrix();
        if (gui) {
            this.renderPreviewModel(block, x, y, z);
        }
        // у редакторі видно лише той бік, що редагується (він завжди в signText — див. TileEntityModSign)
        if (hanging) {
            GlStateManager.translate(x + 0.5D, y + 0.9375D, z + 0.5D);
            float deg = 0.0F;
            if (!gui) {
                deg = block instanceof BlockCeilingHangingSign
                        ? state.getValue(BlockCeilingHangingSign.ROTATION) * 22.5F
                        : state.getValue(BlockWallHangingSign.FACING).getHorizontalAngle();
                GlStateManager.rotate(-deg, 0.0F, 1.0F, 0.0F);
            }
            for (int side = 0; side < (gui ? 1 : 2); side++) {
                if (!gui && !SignTextDrawer.sideVisible(x + 0.5D, z + 0.5D, deg, side == 1, 0.073D)) {
                    continue; // зворотний бік закриває сама табличка
                }
                GlStateManager.pushMatrix();
                if (side == 1) {
                    GlStateManager.rotate(180.0F, 0.0F, 1.0F, 0.0F);
                }
                GlStateManager.translate(0.0F, -0.3125F - 0.32F, 0.073F);
                float s = 0.015625F * 0.9F;
                GlStateManager.scale(s, -s, s);
                this.drawText(te, gui ? te.isSwapped() : side == 1, 9, 60, destroyStage, gui);
                GlStateManager.popMatrix();
            }
        } else {
            GlStateManager.translate(x + 0.5D, y + 0.5D, z + 0.5D);
            boolean standing = block instanceof ModStandingSign;
            float deg = gui ? 0.0F : standing ? state.getValue(BlockStandingSign.ROTATION) * 360 / 16.0F
                    : state.getValue(BlockWallSign.FACING).getHorizontalAngle();
            if (!gui) {
                if (standing) {
                    GlStateManager.rotate(-(state.getValue(BlockStandingSign.ROTATION) * 360) / 16.0F, 0.0F, 1.0F, 0.0F);
                } else {
                    GlStateManager.rotate(-state.getValue(BlockWallSign.FACING).getHorizontalAngle(), 0.0F, 1.0F, 0.0F);
                    GlStateManager.translate(0.0F, -0.3125F, -0.4375F);
                }
            }
            // у настінної таблички зворотний бік притулений до стіни — його не малюємо
            for (int side = 0; side < (standing && !gui ? 2 : 1); side++) {
                // настінна табличка: текст на 0.39 блока позаду центру; стояча — на 0.047 від центру
                if (!gui && !SignTextDrawer.sideVisible(x + 0.5D, z + 0.5D, deg, side == 1, standing ? 0.046666667D : -0.390833333D)) {
                    continue;
                }
                GlStateManager.pushMatrix();
                if (side == 1) {
                    GlStateManager.rotate(180.0F, 0.0F, 1.0F, 0.0F);
                }
                GlStateManager.translate(0.0F, 0.33333334F, 0.046666667F);
                GlStateManager.scale(0.010416667F, -0.010416667F, 0.010416667F);
                this.drawText(te, gui ? te.isSwapped() : side == 1, 10, 90, destroyStage, gui);
                GlStateManager.popMatrix();
            }
        }
        GlStateManager.popMatrix();
    }

    private final String[] lines = new String[4];
    private final int[] widths = new int[4];

    private void drawText(TileEntityModSign te, boolean back, int lineHeight, int maxWidth, int destroyStage, boolean gui) {
        if (destroyStage >= 0) {
            return;
        }
        FontRenderer fr = this.getFontRenderer();
        GlStateManager.glNormal3f(0.0F, 0.0F, -0.010416667F);
        boolean any = false;
        for (int j = 0; j < 4; j++) {
            this.lines[j] = te.getRenderText(back, j, maxWidth, fr);
            this.widths[j] = te.getRenderWidth(back, j, maxWidth, fr);
            any |= !this.lines[j].isEmpty();
        }
        // рядок, що редагується, позначаємо лише на тому боці, який зараз у редакторі (signText)
        int edit = te.getText(back) == te.signText ? te.lineBeingEdited : -1;
        if (any || edit >= 0) {
            EnumDyeColor color = te.getColor(back);
            boolean glow = te.isGlowing(back);
            SignTextDrawer.draw(fr, this.lines, this.widths, lineHeight, edit, color, glow,
                    gui || glow && SignTextDrawer.outlineVisible(te.getPos(), color));
        }
    }

    /** Модель таблички для превʼю в екрані редагування (завжди лицем до гравця). */
    private void renderPreviewModel(Block block, double x, double y, double z) {
        IBlockState display = null;
        for (int i = 0; i < ModBlocks.WOODS.length; i++) {
            if (block == ModBlocks.SIGNS[i] || block == ModBlocks.WALL_SIGNS[i]) {
                display = ModBlocks.SIGNS[i].getDefaultState();
            } else if (block == ModBlocks.HANGING_SIGNS[i] || block == ModBlocks.WALL_HANGING_SIGNS[i]) {
                display = ModBlocks.HANGING_SIGNS[i].getDefaultState();
            }
        }
        if (display == null) {
            return;
        }
        this.bindTexture(TextureMap.LOCATION_BLOCKS_TEXTURE);
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, z);
        // renderModelBrightness сам повертає модель на 90° навколо кута блока (так ваніль малює блоки
        // в руках ендермена) — компенсуємо, інакше дошку видно ребром і зміщеною на блок
        GlStateManager.rotate(-90.0F, 0.0F, 1.0F, 0.0F);
        GlStateManager.disableCull();
        Minecraft.getMinecraft().getBlockRendererDispatcher().renderBlockBrightness(display, 1.0F);
        GlStateManager.enableCull();
        GlStateManager.popMatrix();
    }
}

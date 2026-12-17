package com.futuremcadditional.client;

import com.futuremcadditional.FutureMCAdditional;
import com.futuremcadditional.block.BlockLectern;
import com.futuremcadditional.tileentity.TileEntityLectern;

import net.minecraft.block.state.IBlockState;
import net.minecraft.client.model.ModelBook;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;

/** Розкрита книга на кафедрі (як у ванілі 1.14+, текстура з 26.4). */
public class LecternRenderer extends TileEntitySpecialRenderer<TileEntityLectern> {
    private static final ResourceLocation BOOK = new ResourceLocation(FutureMCAdditional.MODID,
            "textures/entity/enchantment/enchanting_table_book.png");
    private final ModelBook model = new ModelBook();

    @Override
    public void render(TileEntityLectern te, double x, double y, double z, float partialTicks, int destroyStage, float alpha) {
        if (te.getWorld() == null || te.getBook().isEmpty()) {
            return;
        }
        IBlockState state = te.getWorld().getBlockState(te.getPos());
        if (!(state.getBlock() instanceof BlockLectern)) {
            return;
        }
        EnumFacing facing = state.getValue(BlockLectern.FACING);
        GlStateManager.pushMatrix();
        GlStateManager.translate(x + 0.5D, y + 1.0625D, z + 0.5D);
        GlStateManager.rotate(-facing.rotateY().getHorizontalAngle(), 0.0F, 1.0F, 0.0F);
        GlStateManager.rotate(67.5F, 0.0F, 0.0F, 1.0F);
        GlStateManager.translate(0.0F, -0.125F, 0.0F);
        this.bindTexture(BOOK);
        GlStateManager.enableCull();
        this.model.render(null, 0.0F, 0.1F, 0.9F, 1.2F, 0.0F, 0.0625F);
        GlStateManager.popMatrix();
    }
}

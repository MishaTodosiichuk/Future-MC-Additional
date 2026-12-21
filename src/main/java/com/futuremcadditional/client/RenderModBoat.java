package com.futuremcadditional.client;

import com.futuremcadditional.FutureMCAdditional;
import com.futuremcadditional.entity.EntityModBoat;
import com.futuremcadditional.registry.ModBlocks;

import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelBoat;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.entity.RenderBoat;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityBoat;
import net.minecraft.util.ResourceLocation;

/** Ванільна модель човна з текстурами 26.4 (розкладка та сама) і скриня з BoatModel.createChestBoatModel. */
public class RenderModBoat extends RenderBoat {
    private static final ResourceLocation[] BOAT = textures("boat"), CHEST_BOAT = textures("chest_boat");

    private static ResourceLocation[] textures(String dir) {
        ResourceLocation[] r = new ResourceLocation[ModBlocks.TREES.length];
        for (int i = 0; i < r.length; i++) {
            r[i] = new ResourceLocation(FutureMCAdditional.MODID, "textures/entity/" + dir + "/" + ModBlocks.TREES[i] + ".png");
        }
        return r;
    }

    public RenderModBoat(RenderManager manager) {
        super(manager);
        this.modelBoat = new Model();
    }

    @Override
    protected ResourceLocation getEntityTexture(EntityBoat entity) {
        return BOAT[((EntityModBoat) entity).getWood()];
    }

    private final class Model extends ModelBoat {
        private final ModelRenderer[] chest;

        Model() {
            ModelBase base = new ModelBase() {};
            this.chest = new ModelRenderer[] { part(base, 76, 12, 8, 12, -2.0F, -5.0F, -6.0F),
                    part(base, 59, 12, 4, 12, -2.0F, -9.0F, -6.0F), part(base, 59, 2, 4, 1, -1.0F, -6.0F, -1.0F) };
        }

        private ModelRenderer part(ModelBase base, int v, int w, int h, int d, float x, float y, float z) {
            ModelRenderer r = new ModelRenderer(base, 0, v).setTextureSize(128, 128);
            r.addBox(0.0F, 0.0F, 0.0F, w, h, d);
            r.setRotationPoint(x, y, z);
            r.rotateAngleY = -(float) Math.PI / 2.0F;
            return r;
        }

        @Override
        public void render(Entity entity, float a, float b, float c, float d, float e, float scale) {
            super.render(entity, a, b, c, d, e, scale); // повертає модель на 90°, далі система координат та сама, що й у 26.x
            EntityModBoat boat = (EntityModBoat) entity;
            if (boat.hasChest()) {
                RenderModBoat.this.bindTexture(CHEST_BOAT[boat.getWood()]);
                for (ModelRenderer r : this.chest) {
                    r.render(scale);
                }
            }
        }
    }
}

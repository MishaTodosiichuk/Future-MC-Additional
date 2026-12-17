package com.futuremcadditional.client;

import java.lang.reflect.Field;

import com.futuremcadditional.FutureMCAdditional;
import com.futuremcadditional.registry.ModBlocks;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.client.renderer.entity.RenderItemFrame;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/** Ванільний рендер рамки, лише з моделями світляної рамки (задня стінка — текстура 26.x). */
@SideOnly(Side.CLIENT)
@Mod.EventBusSubscriber(modid = FutureMCAdditional.MODID, value = Side.CLIENT)
public class RenderGlowItemFrame extends RenderItemFrame {
    static final ModelResourceLocation FRAME = new ModelResourceLocation(FutureMCAdditional.MODID + ":glow_item_frame_entity", "normal");
    static final ModelResourceLocation MAP = new ModelResourceLocation(FutureMCAdditional.MODID + ":glow_item_frame_entity", "map");

    public RenderGlowItemFrame(RenderManager manager) {
        super(manager, Minecraft.getMinecraft().getRenderItem());
        // моделі рамки у RenderItemFrame — приватні final поля (перше — звичайна, друге — для мапи)
        int n = 0;
        for (Field f : RenderItemFrame.class.getDeclaredFields()) {
            if (f.getType() == ModelResourceLocation.class && !java.lang.reflect.Modifier.isStatic(f.getModifiers())) {
                try {
                    f.setAccessible(true);
                    f.set(this, n++ == 0 ? FRAME : MAP);
                } catch (IllegalAccessException e) {
                    FutureMCAdditional.log().warn("Світляна рамка малюватиметься як звичайна: {}", e.toString());
                }
            }
        }
    }

    /** Моделі рамки вантажимо як «варіанти» предмета (мета 1 і 2 ніде не використовуються). */
    @SubscribeEvent
    public static void onModels(ModelRegistryEvent event) {
        ModelLoader.setCustomModelResourceLocation(ModBlocks.GLOW_ITEM_FRAME, 1, FRAME);
        ModelLoader.setCustomModelResourceLocation(ModBlocks.GLOW_ITEM_FRAME, 2, MAP);
    }
}

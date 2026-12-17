package com.futuremcadditional.client;

import java.util.ArrayList;
import java.util.List;

import com.futuremcadditional.FutureMCAdditional;
import com.futuremcadditional.block.BlockKelp;
import com.futuremcadditional.block.BlockSeagrass;
import com.futuremcadditional.block.BlockWaterloggable;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.MinecraftForgeClient;
import net.minecraftforge.client.event.ModelBakeEvent;
import net.minecraftforge.client.model.BakedModelWrapper;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Рослина у воді малюється у два шари: сама рослина в CUTOUT, намальована нами вода (WaterSprite) — у
 * TRANSLUCENT, як справжня вода. Так прозорі грані правильно сортуються, а шейдери (Iris/Devilica) малюють
 * нашу воду програмою води, а не як кольорове скло.
 */
@SideOnly(Side.CLIENT)
@Mod.EventBusSubscriber(modid = FutureMCAdditional.MODID, value = Side.CLIENT)
public class WaterLayerModel extends BakedModelWrapper<IBakedModel> {

    private WaterLayerModel(IBakedModel parent) {
        super(parent);
    }

    /** Блоки, у моделях яких є наша вода; рендеряться і в CUTOUT, і в TRANSLUCENT. */
    public static boolean isWaterBlock(Block block) {
        return block instanceof BlockSeagrass || block instanceof BlockKelp || block instanceof BlockWaterloggable;
    }

    public static boolean renderInLayer(BlockRenderLayer layer) {
        return layer == BlockRenderLayer.CUTOUT || layer == BlockRenderLayer.TRANSLUCENT;
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onBake(ModelBakeEvent event) {
        List<ModelResourceLocation> keys = new ArrayList<>();
        for (ModelResourceLocation key : event.getModelRegistry().getKeys()) {
            if (FutureMCAdditional.MODID.equals(key.getResourceDomain()) && !"inventory".equals(key.getVariant())
                    && isWaterBlock(ForgeRegistries.BLOCKS.getValue(new ResourceLocation(key.getResourceDomain(), key.getResourcePath())))) {
                keys.add(key);
            }
        }
        for (ModelResourceLocation key : keys) {
            event.getModelRegistry().putObject(key, new WaterLayerModel(event.getModelRegistry().getObject(key)));
        }
    }

    /**
     * Шар води — без м'якого світла (AO), як у справжньої води (BlockFluidRenderer освітлює її рівно).
     * Інакше під навісом вода в траві/ламінарії виходила темнішою за сусідню. Рослина (CUTOUT) — з AO, як і раніше.
     */
    @Override
    public boolean isAmbientOcclusion(IBlockState state) {
        return MinecraftForgeClient.getRenderLayer() != BlockRenderLayer.TRANSLUCENT && super.isAmbientOcclusion(state);
    }

    @Override
    public List<BakedQuad> getQuads(IBlockState state, EnumFacing side, long rand) {
        List<BakedQuad> all = this.originalModel.getQuads(state, side, rand);
        BlockRenderLayer layer = MinecraftForgeClient.getRenderLayer();
        if (layer == null || all.isEmpty()) {
            return all; // предмет у руці, частинки руйнування тощо — уся модель
        }
        boolean water = layer == BlockRenderLayer.TRANSLUCENT;
        List<BakedQuad> res = new ArrayList<>(all.size());
        for (BakedQuad q : all) {
            if ((q.getSprite() != null && WaterSprite.NAME.equals(q.getSprite().getIconName())) == water) {
                res.add(q);
            }
        }
        return res;
    }
}

package com.futuremcadditional.client;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import com.futuremcadditional.FutureMCAdditional;

import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.renderer.vertex.VertexFormatElement;
import net.minecraft.util.EnumFacing;
import net.minecraftforge.client.event.ModelBakeEvent;
import net.minecraftforge.client.model.BakedModelWrapper;
import net.minecraftforge.client.model.pipeline.UnpackedBakedQuad;
import net.minecraftforge.client.model.pipeline.VertexTransformer;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Модель, у якій грані з певною текстурою світяться самі (як "light_emission" у 26.x): у них прописано
 * повну яскравість, а конвеєр освітлення Forge бере максимум зі світлом світу. Тож удень вони звичайні,
 * а вночі / у темряві — яскраві. Без конвеєра Forge (OptiFine тощо) просто малюються як звичайні.
 */
@SideOnly(Side.CLIENT)
@Mod.EventBusSubscriber(modid = FutureMCAdditional.MODID, value = Side.CLIENT)
public class EmissiveModel extends BakedModelWrapper<IBakedModel> {
    /** Блоковий lightmap у тих самих одиницях, що й VertexLighterFlat: рівень * 0x20 / 0xFFFF. */
    private static final float FULL = 15 * 0x20 / (float) 0xFFFF;

    private final String sprite;
    private final Map<EnumFacing, List<BakedQuad>> sided = new EnumMap<>(EnumFacing.class);
    private List<BakedQuad> general;

    private EmissiveModel(IBakedModel parent, String sprite) {
        super(parent);
        this.sprite = sprite;
    }

    @SubscribeEvent
    public static void onBake(ModelBakeEvent event) {
        wrap(event, new ModelResourceLocation(FutureMCAdditional.MODID + ":firefly_bush", "normal"),
                FutureMCAdditional.MODID + ":blocks/firefly_bush_emissive");
        wrap(event, new ModelResourceLocation(FutureMCAdditional.MODID + ":open_eyeblossom", "normal"),
                FutureMCAdditional.MODID + ":blocks/open_eyeblossom_emissive");
    }

    private static void wrap(ModelBakeEvent event, ModelResourceLocation key, String sprite) {
        IBakedModel m = event.getModelRegistry().getObject(key);
        if (m != null) {
            event.getModelRegistry().putObject(key, new EmissiveModel(m, sprite));
        }
    }

    @Override
    public List<BakedQuad> getQuads(IBlockState state, EnumFacing side, long rand) {
        // модель статична — перетворюємо раз і кешуємо (на сторону)
        if (side == null) {
            if (this.general == null) {
                this.general = this.convert(this.originalModel.getQuads(state, null, rand));
            }
            return this.general;
        }
        List<BakedQuad> q = this.sided.get(side);
        if (q == null) {
            q = this.convert(this.originalModel.getQuads(state, side, rand));
            this.sided.put(side, q);
        }
        return q;
    }

    private List<BakedQuad> convert(List<BakedQuad> quads) {
        List<BakedQuad> res = new ArrayList<>(quads.size());
        for (BakedQuad q : quads) {
            res.add(q.getSprite() != null && this.sprite.equals(q.getSprite().getIconName()) ? glow(q) : q);
        }
        return res;
    }

    private static BakedQuad glow(BakedQuad quad) {
        UnpackedBakedQuad.Builder builder = new UnpackedBakedQuad.Builder(DefaultVertexFormats.BLOCK);
        VertexTransformer t = new VertexTransformer(builder) {
            @Override
            public void put(int element, float... data) {
                VertexFormatElement e = DefaultVertexFormats.BLOCK.getElement(element);
                if (e.getUsage() == VertexFormatElement.EnumUsage.UV && e.getIndex() == 1) {
                    super.put(element, FULL, FULL);
                } else {
                    super.put(element, data);
                }
            }
        };
        quad.pipe(t);
        return builder.build();
    }
}

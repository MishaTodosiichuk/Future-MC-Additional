package com.futuremcadditional.client;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.function.Function;

import com.futuremcadditional.FutureMCAdditional;

import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.client.resources.data.AnimationMetadataSection;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.event.TextureStitchEvent;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.ObfuscationReflectionHelper;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;

/**
 * Текстура води всередині морських рослин і коралів ("futuremc_additional:blocks/water_still").
 * Копіює кадри й анімацію тієї текстури, якою зараз малюється ванільна вода: Aqua Acrobatics з
 * новими кольорами води малює її власною сірою текстурою, і без цього вода в наших блоках
 * була б темнішою за сусідню (видно на межі з повітрям).
 */
@Mod.EventBusSubscriber(modid = FutureMCAdditional.MODID, value = Side.CLIENT)
public class WaterSprite extends TextureAtlasSprite {
    public static final String NAME = FutureMCAdditional.MODID + ":blocks/water_still";
    private static final ResourceLocation VANILLA = new ResourceLocation("minecraft", "blocks/water_still");
    private static final ResourceLocation AQUA_ACROBATICS = new ResourceLocation("aquaacrobatics", "blocks/water_still");

    private final ResourceLocation source;

    private WaterSprite(ResourceLocation source) {
        super(NAME);
        this.source = source;
    }

    @SubscribeEvent
    public static void onStitch(TextureStitchEvent.Pre event) {
        ResourceLocation src = aquaAcrobaticsNewWater() ? AQUA_ACROBATICS : VANILLA;
        event.getMap().setTextureEntry(new WaterSprite(src));
    }

    /** Чи малює Aqua Acrobatics воду своєю текстурою (ConfigHandler.BlocksConfig.newWaterColors). */
    private static boolean aquaAcrobaticsNewWater() {
        if (!Loader.isModLoaded("aquaacrobatics")) {
            return false;
        }
        try {
            return Class.forName("com.fuzs.aquaacrobatics.config.ConfigHandler$BlocksConfig")
                    .getField("newWaterColors").getBoolean(null);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            FutureMCAdditional.log().warn("Не вдалося прочитати конфіг Aqua Acrobatics: {}", e.toString());
            return false;
        }
    }

    @Override
    public boolean hasCustomLoader(IResourceManager manager, ResourceLocation location) {
        return true;
    }

    @Override
    public Collection<ResourceLocation> getDependencies() {
        return Collections.singletonList(this.source);
    }

    @Override
    public boolean load(IResourceManager manager, ResourceLocation location,
                        Function<ResourceLocation, TextureAtlasSprite> textureGetter) {
        TextureAtlasSprite src = textureGetter.apply(this.source);
        if (src == null || src.getFrameCount() == 0) {
            return true; // помилка: Forge покаже текстуру "missing" і запише це в лог
        }
        this.setIconWidth(src.getIconWidth());
        this.setIconHeight(src.getIconHeight());
        List<int[][]> frames = new ArrayList<>();
        for (int i = 0; i < src.getFrameCount(); i++) {
            // лише базовий рівень; решту рівнів (null) мипмапів згенерує сам TextureMap —
            // generateMipmapData очікує масив довжиною (рівні + 1), як у вже обробленого джерела
            int[][] srcFrame = src.getFrameTextureData(i);
            int[][] frame = new int[srcFrame.length][];
            frame[0] = srcFrame[0].clone();
            frames.add(frame);
        }
        this.setFramesTextureData(frames);
        AnimationMetadataSection anim = ObfuscationReflectionHelper.getPrivateValue(
                TextureAtlasSprite.class, src, "field_110982_k");
        ObfuscationReflectionHelper.setPrivateValue(TextureAtlasSprite.class, this, anim, "field_110982_k");
        return false;
    }
}

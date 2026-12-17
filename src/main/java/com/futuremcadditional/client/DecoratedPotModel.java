package com.futuremcadditional.client;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.futuremcadditional.FutureMCAdditional;
import com.futuremcadditional.block.BlockDecoratedPot;
import com.futuremcadditional.registry.ModBlocks;
import com.futuremcadditional.tileentity.TileEntityDecoratedPot;

import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.block.model.ItemOverrideList;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.vertex.VertexFormatElement;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;
import net.minecraftforge.client.event.ModelBakeEvent;
import net.minecraftforge.client.event.TextureStitchEvent;
import net.minecraftforge.client.model.BakedModelWrapper;
import net.minecraftforge.client.model.pipeline.UnpackedBakedQuad;
import net.minecraftforge.client.model.pipeline.VertexTransformer;
import net.minecraftforge.common.property.IExtendedBlockState;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Модель горщика: бічні грані замінюються узорами черепків (у 26.x це робить DecoratedPotRenderer).
 * Модель «запікається» в чанк, тож горщики з узорами не навантажують рендер щокадру.
 */
@SideOnly(Side.CLIENT)
@Mod.EventBusSubscriber(modid = FutureMCAdditional.MODID, value = Side.CLIENT)
public class DecoratedPotModel extends BakedModelWrapper<IBakedModel> {
    private static final String SIDE = FutureMCAdditional.MODID + ":entity/decorated_pot/decorated_pot_side";
    private static final String DEFAULT_KEY = String.join(",", Collections.nCopies(4, TileEntityDecoratedPot.BRICK));

    /** Кеш квадів за (напрям, грані). */
    private final Map<String, List<BakedQuad>> cache = new java.util.concurrent.ConcurrentHashMap<>(); // чанки будуються в кількох потоках
    /** Для предмета: напрям і грані фіксовані. */
    private final EnumFacing itemFacing;
    private final String itemKey;
    private final ItemOverrideList overrides;

    private DecoratedPotModel(IBakedModel parent, EnumFacing itemFacing, String itemKey) {
        super(parent);
        this.itemFacing = itemFacing;
        this.itemKey = itemKey;
        this.overrides = itemFacing == null ? super.getOverrides() : new ItemOverrideList(Collections.emptyList()) {
            @Override
            public IBakedModel handleItemState(IBakedModel original, ItemStack stack, World world, EntityLivingBase entity) {
                String[] s = stack.hasTagCompound()
                        ? TileEntityDecoratedPot.readSherds(stack.getTagCompound().getCompoundTag("BlockEntityTag")) : null;
                return s == null ? original : DecoratedPotModel.this.forItem(String.join(",", s));
            }
        };
    }

    private final Map<String, DecoratedPotModel> itemModels = new HashMap<>();

    private DecoratedPotModel forItem(String key) {
        return this.itemModels.computeIfAbsent(key, k -> new DecoratedPotModel(this.originalModel, this.itemFacing, k) {
            @Override
            public ItemOverrideList getOverrides() {
                return ItemOverrideList.NONE;
            }
        });
    }

    @SubscribeEvent
    public static void onStitch(TextureStitchEvent.Pre event) {
        for (String n : ModBlocks.SHERDS) {
            event.getMap().registerSprite(new ResourceLocation(FutureMCAdditional.MODID,
                    "entity/decorated_pot/" + n + "_pottery_pattern"));
        }
    }

    @SubscribeEvent
    public static void onBake(ModelBakeEvent event) {
        String id = FutureMCAdditional.MODID + ":decorated_pot";
        for (EnumFacing f : EnumFacing.HORIZONTALS) {
            ModelResourceLocation key = new ModelResourceLocation(id, "facing=" + f.getName());
            IBakedModel m = event.getModelRegistry().getObject(key);
            if (m != null) {
                event.getModelRegistry().putObject(key, new DecoratedPotModel(m, null, null));
            }
        }
        ModelResourceLocation inv = new ModelResourceLocation(id, "inventory");
        IBakedModel m = event.getModelRegistry().getObject(inv);
        if (m != null) {
            // предмет — модель без повороту (як facing=north): лицьова грань дивиться на північ
            event.getModelRegistry().putObject(inv, new DecoratedPotModel(m, EnumFacing.NORTH, DEFAULT_KEY));
        }
    }

    @Override
    public ItemOverrideList getOverrides() {
        return this.overrides;
    }

    /** Вихідна модель повертає з handlePerspective саму себе — тоді наші грані губляться; повертаємо себе. */
    @Override
    public org.apache.commons.lang3.tuple.Pair<? extends IBakedModel, javax.vecmath.Matrix4f> handlePerspective(
            net.minecraft.client.renderer.block.model.ItemCameraTransforms.TransformType type) {
        return org.apache.commons.lang3.tuple.Pair.of(this, this.originalModel.handlePerspective(type).getRight());
    }

    @Override
    public List<BakedQuad> getQuads(IBlockState state, EnumFacing side, long rand) {
        List<BakedQuad> base = this.originalModel.getQuads(state, side, rand);
        if (side != null) {
            return base; // бічні грані тіла горщика не мають cullface — вони в загальному списку
        }
        EnumFacing facing;
        String key;
        if (state == null) {
            facing = this.itemFacing;
            key = this.itemKey;
        } else {
            facing = state.getValue(BlockHorizontal.FACING);
            key = state instanceof IExtendedBlockState ? ((IExtendedBlockState) state).getValue(BlockDecoratedPot.SHERDS) : null;
        }
        if (facing == null || key == null || key.equals(DEFAULT_KEY)) {
            return base;
        }
        String ck = facing.getName() + "|" + key;
        List<BakedQuad> q = this.cache.get(ck);
        if (q == null) {
            q = retexture(base, facing, key.split(","));
            this.cache.put(ck, q);
        }
        return q;
    }

    private static List<BakedQuad> retexture(List<BakedQuad> quads, EnumFacing facing, String[] sides) {
        // facing горщика дивиться на гравця, що його поставив, — це лицьова (передня) грань
        EnumFacing[] at = { facing.getOpposite(), facing.rotateY(), facing.rotateYCCW(), facing }; // задня, ліва, права, передня
        List<BakedQuad> res = new ArrayList<>(quads.size());
        for (BakedQuad q : quads) {
            TextureAtlasSprite to = null;
            if (q.getSprite() != null && SIDE.equals(q.getSprite().getIconName())) {
                for (int i = 0; i < 4 && i < sides.length; i++) {
                    if (at[i] == q.getFace()) {
                        to = pattern(sides[i]);
                    }
                }
            }
            res.add(to == null ? q : swap(q, to));
        }
        return res;
    }

    /** Узор для предмета-черепка (null — цеглина чи невідомий предмет: звичайна грань). */
    private static TextureAtlasSprite pattern(String item) {
        String suffix = "_pottery_sherd";
        ResourceLocation rl = new ResourceLocation(item);
        if (!FutureMCAdditional.MODID.equals(rl.getResourceDomain()) || !rl.getResourcePath().endsWith(suffix)) {
            return null;
        }
        String n = rl.getResourcePath().substring(0, rl.getResourcePath().length() - suffix.length());
        TextureAtlasSprite s = Minecraft.getMinecraft().getTextureMapBlocks()
                .getAtlasSprite(FutureMCAdditional.MODID + ":entity/decorated_pot/" + n + "_pottery_pattern");
        return s == Minecraft.getMinecraft().getTextureMapBlocks().getMissingSprite() ? null : s;
    }

    private static BakedQuad swap(BakedQuad quad, TextureAtlasSprite to) {
        TextureAtlasSprite from = quad.getSprite();
        UnpackedBakedQuad.Builder builder = new UnpackedBakedQuad.Builder(quad.getFormat());
        VertexTransformer t = new VertexTransformer(builder) {
            @Override
            public void put(int element, float... data) {
                VertexFormatElement e = quad.getFormat().getElement(element);
                if (e.getUsage() == VertexFormatElement.EnumUsage.UV && e.getIndex() == 0) {
                    super.put(element, to.getInterpolatedU(from.getUnInterpolatedU(data[0])),
                            to.getInterpolatedV(from.getUnInterpolatedV(data[1])));
                } else {
                    super.put(element, data);
                }
            }
        };
        quad.pipe(t);
        builder.setTexture(to);
        return builder.build();
    }
}

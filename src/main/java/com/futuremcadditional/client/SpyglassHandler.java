package com.futuremcadditional.client;

import javax.vecmath.Matrix4f;

import org.apache.commons.lang3.tuple.Pair;

import com.futuremcadditional.FutureMCAdditional;
import com.futuremcadditional.registry.ModBlocks;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.event.FOVUpdateEvent;
import net.minecraftforge.client.event.ModelBakeEvent;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.model.BakedModelWrapper;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/** Підзорна труба на клієнті: наближення (FOV × 0.1), прицільна рамка, у руці — 3D-модель 26.x. */
@SideOnly(Side.CLIENT)
@Mod.EventBusSubscriber(modid = FutureMCAdditional.MODID, value = Side.CLIENT)
public final class SpyglassHandler {
    private static final ResourceLocation SCOPE = new ResourceLocation(FutureMCAdditional.MODID, "textures/misc/spyglass_scope.png");
    private static final ModelResourceLocation IN_HAND = new ModelResourceLocation(FutureMCAdditional.MODID + ":spyglass_in_hand", "inventory");

    /** Як Hud.scopeScale у 26.x: рамка «наїжджає» з 0.5 до 1.125. */
    private static float scopeScale = 0.5F;
    private static boolean wasScoping;
    /** Скільки ще тіків примусово перераховувати видимі чанки після зміни FOV. */
    private static int cullRefresh;

    private SpyglassHandler() {
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        boolean scoping = isScoping();
        if (scoping != wasScoping) {
            wasScoping = scoping;
            cullRefresh = 10; // FOV плавно змінюється кілька тіків
        }
        if (!scoping) {
            scopeScale = 0.5F;
        }
        // Ваніла (і Celeritas) перераховують видимі чанки лише коли камера рухається чи повертається; після
        // вузького FOV труби частина світу лишалась відсіченою, доки не поворухнеш мишею.
        if (cullRefresh > 0 && mc.renderGlobal != null) {
            cullRefresh--;
            mc.renderGlobal.setDisplayListEntitiesDirty();
        }
    }

    public static boolean isScoping() {
        Minecraft mc = Minecraft.getMinecraft();
        EntityPlayer p = mc.player;
        return p != null && mc.gameSettings.thirdPersonView == 0 && p.isHandActive()
                && p.getActiveItemStack().getItem() == ModBlocks.SPYGLASS;
    }

    @SubscribeEvent
    public static void onFov(FOVUpdateEvent event) {
        if (isScoping()) {
            event.setNewfov(0.1F);
        }
    }

    @SubscribeEvent
    public static void onHand(RenderHandEvent event) {
        if (isScoping()) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onOverlay(RenderGameOverlayEvent.Pre event) {
        if (!isScoping()) {
            return;
        }
        if (event.getType() == RenderGameOverlayEvent.ElementType.CROSSHAIRS) {
            event.setCanceled(true);
        } else if (event.getType() == RenderGameOverlayEvent.ElementType.ALL) {
            scopeScale += (1.125F - scopeScale) * Math.min(1.0F, 0.5F * Minecraft.getMinecraft().getTickLength());
            drawScope(event.getResolution());
        }
    }

    /** Як Hud.extractSpyglassOverlay у 26.x: квадратна рамка по центру, решта екрана чорна. */
    private static void drawScope(ScaledResolution res) {
        double w = res.getScaledWidth_double(), h = res.getScaledHeight_double();
        double sh = Math.min(w, h) * scopeScale, sw = sh;
        double x0 = (w - sw) / 2, y0 = (h - sh) / 2, x1 = x0 + sw, y1 = y0 + sh;
        GlStateManager.disableDepth();
        GlStateManager.depthMask(false);
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,
                GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
        GlStateManager.color(1, 1, 1, 1);
        GlStateManager.disableAlpha();
        Minecraft.getMinecraft().getTextureManager().bindTexture(SCOPE);
        Tessellator t = Tessellator.getInstance();
        BufferBuilder b = t.getBuffer();
        b.begin(7, DefaultVertexFormats.POSITION_TEX);
        b.pos(x0, y1, -90).tex(0, 1).endVertex();
        b.pos(x1, y1, -90).tex(1, 1).endVertex();
        b.pos(x1, y0, -90).tex(1, 0).endVertex();
        b.pos(x0, y0, -90).tex(0, 0).endVertex();
        t.draw();
        {
            GlStateManager.disableTexture2D();
            GlStateManager.color(0, 0, 0, 1);
            b.begin(7, DefaultVertexFormats.POSITION);
            rect(b, 0, y1, w, h);
            rect(b, 0, 0, w, y0);
            rect(b, 0, y0, x0, y1);
            rect(b, x1, y0, w, y1);
            t.draw();
            GlStateManager.enableTexture2D();
        }
        GlStateManager.color(1, 1, 1, 1);
        GlStateManager.enableAlpha();
        GlStateManager.depthMask(true);
        GlStateManager.enableDepth();
    }

    private static void rect(BufferBuilder b, double x0, double y0, double x1, double y1) {
        b.pos(x0, y1, -90).endVertex();
        b.pos(x1, y1, -90).endVertex();
        b.pos(x1, y0, -90).endVertex();
        b.pos(x0, y0, -90).endVertex();
    }

    // ---- третя особа: труба біля ока (HumanoidModel.ArmPose.SPYGLASS у 26.x) ----
    /** Чи гравець, якого зараз малюють, дивиться в трубу (і якою рукою). */
    static net.minecraft.util.EnumHandSide scopingArm;
    static boolean sneaking;

    @SubscribeEvent
    public static void onRenderPlayer(net.minecraftforge.client.event.RenderPlayerEvent.Pre event) {
        EntityPlayer p = event.getEntityPlayer();
        scopingArm = null;
        if (p.isHandActive() && p.getActiveItemStack().getItem() == ModBlocks.SPYGLASS) {
            scopingArm = p.getActiveHand() == net.minecraft.util.EnumHand.MAIN_HAND ? p.getPrimaryHand() : p.getPrimaryHand().opposite();
            sneaking = p.isSneaking();
        }
        installHeadLayer(event.getRenderer());
        net.minecraft.client.model.ModelPlayer model = event.getRenderer().getMainModel();
        if (!(model.bipedRightArm instanceof PosedArm)) {
            model.bipedRightArm = new PosedArm(model, model.bipedRightArm, net.minecraft.util.EnumHandSide.RIGHT, null);
            model.bipedLeftArm = new PosedArm(model, model.bipedLeftArm, net.minecraft.util.EnumHandSide.LEFT, null);
            model.bipedRightArmwear = new PosedArm(model, model.bipedRightArmwear, net.minecraft.util.EnumHandSide.RIGHT, model.bipedRightArm);
            model.bipedLeftArmwear = new PosedArm(model, model.bipedLeftArmwear, net.minecraft.util.EnumHandSide.LEFT, model.bipedLeftArm);
        }
    }

    @SubscribeEvent
    public static void onRenderPlayerPost(net.minecraftforge.client.event.RenderPlayerEvent.Post event) {
        scopingArm = null;
    }

    private static final java.util.Set<Object> PATCHED = java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());

    /** Замінює ванільний LayerHeldItem гравця на наш (лише точний клас ванілі — чужі заміни не чіпаємо). */
    @SuppressWarnings({ "unchecked", "rawtypes" })
    private static void installHeadLayer(net.minecraft.client.renderer.entity.RenderPlayer renderer) {
        if (!PATCHED.add(renderer)) {
            return;
        }
        for (java.lang.reflect.Field f : net.minecraft.client.renderer.entity.RenderLivingBase.class.getDeclaredFields()) {
            if (f.getType() != java.util.List.class) {
                continue;
            }
            try {
                f.setAccessible(true);
                java.util.List layers = (java.util.List) f.get(renderer);
                for (int i = 0; i < layers.size(); i++) {
                    if (layers.get(i).getClass() == net.minecraft.client.renderer.entity.layers.LayerHeldItem.class) {
                        layers.set(i, new HeldLayer(renderer));
                    }
                }
            } catch (IllegalAccessException e) {
                FutureMCAdditional.log().warn("Труба біля ока малюватиметься в руці: {}", e.toString());
            }
        }
    }

    /**
     * Як LayerHeldItem, але труба, у яку дивляться, малюється біля ока — прикріплена до голови
     * (ItemInHandLayer.renderArmWithSpyglass у 26.x).
     */
    private static final class HeldLayer extends net.minecraft.client.renderer.entity.layers.LayerHeldItem {
        private final net.minecraft.client.renderer.entity.RenderLivingBase<?> renderer;

        HeldLayer(net.minecraft.client.renderer.entity.RenderLivingBase<?> renderer) {
            super(renderer);
            this.renderer = renderer;
        }

        @Override
        public void doRenderLayer(net.minecraft.entity.EntityLivingBase e, float limbSwing, float limbSwingAmount, float partialTicks,
                                  float ageInTicks, float netHeadYaw, float headPitch, float scale) {
            boolean rightMain = e.getPrimaryHand() == net.minecraft.util.EnumHandSide.RIGHT;
            net.minecraft.item.ItemStack left = rightMain ? e.getHeldItemOffhand() : e.getHeldItemMainhand();
            net.minecraft.item.ItemStack right = rightMain ? e.getHeldItemMainhand() : e.getHeldItemOffhand();
            if (left.isEmpty() && right.isEmpty()) {
                return;
            }
            GlStateManager.pushMatrix();
            if (this.renderer.getMainModel().isChild) {
                GlStateManager.translate(0.0F, 0.75F, 0.0F);
                GlStateManager.scale(0.5F, 0.5F, 0.5F);
            }
            this.render(e, right, ItemCameraTransforms.TransformType.THIRD_PERSON_RIGHT_HAND, net.minecraft.util.EnumHandSide.RIGHT);
            this.render(e, left, ItemCameraTransforms.TransformType.THIRD_PERSON_LEFT_HAND, net.minecraft.util.EnumHandSide.LEFT);
            GlStateManager.popMatrix();
        }

        private void render(net.minecraft.entity.EntityLivingBase e, net.minecraft.item.ItemStack stack,
                            ItemCameraTransforms.TransformType type, net.minecraft.util.EnumHandSide side) {
            if (stack.isEmpty()) {
                return;
            }
            boolean leftSide = side == net.minecraft.util.EnumHandSide.LEFT;
            GlStateManager.pushMatrix();
            if (e.isSneaking()) {
                GlStateManager.translate(0.0F, 0.2F, 0.0F);
            }
            if (stack.getItem() == ModBlocks.SPYGLASS && e.isHandActive() && e.getActiveItemStack() == stack
                    && this.renderer.getMainModel() instanceof net.minecraft.client.model.ModelBiped) {
                net.minecraft.client.model.ModelRenderer head = ((net.minecraft.client.model.ModelBiped) this.renderer.getMainModel()).bipedHead;
                float x = head.rotateAngleX;
                head.rotateAngleX = Math.max(-(float) Math.PI / 6F, Math.min((float) Math.PI / 2F, x));
                head.postRender(0.0625F);
                head.rotateAngleX = x;
                GlStateManager.translate(0.0F, -0.25F, 0.0F);
                GlStateManager.rotate(180.0F, 0.0F, 1.0F, 0.0F);
                GlStateManager.scale(0.625F, -0.625F, -0.625F);
                GlStateManager.translate((leftSide ? -2.5F : 2.5F) / 16.0F, -0.0625F, 0.0F);
                Minecraft.getMinecraft().getItemRenderer().renderItem(e, stack, ItemCameraTransforms.TransformType.HEAD);
            } else {
                ((net.minecraft.client.model.ModelBiped) this.renderer.getMainModel()).postRenderArm(0.0625F, side);
                GlStateManager.rotate(-90.0F, 1.0F, 0.0F, 0.0F);
                GlStateManager.rotate(180.0F, 0.0F, 1.0F, 0.0F);
                GlStateManager.translate((leftSide ? -1 : 1) / 16.0F, 0.125F, -0.625F);
                Minecraft.getMinecraft().getItemRenderer().renderItemSide(e, stack, type, leftSide);
            }
            GlStateManager.popMatrix();
        }
    }

    /**
     * Рука моделі гравця, що перед малюванням підставляє кути пози труби. Кути з ModelBiped.setRotationAngles
     * пишуться в це ж поле, тож решта анімацій працює як завжди; рукав (armwear) бере кути з руки.
     */
    private static final class PosedArm extends net.minecraft.client.model.ModelRenderer {
        private final net.minecraft.client.model.ModelBiped model;
        private final net.minecraft.util.EnumHandSide side;
        private final net.minecraft.client.model.ModelRenderer source;

        PosedArm(net.minecraft.client.model.ModelBiped model, net.minecraft.client.model.ModelRenderer original,
                 net.minecraft.util.EnumHandSide side, net.minecraft.client.model.ModelRenderer source) {
            super(model);
            model.boxList.remove(this); // конструктор додає себе до списку моделі; оригінал там лишається
            this.model = model;
            this.side = side;
            this.source = source;
            this.cubeList = original.cubeList;
            this.childModels = original.childModels;
            this.mirror = original.mirror;
            this.showModel = original.showModel;
            this.isHidden = original.isHidden;
            this.textureWidth = original.textureWidth;
            this.textureHeight = original.textureHeight;
            this.setRotationPoint(original.rotationPointX, original.rotationPointY, original.rotationPointZ);
            this.offsetX = original.offsetX;
            this.offsetY = original.offsetY;
            this.offsetZ = original.offsetZ;
        }

        private void pose() {
            if (this.source != null) {
                net.minecraft.client.model.ModelBase.copyModelAngles(this.source, this);
                return;
            }
            if (scopingArm != this.side) {
                return;
            }
            float head = this.model.bipedHead.rotateAngleX;
            float x = head - 1.9198622F - (this.side == net.minecraft.util.EnumHandSide.RIGHT && sneaking ? 0.2617994F : 0.0F);
            this.rotateAngleX = Math.max(-2.4F, Math.min(3.3F, x));
            this.rotateAngleY = this.model.bipedHead.rotateAngleY + (this.side == net.minecraft.util.EnumHandSide.RIGHT ? -0.2617994F : 0.2617994F);
            this.rotateAngleZ = 0.0F;
        }

        @Override
        public void render(float scale) {
            this.pose();
            super.render(scale);
        }

        @Override
        public void postRender(float scale) {
            this.pose();
            super.postRender(scale);
        }
    }

    // ---- модель: у руці 3D-труба, в інтерфейсі / на землі / в рамці — плоска іконка ----
    @SubscribeEvent
    public static void onModels(ModelRegistryEvent event) {
        ModelLoader.registerItemVariants(ModBlocks.SPYGLASS, new ResourceLocation(FutureMCAdditional.MODID, "spyglass_in_hand"));
    }

    @SubscribeEvent
    public static void onBake(ModelBakeEvent event) {
        ModelResourceLocation flatKey = new ModelResourceLocation(FutureMCAdditional.MODID + ":spyglass", "inventory");
        IBakedModel flat = event.getModelRegistry().getObject(flatKey);
        IBakedModel hand = event.getModelRegistry().getObject(IN_HAND);
        if (flat != null && hand != null) {
            event.getModelRegistry().putObject(flatKey, new Perspective(flat, hand));
        }
    }

    private static final class Perspective extends BakedModelWrapper<IBakedModel> {
        private final IBakedModel hand;

        Perspective(IBakedModel flat, IBakedModel hand) {
            super(flat);
            this.hand = hand;
        }

        @Override
        public Pair<? extends IBakedModel, Matrix4f> handlePerspective(ItemCameraTransforms.TransformType type) {
            switch (type) {
                case GUI:
                case GROUND:
                case FIXED:
                    return this.originalModel.handlePerspective(type);
                default:
                    return this.hand.handlePerspective(type);
            }
        }
    }
}

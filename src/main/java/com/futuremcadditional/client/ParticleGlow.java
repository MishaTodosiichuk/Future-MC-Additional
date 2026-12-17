package com.futuremcadditional.client;

import java.util.Random;

import com.futuremcadditional.FutureMCAdditional;

import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.Particle;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.client.event.TextureStitchEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/** Сяйво 26.x (wax_on / wax_off / scrape): світиться саме, повільно розлітається від граней блока. */
@SideOnly(Side.CLIENT)
@Mod.EventBusSubscriber(modid = FutureMCAdditional.MODID, value = Side.CLIENT)
public class ParticleGlow extends Particle {
    private static final ResourceLocation TEXTURE = new ResourceLocation(FutureMCAdditional.MODID, "particle/glow");
    public static final float[] WAX_ON = { 0.91F, 0.55F, 0.08F };
    public static final float[] WAX_OFF = { 1.0F, 1.0F, 1.0F };
    public static final float[] SCRAPE = { 0.29F, 0.58F, 0.51F };

    @SubscribeEvent
    public static void onStitch(TextureStitchEvent.Pre event) {
        event.getMap().registerSprite(TEXTURE);
    }

    public ParticleGlow(World world, double x, double y, double z, double mx, double my, double mz, float[] color) {
        super(world, x, y, z, 0.0D, 0.0D, 0.0D);
        this.setParticleTexture(Minecraft.getMinecraft().getTextureMapBlocks().getAtlasSprite(TEXTURE.toString()));
        this.particleRed = color[0];
        this.particleGreen = color[1];
        this.particleBlue = color[2];
        this.motionX = mx;
        this.motionY = my;
        this.motionZ = mz;
        this.particleScale *= 0.75F;
        this.particleMaxAge = 10 + this.rand.nextInt(30);
        this.particleGravity = 0.0F;
        this.canCollide = false;
    }

    /** Як ParticleUtils.spawnParticlesOnBlockFaces у 26.x: 3-5 частинок трохи назовні кожної грані. */
    public static void spawnOnFaces(World world, BlockPos pos, float[] color) {
        Random r = world.rand;
        for (EnumFacing f : EnumFacing.values()) {
            int n = 3 + r.nextInt(3);
            for (int i = 0; i < n; i++) {
                double x = f.getFrontOffsetX() == 0 ? r.nextDouble() : 0.5D + f.getFrontOffsetX() * 0.55D;
                double y = f.getFrontOffsetY() == 0 ? r.nextDouble() : 0.5D + f.getFrontOffsetY() * 0.55D;
                double z = f.getFrontOffsetZ() == 0 ? r.nextDouble() : 0.5D + f.getFrontOffsetZ() * 0.55D;
                double mx = f.getFrontOffsetX() == 0 ? r.nextDouble() * 2.0D - 1.0D : f.getFrontOffsetX();
                double my = f.getFrontOffsetY() == 0 ? r.nextDouble() * 2.0D - 1.0D : f.getFrontOffsetY();
                double mz = f.getFrontOffsetZ() == 0 ? r.nextDouble() * 2.0D - 1.0D : f.getFrontOffsetZ();
                Minecraft.getMinecraft().effectRenderer.addEffect(new ParticleGlow(world, pos.getX() + x, pos.getY() + y,
                        pos.getZ() + z, mx * 0.01D, my * 0.01D, mz * 0.01D, color));
            }
        }
    }

    @Override
    public int getFXLayer() {
        return 1; // спрайт з атласу блоків
    }

    @Override
    public int getBrightnessForRender(float partialTicks) {
        // від світла довкола до повної яскравості, як у GlowParticle
        float t = Math.min(1.0F, (this.particleAge + partialTicks) / this.particleMaxAge);
        int base = super.getBrightnessForRender(partialTicks);
        int block = base & 255;
        int sky = base >> 16 & 255;
        block = Math.min(240, block + (int) (t * 15.0F * 16.0F));
        return sky << 16 | block;
    }

    @Override
    public void onUpdate() {
        this.prevPosX = this.posX;
        this.prevPosY = this.posY;
        this.prevPosZ = this.posZ;
        if (this.particleAge++ >= this.particleMaxAge) {
            this.setExpired();
            return;
        }
        this.move(this.motionX, this.motionY, this.motionZ);
        this.motionX *= 0.96D;
        this.motionY *= 0.96D;
        this.motionZ *= 0.96D;
    }
}

package com.futuremcadditional.client;

import com.futuremcadditional.FutureMCAdditional;

import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;
import net.minecraftforge.client.event.TextureStitchEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/** Зелене полум'я мідного факела (copper_fire_flame з 26.x); поводиться як ванільне ParticleFlame. */
@SideOnly(Side.CLIENT)
@Mod.EventBusSubscriber(modid = FutureMCAdditional.MODID, value = Side.CLIENT)
public class ParticleCopperFlame extends Particle {
    private static final ResourceLocation TEXTURE = new ResourceLocation(FutureMCAdditional.MODID, "particle/copper_fire_flame");
    private final float flameScale;

    @SubscribeEvent
    public static void onStitch(TextureStitchEvent.Pre event) {
        event.getMap().registerSprite(TEXTURE);
    }

    public ParticleCopperFlame(World world, double x, double y, double z) {
        super(world, x, y, z, 0, 0, 0);
        this.motionX = this.motionX * 0.01D;
        this.motionY = this.motionY * 0.01D;
        this.motionZ = this.motionZ * 0.01D;
        this.posX += (this.rand.nextFloat() - this.rand.nextFloat()) * 0.05F;
        this.posY += (this.rand.nextFloat() - this.rand.nextFloat()) * 0.05F;
        this.posZ += (this.rand.nextFloat() - this.rand.nextFloat()) * 0.05F;
        this.flameScale = this.particleScale;
        this.particleRed = this.particleGreen = this.particleBlue = 1.0F;
        this.particleMaxAge = (int) (8.0D / (Math.random() * 0.8D + 0.2D)) + 4;
        this.setParticleTexture(Minecraft.getMinecraft().getTextureMapBlocks().getAtlasSprite(TEXTURE.toString()));
    }

    @Override
    public int getFXLayer() {
        return 1;
    }

    @Override
    public void renderParticle(BufferBuilder buffer, Entity entity, float partialTicks, float rx, float rz, float ryz, float rxy, float rxz) {
        float f = (this.particleAge + partialTicks) / this.particleMaxAge;
        this.particleScale = this.flameScale * (1.0F - f * f * 0.5F);
        super.renderParticle(buffer, entity, partialTicks, rx, rz, ryz, rxy, rxz);
    }

    @Override
    public int getBrightnessForRender(float partialTicks) {
        float f = Math.min(1.0F, Math.max(0.0F, (this.particleAge + partialTicks) / this.particleMaxAge));
        int i = super.getBrightnessForRender(partialTicks);
        int j = i & 255;
        int k = i >> 16 & 255;
        j = Math.min(240, j + (int) (f * 15.0F * 16.0F));
        return j | k << 16;
    }

    @Override
    public void onUpdate() {
        this.prevPosX = this.posX;
        this.prevPosY = this.posY;
        this.prevPosZ = this.posZ;
        if (this.particleAge++ >= this.particleMaxAge) {
            this.setExpired();
        }
        this.move(this.motionX, this.motionY, this.motionZ);
        this.motionX *= 0.96D;
        this.motionY *= 0.96D;
        this.motionZ *= 0.96D;
        if (this.onGround) {
            this.motionX *= 0.7D;
            this.motionZ *= 0.7D;
        }
    }
}

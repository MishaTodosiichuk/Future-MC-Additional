package com.futuremcadditional.client;

import com.futuremcadditional.FutureMCAdditional;

import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;
import net.minecraftforge.client.event.TextureStitchEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/** Світлячок біля куща зі світлячками: повільно літає, яскраво світиться, плавно з'являється і гасне. */
@SideOnly(Side.CLIENT)
@Mod.EventBusSubscriber(modid = FutureMCAdditional.MODID, value = Side.CLIENT)
public class ParticleFirefly extends Particle {
    private static final ResourceLocation TEXTURE = new ResourceLocation(FutureMCAdditional.MODID, "particle/firefly");
    private static final int FADE = 20;

    @SubscribeEvent
    public static void onStitch(TextureStitchEvent.Pre event) {
        event.getMap().registerSprite(TEXTURE);
    }

    public ParticleFirefly(World world, double x, double y, double z) {
        super(world, x, y, z, 0.0D, 0.0D, 0.0D);
        TextureAtlasSprite sprite = Minecraft.getMinecraft().getTextureMapBlocks().getAtlasSprite(TEXTURE.toString());
        this.setParticleTexture(sprite);
        this.particleScale = 0.234375F; // квадрат 0.2 * 0.234375 = 3/64 блоку, тобто 3/4 пікселя
        this.particleMaxAge = 120 + this.rand.nextInt(80);
        this.particleGravity = 0.0F;
        this.canCollide = false;
        this.motionX = (this.rand.nextDouble() - 0.5D) * 0.02D;
        this.motionY = (this.rand.nextDouble() - 0.5D) * 0.01D;
        this.motionZ = (this.rand.nextDouble() - 0.5D) * 0.02D;
        this.particleAlpha = 0.0F;
    }

    @Override
    public int getFXLayer() {
        return 1; // спрайт з атласу блоків
    }

    @Override
    public int getBrightnessForRender(float partialTicks) {
        return 0xF000F0;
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
        if (this.rand.nextInt(20) == 0) { // зрідка змінює напрямок
            this.motionX = (this.rand.nextDouble() - 0.5D) * 0.03D;
            this.motionY = (this.rand.nextDouble() - 0.5D) * 0.015D;
            this.motionZ = (this.rand.nextDouble() - 0.5D) * 0.03D;
        }
        this.move(this.motionX, this.motionY, this.motionZ);
        int left = this.particleMaxAge - this.particleAge;
        this.particleAlpha = Math.min(1.0F, Math.min(this.particleAge, left) / (float) FADE);
    }
}

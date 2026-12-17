package com.futuremcadditional.client;

import net.minecraft.client.particle.Particle;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/** Спора спорової квітки: falling — повільно падає з квітки; інакше — ширяє в повітрі. */
@SideOnly(Side.CLIENT)
public class ParticleSpore extends Particle {
    private final boolean falling;

    public ParticleSpore(World world, double x, double y, double z, boolean falling) {
        super(world, x, y, z, 0.0D, 0.0D, 0.0D);
        this.falling = falling;
        this.setRBGColorF(0.32F, 0.5F, 0.22F);
        this.setParticleTextureIndex(falling ? 112 : 0);
        this.particleScale = falling ? 1.0F : 0.4F + this.rand.nextFloat() * 0.3F;
        this.setSize(0.01F, 0.01F);
        this.canCollide = true;
        if (falling) {
            this.particleGravity = 0.01F;
            this.particleMaxAge = 80 + this.rand.nextInt(40);
            this.motionX = this.motionY = this.motionZ = 0.0D;
        } else {
            this.particleGravity = 0.0F;
            this.particleMaxAge = 100 + this.rand.nextInt(100);
            this.motionX = (this.rand.nextDouble() - 0.5D) * 0.004D;
            this.motionY = -0.002D;
            this.motionZ = (this.rand.nextDouble() - 0.5D) * 0.004D;
        }
    }

    @Override
    public void onUpdate() {
        this.prevPosX = this.posX;
        this.prevPosY = this.posY;
        this.prevPosZ = this.posZ;
        if (this.particleAge++ >= this.particleMaxAge || this.onGround) {
            this.setExpired();
            return;
        }
        this.motionY -= this.particleGravity * 0.1D;
        this.move(this.motionX, this.motionY, this.motionZ);
        if (this.falling) {
            this.motionY *= 0.96D;
        }
    }
}

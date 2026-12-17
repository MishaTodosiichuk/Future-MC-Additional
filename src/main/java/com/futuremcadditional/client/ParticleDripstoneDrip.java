package com.futuremcadditional.client;

import net.minecraft.block.BlockLiquid;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.particle.Particle;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Крапля з кінчика сталактита. Ванільна ParticleDrip у 1.12 одразу зникає, якщо стоїть усередині твердого блоку
 * (а кінчик сталактита — твердий блок), тому тут свій варіант: висить, потім падає, розбивається об землю / рідину.
 */
@SideOnly(Side.CLIENT)
public class ParticleDripstoneDrip extends Particle {
    private final boolean lava;
    private final BlockPos source;
    private int hang = 40;

    public ParticleDripstoneDrip(World world, double x, double y, double z, boolean lava) {
        super(world, x, y, z, 0.0D, 0.0D, 0.0D);
        this.lava = lava;
        this.source = new BlockPos(x, y, z);
        this.motionX = this.motionY = this.motionZ = 0.0D;
        if (lava) {
            this.setRBGColorF(1.0F, 16 / 255F, 4 / 255F);
        } else {
            this.setRBGColorF(0.1F, 0.25F, 1.0F);
        }
        this.setParticleTextureIndex(113);
        this.setSize(0.01F, 0.01F);
        this.particleGravity = 0.06F;
        this.particleMaxAge = 200;
        this.canCollide = true;
    }

    @Override
    public int getBrightnessForRender(float partialTicks) {
        return this.lava ? 0xF000F0 : super.getBrightnessForRender(partialTicks);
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
        if (this.hang > 0) { // крапля набухає на кінчику
            this.hang--;
            this.particleScale = 1.0F + (40 - this.hang) / 80.0F;
            if (this.hang == 0) {
                this.setParticleTextureIndex(112);
                this.particleScale = 1.0F;
            }
            return;
        }
        this.motionY -= this.particleGravity;
        this.move(this.motionX, this.motionY, this.motionZ);
        this.motionX *= 0.98D;
        this.motionY *= 0.98D;
        this.motionZ *= 0.98D;
        BlockPos pos = new BlockPos(this.posX, this.posY, this.posZ);
        if (this.onGround) {
            this.land();
            return;
        }
        if (pos.equals(this.source)) {
            return; // ще у блоці кінчика
        }
        IBlockState state = this.world.getBlockState(pos);
        Material m = state.getMaterial();
        if (m.isLiquid() || m.isSolid()) {
            double top = MathHelper.floor(this.posY) + 1;
            if (state.getBlock() instanceof BlockLiquid) {
                top -= BlockLiquid.getLiquidHeightPercent(state.getValue(BlockLiquid.LEVEL));
            }
            if (this.posY < top) {
                this.land();
            }
        }
    }

    private void land() {
        this.setExpired();
        // як DripstoneFallAndLandParticle у 26.4: тихий плюскіт води чи лави при падінні
        float volume = 0.3F + this.rand.nextFloat() * 0.7F;
        if (com.futuremcadditional.ModConfig.ambientSounds) {
            this.world.playSound(this.posX, this.posY, this.posZ, com.futuremcadditional.registry.ModSounds.get(
                    this.lava ? "block.pointed_dripstone.drip_lava" : "block.pointed_dripstone.drip_water"),
                    net.minecraft.util.SoundCategory.BLOCKS, volume, 1.0F, false);
        }
        if (!this.lava) {
            this.world.spawnParticle(EnumParticleTypes.WATER_SPLASH, this.posX, this.posY + 0.05D, this.posZ, 0.0D, 0.0D, 0.0D);
        } else {
            this.world.spawnParticle(EnumParticleTypes.SMOKE_NORMAL, this.posX, this.posY + 0.05D, this.posZ, 0.0D, 0.0D, 0.0D);
        }
    }
}

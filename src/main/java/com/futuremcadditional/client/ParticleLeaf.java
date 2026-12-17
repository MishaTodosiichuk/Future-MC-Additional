package com.futuremcadditional.client;

import com.futuremcadditional.FutureMCAdditional;

import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.Particle;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;
import net.minecraftforge.client.event.TextureStitchEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Падаючий листок (лише клієнт, сервер про частинки не знає).
 * Пелюстки вишні — дрібні, крутяться і летять за вітром (як у 26.x); листя тополі, блідого дуба та
 * звичайних дерев — більше, повільно гойдається. Наприкінці лягає на землю і тане.
 */
@SideOnly(Side.CLIENT)
@Mod.EventBusSubscriber(modid = FutureMCAdditional.MODID, value = Side.CLIENT)
public class ParticleLeaf extends Particle {
    /** Набір частинок: назва, номер першої текстури, кількість (як у particles/*.json 26.4). */
    private static final String[] SETS = { "cherry", "pale_oak", "yellow_poplar", "orange_poplar", "red_poplar", "leaf" };
    private static final int[] FIRST = { 0, 0, 1, 1, 1, 0 };
    private static final int[] COUNT = { 12, 12, 4, 4, 4, 12 };
    private final boolean petal;
    private final float swayPhase;
    private final float swaySpeed;
    private final double windX;
    private final double windZ;
    private float spin;

    @SubscribeEvent
    public static void onStitch(TextureStitchEvent.Pre event) {
        for (int k = 0; k < SETS.length; k++) {
            for (int i = 0; i < COUNT[k]; i++) {
                event.getMap().registerSprite(new ResourceLocation(FutureMCAdditional.MODID, "particle/" + SETS[k] + "_" + (FIRST[k] + i)));
            }
        }
    }

    public ParticleLeaf(World world, double x, double y, double z, String set) {
        this(world, x, y, z, set, -1);
    }

    /** tint — колір листя (0xRRGGBB) для сірих текстур "leaf", -1 — без підфарбовування. */
    public ParticleLeaf(World world, double x, double y, double z, String set, int tint) {
        super(world, x, y, z, 0.0D, 0.0D, 0.0D);
        this.setParticleTexture(Minecraft.getMinecraft().getTextureMapBlocks()
                .getAtlasSprite(FutureMCAdditional.MODID + ":particle/" + set + "_" + sprite(set, this.rand)));
        if (tint == -1) {
            this.particleRed = this.particleGreen = this.particleBlue = 1.0F;
        } else {
            this.particleRed = (tint >> 16 & 255) / 255.0F;
            this.particleGreen = (tint >> 8 & 255) / 255.0F;
            this.particleBlue = (tint & 255) / 255.0F;
        }
        this.petal = "cherry".equals(set);
        // у 26.x: розмір вишні 0.05/0.075, решти — удвічі більший (півширина квадрата; у 1.12 це 0.1 * particleScale)
        float half = (this.petal ? 1.0F : 2.0F) * (this.rand.nextBoolean() ? 0.05F : 0.075F);
        this.particleScale = half / 0.1F;
        this.particleMaxAge = 300;
        this.particleGravity = 0.0F;
        this.motionX = this.motionZ = 0.0D;
        this.motionY = this.petal ? 0.0D : -0.021D;
        this.swayPhase = this.rand.nextFloat() * 6.28F;
        this.swaySpeed = 0.05F + this.rand.nextFloat() * 0.05F;
        double a = this.rand.nextDouble() * Math.PI * 2.0D;
        this.windX = Math.cos(a);
        this.windZ = Math.sin(a);
        this.spin = (this.rand.nextBoolean() ? -1.0F : 1.0F) * (float) Math.toRadians(30.0D) / 20.0F;
        this.particleAngle = this.rand.nextFloat() * 6.28F;
        this.prevParticleAngle = this.particleAngle;
    }

    private static int sprite(String set, java.util.Random rand) {
        for (int k = 0; k < SETS.length; k++) {
            if (SETS[k].equals(set)) {
                return FIRST[k] + rand.nextInt(COUNT[k]);
            }
        }
        return 0;
    }

    @Override
    public int getFXLayer() {
        return 1; // спрайт з атласу блоків
    }

    @Override
    public void onUpdate() {
        this.prevPosX = this.posX;
        this.prevPosY = this.posY;
        this.prevPosZ = this.posZ;
        this.prevParticleAngle = this.particleAngle;
        if (this.particleAge++ >= this.particleMaxAge) {
            this.setExpired();
            return;
        }
        if (this.onGround) {
            // лежить на землі: останні 20 тіків тане
            this.particleMaxAge = Math.min(this.particleMaxAge, this.particleAge + 20);
            this.particleAlpha = Math.max(0.0F, (this.particleMaxAge - this.particleAge) / 20.0F);
            return;
        }
        if (this.petal) {
            // пелюстка: прискорюється донизу, вітер дедалі сильніше відносить її вбік, вона крутиться
            float life = Math.min(this.particleAge / 300.0F, 1.0F);
            double wind = 0.02D * Math.pow(life, 1.25D) + 0.004D;
            this.motionY = Math.max(this.motionY - 0.00075D, -0.06D);
            this.motionX = this.windX * wind + Math.sin(this.particleAge * 0.15F + this.swayPhase) * 0.004D;
            this.motionZ = this.windZ * wind;
            this.spin += (float) Math.toRadians(this.spin > 0 ? 5.0D : -5.0D) / 400.0F;
            this.particleAngle += this.spin;
        } else {
            float t = this.particleAge * this.swaySpeed + this.swayPhase;
            this.motionX = Math.sin(t) * 0.02D;
            this.motionZ = Math.cos(t * 0.7F) * 0.02D;
            this.motionY = -0.02D;
            this.particleAngle += 0.03F * (float) Math.sin(t);
        }
        this.move(this.motionX, this.motionY, this.motionZ);
    }
}

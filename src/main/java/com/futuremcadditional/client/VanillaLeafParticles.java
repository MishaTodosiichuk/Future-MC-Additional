package com.futuremcadditional.client;

import java.util.Random;

import com.futuremcadditional.FutureMCAdditional;
import com.futuremcadditional.ModConfig;
import com.futuremcadditional.registry.ModBlocks;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Падаюче листя для ванільних дерев (дуб, ялина, береза, джунглі, акація, темний дуб) і мангра, як у 26.x.
 * Тільки клієнт: сервер нічого не рахує і не надсилає. Ванільний клієнт щотіку перебирає ~1300 випадкових
 * блоків навколо гравця (randomDisplayTick); ми робимо ту саму вибірку в 10 разів рідшою, але з шансом ×10 —
 * у середньому стільки ж листочків, як у ванілі (1% на «тік відображення»), за ~130 перевірок блоків за тік.
 */
@SideOnly(Side.CLIENT)
@Mod.EventBusSubscriber(modid = FutureMCAdditional.MODID, value = Side.CLIENT)
public final class VanillaLeafParticles {
    private static final int SAMPLES = 134;
    private static final float CHANCE = 0.1F;
    private static final Random RAND = new Random();
    private static final BlockPos.MutableBlockPos POS = new BlockPos.MutableBlockPos();

    private VanillaLeafParticles() {
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !ModConfig.fallingLeaves) {
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        WorldClient world = mc.world;
        EntityPlayer player = mc.player;
        if (world == null || player == null || mc.isGamePaused() || mc.gameSettings.particleSetting == 2) {
            return; // налаштування «Частинки: мінімум»
        }
        int samples = mc.gameSettings.particleSetting == 1 ? SAMPLES / 2 : SAMPLES;
        int px = (int) Math.floor(player.posX), py = (int) Math.floor(player.posY), pz = (int) Math.floor(player.posZ);
        for (int i = 0; i < samples; i++) {
            if (RAND.nextFloat() >= CHANCE) {
                continue; // шанс — до вибору позиції: 90% вибірок не витрачають шість випадкових чисел
            }
            int r = (i & 1) == 0 ? 16 : 32; // як у ванілі: половина ближче, половина далі
            POS.setPos(px + RAND.nextInt(r) - RAND.nextInt(r), py + RAND.nextInt(r) - RAND.nextInt(r),
                    pz + RAND.nextInt(r) - RAND.nextInt(r));
            if (!world.isBlockLoaded(POS)) {
                continue;
            }
            IBlockState state = world.getBlockState(POS);
            Block block = state.getBlock();
            if (block != Blocks.LEAVES && block != Blocks.LEAVES2 && block != ModBlocks.TREE_LEAVES[1]) {
                continue;
            }
            BlockPos below = POS.down();
            IBlockState b = world.getBlockState(below);
            if (b.isSideSolid(world, below, EnumFacing.UP) || b.getMaterial() == state.getMaterial()) {
                continue; // як у 26.x: лише з нижнього шару крони
            }
            int tint = mc.getBlockColors().colorMultiplier(state, world, POS, 0);
            mc.effectRenderer.addEffect(new ParticleLeaf(world, POS.getX() + RAND.nextDouble(), POS.getY() - 0.05D,
                    POS.getZ() + RAND.nextDouble(), "leaf", tint));
        }
    }
}

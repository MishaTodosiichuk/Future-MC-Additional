package com.futuremcadditional.block;

import java.util.Random;

import com.futuremcadditional.client.ParticleLeaf;

import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/** Листя вишні / мангра / блідого дуба. particle: null — без частинок, інакше назва набору текстур (cherry, pale_oak). */
public class BlockModLeaves extends BlockAzaleaLeaves {
    private final String particle;
    private final int chance;

    public BlockModLeaves(String particle, int chance) {
        this.particle = particle;
        this.chance = chance;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void randomDisplayTick(IBlockState state, World world, BlockPos pos, Random rand) {
        super.randomDisplayTick(state, world, pos, rand);
        if (this.particle == null || rand.nextInt(this.chance) != 0
                || Minecraft.getMinecraft().gameSettings.particleSetting == 2) { // «Частинки: мінімум»
            return;
        }
        BlockPos below = pos.down();
        IBlockState b = world.getBlockState(below);
        if (b.isSideSolid(world, below, EnumFacing.UP) || b.getBlock() instanceof BlockModLeaves) {
            return;
        }
        Minecraft.getMinecraft().effectRenderer.addEffect(new ParticleLeaf(world, pos.getX() + rand.nextDouble(),
                pos.getY() - 0.05D, pos.getZ() + rand.nextDouble(), this.particle));
    }

    /** Наші дерева ширші за ванільні: листя тримається, якщо до колоди не більше RANGE кроків по листю. */
    private static final int RANGE = 7;

    /**
     * Замість BlockLeaves.updateTick (радіус 4 — замалий для крон мангра й блідого дуба).
     * Листя, що лишилося без колоди ще до виправлення, зрідка саме позначає себе для перевірки (ModConfig.recheckOrphanLeaves).
     */
    @Override
    public void updateTick(World world, BlockPos pos, IBlockState state, Random rand) {
        if (world.isRemote || !state.getValue(DECAYABLE)) {
            return;
        }
        if (!state.getValue(CHECK_DECAY)) {
            if (com.futuremcadditional.ModConfig.recheckOrphanLeaves && rand.nextInt(16) == 0) {
                world.setBlockState(pos, state.withProperty(CHECK_DECAY, true), 4);
            }
            return;
        }
        if (!world.isAreaLoaded(pos, RANGE + 1)) {
            return;
        }
        if (hasLog(world, pos)) {
            world.setBlockState(pos, state.withProperty(CHECK_DECAY, false), 4);
        } else {
            this.dropBlockAsItem(world, pos, state, 0);
            world.setBlockToAir(pos);
        }
    }

    /** Пошук у ширину по листю (будь-якому) до блока, що тримає листя. */
    private static boolean hasLog(World world, BlockPos start) {
        java.util.Set<BlockPos> seen = new java.util.HashSet<>();
        java.util.ArrayDeque<BlockPos> queue = new java.util.ArrayDeque<>();
        seen.add(start);
        queue.add(start);
        for (int depth = 0; depth < RANGE && !queue.isEmpty(); depth++) {
            for (int n = queue.size(); n > 0; n--) {
                BlockPos p = queue.poll();
                for (EnumFacing f : EnumFacing.values()) {
                    BlockPos q = p.offset(f);
                    if (!seen.add(q)) {
                        continue;
                    }
                    IBlockState s = world.getBlockState(q);
                    if (s.getBlock().canSustainLeaves(s, world, q)) {
                        return true;
                    }
                    if (s.getBlock().isLeaves(s, world, q)) {
                        queue.add(q);
                    }
                }
            }
        }
        return false;
    }
}

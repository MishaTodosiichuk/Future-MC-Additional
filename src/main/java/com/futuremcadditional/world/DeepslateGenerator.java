package com.futuremcadditional.world;

import java.util.Random;

import com.google.common.base.Predicate;

import com.futuremcadditional.ModConfig;
import com.futuremcadditional.registry.ModBlocks;

import net.minecraft.block.BlockStone;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import net.minecraft.world.WorldType;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;
import net.minecraft.world.gen.IChunkGenerator;
import net.minecraftforge.fml.common.IWorldGenerator;

/**
 * Глибокосланець замість каменю внизу світу й поклади туфу в ньому. Працює останнім з генераторів, коли руди вже на
 * місці; рудам сусідніх чанків, що згенеруються пізніше, глибокосланець і туф не заважають (isReplaceableOreGen).
 */
public class DeepslateGenerator implements IWorldGenerator {
    /** До цієї висоти — суцільно, від неї до TOP — дедалі рідше (у 26.x перехід теж 8 блоків). */
    private static final int FULL = 8, TOP = 16;

    /** Як у WorldGenMinable(TUFF, 40): природний камінь (граніт, діорит, андезит теж), а глибокосланець — через isReplaceableOreGen. */
    private static final Predicate<IBlockState> NATURAL_STONE = s -> s != null && s.getBlock() == Blocks.STONE
            && s.getValue(BlockStone.VARIANT).isNatural();
    private static final int TUFF_SIZE = 40;

    @Override
    public void generate(Random rand, int chunkX, int chunkZ, World world, IChunkGenerator gen, IChunkProvider provider) {
        if (!ModConfig.deepslate || world.provider.getDimension() != 0 || world.getWorldType() == WorldType.FLAT) {
            return;
        }
        IBlockState stone = Blocks.STONE.getDefaultState().withProperty(BlockStone.VARIANT, BlockStone.EnumType.STONE);
        IBlockState deepslate = ModBlocks.DEEPSLATE.getDefaultState();
        int x0 = chunkX * 16 + 8, z0 = chunkZ * 16 + 8;
        Writer out = new Writer(world);
        // той самий порядок обходу й викликів rand, що й раніше, — світ виходить блок у блок однаковий
        for (int dx = 0; dx < 16; dx++) {
            for (int dz = 0; dz < 16; dz++) {
                int x = x0 + dx, z = z0 + dz;
                ExtendedBlockStorage es = out.section(x, 0, z);
                if (es == Chunk.NULL_BLOCK_STORAGE) {
                    continue; // нижня секція порожня — каменю там немає
                }
                for (int y = 1; y < TOP; y++) {
                    if (es.get(x & 15, y, z & 15) == stone && (y <= FULL || rand.nextInt(TOP - FULL) >= y - FULL)) {
                        out.set(es, x, y, z, stone, deepslate);
                    }
                }
            }
        }
        for (int i = 0; i < 2; i++) { // як WorldGenMinable: сам додає 8 до x і z
            tuff(out, rand, chunkX * 16 + rand.nextInt(16), rand.nextInt(TOP), chunkZ * 16 + rand.nextInt(16));
        }
        out.finish();
    }

    /** Один поклад туфу, як new WorldGenMinable(TUFF, 40).generate(world, rand, pos) (для ігрового тесту). */
    public static void placeTuff(World world, Random rand, BlockPos pos) {
        Writer out = new Writer(world);
        tuff(out, rand, pos.getX(), pos.getY(), pos.getZ());
        out.finish();
    }

    /** Копія WorldGenMinable.generate (ті самі виклики rand), але пише просто в секції чанків. */
    private static void tuff(Writer out, Random rand, int px, int py, int pz) {
        IBlockState tuff = ModBlocks.TUFF.getDefaultState();
        int n = TUFF_SIZE;
        float f = rand.nextFloat() * (float) Math.PI;
        double d0 = (float) (px + 8) + MathHelper.sin(f) * (float) n / 8.0F;
        double d1 = (float) (px + 8) - MathHelper.sin(f) * (float) n / 8.0F;
        double d2 = (float) (pz + 8) + MathHelper.cos(f) * (float) n / 8.0F;
        double d3 = (float) (pz + 8) - MathHelper.cos(f) * (float) n / 8.0F;
        double d4 = py + rand.nextInt(3) - 2;
        double d5 = py + rand.nextInt(3) - 2;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int i = 0; i < n; i++) {
            float f1 = (float) i / (float) n;
            double d6 = d0 + (d1 - d0) * f1, d7 = d4 + (d5 - d4) * f1, d8 = d2 + (d3 - d2) * f1;
            double d9 = rand.nextDouble() * n / 16.0D;
            double d10 = (MathHelper.sin((float) Math.PI * f1) + 1.0F) * d9 + 1.0D;
            double d11 = (MathHelper.sin((float) Math.PI * f1) + 1.0F) * d9 + 1.0D;
            int j = MathHelper.floor(d6 - d10 / 2.0D), k = MathHelper.floor(d7 - d11 / 2.0D), l = MathHelper.floor(d8 - d10 / 2.0D);
            int i1 = MathHelper.floor(d6 + d10 / 2.0D), j1 = MathHelper.floor(d7 + d11 / 2.0D), k1 = MathHelper.floor(d8 + d10 / 2.0D);
            for (int x = j; x <= i1; x++) {
                double a = (x + 0.5D - d6) / (d10 / 2.0D);
                if (a * a >= 1.0D) {
                    continue;
                }
                for (int y = k; y <= j1; y++) {
                    double b = (y + 0.5D - d7) / (d11 / 2.0D);
                    if (a * a + b * b >= 1.0D || y < 0 || y > 255) {
                        continue; // поза світом World.getBlockState дає повітря — його не замінюють
                    }
                    for (int z = l; z <= k1; z++) {
                        double c = (z + 0.5D - d8) / (d10 / 2.0D);
                        if (a * a + b * b + c * c < 1.0D) {
                            ExtendedBlockStorage es = out.section(x, y, z);
                            if (es == Chunk.NULL_BLOCK_STORAGE) {
                                continue; // порожня секція — там лише повітря
                            }
                            IBlockState s = es.get(x & 15, y & 15, z & 15);
                            if (s.getBlock().isReplaceableOreGen(s, out.world, p.setPos(x, y, z), NATURAL_STONE)) {
                                out.set(es, x, y, z, s, tuff);
                            }
                        }
                    }
                }
            }
        }
    }

    /**
     * Запис просто в секції чанка: камінь, глибокосланець і туф однаково непрозорі й не світяться, тож ні світло, ні
     * карта висот не змінюються. Чанк, який гравці вже бачать, отримує зміну так само, як від setBlockState з прапорцем 2.
     */
    private static final class Writer {
        final World world;
        private Chunk chunk;

        Writer(World world) {
            this.world = world;
        }

        ExtendedBlockStorage section(int x, int y, int z) {
            if (this.chunk == null || this.chunk.x != x >> 4 || this.chunk.z != z >> 4) {
                if (this.chunk != null) {
                    this.chunk.markDirty();
                }
                this.chunk = this.world.getChunkFromChunkCoords(x >> 4, z >> 4); // як World.getBlockState
            }
            return this.chunk.getBlockStorageArray()[y >> 4];
        }

        void set(ExtendedBlockStorage es, int x, int y, int z, IBlockState old, IBlockState state) {
            es.set(x & 15, y & 15, z & 15, state);
            if (this.chunk.isPopulated()) {
                BlockPos p = new BlockPos(x, y, z);
                this.world.notifyBlockUpdate(p, old, state, 2);
            }
        }

        void finish() {
            if (this.chunk != null) {
                this.chunk.markDirty();
            }
        }
    }
}

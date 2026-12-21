package com.futuremcadditional.world;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import com.futuremcadditional.registry.ModBlocks;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** Пляма ґрунту на підлозі чи стелі — VegetationPatchFeature з 26.x (мох, блідий мох, глина). */
final class GroundPatch {
    /** Чи можна замінити блок ґрунтом плями. */
    interface Replaceable {
        boolean test(IBlockState state);
    }

    /** #moss_replaceable: природний камінь, земля, трава, мох. */
    static final Replaceable MOSS = s -> {
        Block b = s.getBlock();
        return b == Blocks.STONE || b == Blocks.DIRT || b == Blocks.GRASS || b == Blocks.MYCELIUM || b == ModBlocks.DEEPSLATE
                || b == ModBlocks.TUFF || b == ModBlocks.MUD || b == ModBlocks.MOSS_BLOCK || b == ModBlocks.PALE_MOSS_BLOCK;
    };
    /** #lush_ground_replaceable. */
    static final Replaceable LUSH = s -> MOSS.test(s) || s.getBlock() == Blocks.CLAY || s.getBlock() == Blocks.GRAVEL || s.getBlock() == Blocks.SAND;

    private GroundPatch() {}

    /**
     * @param origin порожня клітинка біля поверхні
     * @param radius не більше 7: пляма сягає radius + 1 блоків
     * @param ceiling стеля замість підлоги
     * @return блоки поверхні, що стали ґрунтом (рослини — на блок вище, а на стелі — нижче)
     */
    static List<BlockPos> place(World world, BlockPos origin, IBlockState ground, Replaceable replaceable, int radiusX, int radiusZ,
                                boolean ceiling, int depth, float extraDepth, int verticalRange, float edgeChance, Random rand) {
        List<BlockPos> surface = new ArrayList<>();
        int in = ceiling ? 1 : -1; // напрямок углиб ґрунту
        int rx = radiusX + 1, rz = radiusZ + 1;
        for (int dx = -rx; dx <= rx; dx++) {
            boolean ex = Math.abs(dx) == rx;
            for (int dz = -rz; dz <= rz; dz++) {
                boolean ez = Math.abs(dz) == rz;
                if (ex && ez || (ex || ez) && rand.nextFloat() > edgeChance) {
                    continue;
                }
                BlockPos p = origin.add(dx, 0, dz);
                for (int i = 0; i < verticalRange && world.isAirBlock(p); i++) {
                    p = p.up(in);
                }
                for (int i = 0; i < verticalRange && !world.isAirBlock(p); i++) {
                    p = p.up(-in);
                }
                BlockPos base = p.up(in);
                if (!world.isAirBlock(p) || !world.getBlockState(base).isFullCube()) {
                    continue;
                }
                int d = depth + (extraDepth > 0.0F && rand.nextFloat() < extraDepth ? 1 : 0);
                boolean placed = false;
                for (int i = 0; i < d; i++) {
                    BlockPos q = base.up(in * i);
                    if (q.getY() < 1 || !replaceable.test(world.getBlockState(q))) {
                        break;
                    }
                    world.setBlockState(q, ground, 2);
                    placed = true;
                }
                if (placed) {
                    surface.add(base);
                }
            }
        }
        return surface;
    }
}

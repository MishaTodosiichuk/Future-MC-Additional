package com.futuremcadditional.world;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import com.futuremcadditional.ModConfig;
import com.futuremcadditional.block.BlockAmethystCluster;
import com.futuremcadditional.registry.ModBlocks;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldType;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.gen.IChunkGenerator;
import net.minecraftforge.fml.common.IWorldGenerator;

/**
 * Аметистові жеоди (як у 26.x, спрощено): порожнина, шар аметисту з брунькуватим (8.3%), кальцит, гладкий базальт
 * (з nether-backport, якщо є). Центр — у межах вже згенерованих сусідніх чанків, тож нових чанків не підвантажує.
 */
public class GeodeGenerator implements IWorldGenerator {
    private Block outer;

    @Override
    public void generate(Random rand, int chunkX, int chunkZ, World world, IChunkGenerator gen, IChunkProvider provider) {
        int chance = ModConfig.amethystGeodeChance;
        if (chance <= 0 || world.provider.getDimension() != 0 || world.getWorldType() == WorldType.FLAT
                || rand.nextInt(chance) != 0) {
            return;
        }
        BlockPos c = new BlockPos(chunkX * 16 + 8 + rand.nextInt(16), 8 + rand.nextInt(28), chunkZ * 16 + 8 + rand.nextInt(16));
        this.place(world, c, rand);
    }

    public void place(World world, BlockPos c, Random rand) {
        if (this.outer == null) {
            Block b = Block.getBlockFromName("nb:smooth_basalt");
            this.outer = b != null && b != Blocks.AIR ? b : ModBlocks.SMOOTH_BASALT;
        }
        double ro = 5.0D + rand.nextDouble();
        double sx = 0.85D + rand.nextDouble() * 0.3D, sy = 0.85D + rand.nextDouble() * 0.3D, sz = 0.85D + rand.nextDouble() * 0.3D;
        double ox = (rand.nextDouble() - 0.5D) * 3.0D, oy = (rand.nextDouble() - 0.5D) * 3.0D, oz = (rand.nextDouble() - 0.5D) * 3.0D;
        IBlockState air = Blocks.AIR.getDefaultState();
        IBlockState amethyst = ModBlocks.AMETHYST_BLOCK.getDefaultState();
        IBlockState budding = ModBlocks.BUDDING_AMETHYST.getDefaultState();
        IBlockState calcite = ModBlocks.CALCITE.getDefaultState();
        IBlockState basalt = this.outer.getDefaultState();
        // Спершу збираємо зміни: жеода, що зачепила б рідину (печерне озеро, лаву, водоносний шар), не ставиться,
        // інакше рідина витекла б у порожнину. Руди, блоки інших модів і структур лишаються як є.
        List<BlockPos> positions = new ArrayList<>();
        List<IBlockState> states = new ArrayList<>();
        List<BlockPos> buddings = new ArrayList<>();
        for (int dx = -7; dx <= 7; dx++) {
            for (int dy = -7; dy <= 7; dy++) {
                for (int dz = -7; dz <= 7; dz++) {
                    double a = Math.sqrt(sq(dx / sx) + sq(dy / sy) + sq(dz / sz));
                    double b = Math.sqrt(sq((dx - ox) / sx) + sq((dy - oy) / sy) + sq((dz - oz) / sz)) + 0.8D;
                    double d = Math.min(a, b);
                    if (d >= ro) {
                        continue;
                    }
                    BlockPos p = c.add(dx, dy, dz);
                    if (p.getY() < 1 || p.getY() > 250) {
                        continue;
                    }
                    IBlockState old = world.getBlockState(p);
                    if (old.getMaterial().isLiquid()) {
                        return;
                    }
                    if (!canReplace(world, p, old)) {
                        continue;
                    }
                    IBlockState s;
                    if (d < ro - 3.0D) {
                        s = air;
                    } else if (d < ro - 2.0D) {
                        boolean bud = rand.nextFloat() < 0.083F;
                        s = bud ? budding : amethyst;
                        if (bud) {
                            buddings.add(p);
                        }
                    } else if (d < ro - 1.0D) {
                        s = calcite;
                    } else {
                        s = basalt;
                    }
                    if (old != s) {
                        positions.add(p);
                        states.add(s);
                    }
                }
            }
        }
        for (int i = 0; i < positions.size(); i++) {
            world.setBlockState(positions.get(i), states.get(i), 2);
        }
        Block[] buds = { ModBlocks.SMALL_AMETHYST_BUD, ModBlocks.MEDIUM_AMETHYST_BUD, ModBlocks.LARGE_AMETHYST_BUD,
                ModBlocks.AMETHYST_CLUSTER };
        for (BlockPos p : buddings) {
            for (EnumFacing f : EnumFacing.values()) {
                BlockPos q = p.offset(f);
                if (world.isAirBlock(q) && rand.nextFloat() < 0.35F) {
                    world.setBlockState(q, buds[rand.nextInt(4)].getDefaultState().withProperty(BlockAmethystCluster.FACING, f), 2);
                }
            }
        }
    }

    /**
     * Що жеода може вирізати: повітря, земля, гравій і камінь, зокрема кам'яні блоки інших модів, які
     * погоджуються на заміну рудою в камені (isReplaceableOreGen). Руди, бедрок і блоки з tile entity — ні.
     */
    private static boolean canReplace(World world, BlockPos p, IBlockState old) {
        Block b = old.getBlock();
        if (b == Blocks.BEDROCK || b.hasTileEntity(old)) {
            return false;
        }
        if (old.getMaterial() == net.minecraft.block.material.Material.AIR || b == Blocks.DIRT || b == Blocks.GRAVEL) {
            return true;
        }
        return b.isReplaceableOreGen(old, world, p, STONE);
    }

    private static final com.google.common.base.Predicate<IBlockState> STONE =
            net.minecraft.block.state.pattern.BlockMatcher.forBlock(Blocks.STONE);

    private static double sq(double v) {
        return v * v;
    }
}

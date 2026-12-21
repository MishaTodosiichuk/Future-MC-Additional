package com.futuremcadditional.world;

import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import com.futuremcadditional.FutureMCAdditional;
import com.futuremcadditional.ModConfig;
import com.futuremcadditional.block.BlockPointedDripstone;
import com.futuremcadditional.registry.ModBlocks;

import net.minecraft.block.Block;
import net.minecraft.block.BlockBush;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.WorldType;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.gen.IChunkGenerator;
import net.minecraft.world.gen.structure.template.PlacementSettings;
import net.minecraft.world.gen.structure.template.Template;
import net.minecraftforge.fml.common.IWorldGenerator;

/**
 * Сірчані печери (sulfur_caves, 26.x): камінь поділено на смуги сірки й кіновару, у печерах — озерця з газом і шпичаки,
 * а нагорі — сірчані джерела з гейзером. Біомів під землею в 1.12 немає, тож їх місце — плями шуму, крім пишних печер.
 * Працює після руд, але перед глибокосланцем: у смугах руди лишаються на місці.
 */
public class SulfurCaves implements IWorldGenerator {
    private static final AreaNoise AREA = new AreaNoise(0x50F0CL, 170.0D);
    private static final int TOP = 58;
    private static final String[] SPRINGS = { "small_1", "small_2", "small_3", "small_4", "medium_1", "medium_2", "medium_3",
            "large_1", "large_2", "extra_large_1" };
    /** Ваги з 26.4: малі 200, середні 90, великі 20 — на кожен розмір, тут поділено між варіантами. */
    private static final int[] SPRING_WEIGHTS = { 50, 50, 50, 50, 30, 30, 30, 10, 10, 10 };

    private static final GroundPatch.Replaceable STONE = s -> s.getBlock() == Blocks.STONE || s.getBlock() == ModBlocks.SULFUR
            || s.getBlock() == ModBlocks.CINNABAR;

    /** Шум смуг; seed той самий, поки світ не змінився. */
    private long seed;
    private BandNoise bands;

    static boolean isSulfur(World world, int x, int z) {
        return AREA.above(world.getSeed(), x, z, ModConfig.sulfurCavesShare) > 0.0D;
    }

    @Override
    public void generate(Random ignored, int chunkX, int chunkZ, World world, IChunkGenerator gen, IChunkProvider provider) {
        if (!ModConfig.sulfurCaves || world.provider.getDimension() != 0 || world.getWorldType() == WorldType.FLAT) {
            return;
        }
        BlockPos corner = new BlockPos(chunkX * 16 + 8, 0, chunkZ * 16 + 8);
        boolean center = isSulfur(world, corner.getX() + 8, corner.getZ() + 8), any = center;
        for (int i = 0; i < 4 && !any; i++) {
            any = isSulfur(world, corner.getX() + (i & 1) * 15, corner.getZ() + (i >> 1) * 15);
        }
        if (!any || ModConfig.lushCaves && LushCaves.isLush(world, corner.add(8, 0, 8))) {
            return;
        }
        Random rand = Archaeology.random(world, chunkX, chunkZ, 0x50F0CL);
        this.stone(world, corner);
        if (!center) {
            return; // край плями: лише камінь
        }
        for (int i = 0; i < 30; i++) {
            pool(world, scan(world, corner, false, rand), rand);
        }
        for (int i = 0; i < 200; i++) {
            spikes(world, scan(world, corner, rand.nextBoolean(), rand), rand);
        }
        if ((chunkX & 1) == 0 && (chunkZ & 1) == 0 && rand.nextInt(3) < 2 && world instanceof WorldServer) { // не впритул одне до одного
            for (int i = 0; i < 4 && !spring((WorldServer) world, corner, gen, rand); i++) {
                // не стало через схил, дерево чи воду — інше місце або розмір
            }
        }
    }

    // ---------------- камінь ----------------

    private void stone(World world, BlockPos corner) {
        BandNoise noise = this.noise(world.getSeed());
        IBlockState sulfur = ModBlocks.SULFUR.getDefaultState(), cinnabar = ModBlocks.CINNABAR.getDefaultState();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int dx = 0; dx < 16; dx++) {
            for (int dz = 0; dz < 16; dz++) {
                int x = corner.getX() + dx, z = corner.getZ() + dz;
                if (!isSulfur(world, x, z)) {
                    continue;
                }
                Chunk chunk = world.getChunkFromBlockCoords(p.setPos(x, 0, z));
                for (int y = 1; y < TOP; y++) {
                    p.setPos(x, y, z);
                    if (chunk.getBlockState(p).getBlock() != Blocks.STONE) {
                        continue;
                    }
                    double v = noise.get(x, y, z);
                    if (v > 0.0D && v < 0.4D) {
                        chunk.setBlockState(p, sulfur); // напряму, як у DeepslateGenerator: непрозорість та сама
                    } else if (v >= 0.4D || v > -0.4D && v < -0.1D) {
                        chunk.setBlockState(p, cinnabar);
                    }
                }
            }
        }
    }

    private synchronized BandNoise noise(long worldSeed) {
        if (this.bands == null || this.seed != worldSeed) {
            this.bands = new BandNoise(new Random(worldSeed ^ 0x50F0CBL));
            this.seed = worldSeed;
        }
        return this.bands;
    }

    /** sulfur_cave_gradient: дві октави (32 і 8 блоків) класичного шуму Перліна. */
    private static final class BandNoise {
        private final int[] perm = new int[512];

        BandNoise(Random rand) {
            for (int i = 0; i < 256; i++) {
                this.perm[i] = i;
            }
            for (int i = 0; i < 256; i++) {
                int j = i + rand.nextInt(256 - i), t = this.perm[i];
                this.perm[i] = this.perm[j];
                this.perm[j] = t;
                this.perm[i + 256] = this.perm[i];
            }
        }

        double get(int x, int y, int z) {
            return 1.25D * this.octave(x / 32.0D + 0.37D, y / 32.0D + 0.37D, z / 32.0D + 0.37D)
                    + 0.3D * this.octave(x / 8.0D + 0.61D, y / 8.0D + 0.61D, z / 8.0D + 0.61D);
        }

        private static double fade(double t) {
            return t * t * t * (t * (t * 6.0D - 15.0D) + 10.0D);
        }

        private double octave(double x, double y, double z) {
            int xi = (int) Math.floor(x), yi = (int) Math.floor(y), zi = (int) Math.floor(z);
            x -= xi;
            y -= yi;
            z -= zi;
            double u = fade(x), v = fade(y), w = fade(z), sum = 0.0D;
            for (int i = 0; i < 8; i++) {
                int a = i & 1, b = i >> 1 & 1, c = i >> 2;
                int h = this.perm[this.perm[this.perm[xi + a & 255] + (yi + b & 255)] + (zi + c & 255)] & 15;
                double dx = x - a, dy = y - b, dz = z - c;
                double g1 = h < 8 ? dx : dy, g2 = h < 4 ? dy : h == 12 || h == 14 ? dx : dz;
                sum += ((h & 1) == 0 ? g1 : -g1) * (a == 0 ? 1.0D - u : u) * (b == 0 ? 1.0D - v : v) * (c == 0 ? 1.0D - w : w)
                        + ((h & 2) == 0 ? g2 : -g2) * (a == 0 ? 1.0D - u : u) * (b == 0 ? 1.0D - v : v) * (c == 0 ? 1.0D - w : w);
            }
            return sum;
        }
    }

    // ---------------- печери ----------------

    private static BlockPos scan(World world, BlockPos corner, boolean ceiling, Random rand) {
        return LushCaves.scan(world, corner, ceiling, rand);
    }

    /** Озерце в сірці, на дні — концентрована сірка. */
    private static void pool(World world, BlockPos origin, Random rand) {
        if (origin == null) {
            return;
        }
        List<BlockPos> surface = GroundPatch.place(world, origin, ModBlocks.SULFUR.getDefaultState(), STONE,
                2 + rand.nextInt(4), 2 + rand.nextInt(4), false, 3, 0.8F, 5, 0.7F, rand);
        Set<BlockPos> water = new HashSet<>();
        for (BlockPos p : surface) {
            if (LushCaves.holds(world, p)) {
                water.add(p);
            }
        }
        for (BlockPos p : water) {
            world.setBlockState(p, Blocks.WATER.getDefaultState(), 2);
            if (rand.nextInt(8) == 0 && world.getBlockState(p.down()).getBlock() == ModBlocks.SULFUR) {
                world.setBlockState(p.down(), ModBlocks.POTENT_SULFUR.getDefaultState(), 2);
            }
        }
    }

    /** Гурт шпичаків на підлозі або стелі: посередині довші. */
    private static void spikes(World world, BlockPos origin, Random rand) {
        if (origin == null) {
            return;
        }
        int radius = 2 + rand.nextInt(4), height = 1 + rand.nextInt(4);
        boolean ceiling = !world.isAirBlock(origin.up());
        EnumFacing tip = ceiling ? EnumFacing.DOWN : EnumFacing.UP;
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz) / (radius + 0.5D);
                if (d > 1.0D || rand.nextFloat() > 0.65F - 0.45F * d) {
                    continue;
                }
                BlockPos p = origin.add(dx, 0, dz);
                for (int i = 0; i < 4 && world.isAirBlock(p) && world.isAirBlock(p.offset(tip.getOpposite())); i++) {
                    p = p.offset(tip.getOpposite());
                }
                Block base = world.getBlockState(p.offset(tip.getOpposite())).getBlock();
                if (base != ModBlocks.SULFUR && base != ModBlocks.CINNABAR) {
                    continue;
                }
                IBlockState spike = ModBlocks.SULFUR_SPIKE.getDefaultState().withProperty(BlockPointedDripstone.TIP_DIRECTION, tip);
                int length = 1 + rand.nextInt(Math.max(1, (int) Math.round(height * (1.0D - d) + 0.5D)));
                for (int i = 0; i < length && p.getY() > 1 && world.isAirBlock(p); i++) {
                    world.setBlockState(p, spike, 2);
                    p = p.offset(tip);
                }
            }
        }
    }

    // ---------------- джерела на поверхні ----------------

    /** @return чи знайшлося місце */
    private static boolean spring(WorldServer world, BlockPos corner, IChunkGenerator gen, Random rand) {
        int roll = rand.nextInt(320), pick = 0;
        while (roll >= SPRING_WEIGHTS[pick]) {
            roll -= SPRING_WEIGHTS[pick++];
        }
        Template t = world.getStructureTemplateManager().getTemplate(world.getMinecraftServer(),
                new ResourceLocation(FutureMCAdditional.MODID, "spring/sulfur_spring_" + SPRINGS[pick]));
        Rotation rotation = Rotation.values()[rand.nextInt(4)];
        BlockPos size = t.transformedSize(rotation);
        if (size.getX() < 1 || size.getX() > 16 || size.getZ() < 1 || size.getZ() > 16) {
            return false; // шаблон не завантажився або підмінений завеликим: виходити за межі чанка не можна
        }
        BlockPos low = corner.add(rand.nextInt(17 - size.getX()), 0, rand.nextInt(17 - size.getZ()));
        int min = 255, max = 0;
        for (int x = 0; x < size.getX(); x++) {
            for (int z = 0; z < size.getZ(); z++) {
                BlockPos top = world.getTopSolidOrLiquidBlock(low.add(x, 0, z));
                Material ground = world.getBlockState(top.down()).getMaterial();
                if (world.getBlockState(top).getMaterial().isLiquid() || ground != Material.GRASS && ground != Material.GROUND
                        && ground != Material.ROCK && ground != Material.SAND) {
                    return false; // вода, дерево чи будівля
                }
                for (int y = 0; y < 5; y++) {
                    if (world.getBlockState(top.up(y)).getMaterial() == Material.WOOD) {
                        return false;
                    }
                }
                min = Math.min(min, top.getY());
                max = Math.max(max, top.getY());
            }
        }
        if (max - min > 3 || min < 16 || gen.isInsideStructure(world, "Village", low.add(size.getX() / 2, min, size.getZ() / 2))) {
            return false;
        }
        BlockPos place = low.up(min - 7); // у шаблоні сім шарів під землею
        t.addBlocksToWorld(world, t.getZeroPositionWithTransform(place, net.minecraft.util.Mirror.NONE, rotation),
                new PlacementSettings().setRotation(rotation).setReplacedBlock(null), 2);
        for (int x = 0; x < size.getX(); x++) {
            for (int z = 0; z < size.getZ(); z++) {
                for (int y = 4; y < 14; y++) { // трава й сніг, під якими змінилася земля
                    BlockPos p = place.add(x, y, z);
                    IBlockState s = world.getBlockState(p);
                    if (s.getBlock() instanceof BlockBush && !((BlockBush) s.getBlock()).canBlockStay(world, p, s)
                            || s.getBlock() == Blocks.SNOW_LAYER && !Blocks.SNOW_LAYER.canPlaceBlockAt(world, p)) {
                        world.setBlockState(p, Blocks.AIR.getDefaultState(), 2);
                    }
                }
            }
        }
        return true;
    }
}

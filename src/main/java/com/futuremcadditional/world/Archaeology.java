package com.futuremcadditional.world;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import com.futuremcadditional.FutureMCAdditional;
import com.futuremcadditional.ModConfig;
import com.futuremcadditional.registry.ModBlocks;
import com.futuremcadditional.tileentity.TileEntitySuspicious;

import net.minecraft.block.BlockFalling;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeDesert;
import net.minecraft.world.gen.feature.WorldGenDesertWells;
import net.minecraftforge.event.terraingen.DecorateBiomeEvent;
import net.minecraftforge.event.terraingen.PopulateChunkEvent;
import net.minecraftforge.fml.common.eventhandler.Event;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraft.world.storage.loot.LootTableList;

/**
 * Підозрілий пісок у світі, як у 26.x, наскільки дозволяють структури 1.12:
 * <ul>
 * <li>Пустельна піраміда. У 26.x під нею є льох з 5–8 підозрілими пісками; у 1.12 льоху немає, тож 5–8 блоків
 * стають у стінах шахти, що веде до скарбниці (між основою піраміди й кімнатою з динамітом).</li>
 * <li>Пустельна криниця: два під дном, як у 26.x.</li>
 * </ul>
 * Підозрілого гравію природно немає: у 26.x він лише в руїнах (океанських і стежкових), яких у 1.12 не існує.
 */
public final class Archaeology {
    public static final ResourceLocation PYRAMID = LootTableList.register(new ResourceLocation(FutureMCAdditional.MODID, "archaeology/desert_pyramid"));
    public static final ResourceLocation WELL = LootTableList.register(new ResourceLocation(FutureMCAdditional.MODID, "archaeology/desert_well"));
    public static final ResourceLocation OCEAN_RUIN = LootTableList.register(new ResourceLocation(FutureMCAdditional.MODID, "archaeology/ocean_ruin_cold"));

    private Archaeology() {}

    /** Обидва обробники: піраміда — EVENT_BUS, криниця — TERRAIN_GEN_BUS. */
    public static void register() {
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(Pyramids.class);
        net.minecraftforge.common.MinecraftForge.TERRAIN_GEN_BUS.register(Wells.class);
    }

    /** Підозрілий пісок з таблицею здобичі; seed від позиції — як у 26.x. */
    static void place(World world, BlockPos pos, ResourceLocation table) {
        world.setBlockState(pos, ModBlocks.SUSPICIOUS_SAND.getDefaultState(), 2);
        TileEntity te = world.getTileEntity(pos);
        if (te instanceof TileEntitySuspicious) {
            ((TileEntitySuspicious) te).setLootTable(table, pos.toLong());
        }
    }

    /** Ґрунт, який можна замінити: твердий, не рідина й не блок з тайл-ентіті, і з опорою знизу. */
    static boolean replaceable(World world, BlockPos pos) {
        IBlockState state = world.getBlockState(pos);
        Material m = state.getMaterial();
        return (m == Material.SAND || m == Material.ROCK || m == Material.GROUND || m == Material.CLAY) && !state.getBlock().hasTileEntity(state)
                && !BlockFalling.canFallThrough(world.getBlockState(pos.down()));
    }

    public static final class Pyramids {
        private Pyramids() {}

        /**
         * Піраміду видно за натискною плитою над динамітом (центр скарбниці, локальні 10, -11, 10). Структура вже
         * згенерована на момент Post, і плита потрапляє рівно в одну область заповнення — тож кожна піраміда
         * обробляється один раз.
         */
        @SubscribeEvent
        public static void onPopulate(PopulateChunkEvent.Post event) {
            World world = event.getWorld();
            if (!ModConfig.archaeology || world.provider.getDimension() != 0) {
                return;
            }
            int x0 = event.getChunkX() * 16 + 8, z0 = event.getChunkZ() * 16 + 8;
            if (!desert(world, x0, z0)) {
                return;
            }
            BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
            for (int dx = 0; dx < 16; dx++) {
                for (int dz = 0; dz < 16; dz++) {
                    for (int y = 30; y < 110; y++) {
                        if (world.getBlockState(p.setPos(x0 + dx, y, z0 + dz)).getBlock() == Blocks.STONE_PRESSURE_PLATE
                                && world.getBlockState(p.setPos(x0 + dx, y - 2, z0 + dz)).getBlock() == Blocks.TNT
                                && world.getBlockState(p.setPos(x0 + dx, y - 1, z0 + dz)).getBlock() == Blocks.SANDSTONE) {
                            decorate(world, new BlockPos(x0 + dx, y, z0 + dz));
                        }
                    }
                }
            }
        }

        private static boolean desert(World world, int x0, int z0) {
            for (int[] o : new int[][] { { 0, 0 }, { 15, 0 }, { 0, 15 }, { 15, 15 }, { 8, 8 } }) {
                Biome b = world.getBiome(new BlockPos(x0 + o[0], 64, z0 + o[1]));
                if (b instanceof BiomeDesert) {
                    return true;
                }
            }
            return false;
        }

        /** plate — натискна плита. Шахта 3×3 над нею; її стіни на висоті +2…+6 — місця для підозрілого піску. */
        private static void decorate(World world, BlockPos plate) {
            List<BlockPos> spots = new ArrayList<>();
            for (int dy = 2; dy <= 6; dy++) {
                for (int d = -1; d <= 1; d++) {
                    spots.add(plate.add(-2, dy, d));
                    spots.add(plate.add(2, dy, d));
                    spots.add(plate.add(d, dy, -2));
                    spots.add(plate.add(d, dy, 2));
                }
            }
            Random rand = new Random(world.getSeed() ^ plate.toLong());
            Collections.shuffle(spots, rand);
            int want = 5 + rand.nextInt(4); // 5–8, як у 26.x
            for (BlockPos pos : spots) {
                if (want == 0) {
                    break;
                }
                if (world.isBlockLoaded(pos) && replaceable(world, pos) && faces(world, pos)) {
                    place(world, pos, PYRAMID);
                    want--;
                }
            }
        }

        /** Лише блоки, що виходять у шахту: їх видно, коли спускаєшся до скарбу. */
        private static boolean faces(World world, BlockPos pos) {
            for (EnumFacing f : EnumFacing.HORIZONTALS) {
                if (world.isAirBlock(pos.offset(f))) {
                    return true;
                }
            }
            return false;
        }
    }

    public static final class Wells {
        private Wells() {}

        /**
         * Ванільна криниця 1.12 (BiomeDesert.decorate): забороняємо її й ставимо ту саму самі — з тими ж викликами
         * генератора випадкових чисел, тож криниці стоять там само, — щоб знати, де вона, і покласти під неї пісок.
         */
        @SubscribeEvent
        public static void onDecorate(DecorateBiomeEvent.Decorate event) {
            if (event.getType() != DecorateBiomeEvent.Decorate.EventType.DESERT_WELL || !ModConfig.archaeology
                    || event.getResult() == Event.Result.DENY) {
                return;
            }
            event.setResult(Event.Result.DENY);
            World world = event.getWorld();
            Random rand = event.getRand();
            if (rand.nextInt(1000) != 0) {
                return;
            }
            BlockPos base = new BlockPos(event.getChunkPos().x * 16, 0, event.getChunkPos().z * 16);
            int i = rand.nextInt(16) + 8, j = rand.nextInt(16) + 8;
            BlockPos start = world.getHeight(base.add(i, 0, j)).up();
            if (!new WorldGenDesertWells().generate(world, rand, start)) {
                return;
            }
            BlockPos center = start; // той самий пошук, що в WorldGenDesertWells.generate (до дна — вода)
            while (center.getY() > 2 && world.getBlockState(center).getMaterial() != Material.WATER) {
                center = center.down();
            }
            if (world.getBlockState(center).getMaterial() != Material.WATER) {
                return;
            }
            Random r = new Random(world.getSeed() ^ center.toLong());
            BlockPos[] cross = { BlockPos.ORIGIN, new BlockPos(1, 0, 0), new BlockPos(-1, 0, 0), new BlockPos(0, 0, 1), new BlockPos(0, 0, -1) };
            for (int depth = 2; depth <= 3; depth++) { // дно криниці — center-1; пісок під ним, на двох рівнях
                BlockPos pos = center.down(depth).add(cross[r.nextInt(cross.length)]);
                if (replaceable(world, pos)) {
                    place(world, pos, WELL);
                }
            }
        }
    }
}

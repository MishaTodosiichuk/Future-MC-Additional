package com.futuremcadditional.world;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import com.futuremcadditional.FutureMCAdditional;
import com.futuremcadditional.ModConfig;
import com.futuremcadditional.registry.ModBlocks;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import net.minecraft.block.Block;
import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTUtil;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityBed;
import net.minecraft.tileentity.TileEntityLockableLoot;
import net.minecraft.util.Mirror;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.WorldType;
import net.minecraft.world.chunk.ChunkPrimer;
import net.minecraft.world.gen.ChunkGeneratorOverworld;
import net.minecraft.world.gen.IChunkGenerator;
import net.minecraft.world.gen.structure.StructureBoundingBox;
import net.minecraft.world.gen.structure.template.PlacementSettings;
import net.minecraft.world.gen.structure.template.Template;
import net.minecraft.world.storage.loot.LootContext;
import net.minecraft.world.storage.loot.LootTableList;
import net.minecraftforge.event.terraingen.PopulateChunkEvent;
import net.minecraftforge.fml.common.eventhandler.Event;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.items.CapabilityItemHandler;
import net.minecraftforge.items.IItemHandler;

/**
 * Покинутий табір (abandoned_camp, 26.x) у плямистому лісі: намет і поруч вогнище зі скринею чи бочкою, інколи —
 * закопана схованка. Частини — з 26.4 (tools/gen_resources.py), і стикуються вони завжди однаково.
 * <p>
 * Місце й поворот залежать лише від seed світу, тож сусідні чанки не садять там тополь (reserved), а весь табір
 * уміщується в чотири чанки, які під час заповнення вже існують.
 */
public final class AbandonedCamps {
    private static final ResourceLocation BARREL = table("abandoned_camp_barrel"), COMMON = table("abandoned_camp_common_chest"),
            SECRET = table("abandoned_camp_secret_chest");
    /** Для Just Enough Resources. */
    public static final ResourceLocation[] TABLES = { BARREL, COMMON, SECRET };

    private static final int SEPARATION = 8;
    private static final long SALT = 91231127L;
    /** Вогнище відносно намету: з'єднувачі (0, 0, 3) і (9, 0, 4) дивляться один на одного. */
    private static final BlockPos CAMP = new BlockPos(-10, 0, -1);
    /** Межі намету з вогнищем до повороту. */
    private static final BlockPos MIN = new BlockPos(-10, 0, -1), MAX = new BlockPos(7, 0, 8);
    private static final int MAX_SLOPE = 4;

    private static List<Piece> tents, camps;

    private AbandonedCamps() {}

    private static ResourceLocation table(String name) {
        return LootTableList.register(new ResourceLocation(FutureMCAdditional.MODID, "chests/" + name));
    }

    private static final class Piece {
        final BlockPos[] pos;
        final IBlockState[] states;
        final String[] loot;
        /** Шар частини, що лежить урівень із землею (частину вогнищ заглиблено: під ними схованка). */
        final int ground;
        final List<BlockPos> trees = new ArrayList<>();
        final List<String> colors = new ArrayList<>();

        Piece(NBTTagCompound t) {
            NBTTagList palette = t.getTagList("palette", 10), blocks = t.getTagList("blocks", 10), list = t.getTagList("trees", 10);
            IBlockState[] known = new IBlockState[palette.tagCount()];
            for (int i = 0; i < known.length; i++) {
                NBTTagCompound c = palette.getCompoundTagAt(i);
                if (!Block.REGISTRY.containsKey(new ResourceLocation(c.getString("Name")))) {
                    c = c.getCompoundTag("Alt"); // блок Future MC, вимкнений у його конфігу
                }
                known[i] = NBTUtil.readBlockState(c);
            }
            this.ground = t.getInteger("ground");
            this.pos = new BlockPos[blocks.tagCount()];
            this.states = new IBlockState[this.pos.length];
            this.loot = new String[this.pos.length];
            for (int i = 0; i < this.pos.length; i++) {
                NBTTagCompound c = blocks.getCompoundTagAt(i);
                this.pos[i] = pos(c);
                this.states[i] = known[c.getInteger("state")];
                this.loot[i] = c.getString("Loot");
            }
            for (int i = 0; i < list.tagCount(); i++) {
                this.trees.add(pos(list.getCompoundTagAt(i)));
                this.colors.add(list.getCompoundTagAt(i).getString("color"));
            }
        }

        private static BlockPos pos(NBTTagCompound c) {
            NBTTagList l = c.getTagList("pos", 3);
            return new BlockPos(l.getIntAt(0), l.getIntAt(1), l.getIntAt(2));
        }
    }

    private static synchronized void load() throws IOException {
        if (camps != null) {
            return;
        }
        String dir = "/assets/" + FutureMCAdditional.MODID + "/structures/abandoned_camp/";
        JsonObject index;
        try (InputStream in = AbandonedCamps.class.getResourceAsStream(dir + "index.json")) {
            index = new JsonParser().parse(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        }
        List<List<Piece>> out = new ArrayList<>();
        for (String key : new String[] { "tents", "camps" }) {
            List<Piece> pieces = new ArrayList<>();
            for (JsonElement id : index.getAsJsonArray(key)) {
                try (InputStream in = AbandonedCamps.class.getResourceAsStream(dir + id.getAsString() + ".nbt")) {
                    pieces.add(new Piece(CompressedStreamTools.readCompressed(in)));
                }
            }
            out.add(pieces);
        }
        tents = out.get(0);
        camps = out.get(1);
    }

    // ================= місце =================
    private static BlockPos turn(BlockPos p, Rotation r) {
        return Template.transformedBlockPos(new PlacementSettings().setRotation(r).setMirror(Mirror.NONE), p);
    }

    /** Чи є табір у чанку. */
    public static boolean isStart(World world, int cx, int cz) {
        if (!ModConfig.abandonedCamps || !(world instanceof WorldServer) || world.provider.getDimension() != 0
                || world.getWorldType() == WorldType.FLAT || !world.getWorldInfo().isMapFeaturesEnabled()) {
            return false;
        }
        int spacing = ModConfig.abandonedCampsSpacing;
        long start = start((WorldServer) world, Math.floorDiv(cx, spacing), Math.floorDiv(cz, spacing), spacing);
        return start == ChunkPos.asLong(cx, cz);
    }

    /** Знайдені місця: квадрат сітки -> чанк табору або NONE. */
    private static final Map<Long, Long> STARTS = new LinkedHashMap<Long, Long>(64, 0.75F, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Long, Long> eldest) {
            return this.size() > 256;
        }
    };
    private static final long NONE = Long.MIN_VALUE;
    private static long cacheSeed;
    private static int cacheSpacing;

    /**
     * Один табір на квадрат сітки (random_spread). У 26.x місце випадкове, а землю під ним вирівнює генератор рельєфу; у 1.12
     * так не можна, тож беремо перше рівне й сухе з кількох випадкових місць. Результат залежить лише від seed світу.
     */
    private static synchronized long start(WorldServer world, int gx, int gz, int spacing) {
        if (cacheSeed != world.getSeed() || cacheSpacing != spacing) {
            STARTS.clear();
            cacheSeed = world.getSeed();
            cacheSpacing = spacing;
        }
        long key = ChunkPos.asLong(gx, gz);
        Long known = STARTS.get(key);
        if (known == null) {
            known = search(world, gx, gz, spacing);
            STARTS.put(key, known);
        }
        return known;
    }

    private static long search(WorldServer world, int gx, int gz, int spacing) {
        Random rand = Archaeology.random(world, gx, gz, SALT);
        for (int tries = 0, checked = 0; tries < 48 && checked < 8; tries++) {
            int cx = gx * spacing + rand.nextInt(spacing - SEPARATION), cz = gz * spacing + rand.nextInt(spacing - SEPARATION);
            if (!dappled(world, cx * 16 + 16, cz * 16 + 16)) {
                continue;
            }
            Rotation r = rotation(world, cx, cz);
            StructureBoundingBox b = box(origin(cx, cz, r), r);
            if (dappled(world, b.minX, b.minZ) && dappled(world, b.maxX, b.minZ) && dappled(world, b.minX, b.maxZ) && dappled(world, b.maxX, b.maxZ)) {
                checked++;
                if (flat(world, cx, cz, b)) {
                    return ChunkPos.asLong(cx, cz);
                }
            }
        }
        return NONE;
    }

    private static boolean dappled(World world, int x, int z) {
        return world.getBiomeProvider().getBiome(new BlockPos(x, 0, z)) == BiomeDappledForest.INSTANCE;
    }

    /** Рельєф із чорнових чанків, без їх завантаження (як у TrailRuins). */
    private static boolean flat(WorldServer world, int cx, int cz, StructureBoundingBox b) {
        IChunkGenerator generator = world.getChunkProvider().chunkGenerator;
        if (!(generator instanceof ChunkGeneratorOverworld)) {
            return true; // перевірить place
        }
        int low = 255, high = 0;
        for (int i = 0; i < 4; i++) {
            int x0 = (cx + (i & 1)) * 16, z0 = (cz + (i >> 1)) * 16;
            ChunkPrimer primer = new ChunkPrimer();
            ((ChunkGeneratorOverworld) generator).setBlocksInChunk(x0 >> 4, z0 >> 4, primer);
            for (int x = Math.max(x0, b.minX); x <= Math.min(x0 + 15, b.maxX); x++) {
                for (int z = Math.max(z0, b.minZ); z <= Math.min(z0 + 15, b.maxZ); z++) {
                    int y = 255;
                    while (y > 0 && primer.getBlockState(x - x0, y, z - z0).getBlock() == Blocks.AIR) {
                        y--;
                    }
                    if (primer.getBlockState(x - x0, y, z - z0).getMaterial().isLiquid()) {
                        return false;
                    }
                    low = Math.min(low, y);
                    high = Math.max(high, y);
                }
            }
        }
        return high - low <= MAX_SLOPE;
    }

    private static Rotation rotation(World world, int cx, int cz) {
        return Rotation.values()[Archaeology.random(world, cx, cz, SALT).nextInt(4)];
    }

    /** Межі табору (y не має значення): середина — у центрі чотирьох чанків, тож крони його тополь за них не виходять. */
    private static StructureBoundingBox box(BlockPos origin, Rotation r) {
        BlockPos a = origin.add(turn(MIN, r)), b = origin.add(turn(MAX, r));
        return new StructureBoundingBox(Math.min(a.getX(), b.getX()), 0, Math.min(a.getZ(), b.getZ()),
                Math.max(a.getX(), b.getX()), 255, Math.max(a.getZ(), b.getZ()));
    }

    private static BlockPos origin(int cx, int cz, Rotation r) {
        BlockPos middle = turn(new BlockPos((MIN.getX() + MAX.getX()) / 2, 0, (MIN.getZ() + MAX.getZ()) / 2), r);
        return new BlockPos(cx * 16 + 16 - middle.getX(), 0, cz * 16 + 16 - middle.getZ());
    }

    /** Чи стоїть (або стоятиме) на цьому місці табір: тополь там не садити. */
    static boolean reserved(World world, BlockPos p) {
        int px = p.getX() >> 4, pz = p.getZ() >> 4;
        for (int cx = px - 1; cx <= px; cx++) {
            for (int cz = pz - 1; cz <= pz; cz++) {
                if (isStart(world, cx, cz)) {
                    Rotation r = rotation(world, cx, cz);
                    StructureBoundingBox b = box(origin(cx, cz, r), r);
                    return p.getX() >= b.minX - 1 && p.getX() <= b.maxX + 1 && p.getZ() >= b.minZ - 1 && p.getZ() <= b.maxZ + 1;
                }
            }
        }
        return false;
    }

    /** До дерев і трави, як у 26.x (surface_structures раніше за vegetal_decoration). */
    @SubscribeEvent
    public static void onPopulate(PopulateChunkEvent.Pre event) {
        World world = event.getWorld();
        int cx = event.getChunkX(), cz = event.getChunkZ();
        if (world instanceof WorldServer && isStart(world, cx, cz)) {
            Rotation r = rotation(world, cx, cz);
            place((WorldServer) world, origin(cx, cz, r), r, Archaeology.random(world, cx, cz, SALT + 1));
        }
    }

    /** Озеро, що вирізає яму просто під наметом, тут зайве (TERRAIN_GEN_BUS). */
    public static final class Lakes {
        private Lakes() {}

        @SubscribeEvent
        public static void onPopulate(PopulateChunkEvent.Populate event) {
            if (event.getType() != PopulateChunkEvent.Populate.EventType.LAKE && event.getType() != PopulateChunkEvent.Populate.EventType.LAVA) {
                return;
            }
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (isStart(event.getWorld(), event.getChunkX() + dx, event.getChunkZ() + dz)) {
                        event.setResult(Event.Result.DENY);
                        return;
                    }
                }
            }
        }
    }

    // ================= встановлення =================
    /** Ставить табір; origin — кут намету (y не важить). false — місце не годиться: вода, крутий схил чи чужа будівля. */
    public static boolean place(WorldServer world, BlockPos origin, Rotation r, Random rand) {
        try {
            load();
        } catch (IOException | RuntimeException e) {
            FutureMCAdditional.log().error("Покинутий табір не прочитано", e);
            return false;
        }
        StructureBoundingBox box = box(origin, r);
        List<Integer> heights = new ArrayList<>();
        int foreign = 0;
        for (BlockPos p : BlockPos.getAllInBox(box.minX, 0, box.minZ, box.maxX, 0, box.maxZ)) {
            BlockPos top = world.getTopSolidOrLiquidBlock(p);
            foreign += soil(world, top) ? 0 : 1;
            heights.add(top.getY());
        }
        Collections.sort(heights);
        int n = heights.size(), base = heights.get(n / 2); // перший вільний блок; шар 0 частин — на блок нижче
        // десята частина може бути ямою (отвір печери) чи камінцем: level їх закриє
        if (foreign > n / 10 || heights.get(n * 9 / 10) - heights.get(n / 10) > MAX_SLOPE || heights.get(n - 1) - base > MAX_SLOPE + 2) {
            return false;
        }
        level(world, box, base);
        BlockPos tentAt = new BlockPos(origin.getX(), base - 1, origin.getZ());
        Piece tent = tents.get(rand.nextInt(tents.size())), camp = camps.get(rand.nextInt(camps.size()));
        put(world, tent, tentAt, BlockPos.ORIGIN, r, rand);
        BlockPos campAt = CAMP.down(camp.ground - tent.ground);
        put(world, camp, tentAt, campAt, r, rand);
        grow(world, tent, tentAt, BlockPos.ORIGIN, r, rand);
        grow(world, camp, tentAt, campAt, r, rand);
        return true;
    }

    private static boolean soil(World world, BlockPos top) {
        Block ground = world.getBlockState(top.down()).getBlock();
        return (ground == Blocks.GRASS || ground == Blocks.DIRT) && !world.getBlockState(top).getMaterial().isLiquid();
    }

    /** Замість beard_thin: під табором рівно, а за три блоки навколо земля сходить до природної висоти. */
    private static void level(World world, StructureBoundingBox box, int base) {
        for (BlockPos column : BlockPos.getAllInBox(box.minX - 3, 0, box.minZ - 3, box.maxX + 3, 0, box.maxZ + 3)) {
            int out = Math.max(Math.max(box.minX - column.getX(), column.getX() - box.maxX),
                    Math.max(box.minZ - column.getZ(), column.getZ() - box.maxZ));
            int away = Math.max(0, out);
            BlockPos top = world.getTopSolidOrLiquidBlock(column);
            int h = top.getY();
            if (away > 0 && (!soil(world, top) || Math.abs(h - base) > 7)) {
                continue; // берег, скеля чи урвище поруч лишаються як є
            }
            int want = Math.max(base - away, Math.min(base + away, h));
            for (int y = Math.max(h, want - 5); y < want; y++) { // глибоку яму накриваємо землею, а не засипаємо до дна
                world.setBlockState(new BlockPos(column.getX(), y, column.getZ()), Blocks.DIRT.getDefaultState(), 2);
            }
            for (int y = (away == 0 ? Math.max(h, want) + 1 : h); y >= want; y--) { // рослини над стежкою теж заважають
                BlockPos p = new BlockPos(column.getX(), y, column.getZ());
                Material m = world.getBlockState(p).getMaterial();
                if (m != Material.AIR && m != Material.LEAVES && (away == 0 || h != want)) {
                    world.setBlockState(p, Blocks.AIR.getDefaultState(), 2);
                }
            }
            if (h != want) {
                world.setBlockState(new BlockPos(column.getX(), want - 1, column.getZ()), Blocks.GRASS.getDefaultState(), 2);
                if (h < want && soil(world, top)) {
                    world.setBlockState(new BlockPos(column.getX(), h - 1, column.getZ()), Blocks.DIRT.getDefaultState(), 2);
                }
            }
        }
    }

    private static IBlockState rotate(IBlockState s, Rotation r) {
        IBlockState out = s.withRotation(r);
        if (out == s && s.getPropertyKeys().contains(BlockHorizontal.FACING)) { // багаття Future MC не вміє повертатися
            out = s.withProperty(BlockHorizontal.FACING, r.rotate(s.getValue(BlockHorizontal.FACING)));
        }
        return out;
    }

    private static void put(WorldServer world, Piece piece, BlockPos at, BlockPos offset, Rotation r, Random rand) {
        for (int i = 0; i < piece.pos.length; i++) {
            BlockPos p = at.add(turn(piece.pos[i].add(offset), r));
            IBlockState s = rotate(piece.states[i], r);
            if (s.getMaterial() == Material.AIR && world.isAirBlock(p)) {
                continue;
            }
            world.setBlockState(p, s, 2);
            TileEntity te = world.getTileEntity(p);
            if (te instanceof TileEntityBed) {
                ((TileEntityBed) te).setColor(EnumDyeColor.YELLOW); // найближче до солом'яного ліжка 26.x
            } else if (te != null && !piece.loot[i].isEmpty()) {
                fill(world, te, new ResourceLocation(FutureMCAdditional.MODID, "chests/" + piece.loot[i]), rand);
            }
        }
    }

    /** Скриня пам'ятає таблицю й наповнюється при відкритті; бочка Future MC так не вміє — наповнюємо одразу. */
    private static void fill(WorldServer world, TileEntity te, ResourceLocation table, Random rand) {
        if (te instanceof TileEntityLockableLoot) {
            ((TileEntityLockableLoot) te).setLootTable(table, rand.nextLong());
            return;
        }
        IItemHandler items = te.getCapability(CapabilityItemHandler.ITEM_HANDLER_CAPABILITY, null);
        if (items == null || items.getSlots() == 0) {
            return;
        }
        for (ItemStack stack : world.getLootTableManager().getLootTableFromLocation(table).generateLootForPools(rand, new LootContext.Builder(world).build())) {
            for (int tries = 0; tries < 16 && !stack.isEmpty(); tries++) {
                int slot = rand.nextInt(items.getSlots());
                if (items.getStackInSlot(slot).isEmpty()) {
                    stack = items.insertItem(slot, stack, false);
                }
            }
        }
    }

    private static void grow(World world, Piece piece, BlockPos at, BlockPos offset, Rotation r, Random rand) {
        for (int i = 0; i < piece.trees.size(); i++) {
            String color = piece.colors.get(i);
            Block leaves = Block.getBlockFromName(FutureMCAdditional.MODID + ":" + color + "_poplar_leaves");
            ModTrees.poplar(ModBlocks.TREE_SAPLINGS[3], world, at.add(turn(piece.trees.get(i).add(offset), r)).up(),
                    leaves != null ? leaves : ModBlocks.POPLAR_LEAVES[0], rand);
        }
    }
}

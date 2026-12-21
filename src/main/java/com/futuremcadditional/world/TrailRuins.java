package com.futuremcadditional.world;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import com.futuremcadditional.FutureMCAdditional;
import com.futuremcadditional.ModConfig;
import com.futuremcadditional.registry.ModBlocks;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import net.minecraft.block.Block;
import net.minecraft.block.BlockDirt;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Biomes;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTUtil;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.Mirror;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldType;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.chunk.ChunkPrimer;
import net.minecraft.world.gen.ChunkGeneratorOverworld;
import net.minecraft.world.gen.IChunkGenerator;
import net.minecraft.world.gen.structure.StructureBoundingBox;
import net.minecraft.world.gen.structure.template.PlacementSettings;
import net.minecraft.world.gen.structure.template.Template;
import net.minecraft.world.storage.loot.LootTableList;
import net.minecraftforge.event.terraingen.PopulateChunkEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/**
 * Руїни стежок (trail_ruins, 1.20): засипана гравієм вежа, від якої розходяться кімнати, дорога й будинки. Частини — з
 * 26.4 (tools/gen_resources.py), складає їх той самий алгоритм з'єднувачів, що й у 26.x (JigsawPlacement).
 * <p>
 * Руїна сягає 80 блоків від центру, тобто багатьох чанків. План цілком визначений seed світу й рахується без
 * звернень до чанків (висота центру — з чорнового чанка, як у лісового маєтку), а кожен чанк ставить лише свою частину.
 */
public final class TrailRuins {
    public static final ResourceLocation COMMON = LootTableList.register(new ResourceLocation(FutureMCAdditional.MODID, "archaeology/trail_ruins_common"));
    public static final ResourceLocation RARE = LootTableList.register(new ResourceLocation(FutureMCAdditional.MODID, "archaeology/trail_ruins_rare"));

    private static final int SEPARATION = 8, MAX_DEPTH = 7, MAX_DISTANCE = 80;
    private static final long SALT = 83469867L;
    private static final String DIR = "/assets/" + FutureMCAdditional.MODID + "/structures/trail_ruins/";

    private static Map<String, List<Piece>> pools;
    private static long cacheSeed;
    /** Плани останніх руїн: кожен потрібен десяткам сусідніх чанків. */
    private static final Map<Long, List<Placed>> LAYOUTS = new LinkedHashMap<Long, List<Placed>>(32, 0.75F, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Long, List<Placed>> eldest) {
            return this.size() > 24;
        }
    };

    private TrailRuins() {}

    // ================= частини =================
    /** З'єднувач (jigsaw): частина приєднується до іншої, коли вони дивляться одна на одну і target == name. */
    private static final class Joint {
        final BlockPos pos;
        final EnumFacing front, top;
        final String name, target, pool;

        Joint(BlockPos pos, EnumFacing front, EnumFacing top, String name, String target, String pool) {
            this.pos = pos;
            this.front = front;
            this.top = top;
            this.name = name;
            this.target = target;
            this.pool = pool;
        }

        Joint at(BlockPos origin, Rotation r) {
            return new Joint(origin.add(turn(this.pos, r)), r.rotate(this.front), r.rotate(this.top), this.name, this.target, this.pool);
        }

        boolean fits(Joint o) {
            return this.front == o.front.getOpposite() && (this.front.getAxis() != EnumFacing.Axis.Y || this.top == o.top)
                    && this.target.equals(o.name);
        }
    }

    private static final class Piece {
        final String id;
        final BlockPos size;
        final BlockPos[] pos;
        final IBlockState[] states;
        final List<Joint> joints = new ArrayList<>();

        Piece(String id, NBTTagCompound t) {
            this.id = id;
            this.size = pos(t.getTagList("size", 3));
            NBTTagList palette = t.getTagList("palette", 10);
            IBlockState[] known = new IBlockState[palette.tagCount()];
            for (int i = 0; i < known.length; i++) {
                NBTTagCompound c = palette.getCompoundTagAt(i);
                if (!Block.REGISTRY.containsKey(new ResourceLocation(c.getString("Name")))) {
                    c = c.getCompoundTag("Alt"); // блок Future MC, вимкнений у його конфігу
                }
                known[i] = NBTUtil.readBlockState(c);
            }
            NBTTagList blocks = t.getTagList("blocks", 10);
            this.pos = new BlockPos[blocks.tagCount()];
            this.states = new IBlockState[this.pos.length];
            for (int i = 0; i < this.pos.length; i++) {
                NBTTagCompound c = blocks.getCompoundTagAt(i);
                this.pos[i] = pos(c.getTagList("pos", 3));
                this.states[i] = known[c.getInteger("state")];
            }
            NBTTagList list = t.getTagList("joints", 10);
            for (int i = 0; i < list.tagCount(); i++) {
                NBTTagCompound c = list.getCompoundTagAt(i);
                this.joints.add(new Joint(pos(c.getTagList("pos", 3)), EnumFacing.byName(c.getString("front")),
                        EnumFacing.byName(c.getString("top")), c.getString("name"), c.getString("target"), c.getString("pool")));
            }
        }

        private static BlockPos pos(NBTTagList l) {
            return new BlockPos(l.getIntAt(0), l.getIntAt(1), l.getIntAt(2));
        }

        /** Межі частини, повернутої навколо origin. */
        StructureBoundingBox box(BlockPos origin, Rotation r) {
            BlockPos a = origin, b = origin.add(turn(this.size.add(-1, -1, -1), r));
            return new StructureBoundingBox(Math.min(a.getX(), b.getX()), a.getY(), Math.min(a.getZ(), b.getZ()),
                    Math.max(a.getX(), b.getX()), b.getY(), Math.max(a.getZ(), b.getZ()));
        }

        List<Joint> joints(BlockPos origin, Rotation r, Random rand) {
            List<Joint> out = new ArrayList<>();
            for (Joint j : this.joints) {
                out.add(j.at(origin, r));
            }
            Collections.shuffle(out, rand);
            return out;
        }
    }

    private static BlockPos turn(BlockPos p, Rotation r) {
        return Template.transformedBlockPos(new PlacementSettings().setRotation(r).setMirror(Mirror.NONE), p);
    }

    private static Map<String, List<Piece>> pools() throws IOException {
        if (pools == null) {
            Map<String, List<Piece>> out = new HashMap<>();
            Map<String, Piece> loaded = new HashMap<>();
            JsonObject json;
            try (InputStream in = TrailRuins.class.getResourceAsStream(DIR + "pools.json")) {
                json = new JsonParser().parse(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            }
            for (Map.Entry<String, JsonElement> e : json.entrySet()) {
                List<Piece> list = new ArrayList<>();
                JsonArray ids = e.getValue().getAsJsonArray();
                for (JsonElement idJson : ids) {
                    String id = idJson.getAsString();
                    if (!loaded.containsKey(id)) {
                        try (InputStream in = TrailRuins.class.getResourceAsStream(DIR + id + ".nbt")) {
                            loaded.put(id, new Piece(id, CompressedStreamTools.readCompressed(in)));
                        }
                    }
                    list.add(loaded.get(id));
                }
                out.put(e.getKey(), list);
            }
            pools = out;
        }
        return pools;
    }

    // ================= план =================
    /** Вільне місце: межі й частини, що вже стоять у них. Частини всередині двору групи мають власне (межі двору). */
    private static final class Space {
        final StructureBoundingBox bounds;
        final List<StructureBoundingBox> taken = new ArrayList<>();

        Space(StructureBoundingBox bounds) {
            this.bounds = bounds;
        }

        boolean free(StructureBoundingBox b) {
            if (b.minX < this.bounds.minX || b.maxX > this.bounds.maxX || b.minY < this.bounds.minY || b.maxY > this.bounds.maxY
                    || b.minZ < this.bounds.minZ || b.maxZ > this.bounds.maxZ) {
                return false;
            }
            for (StructureBoundingBox t : this.taken) {
                if (t.intersectsWith(b)) {
                    return false;
                }
            }
            return true;
        }
    }

    /** Частина на своєму місці, з уже перетвореним гравієм і вибраними підозрілими блоками. */
    private static final class Placed {
        final Piece piece;
        final BlockPos origin;
        final Rotation rotation;
        final StructureBoundingBox box;
        final Space around;
        final int depth;
        final BlockPos[] pos;
        final IBlockState[] states;
        final Map<BlockPos, ResourceLocation> suspicious = new LinkedHashMap<>();

        Placed(Piece piece, BlockPos origin, Rotation rotation, Space around, int depth, Random rand) {
            this.piece = piece;
            this.origin = origin;
            this.rotation = rotation;
            this.box = piece.box(origin, rotation);
            this.around = around;
            this.depth = depth;
            this.pos = new BlockPos[piece.pos.length];
            this.states = new IBlockState[piece.states.length];
            boolean road = piece.id.startsWith("roads/"), top = piece.id.startsWith("tower/tower_top");
            List<BlockPos> gravel = new ArrayList<>();
            for (int i = 0; i < this.pos.length; i++) {
                this.pos[i] = origin.add(turn(piece.pos[i], rotation));
                IBlockState s = piece.states[i];
                if (!top && s.getBlock() == Blocks.GRAVEL) { // trail_ruins_*_archaeology: частина гравію стає землею
                    if (rand.nextFloat() < 0.2F) {
                        s = Blocks.DIRT.getDefaultState();
                    } else if (rand.nextFloat() < 0.1F) {
                        s = Blocks.DIRT.getDefaultState().withProperty(BlockDirt.VARIANT, BlockDirt.DirtType.COARSE_DIRT);
                    }
                } else if (!top && s.getBlock() == ModBlocks.MUD_BRICKS && rand.nextFloat() < 0.1F) {
                    s = ModBlocks.PACKED_MUD.getDefaultState();
                }
                if (s.getBlock() == Blocks.GRAVEL) {
                    gravel.add(this.pos[i]);
                }
                this.states[i] = s.withRotation(rotation);
            }
            Collections.shuffle(gravel, rand);
            int common = road || top ? 2 : 6, rare = road || top ? 0 : 3;
            for (int i = 0; i < Math.min(common + rare, gravel.size()); i++) {
                this.suspicious.put(gravel.get(i), i < common ? COMMON : RARE);
            }
        }
    }

    private static List<Placed> plan(World world, int sx, int sz, IChunkGenerator generator) throws IOException {
        List<Placed> out = new ArrayList<>();
        BlockPos center = new BlockPos(sx * 16 + 8, 0, sz * 16 + 8);
        if (!(generator instanceof ChunkGeneratorOverworld) || !suits(world.getBiomeProvider().getBiome(center))) {
            return out;
        }
        ChunkPrimer primer = new ChunkPrimer();
        ((ChunkGeneratorOverworld) generator).setBlocksInChunk(sx, sz, primer);
        int surface = 255;
        while (surface > 0 && primer.getBlockState(8, surface - 1, 8).getBlock() == Blocks.AIR) {
            surface--;
        }
        if (surface < 24) {
            return out;
        }
        Map<String, List<Piece>> all = pools();
        Random rand = Archaeology.random(world, sx, sz, SALT);
        Space outside = new Space(new StructureBoundingBox(center.getX() - MAX_DISTANCE, 1, center.getZ() - MAX_DISTANCE,
                center.getX() + MAX_DISTANCE, 255, center.getZ() + MAX_DISTANCE));
        List<Piece> starts = all.get("tower");
        Piece tower = starts.get(rand.nextInt(starts.size()));
        Rotation r0 = Rotation.values()[rand.nextInt(4)];
        BlockPos half = turn(new BlockPos(tower.size.getX() / 2, 0, tower.size.getZ() / 2), r0);
        Placed first = new Placed(tower, new BlockPos(center.getX() - half.getX(), surface - 16, center.getZ() - half.getZ()), r0, outside, 0, rand);
        outside.taken.add(first.box);
        out.add(first);
        Deque<Placed> queue = new ArrayDeque<>();
        queue.add(first);
        while (!queue.isEmpty()) {
            Placed parent = queue.poll();
            Space inside = null;
            for (Joint joint : parent.piece.joints(parent.origin, parent.rotation, rand)) {
                List<Piece> pool = all.get(joint.pool);
                if (pool == null || parent.depth >= MAX_DEPTH) {
                    continue;
                }
                BlockPos next = joint.pos.offset(joint.front);
                Space space = parent.around;
                if (parent.box.isVecInside(next)) {
                    if (inside == null) {
                        inside = new Space(parent.box);
                    }
                    space = inside;
                }
                Placed child = attach(joint, next, pool, space, parent.depth + 1, rand);
                if (child != null) {
                    space.taken.add(child.box);
                    out.add(child);
                    queue.add(child);
                }
            }
        }
        return out;
    }

    private static Placed attach(Joint joint, BlockPos next, List<Piece> pool, Space space, int depth, Random rand) {
        List<Piece> candidates = new ArrayList<>(pool);
        Collections.shuffle(candidates, rand);
        List<Rotation> rotations = new ArrayList<>(java.util.Arrays.asList(Rotation.values()));
        for (Piece piece : candidates) {
            Collections.shuffle(rotations, rand);
            for (Rotation r : rotations) {
                for (Joint other : piece.joints(BlockPos.ORIGIN, r, rand)) {
                    if (joint.fits(other)) {
                        BlockPos origin = next.subtract(other.pos);
                        if (space.free(piece.box(origin, r))) {
                            return new Placed(piece, origin, r, space, depth, rand);
                        }
                    }
                }
            }
        }
        return null;
    }

    private static boolean suits(Biome b) {
        return b == Biomes.TAIGA || b == Biomes.TAIGA_HILLS || b == Biomes.COLD_TAIGA || b == Biomes.COLD_TAIGA_HILLS
                || b == Biomes.REDWOOD_TAIGA || b == Biomes.REDWOOD_TAIGA_HILLS || b == Biomes.MUTATED_REDWOOD_TAIGA
                || b == Biomes.MUTATED_REDWOOD_TAIGA_HILLS || b == Biomes.MUTATED_BIRCH_FOREST || b == Biomes.MUTATED_BIRCH_FOREST_HILLS
                || b == Biomes.JUNGLE || b == Biomes.JUNGLE_HILLS;
    }

    static boolean isStart(World world, int cx, int cz) {
        return OceanRuins.isGridStart(world, cx, cz, ModConfig.trailRuinsSpacing, SEPARATION, SALT);
    }

    // ================= встановлення =================
    /** До озер, руд і дерев: рельєф ще чистий, і поверхню видно точно. */
    @SubscribeEvent
    public static void onPopulate(PopulateChunkEvent.Pre event) {
        World world = event.getWorld();
        if (!ModConfig.trailRuins || world.provider.getDimension() != 0 || world.getWorldType() == WorldType.FLAT
                || !world.getWorldInfo().isMapFeaturesEnabled()) {
            return;
        }
        int cx = event.getChunkX(), cz = event.getChunkZ();
        int reach = MAX_DISTANCE / 16 + 1;
        for (int sx = cx - reach; sx <= cx + reach; sx++) {
            for (int sz = cz - reach; sz <= cz + reach; sz++) {
                if (isStart(world, sx, sz)) {
                    for (Placed p : layout(world, sx, sz, event.getGenerator())) {
                        place(world, p, new StructureBoundingBox(cx * 16 + 8, cz * 16 + 8, cx * 16 + 23, cz * 16 + 23));
                    }
                }
            }
        }
    }

    private static synchronized List<Placed> layout(World world, int sx, int sz, IChunkGenerator generator) {
        if (cacheSeed != world.getSeed()) {
            LAYOUTS.clear();
            cacheSeed = world.getSeed();
        }
        long key = net.minecraft.util.math.ChunkPos.asLong(sx, sz);
        List<Placed> plan = LAYOUTS.get(key);
        if (plan == null) {
            try {
                plan = plan(world, sx, sz, generator);
            } catch (IOException | RuntimeException e) {
                FutureMCAdditional.log().error("Руїни стежок у чанку {}, {} не склалися", sx, sz, e);
                plan = Collections.emptyList();
            }
            LAYOUTS.put(key, plan);
        }
        return plan;
    }

    private static void place(World world, Placed p, StructureBoundingBox chunk) {
        if (!p.box.intersectsWith(chunk.minX, chunk.minZ, chunk.maxX, chunk.maxZ)) {
            return;
        }
        boolean tower = p.piece.id.startsWith("tower/tower_");
        int[] surface = new int[256];
        for (int i = 0; i < p.pos.length; i++) {
            BlockPos q = p.pos[i];
            int x = q.getX() - chunk.minX, z = q.getZ() - chunk.minZ;
            if (x < 0 || x > 15 || z < 0 || z > 15) {
                continue;
            }
            if (!tower) { // над схилом нічого не висить: усе, крім вежі, лишається під землею
                int column = x * 16 + z;
                if (surface[column] == 0) {
                    surface[column] = world.getTopSolidOrLiquidBlock(q).getY();
                }
                if (q.getY() >= surface[column]) {
                    continue;
                }
            }
            world.setBlockState(q, p.states[i], 2);
        }
        if (ModConfig.archaeology) {
            for (Map.Entry<BlockPos, ResourceLocation> e : p.suspicious.entrySet()) {
                BlockPos q = e.getKey();
                if (q.getX() >= chunk.minX && q.getX() <= chunk.maxX && q.getZ() >= chunk.minZ && q.getZ() <= chunk.maxZ
                        && world.getBlockState(q).getBlock() == Blocks.GRAVEL && Archaeology.replaceable(world, q)) {
                    Archaeology.place(world, q, ModBlocks.SUSPICIOUS_GRAVEL, e.getValue());
                }
            }
        }
    }
}

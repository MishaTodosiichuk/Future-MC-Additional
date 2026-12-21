package com.futuremcadditional.world;

import java.util.Random;

import com.futuremcadditional.registry.ModBlocks;

import net.minecraft.block.Block;
import net.minecraft.block.BlockLeaves;
import net.minecraft.block.BlockRotatedPillar;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** Дерева з саджанців — алгоритми 26.x (у світі їх саджає GroveGenerator). */
public final class ModTrees {
    public enum Type { CHERRY, MANGROVE, PALE_OAK, POPLAR }

    private ModTrees() {
    }

    /**
     * Прапорці для колод і листя: під час генерації світу — 2, без сповіщення сусідів, як у ванільних деревах (так
     * удвічі швидше); саджанець, що виріс у гравця, — 3. Лише потік сервера.
     */
    private static int flags = 2;

    /** Дерево з саджанця: сусіди (вода, редстоун) дізнаються про нові блоки. */
    public static void growFromSapling(Type type, Block sapling, World world, BlockPos pos, Random rand) {
        flags = 3;
        try {
            grow(type, sapling, world, pos, rand);
        } finally {
            flags = 2;
        }
    }

    public static void grow(Type type, Block sapling, World world, BlockPos pos, Random rand) {
        if (!world.isAreaLoaded(pos, 8)) {
            return; // інакше крона на межі підвантажила б (чи навіть згенерувала) сусідній чанк
        }
        switch (type) {
            case CHERRY: cherry(sapling, world, pos, rand); break;
            case MANGROVE: mangrove(sapling, world, pos, rand); break;
            case PALE_OAK: paleOak(sapling, world, pos, rand); break;
            case POPLAR: poplar(sapling, world, pos, ModBlocks.POPLAR_LEAVES[rand.nextInt(3)], rand); break;
            default: break;
        }
    }

    // ---------------------------------------------------------------------------------------------
    private static boolean free(World world, BlockPos p, Block sapling) {
        if (p.getY() < 1 || p.getY() >= world.getHeight() - 1) {
            return false;
        }
        IBlockState s = world.getBlockState(p);
        Block b = s.getBlock();
        return b == sapling || world.isAirBlock(p) || b.isLeaves(s, world, p) || b.isReplaceable(world, p);
    }

    private static IBlockState log(int i, EnumFacing.Axis axis) {
        return ModBlocks.TREE_LOGS[i].getDefaultState().withProperty(BlockRotatedPillar.AXIS, axis);
    }

    private static void setLog(World world, BlockPos p, IBlockState log, Block sapling) {
        if (free(world, p, sapling)) {
            world.setBlockState(p, log, flags);
        }
    }

    private static void setLeaf(World world, BlockPos p, int i) {
        setLeaf(world, p, ModBlocks.TREE_LEAVES[i]);
    }

    private static void setLeaf(World world, BlockPos p, Block leaf) {
        IBlockState s = world.getBlockState(p);
        if (world.isAirBlock(p) || (s.getBlock().isReplaceable(world, p) && s.getMaterial() != Material.WATER)) {
            world.setBlockState(p, leaf.getDefaultState()
                    .withProperty(BlockLeaves.DECAYABLE, true).withProperty(BlockLeaves.CHECK_DECAY, false), flags);
        }
    }

    // ---------------------------------------------------------------------------------------------
    // ---------------------------------------------------------------------------------------------
    // Вишня як у 26.x: CherryTrunkPlacer(7, 1, 0; гілок 1-3; довжина гілки 2-4; початок -4..-3; кінець -1..0)
    // + CherryFoliagePlacer(радіус 4, висота 5; діри знизу 0.25, на кутах 0.25; звисання 1/6, продовження 1/3).

    private static void cherry(Block sapling, World world, BlockPos pos, Random rand) {
        int height = 7 + rand.nextInt(2);
        int branchStart = Math.max(0, height - 1 - 3 - rand.nextInt(2)); // -4..-3
        int secondStart = Math.max(0, height - 1 - 4);
        if (secondStart >= branchStart) {
            secondStart++;
        }
        int branches = 1 + rand.nextInt(3);
        boolean three = branches == 3;
        boolean two = branches >= 2;
        int trunk = three ? height : two ? Math.max(branchStart, secondStart) + 1 : branchStart + 1;
        // місце: стовбур і простір над ним
        for (int y = 0; y <= height + 2; y++) {
            if (!free(world, pos.up(y), sapling)) {
                return;
            }
        }
        world.setBlockToAir(pos);
        java.util.Set<BlockPos> logs = new java.util.LinkedHashSet<>();
        java.util.List<BlockPos> crowns = new java.util.ArrayList<>();
        for (int y = 0; y < trunk; y++) {
            logs.add(pos.up(y));
            setLog(world, pos.up(y), log(0, EnumFacing.Axis.Y), sapling);
        }
        if (three) {
            crowns.add(pos.up(trunk));
        }
        EnumFacing dir = EnumFacing.Plane.HORIZONTAL.random(rand);
        crowns.add(cherryBranch(world, pos, rand, height, dir, branchStart, branchStart < trunk - 1, sapling));
        if (two) {
            crowns.add(cherryBranch(world, pos, rand, height, dir.getOpposite(), secondStart, secondStart < trunk - 1, sapling));
        }
        for (BlockPos c : crowns) {
            cherryFoliage(world, c, rand);
        }
    }

    private static BlockPos cherryBranch(World world, BlockPos pos, Random rand, int height, EnumFacing dir, int start,
                                         boolean belowTop, Block sapling) {
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos(pos.up(start));
        int endY = height - 1 - rand.nextInt(2); // -1..0
        boolean longer = belowTop || endY < start;
        int length = 2 + rand.nextInt(3) + (longer ? 1 : 0);
        BlockPos end = pos.offset(dir, length).up(endY);
        for (int k = 0; k < (longer ? 2 : 1); k++) {
            m.move(dir);
            setLog(world, m.toImmutable(), log(0, dir.getAxis()), sapling);
        }
        EnumFacing vertical = end.getY() > m.getY() ? EnumFacing.UP : EnumFacing.DOWN;
        for (int guard = 0; guard < 32; guard++) {
            int dist = Math.abs(end.getX() - m.getX()) + Math.abs(end.getY() - m.getY()) + Math.abs(end.getZ() - m.getZ());
            if (dist == 0) {
                break;
            }
            float up = Math.abs(end.getY() - m.getY()) / (float) dist;
            boolean goUp = rand.nextFloat() < up;
            m.move(goUp ? vertical : dir);
            setLog(world, m.toImmutable(), log(0, goUp ? EnumFacing.Axis.Y : dir.getAxis()), sapling);
        }
        return end.up();
    }

    private static void cherryFoliage(World world, BlockPos c, Random rand) {
        int r = 3; // foliageRadius 4 - 1
        cherryRow(world, c, r - 2, 2, rand);
        cherryRow(world, c, r - 1, 1, rand);
        cherryRow(world, c, r, 0, rand);
        cherryRowHanging(world, c, r, -1, rand);
        cherryRowHanging(world, c, r - 1, -2, rand);
    }

    private static boolean cherrySkip(Random rand, int dx, int y, int dz, int range) {
        dx = Math.abs(dx);
        dz = Math.abs(dz);
        if (y == -1 && (dx == range || dz == range) && rand.nextFloat() < 0.25F) {
            return true;
        }
        boolean corner = dx == range && dz == range;
        if (range > 2) {
            return corner || dx + dz > range * 2 - 2 && rand.nextFloat() < 0.25F;
        }
        return corner && rand.nextFloat() < 0.25F;
    }

    private static void cherryRow(World world, BlockPos c, int range, int y, Random rand) {
        for (int dx = -range; dx <= range; dx++) {
            for (int dz = -range; dz <= range; dz++) {
                if (!cherrySkip(rand, dx, y, dz, range)) {
                    setLeaf(world, c.add(dx, y, dz), 0);
                }
            }
        }
    }

    /** Ряд листя, під краєм якого де-не-де звисає листя (1-2 блоки). */
    private static void cherryRowHanging(World world, BlockPos c, int range, int y, Random rand) {
        cherryRow(world, c, range, y, rand);
        for (int dx = -range; dx <= range; dx++) {
            for (int dz = -range; dz <= range; dz++) {
                if (Math.abs(dx) != range && Math.abs(dz) != range) {
                    continue; // лише край ряду
                }
                BlockPos p = c.add(dx, y - 1, dz);
                if (world.getBlockState(p.up()).getBlock() != ModBlocks.TREE_LEAVES[0]) {
                    continue;
                }
                if (hangLeaf(world, c, p, 1.0F / 6.0F, rand)) {
                    hangLeaf(world, c, p.down(), 1.0F / 3.0F, rand);
                }
            }
        }
    }

    private static boolean hangLeaf(World world, BlockPos c, BlockPos p, float chance, Random rand) {
        int dist = Math.abs(p.getX() - c.getX()) + Math.abs(p.getY() - c.getY()) + Math.abs(p.getZ() - c.getZ());
        if (dist >= 7 || rand.nextFloat() > chance) {
            return false;
        }
        setLeaf(world, p, 0);
        return world.getBlockState(p).getBlock() == ModBlocks.TREE_LEAVES[0];
    }

    // ---------------------------------------------------------------------------------------------
    // Мангр як у 26.x: MangroveRootPlacer (стовбур піднятий на 1-3, коріння до ґрунту, у багні — багнисте),
    // UpwardsBranchingTrunkPlacer(2, 1, 4; гілка з імовірністю 0.5 на колоду, 1-4 кроки),
    // RandomSpreadFoliagePlacer(радіус 3, висота 2, 70 спроб) + ліани 0.125 + пропагули 0.14.

    private static boolean mangroveGrowThrough(IBlockState s) {
        Block b = s.getBlock();
        return b == ModBlocks.MUD || b == ModBlocks.MUDDY_MANGROVE_ROOTS || b == ModBlocks.MANGROVE_ROOTS
                || b == ModBlocks.MOSS_CARPET || b == net.minecraft.init.Blocks.VINE || b == ModBlocks.TREE_SAPLINGS[1]
                || b == net.minecraft.init.Blocks.SNOW_LAYER || b == ModBlocks.TREE_LEAVES[1] || b == ModBlocks.TREE_LOGS[1];
    }

    private static boolean mangroveFree(World world, BlockPos p, Block sapling) {
        return free(world, p, sapling) || (p.getY() >= 1 && p.getY() < world.getHeight() - 1 && mangroveGrowThrough(world.getBlockState(p)));
    }

    private static void mangrove(Block sapling, World world, BlockPos pos, Random rand) {
        BlockPos trunk = pos.up(1 + rand.nextInt(3));
        int height = 2 + rand.nextInt(2) + rand.nextInt(5);
        for (int y = 0; y <= trunk.getY() - pos.getY() + height + 1; y++) {
            if (!mangroveFree(world, pos.up(y), sapling)) {
                return;
            }
        }
        // коріння (спершу симуляція: якщо десь корінь задовгий — дерево не росте, як у ванілі)
        java.util.List<BlockPos> roots = new java.util.ArrayList<>();
        roots.add(trunk.down());
        for (EnumFacing dir : EnumFacing.Plane.HORIZONTAL) {
            java.util.List<BlockPos> line = new java.util.ArrayList<>();
            if (!simulateRoots(world, rand, trunk.offset(dir), dir, trunk, line, 0, sapling)) {
                return;
            }
            roots.addAll(line);
            roots.add(trunk.offset(dir));
        }
        world.setBlockToAir(pos);
        for (BlockPos r : roots) {
            Block b = world.getBlockState(r).getBlock();
            boolean muddy = b == ModBlocks.MUD || b == ModBlocks.MUDDY_MANGROVE_ROOTS;
            world.setBlockState(r, (muddy ? ModBlocks.MUDDY_MANGROVE_ROOTS : ModBlocks.MANGROVE_ROOTS).getDefaultState(), 2);
            if (rand.nextFloat() < 0.5F && world.isAirBlock(r.up())) {
                world.setBlockState(r.up(), ModBlocks.MOSS_CARPET.getDefaultState(), 2);
            }
        }
        // стовбур і гілки
        java.util.List<BlockPos> crowns = new java.util.ArrayList<>();
        IBlockState up = log(1, EnumFacing.Axis.Y);
        for (int i = 0; i < height; i++) {
            BlockPos lp = trunk.up(i);
            if (mangroveLog(world, lp, up, sapling) && i < height - 1 && rand.nextFloat() < 0.5F) {
                EnumFacing dir = EnumFacing.Plane.HORIZONTAL.random(rand);
                int len = rand.nextInt(2);
                int branchPos = Math.max(0, len - rand.nextInt(2) - 1);
                int steps = 1 + rand.nextInt(4);
                int along = lp.getY() + branchPos, x = lp.getX(), z = lp.getZ();
                for (int k = branchPos; k < height && steps > 0; k++, steps--) {
                    if (k >= 1) {
                        int y = lp.getY() + k;
                        x += dir.getFrontOffsetX();
                        z += dir.getFrontOffsetZ();
                        along = y;
                        BlockPos bp = new BlockPos(x, y, z);
                        if (mangroveLog(world, bp, up, sapling)) {
                            along = y + 1;
                        }
                        crowns.add(bp);
                    }
                }
                if (along - lp.getY() > 1) {
                    crowns.add(new BlockPos(x, along, z));
                    crowns.add(new BlockPos(x, along - 2, z));
                }
            }
            if (i == height - 1) {
                crowns.add(lp.up());
            }
        }
        java.util.List<BlockPos> leaves = new java.util.ArrayList<>();
        for (BlockPos c : crowns) {
            for (int k = 0; k < 70; k++) {
                BlockPos lp = c.add(rand.nextInt(3) - rand.nextInt(3), rand.nextInt(2) - rand.nextInt(2), rand.nextInt(3) - rand.nextInt(3));
                if (world.isAirBlock(lp) || (free(world, lp, sapling) && !world.getBlockState(lp).getBlock().isLeaves(world.getBlockState(lp), world, lp))) {
                    setLeaf(world, lp, 1);
                    if (world.getBlockState(lp).getBlock() == ModBlocks.TREE_LEAVES[1]) {
                        leaves.add(lp);
                    }
                }
            }
        }
        // ліани (LeaveVineDecorator 0.125)
        for (BlockPos l : leaves) {
            for (EnumFacing f : EnumFacing.Plane.HORIZONTAL) {
                if (rand.nextFloat() < 0.125F && world.isAirBlock(l.offset(f))) {
                    IBlockState vine = net.minecraft.init.Blocks.VINE.getDefaultState()
                            .withProperty(net.minecraft.block.BlockVine.getPropertyFor(f.getOpposite()), true);
                    BlockPos v = l.offset(f);
                    world.setBlockState(v, vine, 2);
                    for (int n = 0; n < 4 && world.isAirBlock(v.down()); n++) {
                        v = v.down();
                        world.setBlockState(v, vine, 2);
                    }
                }
            }
        }
        // пропагули (AttachedToLeavesDecorator: 0.14, 2 вільні блоки знизу, не ближче 1 блока)
        java.util.Collections.shuffle(leaves, rand);
        java.util.Set<BlockPos> excluded = new java.util.HashSet<>();
        for (BlockPos l : leaves) {
            BlockPos p = l.down();
            if (excluded.contains(p) || rand.nextFloat() >= 0.14F || !world.isAirBlock(p) || !world.isAirBlock(p.down())) {
                continue;
            }
            world.setBlockState(p, ((com.futuremcadditional.block.BlockMangrovePropagule) ModBlocks.TREE_SAPLINGS[1])
                    .hanging(rand.nextInt(5)), 2);
            for (BlockPos q : BlockPos.getAllInBox(p.add(-1, 0, -1), p.add(1, 0, 1))) {
                excluded.add(q);
            }
        }
    }

    private static boolean mangroveLog(World world, BlockPos p, IBlockState log, Block sapling) {
        if (!mangroveFree(world, p, sapling)) {
            return false;
        }
        world.setBlockState(p, log, 2);
        return true;
    }

    private static boolean simulateRoots(World world, Random rand, BlockPos p, EnumFacing dir, BlockPos origin,
                                         java.util.List<BlockPos> out, int layer, Block sapling) {
        if (layer == 15 || out.size() > 15) {
            return false;
        }
        BlockPos below = p.down(), next = p.offset(dir);
        int width = Math.abs(p.getX() - origin.getX()) + Math.abs(p.getY() - origin.getY()) + Math.abs(p.getZ() - origin.getZ());
        BlockPos[] cand;
        if (width > 5 && width <= 8) {
            cand = rand.nextFloat() < 0.2F ? new BlockPos[] { below, next.down() } : new BlockPos[] { below };
        } else if (width > 8) {
            cand = new BlockPos[] { below };
        } else if (rand.nextFloat() < 0.2F) {
            cand = new BlockPos[] { below };
        } else {
            cand = new BlockPos[] { rand.nextBoolean() ? next : below };
        }
        for (BlockPos c : cand) {
            if (mangroveFree(world, c, sapling)) {
                out.add(c);
                if (!simulateRoots(world, rand, c, dir, origin, out, layer + 1, sapling)) {
                    return false;
                }
            }
        }
        return true;
    }

    // ---------------------------------------------------------------------------------------------
    // Блідий дуб як у 26.x: DarkOakTrunkPlacer(6, 2, 1) + DarkOakFoliagePlacer(0, 0) + PaleMossDecorator(листя 0.15,
    // стовбур 0.4, земля 0.8). Потрібно 4 саджанці квадратом.

    private static void paleOak(Block sapling, World world, BlockPos pos, Random rand) {
        BlockPos base = null;
        for (int[] o : new int[][] { { 0, 0 }, { -1, 0 }, { 0, -1 }, { -1, -1 } }) {
            BlockPos c = pos.add(o[0], 0, o[1]);
            if (world.getBlockState(c).getBlock() == sapling && world.getBlockState(c.east()).getBlock() == sapling
                    && world.getBlockState(c.south()).getBlock() == sapling && world.getBlockState(c.add(1, 0, 1)).getBlock() == sapling) {
                base = c;
                break;
            }
        }
        if (base == null) {
            return;
        }
        int height = 6 + rand.nextInt(3) + rand.nextInt(2);
        for (int y = 0; y <= height + 1; y++) {
            for (BlockPos q : BlockPos.getAllInBox(base.up(y), base.add(1, y, 1))) {
                if (!free(world, q, sapling)) {
                    return;
                }
            }
        }
        for (BlockPos q : BlockPos.getAllInBox(base, base.add(1, 0, 1))) {
            world.setBlockToAir(q);
            dirtBelow(world, q.down());
        }
        IBlockState up = log(2, EnumFacing.Axis.Y);
        java.util.List<BlockPos> logs = new java.util.ArrayList<>();
        EnumFacing lean = EnumFacing.Plane.HORIZONTAL.random(rand);
        int leanHeight = height - rand.nextInt(4);
        int leanSteps = 2 - rand.nextInt(3);
        int x = base.getX(), z = base.getZ(), tx = x, tz = z, ey = base.getY() + height - 1;
        for (int dy = 0; dy < height; dy++) {
            if (dy >= leanHeight && leanSteps > 0) {
                tx += lean.getFrontOffsetX();
                tz += lean.getFrontOffsetZ();
                leanSteps--;
            }
            BlockPos b = new BlockPos(tx, base.getY() + dy, tz);
            if (world.isAirBlock(b) || world.getBlockState(b).getBlock().isLeaves(world.getBlockState(b), world, b)) {
                for (BlockPos q : new BlockPos[] { b, b.east(), b.south(), b.south().east() }) {
                    if (free(world, q, sapling)) {
                        world.setBlockState(q, up, 2);
                        logs.add(q);
                    }
                }
            }
        }
        java.util.List<BlockPos> leaves = new java.util.ArrayList<>();
        darkOakFoliage(world, new BlockPos(tx, ey, tz), true, rand, leaves);
        for (int ox = -1; ox <= 2; ox++) {
            for (int oz = -1; oz <= 2; oz++) {
                if ((ox < 0 || ox > 1 || oz < 0 || oz > 1) && rand.nextInt(3) <= 0) {
                    int length = rand.nextInt(3) + 2;
                    for (int by = 0; by < length; by++) {
                        BlockPos q = new BlockPos(x + ox, ey - by - 1, z + oz);
                        if (free(world, q, sapling)) {
                            world.setBlockState(q, up, 2);
                            logs.add(q);
                        }
                    }
                    darkOakFoliage(world, new BlockPos(x + ox, ey, z + oz), false, rand, leaves);
                }
            }
        }
        // блідий мох: звисає з листя й колод, латка на землі
        for (BlockPos l : leaves) {
            if (rand.nextFloat() < 0.15F && world.isAirBlock(l.down())) {
                mossHanger(world, l.down(), rand);
            }
        }
        for (BlockPos l : logs) {
            if (rand.nextFloat() < 0.4F && world.isAirBlock(l.down())) {
                mossHanger(world, l.down(), rand);
            }
        }
        if (rand.nextFloat() < 0.8F) {
            paleMossPatch(world, base.up(), rand);
        }
    }

    private static void darkOakFoliage(World world, BlockPos c, boolean two, Random rand, java.util.List<BlockPos> out) {
        if (two) {
            darkOakRow(world, c, 2, -1, true, rand, out);
            darkOakRow(world, c, 3, 0, true, rand, out);
            darkOakRow(world, c, 2, 1, true, rand, out);
            if (rand.nextBoolean()) {
                darkOakRow(world, c, 0, 2, true, rand, out);
            }
        } else {
            darkOakRow(world, c, 2, -1, false, rand, out);
            darkOakRow(world, c, 1, 0, false, rand, out);
        }
    }

    private static void darkOakRow(World world, BlockPos c, int r, int y, boolean two, Random rand, java.util.List<BlockPos> out) {
        int off = two ? 1 : 0;
        for (int dx = -r; dx <= r + off; dx++) {
            for (int dz = -r; dz <= r + off; dz++) {
                if (y == 0 && two && (dx == -r || dx >= r) && (dz == -r || dz >= r)) {
                    continue;
                }
                int ax = two ? Math.min(Math.abs(dx), Math.abs(dx - 1)) : Math.abs(dx);
                int az = two ? Math.min(Math.abs(dz), Math.abs(dz - 1)) : Math.abs(dz);
                if (y == -1 && !two && ax == r && az == r || y == 1 && ax + az > r * 2 - 2) {
                    continue;
                }
                BlockPos p = c.add(dx, y, dz);
                if (world.isAirBlock(p) || world.getBlockState(p).getBlock().isReplaceable(world, p)
                        && world.getBlockState(p).getMaterial() != Material.WATER) {
                    setLeaf(world, p, 2);
                    out.add(p);
                }
            }
        }
    }

    private static void mossHanger(World world, BlockPos p, Random rand) {
        while (world.isAirBlock(p.down()) && rand.nextFloat() >= 0.5F) {
            world.setBlockState(p, ModBlocks.PALE_HANGING_MOSS.getDefaultState(), 2);
            p = p.down();
        }
        world.setBlockState(p, ModBlocks.PALE_HANGING_MOSS.getDefaultState(), 2);
    }

    private static boolean mossReplaceable(IBlockState s) {
        Block b = s.getBlock();
        return b == net.minecraft.init.Blocks.GRASS || b == net.minecraft.init.Blocks.DIRT || b == net.minecraft.init.Blocks.STONE
                || b == net.minecraft.init.Blocks.MYCELIUM || b == ModBlocks.MUD || b == ModBlocks.ROOTED_DIRT
                || b == ModBlocks.MOSS_BLOCK || b == ModBlocks.PALE_MOSS_BLOCK;
    }

    /** Як vegetation_patch pale_moss_patch: радіус 2-4, край 0.75, рослинність 0.3, пошук підлоги на 5 вниз. */
    private static void paleMossPatch(World world, BlockPos origin, Random rand) {
        int r = 2 + rand.nextInt(3);
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                boolean ex = Math.abs(dx) == r, ez = Math.abs(dz) == r;
                if (ex && ez || (ex || ez) && rand.nextFloat() >= 0.75F) {
                    continue;
                }
                BlockPos p = origin.add(dx, 0, dz);
                for (int k = 0; k < 5 && !world.isAirBlock(p); k++) {
                    p = p.up();
                }
                for (int k = 0; k < 5 && world.isAirBlock(p.down()); k++) {
                    p = p.down();
                }
                if (!world.isAirBlock(p) || !mossReplaceable(world.getBlockState(p.down()))) {
                    continue;
                }
                world.setBlockState(p.down(), ModBlocks.PALE_MOSS_BLOCK.getDefaultState(), 2);
                if (rand.nextFloat() < 0.3F) {
                    int v = rand.nextInt(60);
                    if (v < 25) {
                        world.setBlockState(p, ModBlocks.PALE_MOSS_CARPET.getDefaultState(), 2);
                    } else if (v < 50) {
                        world.setBlockState(p, net.minecraft.init.Blocks.TALLGRASS.getDefaultState()
                                .withProperty(net.minecraft.block.BlockTallGrass.TYPE, net.minecraft.block.BlockTallGrass.EnumType.GRASS), 2);
                    } else if (world.isAirBlock(p.up())) {
                        net.minecraft.init.Blocks.DOUBLE_PLANT.placeAt(world, p, net.minecraft.block.BlockDoublePlant.EnumPlantType.GRASS, 2);
                    }
                }
            }
        }
    }

    private static void dirtBelow(World world, BlockPos p) {
        Block b = world.getBlockState(p).getBlock();
        if (b == net.minecraft.init.Blocks.GRASS || b == net.minecraft.init.Blocks.FARMLAND || b == net.minecraft.init.Blocks.MYCELIUM) {
            world.setBlockState(p, net.minecraft.init.Blocks.DIRT.getDefaultState(), 2);
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Тополя як у 26.x: PoplarTrunkPlacer(7, 4, 0; над гілками 4; гілок 1-4) + PoplarFoliagePlacer (ромби, радіус
    // 5/6/7/8 з вагами 5/5/1/1, висота 5-6, бічні діри 0.15) + ShelfMushroomDecorator(0.4).

    public static void poplar(Block sapling, World world, BlockPos pos, Block leaf, Random rand) {
        int height = 7 + rand.nextInt(5);
        for (int y = 0; y <= height + 1; y++) {
            if (!free(world, pos.up(y), sapling)) {
                return;
            }
        }
        world.setBlockToAir(pos);
        dirtBelow(world, pos.down());
        IBlockState up = log(3, EnumFacing.Axis.Y);
        java.util.List<BlockPos> logs = new java.util.ArrayList<>();
        int toBranches = height - 4;
        for (int y = 0; y < height; y++) {
            BlockPos lp = pos.up(y);
            if (free(world, lp, sapling)) {
                world.setBlockState(lp, up, 2);
                logs.add(lp);
            }
            if (y == toBranches - 1) {
                java.util.List<EnumFacing> dirs = new java.util.ArrayList<>(java.util.Arrays.asList(EnumFacing.HORIZONTALS));
                java.util.Collections.shuffle(dirs, rand);
                int branches = 1 + rand.nextInt(4);
                for (int k = 0; k < branches; k++) {
                    BlockPos bp = lp.offset(dirs.get(k));
                    if (free(world, bp, sapling)) {
                        world.setBlockState(bp, log(3, dirs.get(k).getAxis()), 2);
                        logs.add(bp);
                    }
                }
            }
        }
        // крона
        int w = rand.nextInt(12);
        int radius = (w < 5 ? 5 : w < 10 ? 6 : w < 11 ? 7 : 8) - 1;
        int fh = 5 + rand.nextInt(2);
        boolean flip = rand.nextBoolean();
        BlockPos c = pos.up(toBranches);
        poplarRow(world, c, radius - 2, fh - 1, fh, flip, leaf, rand);
        poplarRow(world, c, radius - 1, fh - 2, fh, flip, leaf, rand);
        poplarRow(world, c, radius - 1, fh - 3, fh, flip, leaf, rand);
        for (int y = fh - 4; y >= 1; y--) {
            poplarRow(world, c, radius, y, fh, flip, leaf, rand);
        }
        // усередині великої крони листя на осях стає гілками
        int ly = fh - 4;
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                int ax = Math.abs(dx), az = Math.abs(dz);
                if (ax + az <= radius * 2 - poplarCut(dx, dz, radius, poplarPartial(fh, ly), flip)
                        && (az == 0 && radius - ax >= 4 || ax == 0 && radius - az >= 4)) {
                    BlockPos p = c.add(dx, ly, dz);
                    if (world.getBlockState(p).getBlock() == leaf) {
                        world.setBlockState(p, log(3, az == 0 ? EnumFacing.Axis.X : EnumFacing.Axis.Z), 2);
                        logs.add(p);
                    }
                }
            }
        }
        poplarRow(world, c, radius - 1, 0, fh, flip, leaf, rand);
        poplarRow(world, c, Math.max(1, Math.min(2, radius - 2)), -1, fh, flip, leaf, rand);
        // полицеві гриби на стовбурі (1-4 блоки над основою), з двох перпендикулярних боків
        if (rand.nextFloat() < 0.4F) {
            EnumFacing first = EnumFacing.Plane.HORIZONTAL.random(rand);
            EnumFacing[] dirs = { first, first.rotateY() };
            logs.sort(java.util.Comparator.comparingInt(BlockPos::getY));
            int baseY = logs.get(0).getY();
            for (BlockPos l : logs) {
                int dy = l.getY() - baseY;
                if (dy < 1 || dy > 4) {
                    continue;
                }
                for (EnumFacing f : dirs) {
                    if (rand.nextFloat() <= 0.25F && placeShelf(world, l.offset(f), f, rand)) {
                        break;
                    }
                }
            }
        }
    }

    /** Повалена тополя (FallenTreeFeature): пеньок і колода 2-5 блоків за 2-3 блоки від нього, з трутовиками. */
    static void fallenPoplar(World world, BlockPos pos, Random rand) {
        dirtBelow(world, pos.down());
        world.setBlockState(pos, log(3, EnumFacing.Axis.Y), 2);
        EnumFacing dir = EnumFacing.Plane.HORIZONTAL.random(rand);
        int length = 2 + rand.nextInt(4);
        BlockPos start = pos.offset(dir, 2 + rand.nextInt(2)).up();
        for (int i = 0; i < 6 && !(open(world, start) && lies(world, start)); i++) {
            start = start.down();
        }
        int gap = 0;
        for (int i = 0; i < length; i++) {
            BlockPos p = start.offset(dir, i);
            gap = lies(world, p) ? 0 : gap + 1;
            if (!open(world, p) || gap > 2) {
                return;
            }
        }
        for (int i = 0; i < length; i++) {
            world.setBlockState(start.offset(dir, i), log(3, dir.getAxis()), 2);
        }
        if (rand.nextFloat() >= 0.8F) {
            return;
        }
        for (int i = 0; i < length; i++) {
            BlockPos l = start.offset(dir, i);
            for (EnumFacing f : new EnumFacing[] { dir.rotateY(), dir.rotateYCCW() }) {
                BlockPos p = l.offset(f);
                if (rand.nextFloat() <= 0.25F && world.getBlockState(p.offset(dir)).getBlock() != ModBlocks.SHELF_MUSHROOM
                        && world.getBlockState(p.offset(dir.getOpposite())).getBlock() != ModBlocks.SHELF_MUSHROOM
                        && world.getBlockState(l.offset(f.getOpposite())).getBlock() != ModBlocks.SHELF_MUSHROOM) {
                    placeShelf(world, p, f, rand);
                }
            }
        }
    }

    private static boolean open(World world, BlockPos p) {
        IBlockState s = world.getBlockState(p);
        return !s.getMaterial().isLiquid() && s.getBlock().isReplaceable(world, p);
    }

    private static boolean lies(World world, BlockPos p) {
        return world.getBlockState(p.down()).isSideSolid(world, p.down(), EnumFacing.UP);
    }

    private static boolean placeShelf(World world, BlockPos p, EnumFacing f, Random rand) {
        if (!(world.isAirBlock(p) || world.getBlockState(p).getBlock().isReplaceable(world, p))
                || world.getBlockState(p.down()).getBlock() == ModBlocks.SHELF_MUSHROOM) {
            return false;
        }
        for (EnumFacing n : EnumFacing.values()) {
            if (world.getBlockState(p.offset(n)).getMaterial() == Material.WATER || world.getBlockState(p).getMaterial() == Material.WATER) {
                return false;
            }
        }
        world.setBlockState(p, ModBlocks.SHELF_MUSHROOM.getDefaultState()
                .withProperty(com.futuremcadditional.block.BlockShelfMushroom.FACING, f)
                .withProperty(com.futuremcadditional.block.BlockShelfMushroom.AGE, rand.nextInt(2)), 2);
        return true;
    }

    private static boolean poplarPartial(int fh, int y) {
        return fh - 1 == y || fh - 2 == y;
    }

    private static int poplarCut(int dx, int dz, int r, boolean partial, boolean flip) {
        boolean small = flip ? (dx > 0 && dz > 0 || dz < 0 && dx < 0) : (dx > 0 && dz < 0 || dz > 0 && dx < 0);
        return small ? r - 1 : partial ? r + 1 : r;
    }

    private static void poplarRow(World world, BlockPos c, int r, int y, int fh, boolean flip, Block leaf, Random rand) {
        boolean partial = poplarPartial(fh, y);
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                int ax = Math.abs(dx), az = Math.abs(dz);
                if (partial && (ax == r || az == r)) {
                    continue;
                }
                int side = rand.nextFloat() <= 0.15F ? 1 : 0;
                if (ax + az <= r * 2 - (poplarCut(dx, dz, r, partial, flip) + side)) {
                    setLeaf(world, c.add(dx, y, dz), leaf);
                }
            }
        }
    }
}

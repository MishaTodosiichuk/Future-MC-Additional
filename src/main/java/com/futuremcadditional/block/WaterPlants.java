package com.futuremcadditional.block;

import net.minecraft.block.Block;
import net.minecraft.block.BlockLiquid;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * У 1.12 немає "waterlogged" блоків. Тому морські рослини мають матеріал WATER
 * та властивість BlockLiquid.LEVEL = 0: гра вважає їх джерелом води (плавання, потоки, туман),
 * а саму воду навколо рослини малює модель блоку.
 */
public final class WaterPlants {

    public static boolean isWaterSource(IBlockState state) {
        Block b = state.getBlock();
        return (b == Blocks.WATER || b == Blocks.FLOWING_WATER) && state.getValue(BlockLiquid.LEVEL) == 0;
    }

    public static boolean hasSolidTop(IBlockAccess world, BlockPos pos) {
        IBlockState state = world.getBlockState(pos);
        return state.getBlockFaceShape(world, pos, EnumFacing.UP) == BlockFaceShape.SOLID
                && state.getBlock() != Blocks.MAGMA;
    }

    public static void setWater(World world, BlockPos pos) {
        world.setBlockState(pos, Blocks.WATER.getDefaultState(), world.isRemote ? 11 : 3);
    }

    /** Грань "води" не малюється, якщо поруч вода або непрозорий блок. */
    public static boolean shouldRenderWaterSide(IBlockAccess world, BlockPos pos, EnumFacing side) {
        BlockPos other = pos.offset(side);
        IBlockState state = world.getBlockState(other);
        if (state.getMaterial() == Material.WATER) {
            return false;
        }
        return !state.doesSideBlockRendering(world, other, side.getOpposite());
    }

    /**
     * Світло блока з водою — як у ванільної води (BlockLiquid): найбільше з його власного і з блока над ним.
     * Інакше верхня грань нашої води (на висоті 8/9, тобто всередині блока) освітлюється світлом самого
     * блока, послабленим його непрозорістю, і на мілководді біля берега така вода темніша за сусідню.
     */
    @SideOnly(net.minecraftforge.fml.relauncher.Side.CLIENT)
    public static int waterLight(IBlockAccess world, BlockPos pos) {
        int a = world.getCombinedLight(pos, 0);
        int b = world.getCombinedLight(pos.up(), 0);
        return Math.max(a & 255, b & 255) | Math.max(a >> 16 & 255, b >> 16 & 255) << 16;
    }

    /**
     * Непрозорість для світла — як у ванільної води в цій збірці (з Aqua Acrobatics «Brighter Water» це 1, у ванілі 3).
     * Тоді світло в морській траві й ламінарії рахується так само, як у сусідній воді, і дно під ними не темніше.
     */
    @SuppressWarnings("deprecation")
    public static int waterOpacity() {
        return Blocks.WATER.getDefaultState().getLightOpacity();
    }

    /**
     * Перерахувати світло блока (сервер). Світло, збережене в чанку ще зі старою непрозорістю, саме не оновлюється,
     * тож рослини перевіряють його у випадковому тіку; для одного блока це дешево, якщо нічого не змінилось.
     */
    public static void relight(World world, BlockPos pos) {
        if (!world.isRemote) {
            world.checkLight(pos);
        }
    }

    /** Наш блок, у якому стоїть вода (морська трава, ламінарія, заводнений блок). */
    public static boolean isWet(IBlockState state) {
        Block b = state.getBlock();
        return (b instanceof BlockSeagrass || b instanceof BlockKelp || b instanceof BlockWaterloggable)
                && state.getMaterial() == Material.WATER;
    }

    /** Чи може вода затекти в pos (як BlockDynamicLiquid.canFlowInto / isBlocked у 1.12). */
    private static boolean canFlowInto(World world, BlockPos pos) {
        if (!world.isBlockLoaded(pos)) {
            return false;
        }
        IBlockState state = world.getBlockState(pos);
        Block b = state.getBlock();
        Material m = state.getMaterial();
        if (m.isLiquid() || m == Material.PORTAL || m == Material.STRUCTURE_VOID || m.blocksMovement()) {
            return false;
        }
        return !(b instanceof net.minecraft.block.BlockDoor || b == Blocks.STANDING_SIGN || b == Blocks.WALL_SIGN
                || b == Blocks.LADDER || b == Blocks.REEDS);
    }

    /**
     * Вода з нашого блока розтікається, як із джерела (заводнені блоки в 26.x теж так роблять): донизу падаюча,
     * інакше в боки текуча рівня 1. Далі нею керує ванільна вода — наш блок для неї рахується джерелом
     * (матеріал WATER і LEVEL 0).
     */
    public static void spread(World world, BlockPos src) {
        BlockPos down = src.down();
        if (canFlowInto(world, down)) {
            flowInto(world, down, 8);
            return;
        }
        for (EnumFacing f : EnumFacing.Plane.HORIZONTAL) {
            BlockPos to = src.offset(f);
            if (canFlowInto(world, to)) {
                flowInto(world, to, 1);
            }
        }
    }

    private static void flowInto(World world, BlockPos pos, int level) {
        IBlockState old = world.getBlockState(pos);
        if (old.getMaterial() != Material.AIR) {
            old.getBlock().dropBlockAsItem(world, pos, old, 0);
        }
        world.setBlockState(pos, Blocks.FLOWING_WATER.getDefaultState().withProperty(BlockLiquid.LEVEL, level), 3);
    }

    /** Відкладене розтікання: світ -> (позиція джерела -> тік, коли розтекти). Лише сервер. */
    private static final java.util.Map<World, java.util.Map<BlockPos, Long>> PENDING = new java.util.WeakHashMap<>();

    /** Розтекти воду з src через 5 тіків (tickRate води), як ванільне джерело. */
    public static void scheduleSpread(World world, BlockPos src) {
        PENDING.computeIfAbsent(world, w -> new java.util.LinkedHashMap<>())
                .putIfAbsent(src.toImmutable(), world.getTotalWorldTime() + 5);
    }

    /** Викликається в кінці тіку світу (ModEvents). */
    public static void tickPending(World world) {
        java.util.Map<BlockPos, Long> map = PENDING.get(world);
        if (map == null || map.isEmpty()) {
            return;
        }
        long now = world.getTotalWorldTime();
        java.util.List<BlockPos> due = new java.util.ArrayList<>();
        for (java.util.Iterator<java.util.Map.Entry<BlockPos, Long>> it = map.entrySet().iterator(); it.hasNext();) {
            java.util.Map.Entry<BlockPos, Long> e = it.next();
            if (e.getValue() <= now) {
                due.add(e.getKey());
                it.remove();
            }
        }
        for (BlockPos p : due) {
            if (world.isBlockLoaded(p) && isWet(world.getBlockState(p))) {
                spread(world, p);
            }
        }
    }

    public static void forget(World world) {
        PENDING.remove(world);
    }

    private WaterPlants() {}
}

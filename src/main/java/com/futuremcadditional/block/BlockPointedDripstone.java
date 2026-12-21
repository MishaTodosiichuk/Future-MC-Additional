package com.futuremcadditional.block;

import java.util.Random;

import com.futuremcadditional.registry.ModBlocks;

import net.minecraft.block.Block;
import net.minecraft.block.BlockCauldron;
import net.minecraft.block.BlockLiquid;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.EnumPushReaction;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyDirection;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityFallingBlock;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.IStringSerializable;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.ObfuscationReflectionHelper;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Загострений крапельний камінь: сталактит (вістрям униз) або сталагміт (вістрям угору).
 * Товщина (вістря / зрощене вістря / звуження / середина / основа) обчислюється із сусідів,
 * тому в метаданих зберігаються лише напрямок і "у воді".
 * - сталагміт без опори ламається, сталактит без опори падає і ранить тих, на кого впаде;
 * - падіння на вістря сталагміта завдає більше шкоди;
 * - якщо над опорою сталактита (блоком крапельного каменю) є джерело води, він капає,
 *   поволі наповнює казан під собою і зрідка росте (сам або сталагмітом під собою);
 * - багно над опорою поволі висихає в глину.
 */
public class BlockPointedDripstone extends BlockWaterloggable {
    public static final PropertyDirection TIP_DIRECTION = PropertyDirection.create("vertical_direction", EnumFacing.Plane.VERTICAL);
    public static final PropertyEnum<Thickness> THICKNESS = PropertyEnum.create("thickness", Thickness.class);

    private static final AxisAlignedBB TIP_MERGE = BlockCandle.box(5, 0, 5, 11, 16, 11);
    private static final AxisAlignedBB TIP_UP = BlockCandle.box(5, 0, 5, 11, 11, 11);
    private static final AxisAlignedBB TIP_DOWN = BlockCandle.box(5, 5, 5, 11, 16, 11);
    private static final AxisAlignedBB FRUSTUM = BlockCandle.box(4, 0, 4, 12, 16, 12);
    private static final AxisAlignedBB MIDDLE = BlockCandle.box(3, 0, 3, 13, 16, 13);
    private static final AxisAlignedBB BASE = BlockCandle.box(2, 0, 2, 14, 16, 14);

    private static final int MAX_DRIP_DISTANCE = 11;
    private static final int MAX_STALAGMITE_SEARCH = 10;
    private static final float WATER_DRIP_CHANCE = 0.17578125F;
    private static final float GROWTH_CHANCE = 0.011377778F;

    public BlockPointedDripstone() {
        this(MapColor.BROWN_STAINED_HARDENED_CLAY);
    }

    protected int maxGrowthLength() {
        return 7;
    }

    /** Блок, під яким росте сталактит. */
    protected Block growthBase() {
        return ModBlocks.DRIPSTONE_BLOCK;
    }

    protected BlockPointedDripstone(MapColor color) {
        super(Material.ROCK, color);
        this.setSoundType(SoundType.STONE);
        this.setTickRandomly(true);
        this.setDefaultState(this.withWaterDefaults(this.blockState.getBaseState())
                .withProperty(TIP_DIRECTION, EnumFacing.UP).withProperty(THICKNESS, Thickness.TIP));
    }

    public enum Thickness implements IStringSerializable {
        TIP_MERGE("tip_merge"), TIP("tip"), FRUSTUM("frustum"), MIDDLE("middle"), BASE("base");

        private final String name;

        Thickness(String name) {
            this.name = name;
        }

        @Override
        public String getName() {
            return this.name;
        }
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return new BlockStateContainer(this, TIP_DIRECTION, THICKNESS, WATERLOGGED, SURFACE, BlockLiquid.LEVEL);
    }

    @Override
    public IBlockState getStateFromMeta(int meta) {
        return this.getDefaultState().withProperty(TIP_DIRECTION, (meta & 1) != 0 ? EnumFacing.DOWN : EnumFacing.UP)
                .withProperty(WATERLOGGED, (meta & 2) != 0);
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        return (state.getValue(TIP_DIRECTION) == EnumFacing.DOWN ? 1 : 0) | (state.getValue(WATERLOGGED) ? 2 : 0);
    }

    // ---------------- форма ----------------

    private boolean isDripstone(IBlockState state, EnumFacing dir) {
        return state.getBlock() == this && state.getValue(TIP_DIRECTION) == dir;
    }

    /** Ванільний розрахунок товщини (зрощуються завжди, як без Shift). */
    public Thickness thickness(IBlockAccess world, BlockPos pos, EnumFacing dir) {
        BlockPos next = pos.offset(dir);
        IBlockState n = world.getBlockState(next);
        if (isDripstone(n, dir.getOpposite())) {
            return Thickness.TIP_MERGE;
        }
        if (!isDripstone(n, dir)) {
            return Thickness.TIP;
        }
        if (!isDripstone(world.getBlockState(next.offset(dir)), dir)) {
            return Thickness.FRUSTUM; // наступний — вістря
        }
        return isDripstone(world.getBlockState(pos.offset(dir.getOpposite())), dir) ? Thickness.MIDDLE : Thickness.BASE;
    }

    @Override
    public IBlockState getActualState(IBlockState state, IBlockAccess world, BlockPos pos) {
        return super.getActualState(state, world, pos)
                .withProperty(THICKNESS, thickness(world, pos, state.getValue(TIP_DIRECTION)));
    }

    @Override
    @SuppressWarnings("deprecation")
    public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
        EnumFacing dir = state.getValue(TIP_DIRECTION);
        switch (thickness(source, pos, dir)) {
            case TIP_MERGE:
                return TIP_MERGE;
            case TIP:
                return dir == EnumFacing.DOWN ? TIP_DOWN : TIP_UP;
            case FRUSTUM:
                return FRUSTUM;
            case MIDDLE:
                return MIDDLE;
            default:
                return BASE;
        }
    }

    // ---------------- розміщення / опора ----------------

    /** Опора: твердий бік блоку з протилежного від вістря боку або такий самий крапельний камінь. */
    private boolean canSurvive(IBlockAccess world, BlockPos pos, EnumFacing dir) {
        BlockPos support = pos.offset(dir.getOpposite());
        IBlockState s = world.getBlockState(support);
        return s.getBlockFaceShape(world, support, dir) == BlockFaceShape.SOLID || isDripstone(s, dir);
    }

    @Override
    public boolean canPlaceBlockAt(World world, BlockPos pos) {
        return world.getBlockState(pos).getBlock().isReplaceable(world, pos)
                && (canSurvive(world, pos, EnumFacing.UP) || canSurvive(world, pos, EnumFacing.DOWN));
    }

    @Override
    public IBlockState getStateForPlacement(World world, BlockPos pos, EnumFacing facing, float hitX, float hitY,
                                            float hitZ, int meta, EntityLivingBase placer) {
        EnumFacing dir;
        if (facing.getAxis() == EnumFacing.Axis.Y) {
            dir = facing; // клік по низу блоку -> сталактит, по верху -> сталагміт
        } else {
            dir = placer != null && placer.rotationPitch < 0 ? EnumFacing.DOWN : EnumFacing.UP;
        }
        if (!canSurvive(world, pos, dir)) {
            dir = dir.getOpposite();
        }
        return super.getStateForPlacement(world, pos, facing, hitX, hitY, hitZ, meta, placer).withProperty(TIP_DIRECTION, dir);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void neighborChanged(IBlockState state, World world, BlockPos pos, Block blockIn, BlockPos fromPos) {
        if (world.isRemote) {
            // товщина залежить від блоків за два кроки — перемальовуємо й сусідів
            world.markBlockRangeForRenderUpdate(pos.down(), pos.up());
        } else if (!canSurvive(world, pos, state.getValue(TIP_DIRECTION))) {
            world.scheduleUpdate(pos, this, 2);
        }
    }

    @Override
    public void onBlockAdded(World world, BlockPos pos, IBlockState state) {
        // так розбивається сталактит, що впав (EntityFallingBlock ставить блок, де приземлився)
        if (!world.isRemote && !canSurvive(world, pos, state.getValue(TIP_DIRECTION))) {
            world.scheduleUpdate(pos, this, 1);
        }
    }

    @Override
    public void updateTick(World world, BlockPos pos, IBlockState state, Random rand) {
        if (world.isRemote || canSurvive(world, pos, state.getValue(TIP_DIRECTION))) {
            return;
        }
        if (state.getValue(TIP_DIRECTION) == EnumFacing.DOWN && !world.getBlockState(pos.down()).isSideSolid(world, pos.down(), EnumFacing.UP)) {
            this.fall(world, pos, state);
        } else {
            world.playEvent(2001, pos, Block.getStateId(state)); // частинки й звук руйнування
            this.breakWithDrops(world, pos, state);
        }
    }

    private void fall(World world, BlockPos pos, IBlockState state) {
        IBlockState falling = this.getDefaultState().withProperty(TIP_DIRECTION, EnumFacing.DOWN);
        EntityFallingBlock entity = new EntityFallingBlock(world, pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D, falling);
        entity.fallTime = 1; // блок прибираємо самі, щоб у воді лишилася вода
        entity.setHurtEntities(true);
        ObfuscationReflectionHelper.setPrivateValue(EntityFallingBlock.class, entity, 6.0F, "field_145816_i"); // fallHurtAmount
        this.removeKeepingWater(world, pos, state);
        world.spawnEntity(entity);
    }

    @Override
    public void onFallenUpon(World world, BlockPos pos, Entity entity, float fallDistance) {
        IBlockState state = world.getBlockState(pos);
        if (state.getBlock() == this && state.getValue(TIP_DIRECTION) == EnumFacing.UP
                && thickness(world, pos, EnumFacing.UP) == Thickness.TIP) {
            entity.fall(fallDistance + 2.0F, 2.0F);
        } else {
            super.onFallenUpon(world, pos, entity, fallDistance);
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public EnumPushReaction getMobilityFlag(IBlockState state) {
        return EnumPushReaction.DESTROY;
    }

    // ---------------- крапання / ріст ----------------

    /** Корінь сталактита: найвищий блок вістрям униз; null, якщо pos не в сталактиті. */
    private BlockPos findRoot(IBlockAccess world, BlockPos pos) {
        BlockPos p = pos;
        for (int i = 0; i < MAX_DRIP_DISTANCE && isDripstone(world.getBlockState(p.up()), EnumFacing.DOWN); i++) {
            p = p.up();
        }
        return isDripstone(world.getBlockState(p), EnumFacing.DOWN) ? p : null;
    }

    private BlockPos findTip(IBlockAccess world, BlockPos root) {
        BlockPos p = root;
        for (int i = 0; i < MAX_DRIP_DISTANCE && isDripstone(world.getBlockState(p.down()), EnumFacing.DOWN); i++) {
            p = p.down();
        }
        return p;
    }

    @Override
    public void randomTick(World world, BlockPos pos, IBlockState state, Random rand) {
        // працює лише корінь сталактита, над опорою якого є джерело води (або багно — воно висихає в глину)
        if (state.getValue(TIP_DIRECTION) != EnumFacing.DOWN || isDripstone(world.getBlockState(pos.up()), EnumFacing.DOWN)) {
            return;
        }
        IBlockState source = world.getBlockState(pos.up(2));
        if (source.getBlock() == ModBlocks.MUD) {
            if (rand.nextFloat() < WATER_DRIP_CHANCE) {
                world.setBlockState(pos.up(2), Blocks.CLAY.getDefaultState(), 3);
            }
            return;
        }
        if (!WaterPlants.isWaterSource(source)) {
            return;
        }
        BlockPos tip = findTip(world, pos);
        if (thickness(world, tip, EnumFacing.DOWN) != Thickness.TIP) {
            return; // зрощене вістря не капає
        }
        if (rand.nextFloat() < WATER_DRIP_CHANCE) {
            fillCauldronBelow(world, tip);
        }
        if (rand.nextFloat() < GROWTH_CHANCE && world.getBlockState(pos.up()).getBlock() == this.growthBase()) {
            if (rand.nextBoolean()) {
                if (pos.getY() - tip.getY() + 1 < this.maxGrowthLength()) {
                    this.growInto(world, tip.down(), EnumFacing.DOWN);
                }
            } else {
                this.growStalagmiteBelow(world, tip);
            }
        }
    }

    private static void fillCauldronBelow(World world, BlockPos tip) {
        for (int i = 1; i <= MAX_DRIP_DISTANCE; i++) {
            BlockPos p = tip.down(i);
            IBlockState s = world.getBlockState(p);
            if (s.getBlock() == Blocks.CAULDRON) {
                int level = s.getValue(BlockCauldron.LEVEL);
                if (level < 3) {
                    Blocks.CAULDRON.setWaterLevel(world, p, s, level + 1);
                }
                return;
            }
            if (!world.isAirBlock(p)) {
                return;
            }
        }
    }

    private void growInto(World world, BlockPos pos, EnumFacing dir) {
        IBlockState s = world.getBlockState(pos);
        boolean water = WaterPlants.isWaterSource(s);
        if (water || world.isAirBlock(pos)) {
            world.setBlockState(pos, this.getDefaultState().withProperty(TIP_DIRECTION, dir).withProperty(WATERLOGGED, water), 3);
        }
    }

    private void growStalagmiteBelow(World world, BlockPos tip) {
        for (int i = 1; i <= MAX_STALAGMITE_SEARCH; i++) {
            BlockPos p = tip.down(i);
            IBlockState s = world.getBlockState(p);
            if (s.getMaterial().isLiquid()) {
                return;
            }
            if (isDripstone(s, EnumFacing.UP)) {
                if (thickness(world, p, EnumFacing.UP) == Thickness.TIP) {
                    this.growInto(world, p.up(), EnumFacing.UP);
                }
                return;
            }
            if (!world.isAirBlock(p)) {
                return;
            }
            if (canSurvive(world, p, EnumFacing.UP)) {
                this.growInto(world, p, EnumFacing.UP);
                return;
            }
        }
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void randomDisplayTick(IBlockState state, World world, BlockPos pos, Random rand) {
        if (state.getValue(TIP_DIRECTION) != EnumFacing.DOWN || rand.nextFloat() > 0.12F
                || thickness(world, pos, EnumFacing.DOWN) != Thickness.TIP) {
            return;
        }
        BlockPos root = findRoot(world, pos);
        if (root == null) {
            return;
        }
        boolean lava = world.getBlockState(root.up(2)).getMaterial() == Material.LAVA || world.provider.doesWaterVaporize();
        net.minecraft.client.Minecraft.getMinecraft().effectRenderer.addEffect(new com.futuremcadditional.client.ParticleDripstoneDrip(
                world, pos.getX() + 0.5D, pos.getY() + 0.25D, pos.getZ() + 0.5D, lava));
    }
}

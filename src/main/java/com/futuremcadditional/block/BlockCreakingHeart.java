package com.futuremcadditional.block;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import com.futuremcadditional.registry.ModBlocks;
import com.futuremcadditional.registry.ModSounds;

import net.minecraft.block.Block;
import net.minecraft.block.BlockLog;
import net.minecraft.block.BlockRotatedPillar;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.Item;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.IStringSerializable;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Серце скрипуна 26.x без самого скрипуна. Між двома колодами блідого дуба (вздовж своєї осі) воно вдень дрімає, а вночі
 * прокидається; без колод — «вирване». Уночі зрідка вкриває сусідні колоди блідого дуба смоляними грудками: у 26.x
 * смолу дає поранений скрипун, тут — саме серце. Ламається на 1–3 грудки (з шовковим дотиком — саме серце).
 */
public class BlockCreakingHeart extends Block {
    public enum State implements IStringSerializable {
        UPROOTED, DORMANT, AWAKE;

        @Override
        public String getName() {
            return this.name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    public static final PropertyEnum<EnumFacing.Axis> AXIS = BlockRotatedPillar.AXIS;
    public static final PropertyEnum<State> STATE = PropertyEnum.create("creaking_heart_state", State.class);
    /** Як часто серце перевіряє день і ніч (тіки); вирване не перевіряє. */
    private static final int CHECK = 60;
    /** Скільки грудок довкола серця досить, щоб воно більше не додавало. */
    private static final int MAX_RESIN = 12;

    public BlockCreakingHeart() {
        super(Material.WOOD, MapColor.ADOBE);
        this.setTickRandomly(true);
        this.setDefaultState(this.blockState.getBaseState().withProperty(AXIS, EnumFacing.Axis.Y).withProperty(STATE, State.UPROOTED));
    }

    // ---------------- стани ----------------
    @Override
    protected BlockStateContainer createBlockState() {
        return new BlockStateContainer(this, AXIS, STATE);
    }

    @Override
    public IBlockState getStateFromMeta(int meta) {
        int a = meta / 3, s = meta % 3;
        return this.getDefaultState().withProperty(AXIS, EnumFacing.Axis.values()[MathHelper.clamp(a, 0, 2)])
                .withProperty(STATE, State.values()[s]);
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        return state.getValue(AXIS).ordinal() * 3 + state.getValue(STATE).ordinal();
    }

    @Override
    @SuppressWarnings("deprecation")
    public IBlockState getStateForPlacement(World world, BlockPos pos, EnumFacing facing, float hitX, float hitY, float hitZ,
                                            int meta, EntityLivingBase placer) {
        EnumFacing.Axis axis = facing.getAxis();
        return this.getDefaultState().withProperty(AXIS, axis).withProperty(STATE, wanted(world, pos, axis));
    }

    /** Колода блідого дуба (зокрема обтесана й деревина) з тією самою віссю. */
    public static boolean paleLog(IBlockState s, EnumFacing.Axis axis) {
        Block b = s.getBlock();
        boolean pale = b == ModBlocks.TREE_LOGS[2] || b == ModBlocks.TREE_WOODS[2] || b == ModBlocks.STRIPPED_TREE_LOGS[2]
                || b == ModBlocks.STRIPPED_TREE_WOODS[2];
        if (!pale) {
            return false;
        }
        if (s.getPropertyKeys().contains(BlockRotatedPillar.AXIS)) {
            return s.getValue(BlockRotatedPillar.AXIS) == axis;
        }
        if (s.getPropertyKeys().contains(BlockLog.LOG_AXIS)) {
            return s.getValue(BlockLog.LOG_AXIS).name().equalsIgnoreCase(axis.getName());
        }
        return true;
    }

    private static boolean surrounded(World world, BlockPos pos, EnumFacing.Axis axis) {
        EnumFacing pos1 = EnumFacing.getFacingFromAxis(EnumFacing.AxisDirection.POSITIVE, axis);
        return paleLog(world.getBlockState(pos.offset(pos1)), axis) && paleLog(world.getBlockState(pos.offset(pos1.getOpposite())), axis);
    }

    /** Уночі в звичайному вимірі (як isNaturalNight у 26.x: темно надворі, зокрема в грозу). */
    private static boolean night(World world) {
        return world.provider.isSurfaceWorld() && !world.isDaytime();
    }

    private static State wanted(World world, BlockPos pos, EnumFacing.Axis axis) {
        if (!surrounded(world, pos, axis)) {
            return State.UPROOTED;
        }
        return night(world) ? State.AWAKE : State.DORMANT;
    }

    private void refresh(World world, BlockPos pos, IBlockState state) {
        State s = wanted(world, pos, state.getValue(AXIS));
        if (s != state.getValue(STATE)) {
            world.setBlockState(pos, state.withProperty(STATE, s), 2);
        }
        if (s != State.UPROOTED && !world.isUpdateScheduled(pos, this)) {
            world.scheduleUpdate(pos, this, CHECK);
        }
    }

    @Override
    public void onBlockAdded(World world, BlockPos pos, IBlockState state) {
        if (!world.isRemote) {
            this.refresh(world, pos, state);
        }
    }

    @Override
    public void neighborChanged(IBlockState state, World world, BlockPos pos, Block block, BlockPos fromPos) {
        if (!world.isRemote) {
            this.refresh(world, pos, state);
        }
    }

    @Override
    public void updateTick(World world, BlockPos pos, IBlockState state, Random rand) {
        if (!world.isRemote) {
            this.refresh(world, pos, state); // день і ніч, а для згенерованих у світі — і перший запуск перевірки
        }
    }

    @Override
    public void randomTick(World world, BlockPos pos, IBlockState state, Random rand) {
        this.refresh(world, pos, state);
        IBlockState now = world.getBlockState(pos);
        if (now.getBlock() == this && now.getValue(STATE) == State.AWAKE && rand.nextInt(3) == 0) {
            spreadResin(world, pos, rand);
        }
    }

    // ---------------- смола ----------------
    /** Одна грудка на випадковій вільній грані колод блідого дуба, з'єднаних із серцем (до 4 блоків). */
    public static boolean spreadResin(World world, BlockPos heart, Random rand) {
        BlockGlowLichen resin = (BlockGlowLichen) ModBlocks.RESIN_CLUMP;
        List<BlockPos> logs = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        queue.add(heart);
        seen.add(heart);
        int clumps = 0;
        while (!queue.isEmpty() && logs.size() < 32) {
            BlockPos p = queue.poll();
            for (EnumFacing f : EnumFacing.VALUES) {
                BlockPos q = p.offset(f);
                if (!seen.add(q) || q.distanceSq(heart) > 16.0D || !world.isBlockLoaded(q)) {
                    continue;
                }
                IBlockState s = world.getBlockState(q);
                if (s.getBlock() == resin) {
                    clumps++;
                } else if (isPaleWood(s)) {
                    logs.add(q);
                    queue.add(q);
                }
            }
        }
        if (logs.isEmpty() || clumps >= MAX_RESIN) {
            return false;
        }
        for (int tries = 0; tries < 8; tries++) {
            BlockPos log = logs.get(rand.nextInt(logs.size()));
            EnumFacing side = EnumFacing.VALUES[rand.nextInt(6)];
            BlockPos at = log.offset(side);
            if (world.isBlockLoaded(at) && resin.canAddFace(world, at, side.getOpposite())) {
                resin.addFace(world, at, side.getOpposite());
                return true;
            }
        }
        return false;
    }

    private static boolean isPaleWood(IBlockState s) {
        Block b = s.getBlock();
        return b == ModBlocks.TREE_LOGS[2] || b == ModBlocks.TREE_WOODS[2] || b == ModBlocks.STRIPPED_TREE_LOGS[2]
                || b == ModBlocks.STRIPPED_TREE_WOODS[2];
    }

    // ---------------- здобич ----------------
    @Override
    public Item getItemDropped(IBlockState state, Random rand, int fortune) {
        return Item.getItemFromBlock(ModBlocks.RESIN_CLUMP);
    }

    @Override
    public int quantityDropped(IBlockState state, int fortune, Random random) {
        return Math.min(9, 1 + random.nextInt(3) + (fortune > 0 ? random.nextInt(fortune + 1) : 0));
    }

    @Override
    public int damageDropped(IBlockState state) {
        return 0;
    }

    @Override
    protected net.minecraft.item.ItemStack getSilkTouchDrop(IBlockState state) {
        return new net.minecraft.item.ItemStack(this);
    }

    @Override
    public boolean canSilkHarvest(World world, BlockPos pos, IBlockState state, net.minecraft.entity.player.EntityPlayer player) {
        return true;
    }

    // ---------------- звук ----------------
    @Override
    @SideOnly(Side.CLIENT)
    public void randomDisplayTick(IBlockState state, World world, BlockPos pos, Random rand) {
        if (state.getValue(STATE) == State.AWAKE && rand.nextInt(16) == 0) {
            SoundEvent idle = ModSounds.get("block.creaking_heart.idle");
            if (idle != null) {
                world.playSound(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D, idle, SoundCategory.BLOCKS, 1.0F, 1.0F, false);
            }
        }
    }

    @Override
    public boolean hasComparatorInputOverride(IBlockState state) {
        return false;
    }
}

package com.futuremcadditional.block;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import com.futuremcadditional.tileentity.TileEntityGlowLichen;

import net.minecraft.block.Block;
import net.minecraft.block.BlockLiquid;
import net.minecraft.block.IGrowable;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.EnumPushReaction;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.ChunkCache;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.common.IShearable;

/**
 * Світлолишайник: тонкий шар на 1-6 гранях сусідніх блоків, світить на 7. Грані — у TileEntityGlowLichen,
 * "у воді" — у метаданих. Випадає від ножиць (по штуці за грань); кістяне борошно розносить його далі.
 */
public class BlockGlowLichen extends BlockWaterloggable implements IShearable, IGrowable {
    public static final PropertyBool[] FACES = new PropertyBool[6];

    static {
        for (EnumFacing f : EnumFacing.values()) {
            FACES[f.getIndex()] = PropertyBool.create(f.getName());
        }
    }

    private static final double T = 1 / 16D;
    private static final AxisAlignedBB[] THIN = new AxisAlignedBB[6];

    static {
        THIN[EnumFacing.DOWN.getIndex()] = new AxisAlignedBB(0, 0, 0, 1, T, 1);
        THIN[EnumFacing.UP.getIndex()] = new AxisAlignedBB(0, 1 - T, 0, 1, 1, 1);
        THIN[EnumFacing.NORTH.getIndex()] = new AxisAlignedBB(0, 0, 0, 1, 1, T);
        THIN[EnumFacing.SOUTH.getIndex()] = new AxisAlignedBB(0, 0, 1 - T, 1, 1, 1);
        THIN[EnumFacing.WEST.getIndex()] = new AxisAlignedBB(0, 0, 0, T, 1, 1);
        THIN[EnumFacing.EAST.getIndex()] = new AxisAlignedBB(1 - T, 0, 0, 1, 1, 1);
    }

    private final int light;
    private final boolean shearsOnly;
    private final boolean spreads;

    /** Світлолишайник: світить на 7, випадає від ножиць, кістяне борошно розносить. */
    public BlockGlowLichen() {
        this(MapColor.GRAY, SoundType.PLANT, 7, true, true);
    }

    /** Загальний "багатогранний" шар (грудки смоли тощо). */
    public BlockGlowLichen(MapColor color, SoundType sound, int light, boolean shearsOnly, boolean spreads) {
        super(Material.VINE, color);
        this.light = light;
        this.shearsOnly = shearsOnly;
        this.spreads = spreads;
        this.setSoundType(sound);
        IBlockState s = this.withWaterDefaults(this.blockState.getBaseState());
        for (PropertyBool p : FACES) {
            s = s.withProperty(p, false);
        }
        this.setDefaultState(s);
    }

    @Override
    protected BlockStateContainer createBlockState() {
        List<net.minecraft.block.properties.IProperty<?>> props = new ArrayList<>();
        Collections.addAll(props, FACES);
        Collections.addAll(props, WATERLOGGED, SURFACE, BlockLiquid.LEVEL);
        return new BlockStateContainer(this, props.toArray(new net.minecraft.block.properties.IProperty<?>[0]));
    }

    @Override
    public IBlockState getStateFromMeta(int meta) {
        return this.getDefaultState().withProperty(WATERLOGGED, (meta & 1) != 0);
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        return state.getValue(WATERLOGGED) ? 1 : 0;
    }

    @Override
    public boolean hasTileEntity(IBlockState state) {
        return true;
    }

    @Override
    public TileEntity createTileEntity(World world, IBlockState state) {
        return new TileEntityGlowLichen();
    }

    /** Маска граней; у потоці рендеру не створює TileEntity. */
    public static int faces(IBlockAccess world, BlockPos pos) {
        TileEntity te = world instanceof ChunkCache ? ((ChunkCache) world).getTileEntity(pos, Chunk.EnumCreateEntityType.CHECK)
                : world.getTileEntity(pos);
        return te instanceof TileEntityGlowLichen ? ((TileEntityGlowLichen) te).getFaces() : 0;
    }

    @Override
    public IBlockState getActualState(IBlockState state, IBlockAccess world, BlockPos pos) {
        IBlockState s = super.getActualState(state, world, pos);
        int m = faces(world, pos);
        for (int i = 0; i < 6; i++) {
            s = s.withProperty(FACES[i], (m & (1 << i)) != 0);
        }
        return s;
    }

    @Override
    @SuppressWarnings("deprecation")
    public int getLightValue(IBlockState state) {
        return this.light;
    }

    @Override
    @SuppressWarnings("deprecation")
    public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
        int m = faces(source, pos);
        return Integer.bitCount(m) == 1 ? THIN[Integer.numberOfTrailingZeros(m)] : FULL_BLOCK_AABB;
    }

    @Override
    @SuppressWarnings("deprecation")
    public AxisAlignedBB getCollisionBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
        return NULL_AABB;
    }

    @Override
    public boolean isReplaceable(IBlockAccess world, BlockPos pos) {
        return true;
    }

    @Override
    @SuppressWarnings("deprecation")
    public EnumPushReaction getMobilityFlag(IBlockState state) {
        return EnumPushReaction.DESTROY;
    }

    // ---------------- грані ----------------

    /** Чи можна прикріпити лишайник у pos до блоку з боку dir. */
    public static boolean canAttach(IBlockAccess world, BlockPos pos, EnumFacing dir) {
        BlockPos support = pos.offset(dir);
        IBlockState s = world.getBlockState(support);
        return s.getBlockFaceShape(world, support, dir.getOpposite()) == BlockFaceShape.SOLID || s.getMaterial() == Material.LEAVES;
    }

    /** Чи можна додати грань face у клітинку pos (повітря, джерело води, трава тощо або лишайник без цієї грані). */
    public boolean canAddFace(World world, BlockPos pos, EnumFacing face) {
        IBlockState s = world.getBlockState(pos);
        boolean free;
        if (s.getBlock() == this) {
            free = (faces(world, pos) & (1 << face.getIndex())) == 0;
        } else {
            free = world.isAirBlock(pos) || WaterPlants.isWaterSource(s)
                    || s.getBlock().isReplaceable(world, pos) && !s.getMaterial().isLiquid();
        }
        return free && canAttach(world, pos, face);
    }

    public void addFace(World world, BlockPos pos, EnumFacing face) {
        IBlockState s = world.getBlockState(pos);
        if (s.getBlock() != this) {
            world.setBlockState(pos, this.getDefaultState().withProperty(WATERLOGGED, WaterPlants.isWaterSource(s)), 3);
        }
        TileEntity te = world.getTileEntity(pos);
        if (te instanceof TileEntityGlowLichen) {
            TileEntityGlowLichen l = (TileEntityGlowLichen) te;
            l.setFaces(l.getFaces() | (1 << face.getIndex()));
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public void neighborChanged(IBlockState state, World world, BlockPos pos, Block blockIn, BlockPos fromPos) {
        if (world.isRemote) {
            return;
        }
        TileEntity te = world.getTileEntity(pos);
        if (!(te instanceof TileEntityGlowLichen)) {
            return;
        }
        TileEntityGlowLichen l = (TileEntityGlowLichen) te;
        int m = l.getFaces();
        for (EnumFacing f : EnumFacing.values()) {
            if ((m & (1 << f.getIndex())) != 0 && !canAttach(world, pos, f)) {
                m &= ~(1 << f.getIndex());
            }
        }
        if (m == 0) {
            this.removeKeepingWater(world, pos, state);
        } else {
            l.setFaces(m);
        }
    }

    // ---------------- випадіння ----------------

    @Override
    public Item getItemDropped(IBlockState state, Random rand, int fortune) {
        return Items.AIR;
    }

    @Override
    public boolean canSilkHarvest(World world, BlockPos pos, IBlockState state, EntityPlayer player) {
        return true;
    }

    @Override
    public boolean isShearable(ItemStack item, IBlockAccess world, BlockPos pos) {
        return this.shearsOnly;
    }

    /** Гравець ламає: TileEntity вже прибрано зі світу, тому кількість граней беремо з переданого te. */
    @Override
    public void harvestBlock(World world, EntityPlayer player, BlockPos pos, IBlockState state,
                             @javax.annotation.Nullable TileEntity te, ItemStack stack) {
        if (!this.shearsOnly && te instanceof TileEntityGlowLichen) {
            player.addStat(net.minecraft.stats.StatList.getBlockStats(this));
            player.addExhaustion(0.005F);
            if (!world.isRemote) {
                spawnAsEntity(world, pos, new ItemStack(this, Math.max(1, Integer.bitCount(((TileEntityGlowLichen) te).getFaces()))));
            }
            return;
        }
        super.harvestBlock(world, player, pos, state, te, stack);
    }

    /** Без ножиць (грудки смоли) — по штуці за грань. */
    @Override
    public void getDrops(net.minecraft.util.NonNullList<ItemStack> drops, IBlockAccess world, BlockPos pos, IBlockState state, int fortune) {
        if (!this.shearsOnly) {
            drops.add(new ItemStack(this, Math.max(1, Integer.bitCount(faces(world, pos)))));
        }
    }

    @Override
    public List<ItemStack> onSheared(ItemStack item, IBlockAccess world, BlockPos pos, int fortune) {
        return Collections.singletonList(new ItemStack(this, Math.max(1, Integer.bitCount(faces(world, pos)))));
    }

    // ---------------- поширення ----------------

    @Override
    public boolean canGrow(World world, BlockPos pos, IBlockState state, boolean isClient) {
        return this.spreads;
    }

    @Override
    public boolean canUseBonemeal(World world, Random rand, BlockPos pos, IBlockState state) {
        return true;
    }

    @Override
    public void grow(World world, Random rand, BlockPos pos, IBlockState state) {
        int m = faces(world, pos);
        List<Object[]> options = new ArrayList<>();
        for (EnumFacing f : EnumFacing.values()) {
            if ((m & (1 << f.getIndex())) == 0) {
                continue;
            }
            for (EnumFacing d : EnumFacing.values()) {
                if (d.getAxis() == f.getAxis()) {
                    continue;
                }
                options.add(new Object[] { pos, d });                              // інша грань тієї ж клітинки
                options.add(new Object[] { pos.offset(d), f });                    // сусідня клітинка, та сама стіна
                options.add(new Object[] { pos.offset(d).offset(f), d.getOpposite() }); // за ріг
            }
        }
        Collections.shuffle(options, rand);
        for (Object[] o : options) {
            BlockPos p = (BlockPos) o[0];
            EnumFacing face = (EnumFacing) o[1];
            if (this.canAddFace(world, p, face)) {
                this.addFace(world, p, face);
                return;
            }
        }
    }
}

package com.futuremcadditional.block;

import java.lang.reflect.Field;
import java.util.Random;

import com.futuremcadditional.FutureMCAdditional;
import com.futuremcadditional.tileentity.TileEntityLightningRod;

import net.minecraft.block.BlockDirectional;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.effect.EntityLightningBolt;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.ObfuscationReflectionHelper;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Громовідвід (1.17): блискавка в радіусі 128 блоків б'є в найближчий громовідвід, що бачить небо; після удару
 * 8 тіків дає сигнал редстоуну 15. Окиснюється.
 */
public class BlockLightningRod extends BlockDirectional {
    public static final PropertyBool POWERED = PropertyBool.create("powered");
    private static final double A = 6 / 16D, B = 10 / 16D;
    private static final AxisAlignedBB Y = new AxisAlignedBB(A, 0, A, B, 1, B);
    private static final AxisAlignedBB X = new AxisAlignedBB(0, A, A, 1, B, B);
    private static final AxisAlignedBB Z = new AxisAlignedBB(A, A, 0, B, B, 1);
    private static Field effectOnly;
    private static boolean effectOnlyLooked;

    private final MapColor color;

    public BlockLightningRod(MapColor color) {
        super(Material.IRON);
        this.color = color;
        this.setSoundType(SoundType.METAL);
        this.setDefaultState(this.blockState.getBaseState().withProperty(FACING, EnumFacing.UP).withProperty(POWERED, false));
    }

    @Override
    public MapColor getMapColor(IBlockState state, IBlockAccess world, BlockPos pos) {
        return this.color;
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return new BlockStateContainer(this, FACING, POWERED);
    }

    @Override
    public IBlockState getStateFromMeta(int meta) {
        return this.getDefaultState().withProperty(FACING, EnumFacing.getFront(meta & 7)).withProperty(POWERED, (meta & 8) != 0);
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        return state.getValue(FACING).getIndex() | (state.getValue(POWERED) ? 8 : 0);
    }

    @Override
    public IBlockState getStateForPlacement(World world, BlockPos pos, EnumFacing facing, float hitX, float hitY, float hitZ,
                                            int meta, EntityLivingBase placer, EnumHand hand) {
        IBlockState s = world.getBlockState(pos.offset(facing.getOpposite()));
        // як у ванілі: на інший громовідвід з тим самим напрямком — продовжуємо в той самий бік
        if (s.getBlock() instanceof BlockLightningRod && s.getValue(FACING) == facing) {
            facing = facing.getOpposite();
        }
        return this.getDefaultState().withProperty(FACING, facing);
    }

    @Override
    public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
        switch (state.getValue(FACING).getAxis()) {
            case X: return X;
            case Z: return Z;
            default: return Y;
        }
    }

    @Override
    public boolean isOpaqueCube(IBlockState state) {
        return false;
    }

    @Override
    public boolean isFullCube(IBlockState state) {
        return false;
    }

    @Override
    public BlockFaceShape getBlockFaceShape(IBlockAccess world, IBlockState state, BlockPos pos, EnumFacing face) {
        return BlockFaceShape.UNDEFINED;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public BlockRenderLayer getBlockLayer() {
        return BlockRenderLayer.CUTOUT;
    }

    // ---- TileEntity: лише реєстр позицій ----
    @Override
    public boolean hasTileEntity(IBlockState state) {
        return true;
    }

    @Override
    public TileEntity createTileEntity(World world, IBlockState state) {
        return new TileEntityLightningRod();
    }

    // ---- редстоун ----
    @Override
    public boolean canProvidePower(IBlockState state) {
        return true;
    }

    @Override
    public int getWeakPower(IBlockState state, IBlockAccess world, BlockPos pos, EnumFacing side) {
        return state.getValue(POWERED) ? 15 : 0;
    }

    @Override
    public int getStrongPower(IBlockState state, IBlockAccess world, BlockPos pos, EnumFacing side) {
        return state.getValue(POWERED) && state.getValue(FACING) == side ? 15 : 0;
    }

    private void notifyAround(World world, BlockPos pos, IBlockState state) {
        world.notifyNeighborsOfStateChange(pos, this, false);
        world.notifyNeighborsOfStateChange(pos.offset(state.getValue(FACING).getOpposite()), this, false);
    }

    public void onStruck(World world, BlockPos pos, IBlockState state) {
        world.setBlockState(pos, state.withProperty(POWERED, true), 3);
        this.notifyAround(world, pos, state);
        world.scheduleUpdate(pos, this, 8);
    }

    @Override
    public void updateTick(World world, BlockPos pos, IBlockState state, Random rand) {
        if (state.getValue(POWERED)) {
            world.setBlockState(pos, state.withProperty(POWERED, false), 3);
            this.notifyAround(world, pos, state);
        }
    }

    @Override
    public void randomTick(World world, BlockPos pos, IBlockState state, Random rand) {
        Copper.tick(world, pos, state, rand);
    }

    @Override
    public void breakBlock(World world, BlockPos pos, IBlockState state) {
        if (state.getValue(POWERED)) {
            this.notifyAround(world, pos, state);
        }
        super.breakBlock(world, pos, state);
    }

    // ---- перенаправлення блискавки ----
    /** Знайти громовідвід для блискавки; null — немає. */
    public static BlockPos findRod(World world, BlockPos strike) {
        BlockPos best = null;
        double bestDist = 128.0D * 128.0D;
        for (BlockPos p : TileEntityLightningRod.rods(world)) {
            double dx = p.getX() - strike.getX(), dz = p.getZ() - strike.getZ();
            double d = dx * dx + dz * dz;
            // громовідводи один на одному: блискавка б'є у верхній
            if ((d < bestDist || best != null && d == bestDist && p.getY() > best.getY()) && world.isBlockLoaded(p) && world.getBlockState(p).getBlock() instanceof BlockLightningRod
                    && world.canSeeSky(p.up())) {
                best = p;
                bestDist = d;
            }
        }
        return best;
    }

    public static boolean isEffectOnly(EntityLightningBolt bolt) {
        if (!effectOnlyLooked) {
            effectOnlyLooked = true; // шукаємо один раз, і вдало, і невдало
            try {
                // SRG-ім'я EntityLightningBolt.effectOnly; у dev Forge сам перекладає його в MCP-ім'я
                effectOnly = ObfuscationReflectionHelper.findField(EntityLightningBolt.class, "field_184529_d");
            } catch (RuntimeException e) {
                FutureMCAdditional.log().warn("Не знайдено поле effectOnly блискавки: {}", e.toString());
            }
        }
        try {
            return effectOnly != null && effectOnly.getBoolean(bolt);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return false;
        }
    }

    /** Блок, у який влучає блискавка (як у ванілі: сама позиція, а якщо там повітря — під нею). */
    public static void afterStrike(World world, BlockPos rodTop) {
        IBlockState s = world.getBlockState(rodTop.down());
        if (s.getBlock() instanceof BlockLightningRod) {
            ((BlockLightningRod) s.getBlock()).onStruck(world, rodTop.down(), s);
        }
    }

}

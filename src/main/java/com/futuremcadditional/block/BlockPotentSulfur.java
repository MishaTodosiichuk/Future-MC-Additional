package com.futuremcadditional.block;

import java.util.Random;

import javax.annotation.Nullable;

import com.futuremcadditional.registry.ModSounds;
import com.futuremcadditional.tileentity.TileEntityPotentSulfur;

import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.IStringSerializable;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Концентрована сірка (26.x). Під джерелом води пускає шкідливий газ, а якщо під нею ще й магма або джерело лави —
 * стає гейзером: над магмою вивергається час від часу, над лавою — безперервно. Механіка — в TileEntityPotentSulfur.
 */
public class BlockPotentSulfur extends Block {
    public static final PropertyEnum<State> STATE = PropertyEnum.create("potent_sulfur_state", State.class);

    public enum State implements IStringSerializable {
        DRY, WET, DORMANT, ERUPTING, CONTINUOUS;

        @Override
        public String getName() {
            return this.name().toLowerCase(java.util.Locale.ROOT);
        }

        public boolean erupts() {
            return this == ERUPTING || this == CONTINUOUS;
        }
    }

    public BlockPotentSulfur() {
        super(Material.ROCK, MapColor.GOLD);
        this.setSoundType(SoundType.STONE);
        this.setDefaultState(this.blockState.getBaseState().withProperty(STATE, State.DRY));
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return new BlockStateContainer(this, STATE);
    }

    @Override
    @SuppressWarnings("deprecation")
    public IBlockState getStateFromMeta(int meta) {
        return this.getDefaultState().withProperty(STATE, State.values()[Math.min(meta, State.values().length - 1)]);
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        return state.getValue(STATE).ordinal();
    }

    /** Стан за сусідами. Сплячий гейзер і той, що вивергається, перемикає лише відлік у TileEntityPotentSulfur. */
    private static State validState(World world, BlockPos pos, State now) {
        if (!WaterPlants.isWaterSource(world.getBlockState(pos.up()))) {
            return State.DRY;
        }
        IBlockState heat = world.getBlockState(pos.down());
        if (heat.getMaterial() == Material.LAVA && heat.getBlock().getMetaFromState(heat) == 0) {
            return State.CONTINUOUS;
        }
        if (heat.getBlock() == Blocks.MAGMA) {
            return now == State.ERUPTING ? now : State.DORMANT;
        }
        return State.WET;
    }

    private void update(World world, BlockPos pos, IBlockState state) {
        State now = state.getValue(STATE), next = validState(world, pos, now);
        if (now != next && !world.isRemote) {
            setState(world, pos, state, next);
        }
    }

    public static void setState(World world, BlockPos pos, IBlockState state, State next) {
        TileEntity te = world.getTileEntity(pos);
        if (te instanceof TileEntityPotentSulfur) {
            ((TileEntityPotentSulfur) te).resetCountdown();
            ((TileEntityPotentSulfur) te).stateChanged(next);
        }
        world.setBlockState(pos, state.withProperty(STATE, next), 3);
        if (next.erupts()) {
            world.playSound(null, pos, ModSounds.get(next == State.CONTINUOUS ? "block.potent_sulfur.geyser_continuous_eruption"
                    : "block.potent_sulfur.geyser_eruption"), SoundCategory.BLOCKS, 1.0F, 1.0F);
        }
    }

    @Override
    public void onBlockAdded(World world, BlockPos pos, IBlockState state) {
        this.update(world, pos, state);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void neighborChanged(IBlockState state, World world, BlockPos pos, Block block, BlockPos from) {
        this.update(world, pos, state);
    }

    @Override
    public boolean hasTileEntity(IBlockState state) {
        return true;
    }

    @Nullable
    @Override
    public TileEntity createTileEntity(World world, IBlockState state) {
        return new TileEntityPotentSulfur();
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void randomDisplayTick(IBlockState state, World world, BlockPos pos, Random rand) {
        if (state.getValue(STATE) == State.DRY || !WaterPlants.isWaterSource(world.getBlockState(pos.up()))) {
            return;
        }
        for (int i = 0; i < 2; i++) {
            world.spawnParticle(EnumParticleTypes.WATER_BUBBLE, pos.getX() + rand.nextFloat(), pos.getY() + 1 + rand.nextFloat(),
                    pos.getZ() + rand.nextFloat(), 0.0D, 0.0D, 0.0D);
        }
        if (rand.nextInt(10) == 0 && com.futuremcadditional.ModConfig.ambientSounds) {
            world.playSound(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D, ModSounds.get("block.potent_sulfur.noxious_gas"),
                    SoundCategory.AMBIENT, 1.0F, 1.0F, false);
        }
    }
}

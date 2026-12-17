package com.futuremcadditional.block;

import java.util.Random;

import com.futuremcadditional.registry.ModSounds;
import com.futuremcadditional.tileentity.TileEntitySuspicious;

import net.minecraft.block.Block;
import net.minecraft.block.BlockFalling;
import net.minecraft.block.ITileEntityProvider;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Підозрілий пісок / гравій (BrushableBlock у 26.4). Щітка відкопує предмет; кирка, лопата й навіть шовковий дотик
 * не дають нічого. Без опори знизу блок розсипається (у 26.4 він падає й розбивається, нічого не лишаючи).
 */
public class BlockSuspicious extends Block implements ITileEntityProvider {
    public static final PropertyInteger DUSTED = PropertyInteger.create("dusted", 0, 3);
    private final Block turnsInto;
    private final String kind; // sand / gravel — для звуків щітки

    public BlockSuspicious(Block turnsInto, String kind, MapColor color) {
        super(Material.SAND, color);
        this.turnsInto = turnsInto;
        this.kind = kind;
        this.setDefaultState(this.blockState.getBaseState().withProperty(DUSTED, 0));
    }

    public Block turnsInto() {
        return this.turnsInto;
    }

    public SoundEvent brushSound() {
        return ModSounds.get("item.brush.brushing." + this.kind);
    }

    public SoundEvent completedSound() {
        return ModSounds.get("item.brush.brushing." + this.kind + ".complete");
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return new BlockStateContainer(this, DUSTED);
    }

    @Override
    public IBlockState getStateFromMeta(int meta) {
        return this.getDefaultState().withProperty(DUSTED, meta & 3);
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        return state.getValue(DUSTED);
    }

    @Override
    public TileEntity createNewTileEntity(World world, int meta) {
        return new TileEntitySuspicious();
    }

    @Override
    public void onBlockAdded(World world, BlockPos pos, IBlockState state) {
        world.scheduleUpdate(pos, this, 2);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void neighborChanged(IBlockState state, World world, BlockPos pos, Block block, BlockPos from) {
        world.scheduleUpdate(pos, this, 2);
    }

    @Override
    public void updateTick(World world, BlockPos pos, IBlockState state, Random rand) {
        TileEntity te = world.getTileEntity(pos);
        if (te instanceof TileEntitySuspicious) {
            ((TileEntitySuspicious) te).checkReset();
        }
        if (pos.getY() > 0 && BlockFalling.canFallThrough(world.getBlockState(pos.down()))) {
            world.destroyBlock(pos, false);
        }
    }

    @Override
    public Item getItemDropped(IBlockState state, Random rand, int fortune) {
        return net.minecraft.init.Items.AIR;
    }

    @Override
    public int quantityDropped(Random random) {
        return 0;
    }

    @Override
    public boolean canSilkHarvest(World world, BlockPos pos, IBlockState state, EntityPlayer player) {
        return false;
    }

    @Override
    public int damageDropped(IBlockState state) {
        return 0;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void randomDisplayTick(IBlockState state, World world, BlockPos pos, Random rand) {
        if (rand.nextInt(16) == 0 && BlockFalling.canFallThrough(world.getBlockState(pos.down()))) {
            world.spawnParticle(EnumParticleTypes.FALLING_DUST, pos.getX() + rand.nextDouble(), pos.getY() - 0.05D,
                    pos.getZ() + rand.nextDouble(), 0.0D, 0.0D, 0.0D, Block.getStateId(state));
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public MapColor getMapColor(IBlockState state, IBlockAccess world, BlockPos pos) {
        return this.turnsInto.getDefaultState().getMapColor(world, pos);
    }
}

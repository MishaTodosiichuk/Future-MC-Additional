package com.futuremcadditional.block;

import com.futuremcadditional.tileentity.TileEntityDecoratedPot;

import net.minecraft.block.Block;
import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Enchantments;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.inventory.InventoryHelper;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * Глиняний горщик (decorated pot, без черепків — археології в 1.12 немає): тримає один стос одного предмета.
 * Розбитий інструментом без шовкового дотику — розсипається на 4 цеглини, інакше випадає цілим.
 */
public class BlockDecoratedPot extends Block {
    private static final AxisAlignedBB AABB = new AxisAlignedBB(1 / 16D, 0, 1 / 16D, 15 / 16D, 1, 15 / 16D);

    public BlockDecoratedPot() {
        super(Material.ROCK, MapColor.ADOBE);
        this.setSoundType(SoundType.STONE);
        this.setDefaultState(this.blockState.getBaseState().withProperty(BlockHorizontal.FACING, EnumFacing.NORTH));
    }

    /** Грані горщика для моделі (TileEntityDecoratedPot.sherdKey). */
    public static final net.minecraftforge.common.property.IUnlistedProperty<String> SHERDS =
            new net.minecraftforge.common.property.IUnlistedProperty<String>() {
                @Override
                public String getName() {
                    return "sherds";
                }

                @Override
                public boolean isValid(String value) {
                    return value != null;
                }

                @Override
                public Class<String> getType() {
                    return String.class;
                }

                @Override
                public String valueToString(String value) {
                    return value;
                }
            };

    @Override
    protected BlockStateContainer createBlockState() {
        return new net.minecraftforge.common.property.ExtendedBlockState(this,
                new net.minecraft.block.properties.IProperty[] { BlockHorizontal.FACING },
                new net.minecraftforge.common.property.IUnlistedProperty[] { SHERDS });
    }

    @Override
    public IBlockState getExtendedState(IBlockState state, IBlockAccess world, BlockPos pos) {
        TileEntity te = world.getTileEntity(pos);
        if (state instanceof net.minecraftforge.common.property.IExtendedBlockState && te instanceof TileEntityDecoratedPot) {
            return ((net.minecraftforge.common.property.IExtendedBlockState) state).withProperty(SHERDS,
                    ((TileEntityDecoratedPot) te).sherdKey());
        }
        return state;
    }

    @Override
    public ItemStack getPickBlock(IBlockState state, net.minecraft.util.math.RayTraceResult target, World world, BlockPos pos,
                                  EntityPlayer player) {
        TileEntity te = world.getTileEntity(pos);
        return te instanceof TileEntityDecoratedPot ? TileEntityDecoratedPot.potStack(((TileEntityDecoratedPot) te).getSherds())
                : new ItemStack(this);
    }

    @Override
    public IBlockState getStateFromMeta(int meta) {
        return this.getDefaultState().withProperty(BlockHorizontal.FACING, EnumFacing.getHorizontal(meta & 3));
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        return state.getValue(BlockHorizontal.FACING).getHorizontalIndex();
    }

    @Override
    public IBlockState getStateForPlacement(World world, BlockPos pos, EnumFacing facing, float hitX, float hitY, float hitZ,
                                            int meta, EntityLivingBase placer, EnumHand hand) {
        return this.getDefaultState().withProperty(BlockHorizontal.FACING, placer.getHorizontalFacing().getOpposite());
    }

    @Override
    public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
        return AABB;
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
        return face == EnumFacing.DOWN ? BlockFaceShape.SOLID : BlockFaceShape.UNDEFINED;
    }

    @Override
    public boolean hasTileEntity(IBlockState state) {
        return true;
    }

    @Override
    public TileEntity createTileEntity(World world, IBlockState state) {
        return new TileEntityDecoratedPot();
    }

    @Override
    public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player, EnumHand hand,
                                    EnumFacing facing, float hitX, float hitY, float hitZ) {
        ItemStack held = player.getHeldItem(hand);
        TileEntity te = world.getTileEntity(pos);
        if (held.isEmpty() || !(te instanceof TileEntityDecoratedPot)) {
            return false;
        }
        if (!world.isRemote) {
            ItemStack use = player.capabilities.isCreativeMode ? held.copy() : held;
            boolean ok = ((TileEntityDecoratedPot) te).insertOne(use);
            world.playSound(null, pos, com.futuremcadditional.registry.ModSounds.get(ok ? "block.decorated_pot.insert" : "block.decorated_pot.insert_fail"),
                    SoundCategory.BLOCKS, 1.0F, ok ? 0.7F + 0.5F * ((TileEntityDecoratedPot) te).getStack().getCount() / 64.0F : 1.0F);
            if (ok) {
                world.updateComparatorOutputLevel(pos, this);
            }
        }
        return true;
    }

    @Override
    public boolean hasComparatorInputOverride(IBlockState state) {
        return true;
    }

    @Override
    public int getComparatorInputOverride(IBlockState state, World world, BlockPos pos) {
        TileEntity te = world.getTileEntity(pos);
        return te instanceof TileEntityDecoratedPot ? ((TileEntityDecoratedPot) te).comparator() : 0;
    }

    @Override
    public void breakBlock(World world, BlockPos pos, IBlockState state) {
        TileEntity te = world.getTileEntity(pos);
        if (te instanceof TileEntityDecoratedPot) {
            ItemStack s = ((TileEntityDecoratedPot) te).getStack();
            if (!s.isEmpty()) {
                InventoryHelper.spawnItemStack(world, pos.getX(), pos.getY(), pos.getZ(), s.copy());
            }
        }
        super.breakBlock(world, pos, state);
    }

    // ---- дроп: розбитий інструментом — 4 цеглини ----
    private static final ThreadLocal<Boolean> SHATTER = ThreadLocal.withInitial(() -> false);
    /** Грані горщика, що саме ламається (TE на момент getDrops уже прибрано). */
    private static final ThreadLocal<String[]> SIDES = new ThreadLocal<>();

    @Override
    public void harvestBlock(World world, EntityPlayer player, BlockPos pos, IBlockState state, TileEntity te, ItemStack stack) {
        boolean tool = stack.getItem() instanceof ItemSword || !stack.getItem().getToolClasses(stack).isEmpty();
        SHATTER.set(tool && EnchantmentHelper.getEnchantmentLevel(Enchantments.SILK_TOUCH, stack) == 0);
        SIDES.set(te instanceof TileEntityDecoratedPot ? ((TileEntityDecoratedPot) te).getSherds() : null);
        if (SHATTER.get()) {
            world.playSound(null, pos, com.futuremcadditional.registry.ModSounds.get("block.decorated_pot.shatter"),
                    SoundCategory.BLOCKS, 1.0F, 1.0F);
        }
        try {
            super.harvestBlock(world, player, pos, state, te, stack);
        } finally {
            SHATTER.set(false);
            SIDES.remove();
        }
    }

    @Override
    public void getDrops(net.minecraft.util.NonNullList<ItemStack> drops, IBlockAccess world, BlockPos pos, IBlockState state,
                         int fortune) {
        String[] sides = SIDES.get();
        if (sides == null) {
            // не гравець (вибух, поршень тощо): TE ще на місці, беремо грані з нього
            TileEntity te = world.getTileEntity(pos);
            if (te instanceof TileEntityDecoratedPot) {
                sides = ((TileEntityDecoratedPot) te).getSherds();
            }
        }
        if (sides == null) {
            sides = new String[] { TileEntityDecoratedPot.BRICK, TileEntityDecoratedPot.BRICK, TileEntityDecoratedPot.BRICK,
                    TileEntityDecoratedPot.BRICK };
        }
        if (SHATTER.get()) {
            // розбитий — випадають цеглини й черепки граней (як у 26.x)
            for (String s : sides) {
                net.minecraft.item.Item it = net.minecraft.item.Item.getByNameOrId(s);
                drops.add(new ItemStack(it != null ? it : Items.BRICK));
            }
        } else {
            drops.add(TileEntityDecoratedPot.potStack(sides));
        }
    }

    /** Матеріал «камінь» у 1.12 без кирки нічого не дропає; горщик (як у 26.x) дропається завжди. */
    @Override
    public boolean canHarvestBlock(IBlockAccess world, BlockPos pos, EntityPlayer player) {
        return true;
    }

    @Override
    public boolean canSilkHarvest(World world, BlockPos pos, IBlockState state, EntityPlayer player) {
        return false;
    }
}

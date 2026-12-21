package com.futuremcadditional.block;

import com.futuremcadditional.tileentity.TileEntityLectern;

import net.minecraft.block.Block;
import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.properties.PropertyDirection;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.inventory.InventoryHelper;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.Mirror;
import net.minecraft.util.Rotation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraft.block.SoundType;

/**
 * Кафедра. ПКМ з написаною книгою - покласти, ПКМ порожньою рукою - читати,
 * Shift + ПКМ порожньою рукою - забрати книгу. Книга випадає при руйнуванні.
 */
public class BlockLectern extends Block {
    public static final PropertyDirection FACING = BlockHorizontal.FACING;
    public static final PropertyBool HAS_BOOK = PropertyBool.create("has_book");
    private static final AxisAlignedBB BOUNDS = new AxisAlignedBB(0.0D, 0.0D, 0.0D, 1.0D, 0.9375D, 1.0D);

    public BlockLectern() {
        super(Material.WOOD);
        this.setSoundType(SoundType.WOOD);
        this.setDefaultState(this.blockState.getBaseState().withProperty(FACING, EnumFacing.NORTH).withProperty(HAS_BOOK, false));
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return new BlockStateContainer(this, new IProperty[] { FACING, HAS_BOOK });
    }

    @Override
    public IBlockState getStateFromMeta(int meta) {
        return this.getDefaultState()
                .withProperty(FACING, EnumFacing.getHorizontal(meta & 3))
                .withProperty(HAS_BOOK, (meta & 4) != 0);
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        return state.getValue(FACING).getHorizontalIndex() | (state.getValue(HAS_BOOK) ? 4 : 0);
    }

    @Override
    public IBlockState withRotation(IBlockState state, Rotation rot) {
        return state.withProperty(FACING, rot.rotate(state.getValue(FACING)));
    }

    @Override
    public IBlockState withMirror(IBlockState state, Mirror mirrorIn) {
        return state.withRotation(mirrorIn.toRotation(state.getValue(FACING)));
    }

    @Override
    public void onBlockPlacedBy(World worldIn, BlockPos pos, IBlockState state, EntityLivingBase placer, ItemStack stack) {
        worldIn.setBlockState(pos, state.withProperty(FACING, placer.getHorizontalFacing().getOpposite()).withProperty(HAS_BOOK, false), 2);
    }

    // ---- форма ----
    @Override
    public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
        return BOUNDS;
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
    public BlockFaceShape getBlockFaceShape(IBlockAccess worldIn, IBlockState state, BlockPos pos, EnumFacing face) {
        return BlockFaceShape.UNDEFINED;
    }

    // ---- tile entity ----
    @Override
    public boolean hasTileEntity(IBlockState state) {
        return true;
    }

    @Override
    public TileEntity createTileEntity(World world, IBlockState state) {
        return new TileEntityLectern();
    }

    // ---- взаємодія ----
    @Override
    public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player, EnumHand hand,
                                    EnumFacing facing, float hitX, float hitY, float hitZ) {
        TileEntity te = world.getTileEntity(pos);
        if (!(te instanceof TileEntityLectern)) {
            return false;
        }
        TileEntityLectern lectern = (TileEntityLectern) te;
        ItemStack held = player.getHeldItem(hand);

        if (!state.getValue(HAS_BOOK)) {
            if (held.getItem() == Items.WRITTEN_BOOK) {
                if (!world.isRemote) {
                    ItemStack one = held.copy();
                    one.setCount(1);
                    if (!player.capabilities.isCreativeMode) {
                        held.shrink(1);
                    }
                    lectern.setBook(one);
                    com.futuremcadditional.advancement.MechanicTrigger.award(player, "lectern_book");
                    world.setBlockState(pos, state.withProperty(HAS_BOOK, true), 3);
                    world.playSound(null, pos, com.futuremcadditional.registry.ModSounds.get("item.book.put"), SoundCategory.BLOCKS, 1.0F, 1.0F);
                }
                return true;
            }
            return false;
        }

        if (player.isSneaking() && held.isEmpty()) {
            if (!player.capabilities.allowEdit) {
                return false; // як у ванілі 1.14+: у пригодницькому режимі книгу з кафедри не забрати
            }
            if (!world.isRemote) {
                ItemStack book = lectern.getBook();
                lectern.setBook(ItemStack.EMPTY);
                world.setBlockState(pos, state.withProperty(HAS_BOOK, false), 3);
                if (!player.addItemStackToInventory(book)) {
                    player.dropItem(book, false);
                }
            }
            return true;
        }

        // клієнти знають лише обкладинку (без сторінок); повну книгу сервер надсилає тому, хто читає, і клієнт її відкриває
        if (!world.isRemote && player instanceof net.minecraft.entity.player.EntityPlayerMP) {
            // Пакет із повною книгою може бути великим. Модифікований клієнт, що шле ПКМ кілька разів за тік,
            // змусив би сервер надсилати його щоразу, тому одному гравцю — не частіше ніж раз на OPEN_COOLDOWN тіків.
            long now = world.getTotalWorldTime();
            Long last = LAST_OPEN.get(player);
            if (last == null || now - last >= OPEN_COOLDOWN || now < last) {
                LAST_OPEN.put(player, now);
                READING.put(player, pos.toImmutable());
                ((net.minecraft.entity.player.EntityPlayerMP) player).connection.sendPacket(lectern.getOpenPacket());
            }
        }
        return true;
    }

    private static final int OPEN_COOLDOWN = 10;
    /** Лише серверний потік; слабкі ключі — гравці, що вийшли, не тримаються в пам'яті. */
    private static final java.util.Map<EntityPlayer, Long> LAST_OPEN = new java.util.WeakHashMap<>();
    /** Кафедра, книгу з якої сервер востаннє відкрив гравцеві: лише з неї він може гортати сторінки. */
    private static final java.util.Map<EntityPlayer, BlockPos> READING = new java.util.WeakHashMap<>();

    public static boolean isReading(EntityPlayer player, BlockPos pos) {
        return pos.equals(READING.get(player));
    }

    // ---- редстоун (як LecternBlock у 26.4) ----

    /** Сторінку перегорнули: імпульс 15 на 2 тіки (сильний — у блок під кафедрою), звук і оновлення компаратора. */
    public static void signalPageChange(World world, BlockPos pos) {
        TileEntity te = world.getTileEntity(pos);
        if (!(te instanceof TileEntityLectern)) {
            return;
        }
        IBlockState state = world.getBlockState(pos);
        world.updateComparatorOutputLevel(pos, state.getBlock());
        if (((TileEntityLectern) te).powered) {
            return; // імпульс ще триває: потік пакетів від зміненого клієнта не має сипати звуками й оновленнями сусідів
        }
        ((TileEntityLectern) te).powered = true;
        updatePower(world, pos, state.getBlock());
        world.scheduleUpdate(pos, state.getBlock(), 2);
        world.playSound(null, pos, com.futuremcadditional.registry.ModSounds.get("item.book.page_turn"), SoundCategory.BLOCKS,
                1.0F, 1.0F);
    }

    private static void updatePower(World world, BlockPos pos, Block block) {
        world.notifyNeighborsOfStateChange(pos, block, false);
        world.notifyNeighborsOfStateChange(pos.down(), block, false);
    }

    @Override
    public void updateTick(World world, BlockPos pos, IBlockState state, java.util.Random rand) {
        TileEntity te = world.getTileEntity(pos);
        if (te instanceof TileEntityLectern && ((TileEntityLectern) te).powered) {
            ((TileEntityLectern) te).powered = false;
            updatePower(world, pos, this);
        }
    }

    private static boolean powered(IBlockAccess world, BlockPos pos) {
        TileEntity te = world.getTileEntity(pos);
        return te instanceof TileEntityLectern && ((TileEntityLectern) te).powered;
    }

    @Override
    public boolean canProvidePower(IBlockState state) {
        return true;
    }

    @Override
    public int getWeakPower(IBlockState state, IBlockAccess world, BlockPos pos, EnumFacing side) {
        return powered(world, pos) ? 15 : 0;
    }

    @Override
    public int getStrongPower(IBlockState state, IBlockAccess world, BlockPos pos, EnumFacing side) {
        return side == EnumFacing.UP && powered(world, pos) ? 15 : 0; // запитує блок під кафедрою
    }

    @Override
    public boolean hasComparatorInputOverride(IBlockState state) {
        return true;
    }

    @Override
    public int getComparatorInputOverride(IBlockState state, World world, BlockPos pos) {
        TileEntity te = world.getTileEntity(pos);
        return state.getValue(HAS_BOOK) && te instanceof TileEntityLectern ? ((TileEntityLectern) te).getRedstoneSignal() : 0;
    }

    @Override
    public void breakBlock(World worldIn, BlockPos pos, IBlockState state) {
        TileEntity te = worldIn.getTileEntity(pos);
        if (te instanceof TileEntityLectern && ((TileEntityLectern) te).powered) {
            ((TileEntityLectern) te).powered = false;
            worldIn.notifyNeighborsOfStateChange(pos.down(), this, false);
        }
        if (te instanceof TileEntityLectern) {
            ItemStack book = ((TileEntityLectern) te).getBook();
            if (!book.isEmpty()) {
                InventoryHelper.spawnItemStack(worldIn, pos.getX(), pos.getY(), pos.getZ(), book);
            }
        }
        super.breakBlock(worldIn, pos, state);
    }
}

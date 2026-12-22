package com.futuremcadditional.block;

import java.util.Random;


import com.futuremcadditional.registry.ModBlocks;
import com.futuremcadditional.registry.ModSounds;

import net.minecraft.block.BlockBed;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraft.world.WorldProvider;
import net.minecraftforge.event.entity.player.PlayerSetSpawnEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Солом'яне ліжко (26.x): на одну ніч. Щойно гравець устає, воно розсипається; точку відродження не змінює,
 * а в Незері й Енді просто ламається, без вибуху.
 */
public class BlockStrawBed extends BlockBed {
    private static final AxisAlignedBB FOOT = new AxisAlignedBB(0, 0, 0, 1, 0.25, 1);
    private static final AxisAlignedBB HEAD = new AxisAlignedBB(0, 0, 0, 1, 0.3125, 1);
    /** На скільки гравець лежить вище за низ блока: у ванільного ліжка 0.6875 при висоті 0.5625. */
    private static final double SLEEP_HEIGHT = 0.4375;

    public BlockStrawBed() {
        this.hasTileEntity = false; // кольору немає, малюється звичайною моделлю
    }

    @Override
    public boolean hasTileEntity(IBlockState state) {
        return false;
    }

    @Override
    public TileEntity createNewTileEntity(World world, int meta) {
        return null;
    }

    @Override
    public MapColor getMapColor(IBlockState state, IBlockAccess world, BlockPos pos) {
        return MapColor.YELLOW;
    }

    @Override
    public boolean isBed(IBlockState state, IBlockAccess world, BlockPos pos, Entity player) {
        return true;
    }

    @Override
    public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player, EnumHand hand, EnumFacing side,
                                    float hitX, float hitY, float hitZ) {
        if (!world.isRemote && world.provider.canSleepAt(player, pos) == WorldProvider.WorldSleepResult.BED_EXPLODES) {
            this.fallApart(world, pos);
            return true;
        }
        return super.onBlockActivated(world, pos, state, player, hand, side, hitX, hitY, hitZ);
    }

    /** Гравець устав. Ламаємо наступного тіку: EntityPlayer ще шукає біля ліжка місце, куди стати. */
    @Override
    public void setBedOccupied(IBlockAccess access, BlockPos pos, EntityPlayer player, boolean occupied) {
        super.setBedOccupied(access, pos, player, occupied);
        if (!occupied && access instanceof World && !((World) access).isRemote) {
            ((World) access).scheduleUpdate(pos, this, 1);
        }
    }

    @Override
    public void updateTick(World world, BlockPos pos, IBlockState state, Random rand) {
        if (!world.isRemote && state.getValue(PART) == EnumPartType.HEAD && !state.getValue(OCCUPIED)) {
            this.fallApart(world, pos);
        }
    }

    private void fallApart(World world, BlockPos pos) {
        IBlockState state = world.getBlockState(pos);
        EnumFacing facing = state.getValue(FACING);
        BlockPos other = pos.offset(state.getValue(PART) == EnumPartType.HEAD ? facing.getOpposite() : facing);
        world.playSound(null, pos, ModSounds.get("block.straw_bed.break_leave"), SoundCategory.BLOCKS, 1.0F, 1.0F);
        // без сповіщення сусідів: інакше друга половина випала б предметом
        world.setBlockState(pos, net.minecraft.init.Blocks.AIR.getDefaultState(), 2);
        if (world.getBlockState(other).getBlock() == this) {
            world.setBlockState(other, net.minecraft.init.Blocks.AIR.getDefaultState(), 2);
        }
        world.notifyNeighborsOfStateChange(pos, this, false);
        world.notifyNeighborsOfStateChange(other, this, false);
    }

    @Override
    public Item getItemDropped(IBlockState state, Random rand, int fortune) {
        return state.getValue(PART) == EnumPartType.HEAD ? ModBlocks.STRAW_BED_ITEM : net.minecraft.init.Items.AIR;
    }

    @Override
    public void dropBlockAsItemWithChance(World world, BlockPos pos, IBlockState state, float chance, int fortune) {
        if (!world.isRemote && state.getValue(PART) == EnumPartType.HEAD && world.rand.nextFloat() <= chance) {
            spawnAsEntity(world, pos, new ItemStack(ModBlocks.STRAW_BED_ITEM));
        }
    }

    @Override
    public ItemStack getItem(World world, BlockPos pos, IBlockState state) {
        return new ItemStack(ModBlocks.STRAW_BED_ITEM);
    }

    @Override
    public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
        return state.getValue(PART) == EnumPartType.HEAD ? HEAD : FOOT;
    }

    /** На соломі не підстрибнеш, і падіння вона не пом'якшує. */
    @Override
    public void onLanded(World world, Entity entity) {
        entity.motionY = 0.0D;
    }

    @Override
    public void onFallenUpon(World world, BlockPos pos, Entity entity, float distance) {
        entity.fall(distance, 1.0F);
    }

    @Override
    public EnumBlockRenderType getRenderType(IBlockState state) {
        return EnumBlockRenderType.MODEL;
    }

    @SideOnly(Side.CLIENT)
    @Override
    public boolean hasCustomBreakingProgress(IBlockState state) {
        return false;
    }

    /** Точку відродження солом'яне ліжко не змінює. */
    /** Досягнення «Лише на одну ніч»: гравець прокинувся на солом'яному ліжку (сам виспався, а не встав одразу). */
    @SubscribeEvent
    public static void onWakeUp(net.minecraftforge.event.entity.player.PlayerWakeUpEvent event) {
        net.minecraft.entity.player.EntityPlayer player = event.getEntityPlayer();
        if (!player.world.isRemote && player.bedLocation != null && !event.wakeImmediately()
                && player.world.getBlockState(player.bedLocation).getBlock() instanceof BlockStrawBed) {
            com.futuremcadditional.advancement.MechanicTrigger.award(player, "straw_bed");
        }
    }

    @SubscribeEvent
    public static void onSetSpawn(PlayerSetSpawnEvent event) {
        BlockPos pos = event.getNewSpawn();
        World world = event.getEntityPlayer().world;
        if (pos != null && !event.isForced() && world.isBlockLoaded(pos) && world.getBlockState(pos).getBlock() instanceof BlockStrawBed) {
            event.setCanceled(true);
        }
    }

    /** Ліжко нижче за звичайне: опускаємо гравця, щоб не висів над соломою. */
    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        EntityPlayer player = event.player;
        if (event.phase != TickEvent.Phase.END || !player.isPlayerSleeping() || player.bedLocation == null) {
            return;
        }
        double y = player.bedLocation.getY() + SLEEP_HEIGHT;
        if (player.posY > y + 0.01D && player.posY < y + 0.5D && player.world.getBlockState(player.bedLocation).getBlock() instanceof BlockStrawBed) {
            player.setPosition(player.posX, y, player.posZ);
        }
    }
}

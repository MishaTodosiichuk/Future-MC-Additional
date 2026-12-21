package com.futuremcadditional.item;

import javax.annotation.Nullable;

import com.futuremcadditional.FutureMCAdditional;
import com.futuremcadditional.block.BlockSuspicious;
import com.futuremcadditional.registry.ModSounds;
import com.futuremcadditional.tileentity.TileEntitySuspicious;

import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.EnumAction;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * Щітка (BrushItem у 26.4): ПКМ по блоку й тримати. Кожні 10 тіків — помах із пилом і звуком; по підозрілому піску
 * чи гравію помах розчищає блок (TileEntitySuspicious.brush), успішне розчищення забирає 1 міцності.
 */
public class ItemBrush extends Item {
    private static final int USE_DURATION = 200, PERIOD = 10;

    /**
     * Блок, по якому клікнули. Моди приватів і захист спавну перевіряють саме клік, тож чистити, повернувши погляд
     * на інший блок без нового кліку, не можна. Клієнт і сервер в одиночній грі — різні потоки.
     */
    private static final java.util.Map<EntityPlayer, BlockPos> ALLOWED =
            java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());

    public ItemBrush() {
        this.setMaxStackSize(1);
        this.setMaxDamage(64);
        // модель «у русі» (brush_brushing_0..2), як use_cycle у 26.4: фаза помаху від 0 до 1
        this.addPropertyOverride(new ResourceLocation(FutureMCAdditional.MODID, "brushing"), (stack, world, entity) -> {
            if (entity == null || entity.getActiveItemStack() != stack) {
                return 0.0F;
            }
            return (entity.getItemInUseCount() % PERIOD) / (float) PERIOD;
        });
    }

    @Override
    public EnumActionResult onItemUse(EntityPlayer player, World world, BlockPos pos, EnumHand hand, EnumFacing facing,
            float hitX, float hitY, float hitZ) {
        if (target(player) != null) {
            ALLOWED.put(player, pos.toImmutable());
            player.setActiveHand(hand);
        }
        return EnumActionResult.SUCCESS;
    }

    @Override
    public EnumAction getItemUseAction(ItemStack stack) {
        return EnumAction.NONE;
    }

    @Override
    public int getMaxItemUseDuration(ItemStack stack) {
        return USE_DURATION;
    }

    @Override
    public void onUsingTick(ItemStack stack, EntityLivingBase entity, int remaining) {
        if (remaining < 0 || !(entity instanceof EntityPlayer)) {
            entity.stopActiveHand();
            return;
        }
        EntityPlayer player = (EntityPlayer) entity;
        RayTraceResult hit = target(player);
        if (hit == null || !hit.getBlockPos().equals(ALLOWED.get(player))) {
            player.stopActiveHand(); // якщо кнопку тримають, гра сама клікне по новому блоку
            return;
        }
        int elapsed = USE_DURATION - remaining + 1;
        if (elapsed % PERIOD != 5) {
            return; // останній тік перед зворотним рухом
        }
        World world = player.world;
        BlockPos pos = hit.getBlockPos();
        IBlockState state = world.getBlockState(pos);
        if (world.isRemote) {
            dust(world, hit, state);
        }
        SoundEvent sound = state.getBlock() instanceof BlockSuspicious ? ((BlockSuspicious) state.getBlock()).brushSound()
                : ModSounds.get("item.brush.brushing.generic");
        world.playSound(player, pos, sound, SoundCategory.BLOCKS, 1.0F, 1.0F);
        if (!world.isRemote) {
            TileEntity te = world.getTileEntity(pos);
            if (te instanceof TileEntitySuspicious
                    && ((TileEntitySuspicious) te).brush(world.getTotalWorldTime(), player, hit.sideHit)) {
                stack.damageItem(1, player);
            }
        }
    }

    /** Блок, на який дивиться гравець, у межах досяжності (у 1.12 Entity.rayTrace є лише на клієнті). */
    @Nullable
    private static RayTraceResult target(EntityPlayer player) {
        double reach = player.getEntityAttribute(EntityPlayer.REACH_DISTANCE).getAttributeValue();
        Vec3d eyes = player.getPositionEyes(1.0F);
        Vec3d end = eyes.add(player.getLook(1.0F).scale(reach));
        RayTraceResult hit = player.world.rayTraceBlocks(eyes, end, false, false, true);
        return hit != null && hit.typeOfHit == RayTraceResult.Type.BLOCK ? hit : null;
    }

    /** Пил з місця, яке чистять (BrushItem.spawnDustParticles, спрощено). */
    private static void dust(World world, RayTraceResult hit, IBlockState state) {
        if (state.getRenderType() == net.minecraft.util.EnumBlockRenderType.INVISIBLE) {
            return;
        }
        int id = net.minecraft.block.Block.getStateId(state);
        int n = 7 + world.rand.nextInt(5);
        EnumFacing side = hit.sideHit;
        for (int i = 0; i < n; i++) {
            double dx = side.getAxis() == EnumFacing.Axis.X ? side.getFrontOffsetX() * 0.1D : (world.rand.nextDouble() - 0.5D) * 0.3D;
            double dz = side.getAxis() == EnumFacing.Axis.Z ? side.getFrontOffsetZ() * 0.1D : (world.rand.nextDouble() - 0.5D) * 0.3D;
            world.spawnParticle(EnumParticleTypes.BLOCK_DUST, hit.hitVec.x, hit.hitVec.y, hit.hitVec.z, dx, 0.0D, dz, id);
        }
    }
}

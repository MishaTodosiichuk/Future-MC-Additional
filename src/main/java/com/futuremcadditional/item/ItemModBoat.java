package com.futuremcadditional.item;

import com.futuremcadditional.entity.EntityModBoat;
import com.futuremcadditional.entity.EntityModChestBoat;
import com.futuremcadditional.registry.ModBlocks;

import net.minecraft.block.BlockDispenser;
import net.minecraft.block.material.Material;
import net.minecraft.dispenser.BehaviorDefaultDispenseItem;
import net.minecraft.dispenser.IBlockSource;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityBoat;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBoat;
import net.minecraft.item.ItemStack;
import net.minecraft.stats.StatList;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/** Човен (зі скринею чи без) із дерева мода. Нащадок ItemBoat, тож піч і інші моди вважають його човном. */
public class ItemModBoat extends ItemBoat {
    private final int wood;
    private final boolean chest;

    public ItemModBoat(int wood, boolean chest) {
        super(EntityBoat.Type.OAK);
        this.wood = wood;
        this.chest = chest;
    }

    public static Item get(int wood, boolean chest) {
        return (chest ? ModBlocks.CHEST_BOATS : ModBlocks.BOATS)[wood];
    }

    private EntityModBoat create(World world, double x, double y, double z, float yaw, ItemStack stack) {
        EntityModBoat boat = this.chest ? new EntityModChestBoat(world) : new EntityModBoat(world);
        boat.setPosition(x, y, z);
        boat.prevPosX = x;
        boat.prevPosY = y;
        boat.prevPosZ = z;
        boat.setWood(this.wood);
        boat.rotationYaw = yaw;
        if (stack.hasDisplayName()) {
            boat.setCustomNameTag(stack.getDisplayName());
        }
        return boat;
    }

    /** Як ItemBoat.onItemRightClick, але зі своєю сутністю. */
    @Override
    public ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer player, EnumHand hand) {
        ItemStack stack = player.getHeldItem(hand);
        Vec3d eyes = player.getPositionEyes(1.0F);
        Vec3d look = player.getLook(1.0F);
        RayTraceResult hit = world.rayTraceBlocks(eyes, eyes.add(look.scale(5.0D)), true);
        if (hit == null || hit.typeOfHit != RayTraceResult.Type.BLOCK) {
            return new ActionResult<>(EnumActionResult.PASS, stack);
        }
        for (Entity e : world.getEntitiesWithinAABBExcludingEntity(player,
                player.getEntityBoundingBox().expand(look.x * 5.0D, look.y * 5.0D, look.z * 5.0D).grow(1.0D))) {
            if (e.canBeCollidedWith() && e.getEntityBoundingBox().grow(e.getCollisionBorderSize()).contains(eyes)) {
                return new ActionResult<>(EnumActionResult.PASS, stack);
            }
        }
        boolean water = world.getBlockState(hit.getBlockPos()).getMaterial() == Material.WATER;
        EntityModBoat boat = this.create(world, hit.hitVec.x, water ? hit.hitVec.y - 0.12D : hit.hitVec.y, hit.hitVec.z, player.rotationYaw, stack);
        if (!world.getCollisionBoxes(boat, boat.getEntityBoundingBox().grow(-0.1D)).isEmpty()) {
            return new ActionResult<>(EnumActionResult.FAIL, stack);
        }
        if (!world.isRemote) {
            world.spawnEntity(boat);
        }
        if (!player.capabilities.isCreativeMode) {
            stack.shrink(1);
        }
        player.addStat(StatList.getObjectUseStats(this));
        return new ActionResult<>(EnumActionResult.SUCCESS, stack);
    }

    /** Роздавач спускає човен на воду (Bootstrap.BehaviorDispenseBoat). */
    public static void registerDispenser() {
        for (Item[] items : new Item[][] { ModBlocks.BOATS, ModBlocks.CHEST_BOATS }) {
            for (Item item : items) {
                BlockDispenser.DISPENSE_BEHAVIOR_REGISTRY.putObject(item, new Dispense());
            }
        }
    }

    private static final class Dispense extends BehaviorDefaultDispenseItem {
        private final BehaviorDefaultDispenseItem drop = new BehaviorDefaultDispenseItem();

        @Override
        public ItemStack dispenseStack(IBlockSource source, ItemStack stack) {
            EnumFacing f = source.getBlockState().getValue(BlockDispenser.FACING);
            World world = source.getWorld();
            BlockPos front = source.getBlockPos().offset(f);
            double lift;
            if (world.getBlockState(front).getMaterial() == Material.WATER) {
                lift = 1.0D;
            } else if (world.getBlockState(front).getMaterial() == Material.AIR
                    && world.getBlockState(front.down()).getMaterial() == Material.WATER) {
                lift = 0.0D;
            } else {
                return this.drop.dispense(source, stack);
            }
            world.spawnEntity(((ItemModBoat) stack.getItem()).create(world, source.getX() + f.getFrontOffsetX() * 1.125D,
                    source.getY() + f.getFrontOffsetY() * 1.125D + lift, source.getZ() + f.getFrontOffsetZ() * 1.125D,
                    f.getHorizontalAngle(), stack));
            stack.shrink(1);
            return stack;
        }

        @Override
        protected void playDispenseSound(IBlockSource source) {
            source.getWorld().playEvent(1000, source.getBlockPos(), 0);
        }
    }
}

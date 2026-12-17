package com.futuremcadditional.item;

import com.futuremcadditional.registry.ModSounds;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.EnumAction;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.world.World;

/** Підзорна труба: поки тримаєш ПКМ — наближення (див. client/SpyglassHandler). */
public class ItemSpyglass extends Item {
    public ItemSpyglass() {
        this.setMaxStackSize(1);
    }

    @Override
    public int getMaxItemUseDuration(ItemStack stack) {
        return 1200;
    }

    @Override
    public EnumAction getItemUseAction(ItemStack stack) {
        return EnumAction.NONE;
    }

    @Override
    public ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer player, EnumHand hand) {
        player.playSound(ModSounds.get("item.spyglass.use"), 1.0F, 1.0F);
        com.futuremcadditional.advancement.MechanicTrigger.award(player, "use_spyglass");
        player.setActiveHand(hand);
        return new ActionResult<>(EnumActionResult.SUCCESS, player.getHeldItem(hand));
    }

    /** Відпустив ПКМ (або минули 1200 тіків) — звук складання, як у 26.4. */
    @Override
    public void onPlayerStoppedUsing(ItemStack stack, World world, EntityLivingBase entity, int timeLeft) {
        entity.playSound(ModSounds.get("item.spyglass.stop_using"), 1.0F, 1.0F);
    }

    @Override
    public ItemStack onItemUseFinish(ItemStack stack, World world, EntityLivingBase entity) {
        entity.playSound(ModSounds.get("item.spyglass.stop_using"), 1.0F, 1.0F);
        return stack;
    }
}

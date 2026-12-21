package com.futuremcadditional.world;

import java.util.Collections;
import java.util.Random;

import com.futuremcadditional.compat.FutureMcCompat;

import net.minecraft.init.MobEffects;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.potion.PotionUtils;
import net.minecraft.world.storage.loot.LootContext;
import net.minecraft.world.storage.loot.LootEntryItem;
import net.minecraft.world.storage.loot.LootPool;
import net.minecraft.world.storage.loot.conditions.LootCondition;
import net.minecraft.world.storage.loot.functions.LootFunction;
import net.minecraftforge.event.LootTableLoadEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/**
 * Підозріле рагу Future MC у піску пустельної криниці, як у 26.4. Додається кодом, а не в JSON: рагу можна вимкнути
 * в конфігу Future MC, а запис із неіснуючим предметом зламав би всю таблицю.
 */
public final class StewLoot {
    private StewLoot() {}

    @SubscribeEvent
    public static void onLoad(LootTableLoadEvent event) {
        if (!Archaeology.WELL.equals(event.getName())) {
            return;
        }
        Item stew = FutureMcCompat.futureItem("suspicious_stew");
        LootPool pool = event.getTable().getPool("archaeology0");
        if (stew != null && pool != null && pool.getEntry("suspicious_stew") == null) {
            pool.addEntry(new LootEntryItem(stew, 1, 0, new LootFunction[] { new StewEffect() }, new LootCondition[0], "suspicious_stew"));
        }
    }

    /** set_stew_effect: один випадковий ефект; тривалість у секундах (від, до). Future MC читає ефекти як у зілля. */
    static final class StewEffect extends LootFunction {
        private static final Potion[] EFFECTS = { MobEffects.NIGHT_VISION, MobEffects.JUMP_BOOST, MobEffects.WEAKNESS,
                MobEffects.BLINDNESS, MobEffects.POISON, MobEffects.SATURATION };
        private static final int[][] SECONDS = { { 7, 10 }, { 7, 10 }, { 6, 8 }, { 5, 7 }, { 10, 20 }, { 7, 10 } };

        StewEffect() {
            super(new LootCondition[0]);
        }

        @Override
        public ItemStack apply(ItemStack stack, Random rand, LootContext context) {
            int i = rand.nextInt(EFFECTS.length);
            int seconds = SECONDS[i][0] + rand.nextInt(SECONDS[i][1] - SECONDS[i][0] + 1);
            // миттєвим ефектам (насичення) тривалість не множиться на 20, як і у ванілі
            return PotionUtils.appendEffects(stack, Collections.singletonList(
                    new PotionEffect(EFFECTS[i], EFFECTS[i].isInstant() ? seconds : seconds * 20)));
        }
    }
}

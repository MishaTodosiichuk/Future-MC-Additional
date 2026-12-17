package com.futuremcadditional.advancement;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.futuremcadditional.FutureMCAdditional;
import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonObject;

import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.advancements.ICriterionTrigger;
import net.minecraft.advancements.PlayerAdvancements;
import net.minecraft.advancements.critereon.AbstractCriterionInstance;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.JsonUtils;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.common.util.FakePlayer;

/**
 * Критерій досягнень «гравець скористався механікою мода»: {"trigger": "futuremc_additional:mechanic",
 * "conditions": {"mechanic": "wax_copper"}}. Досягнення — assets/futuremc_additional/advancements (gen_resources.py).
 */
public final class MechanicTrigger implements ICriterionTrigger<MechanicTrigger.Instance> {
    private static final ResourceLocation ID = new ResourceLocation(FutureMCAdditional.MODID, "mechanic");
    public static final MechanicTrigger INSTANCE = new MechanicTrigger();

    private final Map<PlayerAdvancements, Set<Listener<Instance>>> listeners = new HashMap<>();

    private MechanicTrigger() {}

    public static void register() {
        CriteriaTriggers.register(INSTANCE);
    }

    /** Гравець (сервер, не FakePlayer механізмів) скористався механікою name. На клієнті нічого не робить. */
    public static void award(EntityPlayer player, String name) {
        if (player instanceof EntityPlayerMP && !(player instanceof FakePlayer)) {
            INSTANCE.trigger((EntityPlayerMP) player, name);
        }
    }

    private void trigger(EntityPlayerMP player, String name) {
        Set<Listener<Instance>> set = this.listeners.get(player.getAdvancements());
        if (set == null) {
            return;
        }
        List<Listener<Instance>> hit = new ArrayList<>(); // grantCriterion змінює набір слухачів — спершу збираємо
        for (Listener<Instance> l : set) {
            if (l.getCriterionInstance().mechanic.equals(name)) {
                hit.add(l);
            }
        }
        for (Listener<Instance> l : hit) {
            l.grantCriterion(player.getAdvancements());
        }
    }

    @Override
    public ResourceLocation getId() {
        return ID;
    }

    @Override
    public void addListener(PlayerAdvancements advancements, Listener<Instance> listener) {
        this.listeners.computeIfAbsent(advancements, k -> new HashSet<>()).add(listener);
    }

    @Override
    public void removeListener(PlayerAdvancements advancements, Listener<Instance> listener) {
        Set<Listener<Instance>> set = this.listeners.get(advancements);
        if (set != null) {
            set.remove(listener);
            if (set.isEmpty()) {
                this.listeners.remove(advancements);
            }
        }
    }

    @Override
    public void removeAllListeners(PlayerAdvancements advancements) {
        this.listeners.remove(advancements);
    }

    @Override
    public Instance deserializeInstance(JsonObject json, JsonDeserializationContext context) {
        return new Instance(JsonUtils.getString(json, "mechanic"));
    }

    public static class Instance extends AbstractCriterionInstance {
        final String mechanic;

        Instance(String mechanic) {
            super(ID);
            this.mechanic = mechanic;
        }
    }
}

package com.futuremcadditional.registry;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;

import javax.annotation.Nullable;

import com.futuremcadditional.FutureMCAdditional;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundEvent;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.ObfuscationReflectionHelper;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.registry.ForgeRegistries;

/**
 * Звуки з Minecraft 26.4. Файли, sounds.json і таблицю sound_sets.json створює tools/gen_resources.py:
 * events — власні події мода (тих, що вже є в 1.12, там немає — для них грає ванільна), sets — набори звуків блоків
 * (data/minecraft/block_sound_set у 26.4), blocks — набір для кожного блока мода.
 */
@Mod.EventBusSubscriber(modid = FutureMCAdditional.MODID)
public final class ModSounds {
    private static final String TABLE = "/assets/" + FutureMCAdditional.MODID + "/sound_sets.json";
    private static final Map<String, SoundEvent> OWN = new HashMap<>();
    private static JsonObject table;

    private ModSounds() {}

    private static synchronized JsonObject table() {
        if (table == null) {
            try (InputStream in = ModSounds.class.getResourceAsStream(TABLE)) {
                table = in == null ? new JsonObject()
                        : new JsonParser().parse(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            } catch (Exception e) {
                FutureMCAdditional.log().error("Не вдалося прочитати {}: {}", TABLE, e.toString());
                table = new JsonObject();
            }
            if (table.has("events")) {
                for (JsonElement e : table.getAsJsonArray("events")) {
                    String name = e.getAsString();
                    ResourceLocation id = new ResourceLocation(FutureMCAdditional.MODID, name);
                    OWN.put(name, new SoundEvent(id).setRegistryName(id));
                }
            }
        }
        return table;
    }

    /**
     * Подія за назвою з 26.4 (наприклад "item.book.page_turn"): власна, якщо мод її має, інакше ванільна з 1.12.
     * Якщо немає ніде — тиша (подія "empty").
     */
    public static SoundEvent get(String name) {
        table();
        SoundEvent e = OWN.get(name);
        if (e == null) {
            e = ForgeRegistries.SOUND_EVENTS.getValue(new ResourceLocation(name));
        }
        if (e == null) {
            e = OWN.get("empty");
        }
        return e != null ? e : net.minecraft.init.SoundEvents.BLOCK_STONE_STEP;
    }

    @SubscribeEvent
    public static void registerSounds(RegistryEvent.Register<SoundEvent> event) {
        table();
        event.getRegistry().registerAll(OWN.values().toArray(new SoundEvent[0]));
    }

    /** Після реєстрації блоків мода: кожному — набір звуків, як у 26.4. Події реєструються пізніше, але вже існують. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void applyBlockSounds(RegistryEvent.Register<Block> event) {
        JsonObject t = table();
        if (!com.futuremcadditional.ModConfig.blockSounds || !t.has("sets") || !t.has("blocks")) {
            return;
        }
        Map<String, SoundType> types = new HashMap<>();
        for (Map.Entry<String, JsonElement> e : t.getAsJsonObject("sets").entrySet()) {
            types.put(e.getKey(), soundType(e.getKey(), e.getValue().getAsJsonObject()));
        }
        JsonObject blocks = t.getAsJsonObject("blocks");
        int set = 0;
        for (Block block : ModBlocks.BLOCKS) {
            String path = block.getRegistryName().getResourcePath();
            JsonElement s = blocks.get(path);
            if (s == null) {
                s = blocks.get(path.replace("_double_slab", "_slab")); // подвійна плита — як звичайна
            }
            SoundType type = s == null ? null : types.get(s.getAsString());
            if (type != null) {
                ObfuscationReflectionHelper.setPrivateValue(Block.class, block, type, "field_149762_H"); // blockSoundType
                set++;
            }
        }
        FutureMCAdditional.log().debug("Звуки 26.4 призначено {} блокам", set);
    }

    private static SoundType soundType(String name, JsonObject o) {
        if (o.has("vanilla")) {
            switch (o.get("vanilla").getAsString()) {
                case "WOOD": return SoundType.WOOD;
                case "PLANT": return SoundType.PLANT;
                case "GLASS": return SoundType.GLASS;
                case "SNOW": return SoundType.SNOW;
                case "CLOTH": return SoundType.CLOTH;
                case "SLIME": return SoundType.SLIME;
                case "METAL": return SoundType.METAL;
                case "SAND": return SoundType.SAND;
                case "GROUND": return SoundType.GROUND;
                case "LADDER": return SoundType.LADDER;
                case "ANVIL": return SoundType.ANVIL;
                default: return SoundType.STONE;
            }
        }
        float volume = o.get("volume").getAsFloat(), pitch = o.get("pitch").getAsFloat();
        SoundEvent brk = get(o.get("break").getAsString()), step = get(o.get("step").getAsString()),
                place = get(o.get("place").getAsString()), hit = get(o.get("hit").getAsString()),
                fall = get(o.get("fall").getAsString());
        if ("amethyst_block".equals(name)) {
            return new SoundType(volume, pitch, brk, step, place, hit, fall) {
                @Override
                public SoundEvent getStepSound() {
                    AmethystChime.onStep();
                    return super.getStepSound();
                }
            };
        }
        return new SoundType(volume, pitch, brk, step, place, hit, fall);
    }

    /**
     * Дзвін аметисту під час ходьби (Entity.playAmethystStepSound у 26.4): не частіше ніж раз на 20 тіків, гучніше
     * й вище, що довше йдеш по аметисту. Entity.playStepSound у 1.12 спершу питає блок getSoundType(..., entity) —
     * аметистові блоки запам'ятовують тут сутність (see BlockAmethyst), — а потім бере крок getStepSound().
     */
    public static final class AmethystChime {
        private static final ThreadLocal<Entity> STEPPING = new ThreadLocal<>();
        /** сутність -> {інтенсивність, тік останнього дзвону}; клієнт і сервер в одиночній грі — різні потоки. */
        private static final Map<Entity, float[]> STATE = Collections.synchronizedMap(new WeakHashMap<>());

        private AmethystChime() {}

        public static void mark(@Nullable Entity entity) {
            STEPPING.set(entity);
        }

        static void onStep() {
            Entity e = STEPPING.get();
            STEPPING.remove();
            if (e == null || e.world == null || !com.futuremcadditional.ModConfig.amethystChime) {
                return;
            }
            float[] s = STATE.computeIfAbsent(e, k -> new float[] { 0.0F, -1000.0F });
            int tick = e.ticksExisted;
            if (tick < s[1] + 20 && tick >= s[1]) {
                return;
            }
            float intensity = (float) (s[0] * Math.pow(0.997D, Math.max(0.0F, tick - s[1])));
            intensity = Math.min(1.0F, intensity + 0.07F);
            float pitch = 0.5F + intensity * e.world.rand.nextFloat() * 1.2F;
            float volume = 0.1F + intensity * 1.2F;
            s[0] = intensity;
            s[1] = tick;
            e.playSound(get("block.amethyst_block.chime"), volume, pitch);
        }
    }
}

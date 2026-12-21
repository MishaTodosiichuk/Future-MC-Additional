package com.futuremcadditional.event;
import net.minecraft.block.BlockDirt;
import net.minecraft.init.PotionTypes;
import net.minecraft.potion.PotionUtils;
import net.minecraft.util.EnumParticleTypes;

import com.futuremcadditional.block.BlockCandle;
import net.minecraft.block.BlockCake;
import net.minecraft.item.ItemBlock;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import com.futuremcadditional.ModConfig;
import com.futuremcadditional.FutureMCAdditional;
import com.futuremcadditional.block.BlockSeagrass;
import com.futuremcadditional.registry.ExclusivePlankRecipe;
import com.futuremcadditional.block.WaterPlants;
import com.futuremcadditional.registry.ModBlocks;

import net.minecraft.block.BlockRotatedPillar;
import net.minecraft.block.IGrowable;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.item.crafting.ShapedRecipes;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.event.entity.player.BonemealEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.Event;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.common.crafting.IShapedRecipe;
import net.minecraftforge.oredict.ShapedOreRecipe;
import net.minecraftforge.registries.IForgeRegistry;

@Mod.EventBusSubscriber(modid = FutureMCAdditional.MODID)
public class ModEvents {

    /**
     * Кістяне борошно на дно під водою -> навколо виростає морська трава (як у ванілі 1.13+).
     */
    @SubscribeEvent
    public static void onBonemeal(BonemealEvent event) {
        World world = event.getWorld();
        BlockPos pos = event.getPos();
        IBlockState state = event.getBlock();
        if (event.getResult() != Event.Result.DEFAULT || state.getBlock() instanceof IGrowable
                || state.getMaterial() == Material.WATER) {
            return; // інший мод уже обробив подію, або блок росте сам (IGrowable, зокрема наша морська трава)
        }
        if (state.getBlock() == ModBlocks.TREE_LEAVES[1]) {
            // кістяне борошно на мангровому листі: знизу звисає пропагула
            if (world.isAirBlock(pos.down())) {
                event.setResult(Event.Result.ALLOW);
                if (!world.isRemote) {
                    world.setBlockState(pos.down(), ((com.futuremcadditional.block.BlockMangrovePropagule) ModBlocks.TREE_SAPLINGS[1]).hanging(0), 3);
                    com.futuremcadditional.advancement.MechanicTrigger.award(event.getEntityPlayer(), "bonemeal_mangrove");
                }
            }
            return;
        }
        if (state.getBlock() == Blocks.CACTUS) {
            // кістяне борошно на кактусі: квітка на верхівці стовпа
            BlockPos top = pos;
            for (int i = 0; i < 32 && world.getBlockState(top.up()).getBlock() == Blocks.CACTUS; i++) {
                top = top.up();
            }
            if (world.isAirBlock(top.up())) {
                event.setResult(Event.Result.ALLOW);
                if (!world.isRemote) {
                    world.setBlockState(top.up(), ModBlocks.CACTUS_FLOWER.getDefaultState(), 3);
                    com.futuremcadditional.advancement.MechanicTrigger.award(event.getEntityPlayer(), "bonemeal_cactus");
                }
            }
            return;
        }
        BlockPos water = pos.up();
        if (!WaterPlants.isWaterSource(world.getBlockState(water)) || !WaterPlants.hasSolidTop(world, pos)) {
            return;
        }
        event.setResult(Event.Result.ALLOW);
        if (!world.isRemote) {
            growSeagrass(world, water, world.rand);
            com.futuremcadditional.advancement.MechanicTrigger.award(event.getEntityPlayer(), "bonemeal_seagrass");
        }
    }

    private static void growSeagrass(World world, BlockPos start, Random rand) {
        BlockSeagrass seagrass = (BlockSeagrass) ModBlocks.SEAGRASS;
        outer:
        for (int i = 0; i < 128; ++i) {
            BlockPos p = start;
            for (int j = 0; j < i / 16; ++j) {
                p = p.add(rand.nextInt(3) - 1, (rand.nextInt(3) - 1) * rand.nextInt(3) / 2, rand.nextInt(3) - 1);
                if (world.getBlockState(p).isFullCube()) {
                    continue outer;
                }
            }
            IBlockState s = world.getBlockState(p);
            if (WaterPlants.isWaterSource(s) && WaterPlants.hasSolidTop(world, p.down())) {
                world.setBlockState(p, seagrass.getDefaultState(), 3);
            } else if (s.getBlock() == seagrass && rand.nextInt(10) == 0 && seagrass.canGrow(world, p, s, false)) {
                seagrass.grow(world, rand, p, s);
            }
        }
    }

    /**
     * Свічка по цілому ванільному торту -> торт зі свічкою. Через подію, бо інакше торт
     * (його onBlockActivated викликається раніше за предмет) просто з'їдався б.
     */
    @SubscribeEvent(priority = net.minecraftforge.fml.common.eventhandler.EventPriority.LOW)
    public static void onCandleOnCake(PlayerInteractEvent.RightClickBlock event) {
        if (com.futuremcadditional.event.Protection.denied(event)) {
            return;
        }
        ItemStack stack = event.getItemStack();
        if (stack.isEmpty() || !(stack.getItem() instanceof ItemBlock)
                || !(((ItemBlock) stack.getItem()).getBlock() instanceof BlockCandle)) {
            return;
        }
        World world = event.getWorld();
        BlockPos pos = event.getPos();
        IBlockState state = world.getBlockState(pos);
        if (state.getBlock() != Blocks.CAKE || state.getValue(BlockCake.BITES) != 0) {
            return;
        }
        EntityPlayer player = event.getEntityPlayer();
        if (!player.canPlayerEdit(pos, event.getFace(), stack)) {
            return;
        }
        BlockCandle candle = (BlockCandle) ((ItemBlock) stack.getItem()).getBlock();
        world.playSound(player, pos, com.futuremcadditional.registry.ModSounds.get("block.cake.add_candle"), SoundCategory.BLOCKS, 1.0F, 1.0F);
        if (!world.isRemote) {
            world.setBlockState(pos, candle.getCake().getDefaultState(), 3);
            com.futuremcadditional.advancement.MechanicTrigger.award(player, "candle_cake");
            if (!player.capabilities.isCreativeMode) {
                stack.shrink(1);
            }
        }
        event.setCanceled(true);
        event.setCancellationResult(EnumActionResult.SUCCESS);
    }

    /** Рослина мода в порожній ванільний горщик -> наш блок горщика з нею (список рослин ванільного горщика сталий). */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onPotPlant(PlayerInteractEvent.RightClickBlock event) {
        if (com.futuremcadditional.event.Protection.denied(event) || !(event.getItemStack().getItem() instanceof ItemBlock)) {
            return;
        }
        ItemStack stack = event.getItemStack();
        net.minecraft.block.Block potted = ModBlocks.POTTED.get(((ItemBlock) stack.getItem()).getBlock());
        World world = event.getWorld();
        BlockPos pos = event.getPos();
        EntityPlayer player = event.getEntityPlayer();
        if (potted == null || player.isSneaking() || world.getBlockState(pos).getBlock() != Blocks.FLOWER_POT
                || !player.canPlayerEdit(pos, event.getFace(), stack)) {
            return;
        }
        net.minecraft.tileentity.TileEntity pot = world.getTileEntity(pos);
        if (!(pot instanceof net.minecraft.tileentity.TileEntityFlowerPot)
                || !((net.minecraft.tileentity.TileEntityFlowerPot) pot).getFlowerItemStack().isEmpty()) {
            return;
        }
        if (!world.isRemote) {
            world.setBlockState(pos, potted.getDefaultState(), 3);
            player.addStat(net.minecraft.stats.StatList.FLOWER_POTTED);
            if (!player.capabilities.isCreativeMode) {
                stack.shrink(1);
            }
        }
        event.setCanceled(true);
        event.setCancellationResult(EnumActionResult.SUCCESS);
    }

    /** Блок сушеної ламінарії — паливо (200 секунд, як у ванілі). */
    @SubscribeEvent
    public static void onFuel(net.minecraftforge.event.furnace.FurnaceFuelBurnTimeEvent event) {
        // подія приходить дуже часто (печі, лійки, перевірки палива іншими модами), тож предмети — з готового набору
        if (event.getItemStack().isEmpty()) {
            return;
        }
        if (saplingItems == null) { // у одиночній грі можуть одночасно рахувати клієнт і сервер — набір публікуємо останнім
            java.util.Set<Item> set = new java.util.HashSet<>();
            for (net.minecraft.block.Block sapling : ModBlocks.TREE_SAPLINGS) {
                set.add(Item.getItemFromBlock(sapling));
            }
            driedKelpItem = Item.getItemFromBlock(ModBlocks.DRIED_KELP_BLOCK);
            saplingItems = set;
        }
        Item item = event.getItemStack().getItem();
        if (saplingItems.contains(item)) {
            event.setBurnTime(100);
        } else if (item == driedKelpItem) {
            event.setBurnTime(4000);
        }
    }

    private static volatile java.util.Set<Item> saplingItems;
    private static Item driedKelpItem;

    /** Мотика по вкоріненій землі -> земля + висяче коріння (як у ванілі). */
    /** Мідь: стільник Future MC воскує, сокира знімає віск або один шар окиснення. */
    @SubscribeEvent(priority = net.minecraftforge.fml.common.eventhandler.EventPriority.LOW)
    public static void onCopperInteract(PlayerInteractEvent.RightClickBlock event) {
        if (com.futuremcadditional.event.Protection.denied(event)) {
            return;
        }
        World world = event.getWorld();
        BlockPos pos = event.getPos();
        IBlockState state = world.getBlockState(pos);
        net.minecraft.block.Block block = state.getBlock();
        if (!com.futuremcadditional.block.Copper.AGE.containsKey(block)) {
            return;
        }
        ItemStack stack = event.getItemStack();
        if (stack.isEmpty()) {
            return;
        }
        EntityPlayer player = event.getEntityPlayer();
        net.minecraft.block.Block to = null;
        boolean wax = false;
        boolean unwax = false;
        if (com.futuremcadditional.block.Copper.isWax(stack)) {
            to = com.futuremcadditional.block.Copper.WAX.get(block);
            wax = true;
        } else if (stack.getItem().getToolClasses(stack).contains("axe")) {
            to = com.futuremcadditional.block.Copper.UNWAX.get(block);
            unwax = to != null;
            if (to == null) {
                to = com.futuremcadditional.block.Copper.PREV.get(block);
            }
        }
        if (to == null || !player.canPlayerEdit(pos, event.getFace(), stack)) {
            return;
        }
        if (!world.isRemote) {
            com.futuremcadditional.block.Copper.replace(world, pos, state, to);
            com.futuremcadditional.advancement.MechanicTrigger.award(player, wax ? "wax_copper" : unwax ? "wax_off" : "scrape_copper");
            world.playSound(null, pos, com.futuremcadditional.registry.ModSounds.get(wax ? "item.honeycomb.wax_on" : unwax ? "item.axe.wax_off" : "item.axe.scrape"),
                    SoundCategory.BLOCKS, 1.0F, 1.0F);
            if (wax) {
                if (!player.capabilities.isCreativeMode) {
                    stack.shrink(1);
                }
            } else {
                stack.damageItem(1, player);
            }
        } else {
            FutureMCAdditional.proxy.spawnGlow(world, pos, wax ? 0 : unwax ? 1 : 2);
        }
        event.setCanceled(true);
        event.setCancellationResult(EnumActionResult.SUCCESS);
    }

    @SubscribeEvent
    public static void onHoeRootedDirt(net.minecraftforge.event.entity.player.UseHoeEvent event) {
        World world = event.getWorld();
        BlockPos pos = event.getPos();
        if (world.getBlockState(pos).getBlock() != ModBlocks.ROOTED_DIRT || event.getResult() != Event.Result.DEFAULT) {
            return;
        }
        world.playSound(event.getEntityPlayer(), pos, SoundEvents.ITEM_HOE_TILL, SoundCategory.BLOCKS, 1.0F, 1.0F);
        if (!world.isRemote) {
            world.setBlockState(pos, Blocks.DIRT.getDefaultState(), 11);
            net.minecraft.block.Block.spawnAsEntity(world, pos.up(), new ItemStack(ModBlocks.HANGING_ROOTS));
        }
        event.setResult(Event.Result.ALLOW); // мотика зношується сама
    }

    /** Пляшка води по землі (звичайній або грубій) -> багно, як у ванілі. */
    @SubscribeEvent(priority = net.minecraftforge.fml.common.eventhandler.EventPriority.LOW)
    public static void onWaterBottleOnDirt(PlayerInteractEvent.RightClickBlock event) {
        if (com.futuremcadditional.event.Protection.denied(event)) {
            return;
        }
        ItemStack stack = event.getItemStack();
        if (stack.getItem() != Items.POTIONITEM || PotionUtils.getPotionFromItem(stack) != PotionTypes.WATER) {
            return;
        }
        World world = event.getWorld();
        BlockPos pos = event.getPos();
        IBlockState state = world.getBlockState(pos);
        if (state.getBlock() != Blocks.DIRT || state.getValue(BlockDirt.VARIANT) == BlockDirt.DirtType.PODZOL) {
            return;
        }
        EntityPlayer player = event.getEntityPlayer();
        if (!player.canPlayerEdit(pos, event.getFace(), stack)) {
            return;
        }
        world.playSound(player, pos, SoundEvents.ITEM_BOTTLE_EMPTY, SoundCategory.BLOCKS, 1.0F, 1.0F);
        if (world.isRemote) {
            for (int i = 0; i < 5; i++) {
                world.spawnParticle(EnumParticleTypes.WATER_SPLASH, pos.getX() + world.rand.nextDouble(), pos.getY() + 1.0D,
                        pos.getZ() + world.rand.nextDouble(), 0.0D, 0.0D, 0.0D);
            }
        } else {
            world.setBlockState(pos, ModBlocks.MUD.getDefaultState(), 3);
            com.futuremcadditional.advancement.MechanicTrigger.award(player, "make_mud");
            if (!player.capabilities.isCreativeMode) {
                stack.shrink(1);
                ItemStack bottle = new ItemStack(Items.GLASS_BOTTLE);
                if (stack.isEmpty()) {
                    player.setHeldItem(event.getHand(), bottle);
                } else if (!player.inventory.addItemStackToInventory(bottle)) {
                    player.dropItem(bottle, false);
                }
            }
        }
        event.setCanceled(true);
        event.setCancellationResult(EnumActionResult.SUCCESS);
    }

    /** Сокира по блоку бамбуку -> обтесаний блок бамбуку. */
    @SubscribeEvent(priority = net.minecraftforge.fml.common.eventhandler.EventPriority.LOW)
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (com.futuremcadditional.event.Protection.denied(event)) {
            return;
        }
        ItemStack stack = event.getItemStack();
        if (stack.isEmpty() || !stack.getItem().getToolClasses(stack).contains("axe")) {
            return;
        }
        World world = event.getWorld();
        BlockPos pos = event.getPos();
        IBlockState state = world.getBlockState(pos);
        net.minecraft.block.Block stripped = state.getBlock() == ModBlocks.BAMBOO_BLOCK ? ModBlocks.STRIPPED_BAMBOO_BLOCK
                : ModBlocks.STRIPPED.get(state.getBlock());
        if (stripped == null) {
            return;
        }
        EntityPlayer player = event.getEntityPlayer();
        if (!player.canPlayerEdit(pos, event.getFace(), stack)) {
            return; // приват-зони (FTB Utilities тощо) і пригодницький режим
        }
        world.playSound(player, pos, com.futuremcadditional.registry.ModSounds.get("item.axe.strip"), SoundCategory.BLOCKS, 1.0F, 1.0F);
        if (!world.isRemote) {
            world.setBlockState(pos, stripped.getDefaultState()
                    .withProperty(BlockRotatedPillar.AXIS, state.getValue(BlockRotatedPillar.AXIS)), 11);
            stack.damageItem(1, player);
        }
        event.setCanceled(true);
        event.setCancellationResult(EnumActionResult.SUCCESS);
    }

    /** Вироби, ванільні рецепти яких приймають будь-які дошки (ore plankWood). */
    private static final Item[] PLANK_OUTPUTS_ALL_WOODS = { Items.SIGN, Item.getItemFromBlock(Blocks.WOODEN_BUTTON),
            Item.getItemFromBlock(Blocks.WOODEN_PRESSURE_PLATE) };

    /**
     * Ванільні рецепти таблички, дерев'яної кнопки, натискної плити й люка приймають будь-які дошки і,
     * стоячи в реєстрі раніше, перехоплювали б наші рецепти (ялинові дошки -> дубова табличка).
     * Обгортаємо їх так, щоб вони поступалися лише для «наших» порід, а результат (minecraft:sign тощо)
     * і поведінка з дошками інших модів лишилися ванільними — інакше ламаються рецепти збірок.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void registerRecipes(RegistryEvent.Register<IRecipe> event) {
        if (!ModConfig.exclusiveWoodRecipes) {
            return;
        }
        List<ItemStack> allWoods = new ArrayList<>();
        for (int meta = 1; meta <= 5; meta++) { // ялина, береза, джунглі, акація, темний дуб
            allWoods.add(new ItemStack(Blocks.PLANKS, 1, meta));
        }
        allWoods.add(new ItemStack(ModBlocks.BAMBOO_PLANKS));
        List<ItemStack> bambooOnly = new ArrayList<>(); // породи з власним люком
        bambooOnly.add(new ItemStack(ModBlocks.BAMBOO_PLANKS));
        for (net.minecraft.block.Block planks : ModBlocks.TREE_PLANKS) {
            allWoods.add(new ItemStack(planks));
            bambooOnly.add(new ItemStack(planks));
        }
        Item trapdoor = Item.getItemFromBlock(Blocks.TRAPDOOR);

        IForgeRegistry<IRecipe> registry = event.getRegistry();
        List<IRecipe> replace = new ArrayList<>();
        for (IRecipe r : registry.getValuesCollection()) {
            // лише стандартні класи рецептів; власні класи інших модів (напр. люки Future MC) не чіпаємо
            if ((r.getClass() == ShapedRecipes.class || r.getClass() == ShapedOreRecipe.class) && r.getRegistryName() != null
                    && !FutureMCAdditional.MODID.equals(r.getRegistryName().getResourceDomain())) {
                Item out = r.getRecipeOutput().getItem();
                if (out == trapdoor || Arrays.asList(PLANK_OUTPUTS_ALL_WOODS).contains(out)) {
                    replace.add(r);
                }
            }
        }
        for (IRecipe r : replace) {
            boolean trap = r.getRecipeOutput().getItem() == trapdoor;
            registry.register(new ExclusivePlankRecipe((IShapedRecipe) r, trap ? bambooOnly : allWoods));
            FutureMCAdditional.log().debug("Рецепт {} поступається рецептам futuremc_additional для окремих порід", r.getRegistryName());
        }
    }

    /** Біля морської трави / заводненого блока звільнилося місце (або такий блок поставили) — вода затікає. */
    @SubscribeEvent
    public static void onNeighborNotify(net.minecraftforge.event.world.BlockEvent.NeighborNotifyEvent event) {
        World world = event.getWorld();
        if (world.isRemote) {
            return;
        }
        BlockPos pos = event.getPos();
        IBlockState state = event.getState();
        if (com.futuremcadditional.block.WaterPlants.isWet(state)) {
            com.futuremcadditional.block.WaterPlants.scheduleSpread(world, pos);
            return;
        }
        if (state.getMaterial().isLiquid() || state.getMaterial().blocksMovement()) {
            return;
        }
        // Сусіди, з яких вода могла б сюди затекти: згори і з боків. Подія приходить на кожне оновлення сусіда
        // (редстоун, ламання блоків), тому читаємо прямо з секцій чанка, без нових BlockPos і пошуку чанка в світі.
        net.minecraft.world.chunk.Chunk chunk = world.getChunkFromBlockCoords(pos);
        BlockPos.MutableBlockPos n = new BlockPos.MutableBlockPos();
        if (wetAt(world, chunk, n.setPos(pos.getX(), pos.getY() + 1, pos.getZ()))) {
            com.futuremcadditional.block.WaterPlants.scheduleSpread(world, n);
            return;
        }
        for (net.minecraft.util.EnumFacing f : net.minecraft.util.EnumFacing.Plane.HORIZONTAL) {
            if (wetAt(world, chunk, n.setPos(pos.getX() + f.getFrontOffsetX(), pos.getY(), pos.getZ() + f.getFrontOffsetZ()))) {
                com.futuremcadditional.block.WaterPlants.scheduleSpread(world, n);
                return;
            }
        }
    }

    /** Чи в p наш «мокрий» блок. chunk — чанк події; сусідній чанк читаємо, лише якщо він завантажений. */
    private static boolean wetAt(World world, net.minecraft.world.chunk.Chunk chunk, BlockPos p) {
        if (p.getY() < 0 || p.getY() >= 256) {
            return false;
        }
        net.minecraft.world.chunk.Chunk c = chunk;
        if ((p.getX() >> 4) != c.x || (p.getZ() >> 4) != c.z) {
            if (!world.isBlockLoaded(p)) {
                return false;
            }
            c = world.getChunkFromBlockCoords(p);
        }
        net.minecraft.world.chunk.storage.ExtendedBlockStorage s = c.getBlockStorageArray()[p.getY() >> 4];
        if (s == net.minecraft.world.chunk.Chunk.NULL_BLOCK_STORAGE || s.isEmpty()) {
            return false; // порожня секція — там лише повітря
        }
        return com.futuremcadditional.block.WaterPlants.isWet(s.get(p.getX() & 15, p.getY() & 15, p.getZ() & 15));
    }

    @SubscribeEvent
    public static void onWorldTick(net.minecraftforge.fml.common.gameevent.TickEvent.WorldTickEvent event) {
        if (event.phase == net.minecraftforge.fml.common.gameevent.TickEvent.Phase.END && !event.world.isRemote) {
            com.futuremcadditional.block.WaterPlants.tickPending(event.world);
        }
    }

    @SubscribeEvent
    public static void onWorldUnload(net.minecraftforge.event.world.WorldEvent.Unload event) {
        com.futuremcadditional.block.WaterPlants.forget(event.getWorld());
    }

    /** Блискавка, що з'являється в радіусі 128 блоків від громовідводу, б'є в нього (1.17). */
    @SubscribeEvent
    public static void onLightning(net.minecraftforge.event.entity.EntityJoinWorldEvent event) {
        if (!(event.getEntity() instanceof net.minecraft.entity.effect.EntityLightningBolt) || event.getWorld().isRemote) {
            return;
        }
        World world = event.getWorld();
        net.minecraft.entity.effect.EntityLightningBolt bolt = (net.minecraft.entity.effect.EntityLightningBolt) event.getEntity();
        BlockPos at = new BlockPos(bolt);
        if (com.futuremcadditional.block.BlockLightningRod.isEffectOnly(bolt)) {
            return;
        }
        BlockPos rod = com.futuremcadditional.block.BlockLightningRod.findRod(world, at);
        if (rod == null) {
            return;
        }
        BlockPos top = rod.up();
        if (!top.equals(at)) {
            event.setCanceled(true);
            // конструктор EntityLightningBolt уже підпалив точку удару і до 4 випадкових блоків у кубі 3×3×3 навколо.
            // Гасимо лише щойно поставлений вогонь (AGE 0): вогонь, що вже горів (камін на незераку), з часом старіє.
            for (BlockPos p : BlockPos.getAllInBoxMutable(at.add(-1, -1, -1), at.add(1, 1, 1))) {
                if (!world.isBlockLoaded(p)) {
                    continue;
                }
                IBlockState fire = world.getBlockState(p);
                if (fire.getBlock() == Blocks.FIRE && fire.getValue(net.minecraft.block.BlockFire.AGE) == 0) {
                    world.setBlockToAir(p);
                }
            }
            world.addWeatherEffect(new net.minecraft.entity.effect.EntityLightningBolt(world, top.getX() + 0.5D, top.getY(), top.getZ() + 0.5D, false));
            return;
        }
        com.futuremcadditional.block.BlockLightningRod.afterStrike(world, top);
        for (EntityPlayer p : world.playerEntities) { // свідки удару в громовідвід
            if (p.getDistanceSqToCenter(top) <= 64.0D * 64.0D) {
                com.futuremcadditional.advancement.MechanicTrigger.award(p, "lightning_rod");
            }
        }
    }
}

package com.futuremcadditional.gametest;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import com.futuremcadditional.FutureMCAdditional;
import com.futuremcadditional.block.BlockBuddingAmethyst;
import com.futuremcadditional.block.BlockLectern;
import com.futuremcadditional.block.BlockLightningRod;
import com.futuremcadditional.block.BlockPointedDripstone;
import com.futuremcadditional.entity.EntityModChestBoat;
import com.futuremcadditional.registry.ModBlocks;
import com.futuremcadditional.tileentity.TileEntityDecoratedPot;
import com.futuremcadditional.tileentity.TileEntityLectern;
import com.futuremcadditional.tileentity.TileEntitySuspicious;
import com.futuremcadditional.world.AbandonedCamps;
import com.futuremcadditional.world.Archaeology;
import com.futuremcadditional.world.DeepslateGenerator;
import com.futuremcadditional.world.OceanRuins;

import net.minecraft.block.Block;
import net.minecraft.block.BlockStone;
import net.minecraft.block.state.IBlockState;
import net.minecraft.world.gen.feature.WorldGenMinable;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagString;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityLockableLoot;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import net.minecraft.world.storage.loot.LootContext;
import net.minecraft.world.storage.loot.LootTable;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.entity.EntityTravelToDimensionEvent;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import net.minecraftforge.items.CapabilityItemHandler;
import net.minecraftforge.items.IItemHandler;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Ігрові тести: на живому dev-сервері перевіряють помилки, які вже траплялися. Запускає tools/smoke_test.sh; окремий мод,
 * у готовий jar не потрапляє. Новий тест — метод без аргументів і рядок у run().
 */
@Mod(modid = "futuremc_additional_gametest", name = "Future MC Additional: game tests", version = "1",
        dependencies = "required-after:" + FutureMCAdditional.MODID, acceptableRemoteVersions = "*")
public class GameTests {
    private static final Logger LOG = LogManager.getLogger("futuremc_additional_gametest");

    private interface Test {
        void run() throws Exception;
    }

    private int ticks, passed, failed;
    private WorldServer world;
    /** Порожнє місце високо над точкою появи: її чанки завантажені завжди. */
    private BlockPos o;

    private BlockPos watched;
    private int notifications;
    private boolean denyTravel;

    @Mod.EventHandler
    public void init(net.minecraftforge.fml.common.event.FMLInitializationEvent event) {
        MinecraftForge.EVENT_BUS.register(this);
    }

    @SubscribeEvent
    public void onTick(TickEvent.ServerTickEvent event) {
        if (event.phase == TickEvent.Phase.END && ++this.ticks == 20) {
            this.world = FMLCommonHandler.instance().getMinecraftServerInstance().getWorld(0);
            this.o = new BlockPos(this.world.getSpawnPoint().getX(), 180, this.world.getSpawnPoint().getZ());
            this.run();
            LOG.info("GAMETEST END passed={} failed={}", this.passed, this.failed);
        }
    }

    @SubscribeEvent
    public void onNotify(BlockEvent.NeighborNotifyEvent event) {
        if (event.getPos().equals(this.watched)) {
            this.notifications++;
        }
    }

    @SubscribeEvent
    public void onTravel(EntityTravelToDimensionEvent event) {
        if (this.denyTravel) {
            event.setCanceled(true);
        }
    }

    private void run() {
        this.test("сталактит не росте далі за свою межу", this::stalactites);
        this.test("аметист не вантажить сусідній чанк", this::amethyst);
        this.test("щітка чистить лише блок, по якому клікнули", this::brush);
        this.test("човен зі скринею не губить вміст", this::chestBoat);
        this.test("компаратор горщика рахує як у ванілі", this::pot);
        this.test("блискавка б'є у верхній громовідвід", this::lightningRod);
        this.test("кафедра витримує потік пакетів", this::lectern);
        this.test("покинуті табори стають цілими", this::camps);
        this.test("солом'яне ліжко розсипається й не міняє точку відродження", this::strawBed);
        this.test("туф ставиться так само, як ванільним генератором руд", this::tuff);
        this.test("мідь окиснюється, сокира зішкрябує, віск зупиняє", this::copper);
        this.test("лійки кладуть предмети на полицю й забирають їх", this::shelfHoppers);
        this.test("гейзер сірки підкидає вгору лише над водою", this::geyser);
        this.test("серце скрипня прокидається вночі й дає смолу", this::creakingHeart);
        this.test("мідні двері окиснюються обома половинами разом", this::copperDoor);
        this.test("вощену табличку не можна редагувати", this::waxedSign);
        this.test("аметист росте від бруньки до друзи", this::amethystGrowth);
        this.test("сплячий гейзер вивергається одразу, щойно змінився стан", this::geyserWakes);
        this.test("таблиці здобичі читаються", this::lootTables);
        this.test("рецепти мають результат", this::recipes);
    }

    private void test(String name, Test test) {
        try {
            for (BlockPos p : BlockPos.getAllInBox(this.o.add(-8, -16, -8), this.o.add(8, 8, 8))) { // сліди попереднього тесту чи запуску
                this.world.setBlockState(p, Blocks.AIR.getDefaultState(), 2);
            }
            test.run();
            this.passed++;
            LOG.info("GAMETEST ok: {}", name);
        } catch (Exception | AssertionError | LinkageError e) {
            this.failed++;
            LOG.info("GAMETEST FAILED: {} — {}", name, e.toString(), e);
        }
    }

    private static void check(boolean ok, String message) {
        if (!ok) {
            throw new AssertionError(message);
        }
    }

    private static void equal(String what, Object expected, Object actual) {
        check(expected.equals(actual), what + ": очікувалося " + expected + ", а є " + actual);
    }

    // ================= тести =================
    private void stalactites() {
        this.stalactite(ModBlocks.POINTED_DRIPSTONE, ModBlocks.DRIPSTONE_BLOCK, 7);
        this.stalactite(ModBlocks.SULFUR_SPIKE, ModBlocks.SULFUR, 2);
    }

    private void stalactite(Block block, Block base, int expected) {
        BlockPos root = this.o.down();
        for (int i = 0; i < 16; i++) {
            this.world.setBlockState(root.down(i), Blocks.AIR.getDefaultState(), 2);
        }
        this.world.setBlockState(this.o, base.getDefaultState());
        this.world.setBlockState(this.o.up(), Blocks.WATER.getDefaultState(), 2);
        this.world.setBlockState(root, block.getDefaultState().withProperty(BlockPointedDripstone.TIP_DIRECTION, EnumFacing.DOWN), 3);
        Random rand = new Random(5);
        for (int i = 0; i < 60000; i++) {
            block.randomTick(this.world, root, this.world.getBlockState(root), rand);
        }
        int length = 0;
        while (this.world.getBlockState(root.down(length)).getBlock() == block) {
            length++;
        }
        equal("довжина " + block.getRegistryName(), expected, length);
    }

    private void amethyst() {
        int cx = this.o.getX() >> 4, cz = this.o.getZ() >> 4;
        while (this.world.getChunkProvider().chunkExists(cx + 1, cz)) {
            cx++;
        }
        BlockPos edge = new BlockPos(cx * 16 + 15, 150, cz * 16 + 8);
        IBlockState budding = ModBlocks.BUDDING_AMETHYST.getDefaultState();
        this.world.getChunkFromChunkCoords(cx, cz).setBlockState(edge, budding);
        this.world.setBlockState(this.o, budding, 2);
        Random rand = new Random(5);
        for (int i = 0; i < 300; i++) {
            ((BlockBuddingAmethyst) ModBlocks.BUDDING_AMETHYST).updateTick(this.world, edge, budding, rand);
            ((BlockBuddingAmethyst) ModBlocks.BUDDING_AMETHYST).updateTick(this.world, this.o, budding, rand);
        }
        check(!this.world.getChunkProvider().chunkExists(cx + 1, cz), "сусідній чанк завантажився");
        equal("друза в завантаженому місці", ModBlocks.AMETHYST_CLUSTER, this.world.getBlockState(this.o.up()).getBlock());
    }

    private void brush() {
        FakePlayer player = FakePlayerFactory.getMinecraft(this.world);
        ItemStack brush = new ItemStack(ModBlocks.BRUSH);
        player.setHeldItem(EnumHand.MAIN_HAND, brush);
        BlockPos own = this.o, other = this.o.add(0, 0, 3);
        for (BlockPos p : new BlockPos[] { own, other }) {
            this.world.setBlockState(p.down(), Blocks.STONE.getDefaultState());
            this.world.setBlockState(p, ModBlocks.SUSPICIOUS_SAND.getDefaultState());
        }
        player.setPosition(own.getX() + 0.5D, own.getY() + 1, own.getZ() + 1.5D);
        this.look(player, own);
        this.click(player, brush, own);
        brush.getItem().onUsingTick(brush, player, 196);
        check(this.brushed(own), "блок, по якому клікнули, не чиститься");
        this.look(player, other);
        brush.getItem().onUsingTick(brush, player, 196);
        check(!this.brushed(other), "чужий блок чиститься без кліку");
        this.click(player, brush, other);
        brush.getItem().onUsingTick(brush, player, 196);
        check(this.brushed(other), "після кліку інший блок не чиститься");
    }

    private void click(FakePlayer player, ItemStack brush, BlockPos p) {
        brush.getItem().onItemUse(player, this.world, p, EnumHand.MAIN_HAND, EnumFacing.UP, 0.5F, 1.0F, 0.5F);
    }

    private boolean brushed(BlockPos p) {
        return ((TileEntitySuspicious) this.world.getTileEntity(p)).getHitDirection() != null;
    }

    private void look(FakePlayer player, BlockPos p) {
        double x = p.getX() + 0.5D - player.posX, y = p.getY() + 0.9D - player.posY - player.getEyeHeight(), z = p.getZ() + 0.5D - player.posZ;
        player.rotationYaw = player.rotationYawHead = (float) Math.toDegrees(Math.atan2(-x, z));
        player.rotationPitch = (float) -Math.toDegrees(Math.atan2(y, Math.sqrt(x * x + z * z)));
    }

    private void chestBoat() {
        for (boolean cancelled : new boolean[] { false, true }) {
            AxisAlignedBB around = new AxisAlignedBB(this.o).grow(4);
            this.world.getEntitiesWithinAABB(EntityItem.class, around).forEach(EntityItem::setDead);
            EntityModChestBoat boat = new EntityModChestBoat(this.world);
            boat.setPosition(this.o.getX(), this.o.getY(), this.o.getZ());
            this.world.spawnEntity(boat);
            boat.setInventorySlotContents(0, new ItemStack(Items.DIAMOND, 5));
            if (cancelled) {
                this.denyTravel = true;
                boat.changeDimension(-1);
                this.denyTravel = false;
            }
            boat.setDead();
            int diamonds = 0;
            for (EntityItem item : this.world.getEntitiesWithinAABB(EntityItem.class, around)) {
                diamonds += item.isDead ? 0 : item.getItem().getCount();
                item.setDead();
            }
            equal("діаманти" + (cancelled ? " після скасованого порталу" : ""), 5, diamonds);
        }
    }

    private void pot() {
        this.world.setBlockState(this.o, ModBlocks.DECORATED_POT.getDefaultState());
        TileEntityDecoratedPot pot = (TileEntityDecoratedPot) this.world.getTileEntity(this.o);
        equal("порожній", 0, pot.comparator());
        ItemStack stone = new ItemStack(Blocks.STONE, 64);
        for (int i = 1; i <= 64; i++) {
            pot.insertOne(stone);
            equal("сигнал для " + i, 1 + 14 * i / 64, pot.comparator());
        }
    }

    private void lightningRod() {
        for (int i = 0; i < 20; i++) { // порядок у HashSet залежить від координат
            BlockPos p = this.o.add(i % 8 - 4, i % 5 - 12, i / 8);
            for (int h = 0; h < 3; h++) {
                this.world.setBlockState(p.up(h), ModBlocks.LIGHTNING_ROD[0].getDefaultState(), 2);
            }
            equal("громовідвід", p.up(2), BlockLightningRod.findRod(this.world, p.down(50)));
            for (int h = 0; h < 3; h++) {
                this.world.setBlockToAir(p.up(h));
            }
        }
    }

    private void lectern() {
        this.world.setBlockState(this.o, ModBlocks.LECTERN.getDefaultState().withProperty(BlockLectern.HAS_BOOK, true));
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        NBTTagList pages = new NBTTagList();
        for (int i = 0; i < 50; i++) {
            pages.appendTag(new NBTTagString("\"x\""));
        }
        book.setTagInfo("pages", pages);
        TileEntityLectern lectern = (TileEntityLectern) this.world.getTileEntity(this.o);
        lectern.setBook(book);
        this.watched = this.o;
        this.notifications = 0;
        for (int i = 1; i <= 199; i++) {
            lectern.setPage(i % 50);
        }
        this.watched = null;
        equal("сторінка", 49, lectern.getPage());
        equal("сигнал на останній сторінці", 15, lectern.getRedstoneSignal());
        check(this.notifications <= 2, "оновлень сусідів: " + this.notifications);
    }

    private void camps() {
        BlockPos center = new BlockPos(this.o.getX(), 0, this.o.getZ());
        Set<String> seen = new HashSet<>();
        int containers = 0;
        for (int i = 0; i < 120; i++) {
            for (BlockPos p : BlockPos.getAllInBox(center.add(-24, 1, -24), center.add(24, 40, 24))) {
                IBlockState want = p.getY() < 3 ? Blocks.DIRT.getDefaultState() : p.getY() == 3 ? Blocks.GRASS.getDefaultState() : Blocks.AIR.getDefaultState();
                if (this.world.getBlockState(p) != want) {
                    TileEntity te = this.world.getTileEntity(p);
                    if (te instanceof IInventory) {
                        ((IInventory) te).clear();
                    }
                    this.world.removeTileEntity(p);
                    this.world.setBlockState(p, want, 2);
                }
            }
            check(AbandonedCamps.place(this.world, center, Rotation.values()[i % 4], new Random(i)), "табір " + i + " не став на рівному місці");
            int loot = 0, wool = 0;
            for (BlockPos p : BlockPos.getAllInBox(center.add(-14, 1, -14), center.add(14, 14, 14))) {
                IBlockState state = this.world.getBlockState(p);
                seen.add(String.valueOf(state.getBlock().getRegistryName()));
                wool += state.getBlock() == ModBlocks.WOOL_STAIRS[0] ? 1 : 0;
                TileEntity te = this.world.getTileEntity(p);
                if (te == null) {
                    continue;
                }
                if (te instanceof TileEntityLockableLoot) {
                    check(((TileEntityLockableLoot) te).getLootTable() != null, "скриня без здобичі, табір " + i);
                    loot++;
                } else if (te.hasCapability(CapabilityItemHandler.ITEM_HANDLER_CAPABILITY, null)
                        && String.valueOf(state.getBlock().getRegistryName()).endsWith("barrel")) {
                    IItemHandler items = te.getCapability(CapabilityItemHandler.ITEM_HANDLER_CAPABILITY, null);
                    int filled = 0;
                    for (int slot = 0; slot < items.getSlots(); slot++) {
                        filled += items.getStackInSlot(slot).isEmpty() ? 0 : 1;
                    }
                    check(filled >= 3, "майже порожня бочка, табір " + i);
                    loot++;
                }
            }
            check(wool >= 15, "намет без тенту, табір " + i);
            check(loot >= 1, "табір " + i + " без скринь і бочок");
            containers += loot;
        }
        for (String id : new String[] { "minecraft:chest", "futuremc_additional:straw_bed", "minecraft:carpet", "minecraft:grass_path", "futuremc_additional:poplar_log" }) {
            check(seen.contains(id), "у таборах жодного разу не трапилося " + id);
        }
        LOG.info("GAMETEST info: 120 таборів, скринь і бочок {}, видів блоків {}", containers, seen.size());
    }

    private void tuff() {
        IBlockState[] mix = { Blocks.STONE.getDefaultState(), ModBlocks.DEEPSLATE.getDefaultState(), Blocks.AIR.getDefaultState(),
                Blocks.STONE.getDefaultState().withProperty(BlockStone.VARIANT, BlockStone.EnumType.GRANITE), Blocks.DIRT.getDefaultState(),
                Blocks.STONE.getDefaultState().withProperty(BlockStone.VARIANT, BlockStone.EnumType.DIORITE_SMOOTH) };
        BlockPos a = new BlockPos((this.o.getX() >> 4 << 4) - 64, 120, this.o.getZ() >> 4 << 4), b = a.add(48, 0, 0);
        int total = 0;
        for (int seed = 0; seed < 6; seed++) {
            for (BlockPos p : BlockPos.getAllInBox(a.add(-4, -10, -4), a.add(28, 10, 28))) {
                int r = p.getX() * 31 + p.getY() * 17 + p.getZ() * 7 + seed;
                IBlockState s = mix[Math.floorMod(r * r + r / 3, mix.length)];
                this.world.setBlockState(p, s, 2);
                this.world.setBlockState(p.add(48, 0, 0), s, 2);
            }
            BlockPos at = a.add(seed * 2, seed - 3, 15 - seed * 2);
            new WorldGenMinable(ModBlocks.TUFF.getDefaultState(), 40).generate(this.world, new Random(seed), at);
            DeepslateGenerator.placeTuff(this.world, new Random(seed), at.add(48, 0, 0));
            for (BlockPos p : BlockPos.getAllInBox(a.add(-4, -10, -4), a.add(28, 10, 28))) {
                IBlockState want = this.world.getBlockState(p), got = this.world.getBlockState(p.add(48, 0, 0));
                check(want == got, "туф інакше в " + p + ": " + want + " / " + got + ", seed " + seed);
                if (want.getBlock() == ModBlocks.TUFF) {
                    total++;
                }
            }
        }
        check(total > 100, "туфу замало: " + total);
        for (BlockPos p : BlockPos.getAllInBox(a.add(-4, -10, -4), b.add(28, 10, 28))) {
            this.world.setBlockState(p, Blocks.AIR.getDefaultState(), 2);
        }
    }

    private static Block block(String name) {
        Block b = Block.getBlockFromName(FutureMCAdditional.MODID + ":" + name);
        check(b != null && b != Blocks.AIR, "немає блока " + name);
        return b;
    }

    private void copper() {
        BlockPos p = this.o;
        Block cut = block("cut_copper"), exposed = block("exposed_cut_copper"), waxed = block("waxed_cut_copper");
        this.world.setBlockState(p, cut.getDefaultState(), 2);
        Random always = new Random() {
            @Override
            public float nextFloat() {
                return 0.0F;
            }
        };
        com.futuremcadditional.block.Copper.tick(this.world, p, this.world.getBlockState(p), always);
        equal("окиснення", exposed, this.world.getBlockState(p).getBlock());
        FakePlayer player = FakePlayerFactory.getMinecraft(this.world);
        player.setHeldItem(EnumHand.MAIN_HAND, new ItemStack(Items.IRON_AXE));
        net.minecraftforge.common.ForgeHooks.onRightClickBlock(player, EnumHand.MAIN_HAND, p, EnumFacing.UP, new net.minecraft.util.math.Vec3d(0.5D, 1.0D, 0.5D));
        equal("сокира зішкрябує стадію", cut, this.world.getBlockState(p).getBlock());
        List<ItemStack> wax = net.minecraftforge.oredict.OreDictionary.getOres(com.futuremcadditional.block.Copper.WAX_ORE);
        if (wax.isEmpty()) {
            LOG.info("GAMETEST: воску в OreDictionary немає, віск не перевіряю");
            return;
        }
        player.setHeldItem(EnumHand.MAIN_HAND, new ItemStack(wax.get(0).getItem(), 1, Math.max(0, wax.get(0).getMetadata() == 32767 ? 0 : wax.get(0).getMetadata())));
        net.minecraftforge.common.ForgeHooks.onRightClickBlock(player, EnumHand.MAIN_HAND, p, EnumFacing.UP, new net.minecraft.util.math.Vec3d(0.5D, 1.0D, 0.5D));
        equal("віск", waxed, this.world.getBlockState(p).getBlock());
        com.futuremcadditional.block.Copper.tick(this.world, p, this.world.getBlockState(p), always);
        equal("вощена мідь не окиснюється", waxed, this.world.getBlockState(p).getBlock());
        player.setHeldItem(EnumHand.MAIN_HAND, new ItemStack(Items.IRON_AXE));
        net.minecraftforge.common.ForgeHooks.onRightClickBlock(player, EnumHand.MAIN_HAND, p, EnumFacing.UP, new net.minecraft.util.math.Vec3d(0.5D, 1.0D, 0.5D));
        equal("сокира знімає віск", cut, this.world.getBlockState(p).getBlock());
    }

    private void shelfHoppers() {
        BlockPos shelf = this.o, top = shelf.up(), bottom = shelf.down();
        this.world.setBlockState(shelf, block("oak_shelf").getDefaultState(), 2);
        this.world.setBlockState(top, Blocks.HOPPER.getDefaultState().withProperty(net.minecraft.block.BlockHopper.FACING, EnumFacing.DOWN), 2);
        net.minecraft.tileentity.TileEntityHopper in = (net.minecraft.tileentity.TileEntityHopper) this.world.getTileEntity(top);
        in.setInventorySlotContents(0, new ItemStack(Items.DIAMOND, 2));
        for (int i = 0; i < 40; i++) {
            in.update();
        }
        IItemHandler items = this.world.getTileEntity(shelf).getCapability(CapabilityItemHandler.ITEM_HANDLER_CAPABILITY, EnumFacing.UP);
        int onShelf = 0;
        for (int i = 0; i < items.getSlots(); i++) {
            onShelf += items.getStackInSlot(i).getItem() == Items.DIAMOND ? items.getStackInSlot(i).getCount() : 0;
        }
        equal("діамантів на полиці", 2, onShelf);
        this.world.setBlockState(top, Blocks.AIR.getDefaultState(), 2);
        this.world.setBlockState(bottom, Blocks.HOPPER.getDefaultState().withProperty(net.minecraft.block.BlockHopper.FACING, EnumFacing.EAST), 2);
        net.minecraft.tileentity.TileEntityHopper out = (net.minecraft.tileentity.TileEntityHopper) this.world.getTileEntity(bottom);
        for (int i = 0; i < 40; i++) {
            out.update();
        }
        int pulled = 0;
        for (int i = 0; i < out.getSizeInventory(); i++) {
            pulled += out.getStackInSlot(i).getItem() == Items.DIAMOND ? out.getStackInSlot(i).getCount() : 0;
        }
        equal("лійка забрала з полиці", 2, pulled);
        this.world.setBlockState(bottom, Blocks.AIR.getDefaultState(), 2);
    }

    private void geyser() {
        BlockPos p = this.o;
        for (BlockPos q : BlockPos.getAllInBox(p.add(-1, -2, -1), p.add(1, 1, 1))) {
            this.world.setBlockState(q, Blocks.STONE.getDefaultState(), 2);
        }
        this.world.setBlockState(p.down(), Blocks.MAGMA.getDefaultState(), 2);
        this.world.setBlockState(p, block("potent_sulfur").getDefaultState(), 3);
        this.world.setBlockState(p.up(), Blocks.WATER.getDefaultState(), 3);
        IBlockState s = this.world.getBlockState(p);
        net.minecraft.block.properties.IProperty<?> prop = s.getBlock().getBlockState().getProperty("potent_sulfur_state");
        equal("над магмою під водою", "dormant", s.getValue(prop).toString().toLowerCase(java.util.Locale.ROOT));
        this.world.setBlockState(p.down(), Blocks.LAVA.getDefaultState(), 3);
        s = this.world.getBlockState(p);
        equal("над лавою", "continuous", s.getValue(prop).toString().toLowerCase(java.util.Locale.ROOT));
        EntityItem item = new EntityItem(this.world, p.getX() + 0.5D, p.getY() + 1.2D, p.getZ() + 0.5D, new ItemStack(Items.STICK));
        this.world.spawnEntity(item);
        item.motionY = 0.0D;
        item.fallDistance = 5.0F;
        net.minecraft.util.ITickable te = (net.minecraft.util.ITickable) this.world.getTileEntity(p);
        te.update();
        check(item.motionY > 0.15D, "струмінь не підкинув предмет: " + item.motionY);
        check(item.fallDistance == 0.0F, "у струмені рахується падіння");
        this.world.setBlockState(p.up(2), Blocks.STONE.getDefaultState(), 2); // над водою твердий блок
        item.motionY = 0.0D;
        te.update();
        check(item.motionY == 0.0D, "під кришкою струмінь усе одно б'є");
        item.setDead();
        for (BlockPos q : BlockPos.getAllInBox(p.add(-1, -2, -1), p.add(1, 2, 1))) {
            this.world.setBlockState(q, Blocks.AIR.getDefaultState(), 2);
        }
    }

    private void creakingHeart() {
        BlockPos h = this.o;
        com.futuremcadditional.block.BlockCreakingHeart heart = (com.futuremcadditional.block.BlockCreakingHeart) ModBlocks.CREAKING_HEART;
        long time = this.world.getWorldTime();
        try {
            for (int y = -3; y <= 3; y++) {
                if (y != 0) {
                    this.world.setBlockState(h.up(y), ModBlocks.TREE_LOGS[2].getDefaultState()
                            .withProperty(net.minecraft.block.BlockRotatedPillar.AXIS, EnumFacing.Axis.Y), 2); // стовбур стоїть
                }
            }
            this.world.setWorldTime(6000L);
            this.world.setSkylightSubtracted(this.world.calculateSkylightSubtracted(1.0F));
            this.world.setBlockState(h, heart.getDefaultState(), 3);
            equal("удень між колодами", com.futuremcadditional.block.BlockCreakingHeart.State.DORMANT,
                    this.world.getBlockState(h).getValue(com.futuremcadditional.block.BlockCreakingHeart.STATE));
            this.world.setWorldTime(18000L);
            this.world.setSkylightSubtracted(this.world.calculateSkylightSubtracted(1.0F));
            heart.updateTick(this.world, h, this.world.getBlockState(h), new Random(1));
            equal("уночі", com.futuremcadditional.block.BlockCreakingHeart.State.AWAKE,
                    this.world.getBlockState(h).getValue(com.futuremcadditional.block.BlockCreakingHeart.STATE));
            check(com.futuremcadditional.block.BlockCreakingHeart.spreadResin(this.world, h, new Random(2)), "смола не з'явилася");
            int resin = 0;
            for (BlockPos q : BlockPos.getAllInBox(h.add(-2, -5, -2), h.add(2, 5, 2))) {
                resin += this.world.getBlockState(q).getBlock() == ModBlocks.RESIN_CLUMP ? 1 : 0;
            }
            equal("грудок смоли", 1, resin);
            this.world.setBlockState(h.up(), Blocks.AIR.getDefaultState(), 3);
            equal("без колоди над ним", com.futuremcadditional.block.BlockCreakingHeart.State.UPROOTED,
                    this.world.getBlockState(h).getValue(com.futuremcadditional.block.BlockCreakingHeart.STATE));
            int min = 9, max = 0;
            for (int i = 0; i < 200; i++) {
                int n = heart.quantityDropped(this.world.getBlockState(h), 0, new Random(i));
                min = Math.min(min, n);
                max = Math.max(max, n);
            }
            check(min == 1 && max == 3, "грудок при ламанні " + min + ".." + max + " замість 1..3");
        } finally {
            this.world.setWorldTime(time);
            this.world.setSkylightSubtracted(this.world.calculateSkylightSubtracted(1.0F));
            for (BlockPos q : BlockPos.getAllInBox(h.add(-2, -5, -2), h.add(2, 5, 2))) {
                this.world.setBlockState(q, Blocks.AIR.getDefaultState(), 2);
            }
        }
    }

    private void copperDoor() {
        BlockPos p = this.o;
        Block door = block("copper_door"), exposed = block("exposed_copper_door");
        this.world.setBlockState(p.down(), Blocks.STONE.getDefaultState(), 2);
        this.world.setBlockState(p, door.getDefaultState().withProperty(net.minecraft.block.BlockDoor.HALF, net.minecraft.block.BlockDoor.EnumDoorHalf.LOWER), 2);
        this.world.setBlockState(p.up(), door.getDefaultState().withProperty(net.minecraft.block.BlockDoor.HALF, net.minecraft.block.BlockDoor.EnumDoorHalf.UPPER), 2);
        Random always = new Random() {
            @Override
            public float nextFloat() {
                return 0.0F;
            }
        };
        com.futuremcadditional.block.Copper.tick(this.world, p.up(), this.world.getBlockState(p.up()), always);
        equal("верхня половина сама не окиснюється", door, this.world.getBlockState(p.up()).getBlock());
        com.futuremcadditional.block.Copper.tick(this.world, p, this.world.getBlockState(p), always);
        equal("нижня половина", exposed, this.world.getBlockState(p).getBlock());
        equal("верхня половина разом із нижньою", exposed, this.world.getBlockState(p.up()).getBlock());
        equal("половина двері зберегла", net.minecraft.block.BlockDoor.EnumDoorHalf.UPPER,
                this.world.getBlockState(p.up()).getValue(net.minecraft.block.BlockDoor.HALF));
    }

    private void waxedSign() {
        BlockPos p = this.o;
        this.world.setBlockState(p.down(), Blocks.STONE.getDefaultState(), 2);
        this.world.setBlockState(p, block("oak_sign").getDefaultState(), 2);
        com.futuremcadditional.tileentity.TileEntityModSign sign = (com.futuremcadditional.tileentity.TileEntityModSign) this.world.getTileEntity(p);
        FakePlayer player = FakePlayerFactory.getMinecraft(this.world);
        player.setPosition(p.getX() + 0.5D, p.getY(), p.getZ() - 1.5D);
        sign.setPlayer(player);
        check(sign.getIsEditable(), "звичайну табличку поруч не можна редагувати");
        sign.setLook(false, net.minecraft.item.EnumDyeColor.BLACK, false, true);
        sign.setPlayer(player);
        check(!sign.getIsEditable(), "вощену табличку можна редагувати");
    }

    private void amethystGrowth() {
        BlockPos p = this.o;
        this.world.setBlockState(p, ModBlocks.BUDDING_AMETHYST.getDefaultState(), 2);
        Random rand = new Random(7);
        boolean cluster = false;
        for (int i = 0; i < 2000 && !cluster; i++) {
            ModBlocks.BUDDING_AMETHYST.updateTick(this.world, p, this.world.getBlockState(p), rand);
            for (EnumFacing f : EnumFacing.VALUES) {
                IBlockState s = this.world.getBlockState(p.offset(f));
                if (s.getBlock() instanceof com.futuremcadditional.block.BlockAmethystCluster) {
                    equal("брунька дивиться від блока", f, s.getValue(com.futuremcadditional.block.BlockAmethystCluster.FACING));
                    cluster |= s.getBlock() == ModBlocks.AMETHYST_CLUSTER;
                }
            }
        }
        check(cluster, "за 2000 тіків не виросло жодної друзи");
        equal("брунькуватий аметист лишився", ModBlocks.BUDDING_AMETHYST, this.world.getBlockState(p).getBlock());
    }

    private void geyserWakes() {
        BlockPos p = this.o;
        for (BlockPos q : BlockPos.getAllInBox(p.add(-1, -2, -1), p.add(1, 1, 1))) {
            this.world.setBlockState(q, Blocks.STONE.getDefaultState(), 2);
        }
        this.world.setBlockState(p.down(), Blocks.MAGMA.getDefaultState(), 2);
        this.world.setBlockState(p, block("potent_sulfur").getDefaultState(), 3);
        this.world.setBlockState(p.up(), Blocks.WATER.getDefaultState(), 3);
        com.futuremcadditional.tileentity.TileEntityPotentSulfur te = (com.futuremcadditional.tileentity.TileEntityPotentSulfur) this.world.getTileEntity(p);
        for (int i = 0; i < 12; i++) {
            te.update(); // спить і запам'ятовує, що спить
        }
        EntityItem item = new EntityItem(this.world, p.getX() + 0.5D, p.getY() + 1.2D, p.getZ() + 0.5D, new ItemStack(Items.STICK));
        this.world.spawnEntity(item);
        item.motionY = 0.0D;
        te.update();
        check(item.motionY == 0.0D, "сплячий гейзер підкинув предмет");
        com.futuremcadditional.block.BlockPotentSulfur.setState(this.world, p, this.world.getBlockState(p),
                com.futuremcadditional.block.BlockPotentSulfur.State.ERUPTING);
        for (int i = 0; i < 2; i++) { // будь-який тік, не лише кожен десятий
            te.update();
        }
        check(item.motionY > 0.15D, "гейзер не вивергся одразу: " + item.motionY);
        item.setDead();
        for (BlockPos q : BlockPos.getAllInBox(p.add(-1, -2, -1), p.add(1, 2, 1))) {
            this.world.setBlockState(q, Blocks.AIR.getDefaultState(), 2);
        }
    }

    private void strawBed() {
        FakePlayer player = FakePlayerFactory.getMinecraft(this.world);
        ItemStack bed = new ItemStack(ModBlocks.STRAW_BED_ITEM, 2);
        player.setHeldItem(EnumHand.MAIN_HAND, bed);
        player.setPosition(this.o.getX() + 0.5D, this.o.getY(), this.o.getZ() - 1.5D);
        player.rotationYaw = 0.0F; // дивиться на південь (+z)
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 2; z++) {
                this.world.setBlockState(this.o.add(x, -1, z), Blocks.STONE.getDefaultState());
            }
        }
        BlockPos foot = this.o, head = this.o.south();
        bed.getItem().onItemUse(player, this.world, foot.down(), EnumHand.MAIN_HAND, EnumFacing.UP, 0.5F, 1.0F, 0.5F);
        equal("ноги", ModBlocks.STRAW_BED, this.world.getBlockState(foot).getBlock());
        equal("голова", ModBlocks.STRAW_BED, this.world.getBlockState(head).getBlock());
        equal("предметів лишилося", 1, bed.getCount());
        BlockPos spawn = player.getBedLocation(0);
        player.setSpawnPoint(head, false);
        equal("точка відродження", String.valueOf(spawn), String.valueOf(player.getBedLocation(0)));
        Block block = ModBlocks.STRAW_BED;
        block.setBedOccupied(this.world, head, player, true);
        block.setBedOccupied(this.world, head, player, false); // гравець устав
        block.updateTick(this.world, head, this.world.getBlockState(head), new Random(1));
        check(this.world.isAirBlock(head) && this.world.isAirBlock(foot), "ліжко не розсипалося");
        List<net.minecraft.entity.item.EntityItem> drops = this.world.getEntitiesWithinAABB(net.minecraft.entity.item.EntityItem.class,
                new net.minecraft.util.math.AxisAlignedBB(foot).grow(3), e -> e.getItem().getItem() == ModBlocks.STRAW_BED_ITEM);
        equal("солом'яних ліжок випало", 0, drops.size());
    }

    private void lootTables() {
        List<String> bad = new ArrayList<>();
        List<ResourceLocation> tables = new ArrayList<>(Arrays.asList(Archaeology.TABLES));
        tables.addAll(Arrays.asList(OceanRuins.CHEST_SMALL, OceanRuins.CHEST_BIG));
        tables.addAll(Arrays.asList(AbandonedCamps.TABLES));
        for (ResourceLocation id : tables) {
            LootTable table = this.world.getLootTableManager().getLootTableFromLocation(id);
            int items = 0;
            for (int seed = 0; seed < 50; seed++) {
                items += table.generateLootForPools(new Random(seed), new LootContext.Builder(this.world).build()).size();
            }
            if (table == LootTable.EMPTY_LOOT_TABLE || items == 0) {
                bad.add(id.toString());
            }
        }
        check(bad.isEmpty(), "порожні таблиці " + bad);
    }

    private void recipes() {
        int count = 0;
        for (IRecipe recipe : ForgeRegistries.RECIPES) {
            if (FutureMCAdditional.MODID.equals(recipe.getRegistryName().getResourceDomain())) {
                count++;
                check(!recipe.getRecipeOutput().isEmpty(), "порожній рецепт " + recipe.getRegistryName());
            }
        }
        check(count > 300, "рецептів лише " + count);
    }
}

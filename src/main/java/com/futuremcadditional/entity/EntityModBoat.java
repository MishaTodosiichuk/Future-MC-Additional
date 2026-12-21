package com.futuremcadditional.entity;

import com.futuremcadditional.item.ItemModBoat;
import com.futuremcadditional.registry.ModBlocks;

import net.minecraft.entity.item.EntityBoat;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;

/** Човен із дерева мода: порода — індекс у ModBlocks.TREES (ванільний EntityBoat.Type розширити не можна). */
public class EntityModBoat extends EntityBoat {
    private static final DataParameter<Integer> WOOD = EntityDataManager.createKey(EntityModBoat.class, DataSerializers.VARINT);

    public EntityModBoat(World world) {
        super(world);
    }

    @Override
    protected void entityInit() {
        super.entityInit();
        this.dataManager.register(WOOD, 0);
    }

    public int getWood() {
        return MathHelper.clamp(this.dataManager.get(WOOD), 0, ModBlocks.TREES.length - 1);
    }

    public void setWood(int wood) {
        this.dataManager.set(WOOD, wood);
    }

    public boolean hasChest() {
        return false;
    }

    @Override
    public Item getItemBoat() {
        return ItemModBoat.get(this.getWood(), this.hasChest());
    }

    /** Човен, розбитий падінням, ванільно сиплеться дубовими дошками — підставляємо дошки своєї породи. */
    @Override
    public EntityItem entityDropItem(ItemStack stack, float offsetY) {
        if (stack.getItem() == Item.getItemFromBlock(Blocks.PLANKS)) {
            stack = new ItemStack(ModBlocks.TREE_PLANKS[this.getWood()], stack.getCount());
        }
        return super.entityDropItem(stack, offsetY);
    }

    @Override
    protected void writeEntityToNBT(NBTTagCompound tag) {
        super.writeEntityToNBT(tag);
        tag.setString("Wood", ModBlocks.TREES[this.getWood()]);
    }

    @Override
    protected void readEntityFromNBT(NBTTagCompound tag) {
        super.readEntityFromNBT(tag);
        for (int i = 0; i < ModBlocks.TREES.length; i++) {
            if (ModBlocks.TREES[i].equals(tag.getString("Wood"))) {
                this.setWood(i);
            }
        }
    }
}

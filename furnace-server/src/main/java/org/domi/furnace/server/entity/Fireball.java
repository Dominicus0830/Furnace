// 바닐라 Fireball(AbstractHurtingProjectile + 아이템 모양): 클라이언트가 그릴 아이템(기본 불쏘시개)을 데이터(8)로 가진다. 기본 모양이면 빈 스택을 둔다.
package org.domi.furnace.server.entity;

import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.protocol.play.SetEntityData;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.projectile.Fireball")
public abstract class Fireball extends AbstractHurtingProjectile {
    public static final int DATA_ITEM_STACK = EntityDataIds.Fireball_DATA_ITEM_STACK;

    protected Fireball(EntityType type, ChunkLevel level, int id) { super(type, level, id); }

    private static ItemStack defaultItem() { return new ItemStack(org.domi.furnace.server.item.ItemContext.id("minecraft:item", "fire_charge"), 1); }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(DATA_ITEM_STACK, SetEntityData.SERIALIZER_ITEM, ItemStack.EMPTY);
    }

    private ItemStack itemRaw() { return (ItemStack) entityData.get(DATA_ITEM_STACK); }

    public ItemStack getItem() {
        ItemStack raw = itemRaw();
        return raw.isEmpty() ? defaultItem() : raw;
    }

    public void setItem(ItemStack stack) {
        if (stack.itemId() != defaultItem().itemId() || stack.tag().present()) entityData.set(DATA_ITEM_STACK, stack.withCount(1));
    }

    @Override
    protected void addAdditionalSaveData(NbtCompound tag) {
        super.addAdditionalSaveData(tag);
        if (!itemRaw().isEmpty()) tag.putCompound("Item", ItemStackNbt.write(itemRaw()));
    }

    @Override
    protected void readAdditionalSaveData(NbtCompound tag) {
        super.readAdditionalSaveData(tag);
        setItem(ItemStackNbt.read(tag.getCompound("Item")));
    }
}

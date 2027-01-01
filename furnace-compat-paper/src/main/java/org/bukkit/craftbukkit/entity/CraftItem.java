package org.bukkit.craftbukkit.entity;

import org.bukkit.entity.Item;
import org.domi.furnace.compat.paper.EntityStates;

/**
 * 떨어진 아이템 엔티티(minecraft:item) 위의 Bukkit {@link Item}. Paper 처럼 getItemStack 은 살아있는 거울이라 돌려받은 스택을 고치면 아이템 엔티티가 바뀐다.
 */
public class CraftItem extends CraftEntity implements Item {

    private static final Class<org.domi.furnace.api.entity.ObjectState> O = org.domi.furnace.api.entity.ObjectState.class;

    public CraftItem(org.domi.furnace.api.entity.Entity handle) { super(handle); }

    /** Paper {@code CraftItem(server, entity)}: NMS 몸통이 아이템 엔티티의 Bukkit 쪽을 새로 감쌀 때(화살을 주울 때의 줍기 이벤트). 같은 엔티티를 가리킨다. */
    public CraftItem(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.item.ItemEntity entity) {
        this(((CraftEntity) entity.getBukkitEntity()).furnaceHandle());
    }

    /** Paper {@code CraftItem(server, entity, item)}: NMS 엔티티는 {@code entity}, 아이템 읽기·쓰기는 {@code item} 것. */
    public CraftItem(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.Entity entity, net.minecraft.world.entity.item.ItemEntity item) {
        super(server, (net.minecraft.world.entity.Entity) item);
        furnaceShim(entity);
    }

    @Override
    public org.bukkit.inventory.ItemStack getItemStack() {
        if (!EntityStates.live(furnaceHandle())) {   // 소유 스레드가 아니면 핸들을 만든 순간의 스냅숏(옛 동작 그대로 — 이벤트 처리 스레드가 읽는다)
            var snap = furnaceHandle().droppedItem();
            return snap == null ? new org.bukkit.inventory.ItemStack(org.bukkit.Material.AIR) : org.domi.furnace.compat.paper.CompatItems.copyOf(snap);
        }
        return org.bukkit.craftbukkit.inventory.CraftItemStack.asCraftMirror(furnaceLiveStack(furnaceHandle()));
    }

    /** 호환 모듈 전용: 주인 스레드에서 이 아이템 엔티티의 살아 있는 스택(고치면 엔티티가 바뀐다). NMS {@code ItemEntity#getItem} 도 이것을 준다. */
    public static net.minecraft.world.item.ItemStack furnaceLiveStack(org.domi.furnace.api.entity.Entity handle) {
        org.domi.furnace.api.item.ItemStack now = EntityStates.read(handle, O, org.domi.furnace.api.entity.ObjectState::itemStack, org.domi.furnace.api.item.ItemStack.EMPTY, "Item#getItemStack");
        return net.minecraft.world.item.ItemStack.liveContainerSlot((expect, next) -> EntityStates.change(handle, O, s -> s.replaceItemStack(expect, next), false, "Item#getItemStack"), now);
    }

    @Override
    public void setItemStack(org.bukkit.inventory.ItemStack stack) {
        org.domi.furnace.api.item.ItemStack f = stack == null ? org.domi.furnace.api.item.ItemStack.EMPTY : org.domi.furnace.compat.paper.CompatItems.toFurnace(stack);
        EntityStates.write(furnaceHandle(), O, s -> s.setItemStack(f), "Item#setItemStack");
    }

    @Override public int getPickupDelay() {
        if (!EntityStates.live(furnaceHandle())) return Math.max(0, furnaceHandle().pickupDelay());
        return EntityStates.read(furnaceHandle(), O, org.domi.furnace.api.entity.ObjectState::itemPickupDelay, 0, "Item#getPickupDelay"); }

    @Override public void setPickupDelay(int delay) { EntityStates.write(furnaceHandle(), O, s -> s.setItemPickupDelay(delay), "Item#setPickupDelay"); }

    @Override public void setUnlimitedLifetime(boolean unlimited) { EntityStates.write(furnaceHandle(), O, s -> s.setItemUnlimitedLifetime(unlimited), "Item#setUnlimitedLifetime"); }

    @Override public boolean isUnlimitedLifetime() { return EntityStates.read(furnaceHandle(), O, org.domi.furnace.api.entity.ObjectState::itemUnlimitedLifetime, false, "Item#isUnlimitedLifetime"); }

    @Override public void setOwner(java.util.UUID owner) { EntityStates.write(furnaceHandle(), O, s -> s.setItemOwner(owner), "Item#setOwner"); }

    @Override public java.util.UUID getOwner() { return EntityStates.read(furnaceHandle(), O, org.domi.furnace.api.entity.ObjectState::itemOwner, null, "Item#getOwner"); }

    @Override public void setThrower(java.util.UUID uuid) { EntityStates.write(furnaceHandle(), O, s -> s.setItemThrower(uuid), "Item#setThrower"); }

    @Override public java.util.UUID getThrower() { return EntityStates.read(furnaceHandle(), O, org.domi.furnace.api.entity.ObjectState::itemThrower, null, "Item#getThrower"); }

    @Override public net.kyori.adventure.util.TriState getFrictionState() { return net.kyori.adventure.util.TriState.values()[EntityStates.read(furnaceHandle(), O, org.domi.furnace.api.entity.ObjectState::itemFrictionState, 0, "Item#getFrictionState")]; }

    @Override public void setFrictionState(net.kyori.adventure.util.TriState state) {
        java.util.Objects.requireNonNull(state, "state may not be null");
        EntityStates.write(furnaceHandle(), O, s -> s.setItemFrictionState(state.ordinal()), "Item#setFrictionState");
    }

    @Override public boolean canMobPickup() { return EntityStates.read(furnaceHandle(), O, org.domi.furnace.api.entity.ObjectState::itemCanMobPickup, true, "Item#canMobPickup"); }

    @Override public void setCanMobPickup(boolean canMobPickup) { EntityStates.write(furnaceHandle(), O, s -> s.setItemCanMobPickup(canMobPickup), "Item#setCanMobPickup"); }

    @Override public boolean canPlayerPickup() { return EntityStates.read(furnaceHandle(), O, org.domi.furnace.api.entity.ObjectState::itemPickupDelay, 0, "Item#canPlayerPickup") != 32767; }

    @Override public void setCanPlayerPickup(boolean canPlayerPickup) { EntityStates.write(furnaceHandle(), O, s -> s.setItemPickupDelay(canPlayerPickup ? 0 : 32767), "Item#setCanPlayerPickup"); }

    @Override public boolean willAge() { return !isUnlimitedLifetime(); }

    @Override public void setWillAge(boolean willAge) { EntityStates.write(furnaceHandle(), O, s -> s.setItemAge(willAge ? 0 : -32768), "Item#setWillAge"); }

    @Override public int getHealth() { return EntityStates.read(furnaceHandle(), O, org.domi.furnace.api.entity.ObjectState::itemHealth, 5, "Item#getHealth"); }

    @Override public void setHealth(int health) { EntityStates.write(furnaceHandle(), O, s -> s.setItemHealth(health), "Item#setHealth"); }
}

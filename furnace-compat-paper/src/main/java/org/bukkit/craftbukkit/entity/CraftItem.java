package org.bukkit.craftbukkit.entity;

import org.bukkit.entity.Item;
import org.domi.furnace.compat.paper.EntityStates;

/**
 * 떨어진 아이템 엔티티(minecraft:item) 위의 Bukkit {@link Item}. Paper 처럼 getItemStack 은 살아있는 거울이라 돌려받은 스택을 고치면 아이템 엔티티가 바뀐다.
 */
public class CraftItem extends CraftEntity implements Item {

    private static final Class<org.domi.furnace.api.entity.ObjectState> O = org.domi.furnace.api.entity.ObjectState.class;

    /** 아이템 쪽 값을 답하는 다른 엔티티(화살을 주울 때). 보통은 null — 이 엔티티 자신이 답한다. */
    private final org.domi.furnace.api.entity.Entity other;

    public CraftItem(org.domi.furnace.api.entity.Entity handle) {
        super(handle);
        this.other = null;
    }

    /** Paper {@code CraftItem(server, entity)}: NMS 몸통이 아이템 엔티티의 Bukkit 쪽을 새로 감쌀 때(화살을 주울 때의 줍기 이벤트). 같은 엔티티를 가리킨다. */
    public CraftItem(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.item.ItemEntity entity) {
        this(((CraftEntity) entity.getBukkitEntity()).furnaceHandle());
    }

    /** Paper {@code CraftItem(server, entity, item)}: 엔티티 쪽 물음은 entity(화살)가, 아이템 쪽 물음은 item 이 답한다. */
    public CraftItem(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.Entity entity, net.minecraft.world.entity.item.ItemEntity item) {
        super(((CraftEntity) entity.getBukkitEntity()).furnaceHandle());
        this.other = ((CraftEntity) item.getBukkitEntity()).furnaceHandle();
    }

    /** 스택·줍기 지연 같은 아이템 쪽 값을 답하는 엔티티. 이 객체가 새 엔티티로 옮겨 가면(restoreFrom) 그것을 따라간다. */
    private org.domi.furnace.api.entity.Entity item() { return other != null ? other : furnaceHandle(); }

    @Override
    public org.bukkit.inventory.ItemStack getItemStack() {
        if (!EntityStates.live(item())) {   // 소유 스레드가 아니면 핸들을 만든 순간의 스냅숏(옛 동작 그대로 — 이벤트 처리 스레드가 읽는다)
            var snap = item().droppedItem();
            return snap == null ? new org.bukkit.inventory.ItemStack(org.bukkit.Material.AIR) : org.domi.furnace.compat.paper.CompatItems.copyOf(snap);
        }
        return org.bukkit.craftbukkit.inventory.CraftItemStack.asCraftMirror(furnaceLiveStack(item()));
    }

    /** 호환 모듈 전용: 주인 스레드에서 이 아이템 엔티티의 살아 있는 스택(고치면 엔티티가 바뀐다). NMS {@code ItemEntity#getItem} 도 이것을 준다. */
    public static net.minecraft.world.item.ItemStack furnaceLiveStack(org.domi.furnace.api.entity.Entity handle) {
        org.domi.furnace.api.item.ItemStack now = EntityStates.read(handle, O, org.domi.furnace.api.entity.ObjectState::itemStack, org.domi.furnace.api.item.ItemStack.EMPTY, "Item#getItemStack");
        return net.minecraft.world.item.ItemStack.liveContainerSlot((expect, next) -> EntityStates.read(handle, O, s -> s.replaceItemStack(expect, next), false, "Item#getItemStack"), now);
    }

    @Override
    public void setItemStack(org.bukkit.inventory.ItemStack stack) {
        org.domi.furnace.api.item.ItemStack f = stack == null ? org.domi.furnace.api.item.ItemStack.EMPTY : org.domi.furnace.compat.paper.CompatItems.toFurnace(stack);
        EntityStates.write(item(), O, s -> s.setItemStack(f), "Item#setItemStack");
    }

    @Override public int getPickupDelay() {
        if (!EntityStates.live(item())) return Math.max(0, item().pickupDelay());
        return EntityStates.read(item(), O, org.domi.furnace.api.entity.ObjectState::itemPickupDelay, 0, "Item#getPickupDelay"); }

    @Override public void setPickupDelay(int delay) { EntityStates.write(item(), O, s -> s.setItemPickupDelay(delay), "Item#setPickupDelay"); }

    @Override public void setUnlimitedLifetime(boolean unlimited) { EntityStates.write(item(), O, s -> s.setItemUnlimitedLifetime(unlimited), "Item#setUnlimitedLifetime"); }

    @Override public boolean isUnlimitedLifetime() { return EntityStates.read(item(), O, org.domi.furnace.api.entity.ObjectState::itemUnlimitedLifetime, false, "Item#isUnlimitedLifetime"); }

    @Override public void setOwner(java.util.UUID owner) { EntityStates.write(item(), O, s -> s.setItemOwner(owner), "Item#setOwner"); }

    @Override public java.util.UUID getOwner() { return EntityStates.read(item(), O, org.domi.furnace.api.entity.ObjectState::itemOwner, null, "Item#getOwner"); }

    @Override public void setThrower(java.util.UUID uuid) { EntityStates.write(item(), O, s -> s.setItemThrower(uuid), "Item#setThrower"); }

    @Override public java.util.UUID getThrower() { return EntityStates.read(item(), O, org.domi.furnace.api.entity.ObjectState::itemThrower, null, "Item#getThrower"); }

    @Override public net.kyori.adventure.util.TriState getFrictionState() { return net.kyori.adventure.util.TriState.values()[EntityStates.read(item(), O, org.domi.furnace.api.entity.ObjectState::itemFrictionState, 0, "Item#getFrictionState")]; }

    @Override public void setFrictionState(net.kyori.adventure.util.TriState state) {
        java.util.Objects.requireNonNull(state, "state may not be null");
        EntityStates.write(item(), O, s -> s.setItemFrictionState(state.ordinal()), "Item#setFrictionState");
    }

    @Override public boolean canMobPickup() { return EntityStates.read(item(), O, org.domi.furnace.api.entity.ObjectState::itemCanMobPickup, true, "Item#canMobPickup"); }

    @Override public void setCanMobPickup(boolean canMobPickup) { EntityStates.write(item(), O, s -> s.setItemCanMobPickup(canMobPickup), "Item#setCanMobPickup"); }

    @Override public boolean canPlayerPickup() { return EntityStates.read(item(), O, org.domi.furnace.api.entity.ObjectState::itemPickupDelay, 0, "Item#canPlayerPickup") != 32767; }

    @Override public void setCanPlayerPickup(boolean canPlayerPickup) { EntityStates.write(item(), O, s -> s.setItemPickupDelay(canPlayerPickup ? 0 : 32767), "Item#setCanPlayerPickup"); }

    @Override public boolean willAge() { return !isUnlimitedLifetime(); }

    @Override public void setWillAge(boolean willAge) { EntityStates.write(item(), O, s -> s.setItemAge(willAge ? 0 : -32768), "Item#setWillAge"); }

    @Override public int getHealth() { return EntityStates.read(item(), O, org.domi.furnace.api.entity.ObjectState::itemHealth, 5, "Item#getHealth"); }

    @Override public void setHealth(int health) { EntityStates.write(item(), O, s -> s.setItemHealth(health), "Item#setHealth"); }
}

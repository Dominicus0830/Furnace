package net.minecraft.world.entity.item;

import net.minecraft.world.entity.Entity;
import org.bukkit.craftbukkit.entity.CraftEntity;

/**
 * 떨어진 아이템 엔티티(Mojang 이름 shim, NMS shim 5번 묶음). {@code CraftItem#getHandle()} 이 이것을 준다 — 플러그인이 {@code instanceof ItemEntity} 로
 * 종류를 가리고 {@link Entity} 의 자리 읽기·{@code moveTo} 를 쓴다.
 */
class ItemEntity {

    /**
     * 바닐라 {@code getItem}: 월드 밖이면 엔티티 데이터 칸의 스택, 월드에 있고 부른 스레드가 주인이면 살아 있는 스택(고치면 엔티티가 바뀐다 — Bukkit {@code Item#getItemStack} 과 같은
     * 길), 다른 스레드면 핸들을 만든 순간의 복사본. 아이템 정보가 없으면 빈 스택.
     */
    public net.minecraft.world.item.ItemStack getItem() {
        if (furnaceNotInWorld()) return (net.minecraft.world.item.ItemStack) getEntityData().get(org.domi.furnace.compat.nms.NmsEntityData.accessor(ItemEntity.class, "DATA_ITEM"));
        var handle = getBukkitEntity().furnaceHandle();
        if (org.domi.furnace.compat.paper.EntityStates.live(handle)) return org.bukkit.craftbukkit.entity.CraftItem.furnaceLiveStack(handle);
        var stack = handle.droppedItem();
        return stack == null || stack.isEmpty() ? net.minecraft.world.item.ItemStack.EMPTY : net.minecraft.world.item.ItemStack.fromFurnace(stack, stack.amount());
    }

    /**
     * Paper restoreFrom: 저장 데이터를 옮기면 던진 사람 UUID("Thrower")가 따라온다. Paper 가 더 옮기는 {@code cachedThrower} 는 여기서 늘 그 UUID 로 찾는 값이라 따로 없다.
     */
    @Override
    public void restoreFrom(Entity original) { super.restoreFrom(original); }
}

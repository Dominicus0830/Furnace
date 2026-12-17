package com.destroystokyo.paper.loottable;

import java.util.UUID;
import org.bukkit.entity.Player;
import org.bukkit.loot.Lootable;

/** Paper 1.21.1 LootableInventory: 전리품 표로 채우고, 설정이 켜져 있으면 시간이 지나 다시 채우는 인벤토리(구조물 상자 등). */
public interface LootableInventory extends Lootable {

    /** 이 용기가 다시 채워지는가(lootables.auto-replenish). */
    boolean isRefillEnabled();

    /** 한 번이라도 채웠는가. */
    boolean hasBeenFilled();

    default boolean hasPlayerLooted(final Player player) { return this.hasPlayerLooted(player.getUniqueId()); }

    /** 그 플레이어가 지금 털 수 있는가(다시 털기 제한). */
    boolean canPlayerLoot(UUID player);

    boolean hasPlayerLooted(UUID player);

    default Long getLastLooted(final Player player) { return this.getLastLooted(player.getUniqueId()); }

    /** 그 플레이어가 마지막으로 턴 때(밀리초, 없으면 null). */
    Long getLastLooted(UUID player);

    default boolean setHasPlayerLooted(final Player player, final boolean looted) { return this.setHasPlayerLooted(player.getUniqueId(), looted); }

    /** 털어 간 기록을 바꾸고 이전 상태를 돌려준다. */
    boolean setHasPlayerLooted(UUID player, boolean looted);

    /** 다시 채우기가 예약돼 있는가. */
    boolean hasPendingRefill();

    /** 마지막으로 채운 때(밀리초, 없으면 -1). */
    long getLastFilled();

    /** 다음에 다시 채울 수 있는 때(밀리초, 없으면 -1). */
    long getNextRefill();

    /** 다음 채우기 때를 바꾸고 이전 값을 돌려준다(-1 보다 작으면 -1). */
    long setNextRefill(long refillAt);
}

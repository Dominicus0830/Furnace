package com.destroystokyo.paper.loottable;

import java.util.UUID;
import org.domi.furnace.compat.paper.CompatLoot;

/** Paper PaperLootableInventory: LootableInventory 몸통. 기록은 {@link #furnaceLootData()}(Paper getLootableData), 설정은 서버 lootables.*. */
public interface PaperLootableInventory extends LootableInventory, org.bukkit.loot.Lootable {

    PaperLootableInventoryData getLootableData();

    LootableInventory getAPILootableInventory();

    net.minecraft.world.level.Level getNMSWorld();

    default org.bukkit.World getBukkitWorld() { return this.getNMSWorld().getWorld(); }

    /** 이 용기의 다시 채우기 기록(서버 값). */
    CompatLoot.Data furnaceLootData();

    @Override
    default boolean isRefillEnabled() { return CompatLoot.rules().autoReplenish(); }

    @Override
    default boolean hasBeenFilled() { return this.getLastFilled() != -1; }

    @Override
    default boolean hasPlayerLooted(final UUID player) { return this.furnaceLootData().lastLooted(player) != null; }

    @Override
    default boolean canPlayerLoot(final UUID player) { return CompatLoot.rules().canPlayerLoot(this.furnaceLootData().lastLooted(player)); }

    @Override
    default Long getLastLooted(final UUID player) { return this.furnaceLootData().lastLooted(player); }

    @Override
    default boolean setHasPlayerLooted(final UUID player, final boolean looted) {
        final boolean hasLooted = this.hasPlayerLooted(player);
        if (hasLooted != looted) this.furnaceLootData().setLooted(player, looted);
        return hasLooted;
    }

    @Override
    default boolean hasPendingRefill() {
        var d = this.furnaceLootData();
        final long nextRefill = d.nextRefill();
        return nextRefill != -1 && nextRefill > d.lastFill();
    }

    @Override
    default long getLastFilled() { return this.furnaceLootData().lastFill(); }

    @Override
    default long getNextRefill() { return this.furnaceLootData().nextRefill(); }

    @Override
    default long setNextRefill(long refillAt) {
        if (refillAt < -1) refillAt = -1;
        return this.furnaceLootData().setNextRefill(refillAt);
    }
}

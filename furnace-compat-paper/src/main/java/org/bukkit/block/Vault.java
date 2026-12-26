// 생성됨: tools/compat/gen-bukkit-block-state-classes.py — 손으로 고치려면 이 줄을 지운다.
package org.bukkit.block;

/** Paper 1.21.1 Vault 의 형(종류 가르기용). 메서드는 아직 없다. */
public interface Vault extends TileState {

    double getActivationRange();

    void setActivationRange(double activationRange);

    double getDeactivationRange();

    void setDeactivationRange(double deactivationRange);

    org.bukkit.inventory.ItemStack getKeyItem();

    void setKeyItem(org.bukkit.inventory.ItemStack key);

    org.bukkit.loot.LootTable getLootTable();

    void setLootTable(org.bukkit.loot.LootTable lootTable);

    org.bukkit.loot.LootTable getDisplayedLootTable();

    void setDisplayedLootTable(org.bukkit.loot.LootTable lootTable);

    long getNextStateUpdateTime();

    void setNextStateUpdateTime(long nextStateUpdateTime);

    java.util.Collection<java.util.UUID> getRewardedPlayers();

    boolean addRewardedPlayer(java.util.UUID playerUUID);

    boolean removeRewardedPlayer(java.util.UUID playerUUID);

    boolean hasRewardedPlayer(java.util.UUID playerUUID);

    java.util.Set<java.util.UUID> getConnectedPlayers();

    boolean hasConnectedPlayer(java.util.UUID playerUUID);

    org.bukkit.inventory.ItemStack getDisplayedItem();

    void setDisplayedItem(org.bukkit.inventory.ItemStack displayedItem);
}

package org.bukkit.craftbukkit.block;

import com.google.common.base.Preconditions;
import com.google.common.collect.ImmutableSet;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.loot.LootTable;
import org.domi.furnace.api.nbt.NbtCompound;
import org.domi.furnace.api.nbt.NbtList;
import org.domi.furnace.compat.paper.CompatItems;
import org.domi.furnace.compat.paper.ItemNbtCodec;

/**
 * 블록 엔티티 vault 의 블록 상태(Paper CraftVault 이름). 블록 엔티티 NBT 사본의 config·server_data·shared_data 를 바닐라 코덱의 기본값대로 읽고 쓴다.
 */
public class CraftVault extends org.bukkit.craftbukkit.block.CraftBlockEntityState implements org.bukkit.block.Vault {

    private static final String DEFAULT_LOOT_TABLE = "minecraft:chests/trial_chambers/reward";
    private static final int MAX_REWARDED = 128;

    public CraftVault(String dimension, org.domi.furnace.api.world.BlockPos pos, org.bukkit.block.data.BlockData data) { super(dimension, pos, data); }

    /** 읽기용: 없으면 빈 묶음(사본은 건드리지 않는다). */
    private NbtCompound part(String key) { return snapshotNbt().get(key) instanceof NbtCompound c ? c : new NbtCompound(); }

    private NbtCompound editPart(String key) {
        NbtCompound c = part(key);
        snapshotNbt().putCompound(key, c);
        return c;
    }

    @Override
    public double getActivationRange() { return part("config").get("activation_range") instanceof Number n ? n.doubleValue() : 4.0; }

    @Override
    public void setActivationRange(double range) {
        Preconditions.checkArgument(Double.isFinite(range), "activation range must not be NaN or infinite");
        Preconditions.checkArgument(range <= getDeactivationRange(), "New activation range (%s) must be less or equal to deactivation range (%s)",
                Double.valueOf(range), Double.valueOf(getDeactivationRange()));
        editPart("config").putDouble("activation_range", range);
    }

    @Override
    public double getDeactivationRange() { return part("config").get("deactivation_range") instanceof Number n ? n.doubleValue() : 4.5; }

    @Override
    public void setDeactivationRange(double range) {
        Preconditions.checkArgument(Double.isFinite(range), "deactivation range must not be NaN or infinite");
        Preconditions.checkArgument(range >= getActivationRange(), "New deactivation range (%s) must be more or equal to activation range (%s)",
                Double.valueOf(range), Double.valueOf(getActivationRange()));
        editPart("config").putDouble("deactivation_range", range);
    }

    @Override
    public ItemStack getKeyItem() {
        NbtCompound c = part("config");
        if (c.get("key_item") instanceof NbtCompound item) return CompatItems.copyOf(ItemNbtCodec.fromNbt(item));
        return c.contains("key_item") ? new ItemStack(org.bukkit.Material.AIR) : new ItemStack(org.bukkit.Material.TRIAL_KEY);
    }

    @Override
    public void setKeyItem(ItemStack key) {
        Preconditions.checkArgument(key != null, "key must not be null");
        editPart("config").putCompound("key_item", ItemNbtCodec.toNbt(CompatItems.toFurnace(key)));
    }

    private static LootTable table(Object id) {
        NamespacedKey key = id instanceof String s ? NamespacedKey.fromString(s) : null;
        return key == null ? null : Bukkit.getLootTable(key);
    }

    @Override
    public LootTable getLootTable() {
        Object id = part("config").get("loot_table");
        return table(id == null ? DEFAULT_LOOT_TABLE : id);
    }

    @Override
    public void setLootTable(LootTable lootTable) {
        Preconditions.checkArgument(lootTable != null, "lootTable must not be null");
        editPart("config").putString("loot_table", lootTable.getKey().toString());
    }

    @Override
    public LootTable getDisplayedLootTable() { return table(part("config").get("override_loot_table_to_display")); }

    @Override
    public void setDisplayedLootTable(LootTable lootTable) {
        NbtCompound c = editPart("config");
        if (lootTable == null) c.remove("override_loot_table_to_display");
        else c.putString("override_loot_table_to_display", lootTable.getKey().toString());
    }

    @Override
    public long getNextStateUpdateTime() { return part("server_data").get("state_updating_resumes_at") instanceof Number n ? n.longValue() : 0L; }

    @Override
    public void setNextStateUpdateTime(long time) { editPart("server_data").putLong("state_updating_resumes_at", time); }

    private Set<UUID> ids(String part, String key) {
        Set<UUID> out = new LinkedHashSet<>();
        NbtList l = part(part).getList(key);
        for (int i = 0; i < l.size(); i++) {
            int[] a = l.getIntArray(i);
            if (a.length == 4) out.add(new UUID((long) a[0] << 32 | a[1] & 0xFFFFFFFFL, (long) a[2] << 32 | a[3] & 0xFFFFFFFFL));
        }
        return out;
    }

    private void putRewarded(Set<UUID> set) {
        NbtList l = new NbtList();
        for (UUID u : set) {
            long m = u.getMostSignificantBits(), lo = u.getLeastSignificantBits();
            l.add(new int[]{(int) (m >> 32), (int) m, (int) (lo >> 32), (int) lo});
        }
        editPart("server_data").putList("rewarded_players", l);
    }

    @Override
    public Collection<UUID> getRewardedPlayers() { return ImmutableSet.copyOf(ids("server_data", "rewarded_players")); }

    /** 바닐라 addToRewardedPlayers: 128명을 넘으면 가장 오래된 한 명을 뺀다. */
    @Override
    public boolean addRewardedPlayer(UUID playerUUID) {
        Preconditions.checkArgument(playerUUID != null, "playerUUID must not be null");
        Set<UUID> s = ids("server_data", "rewarded_players");
        boolean added = s.add(playerUUID);
        if (s.size() > MAX_REWARDED) s.remove(s.iterator().next());
        putRewarded(s);
        return added;
    }

    @Override
    public boolean removeRewardedPlayer(UUID playerUUID) {
        Preconditions.checkArgument(playerUUID != null, "playerUUID must not be null");
        Set<UUID> s = ids("server_data", "rewarded_players");
        if (!s.remove(playerUUID)) return false;
        putRewarded(s);
        return true;
    }

    @Override
    public boolean hasRewardedPlayer(UUID playerUUID) { return ids("server_data", "rewarded_players").contains(playerUUID); }

    @Override
    public Set<UUID> getConnectedPlayers() { return ImmutableSet.copyOf(ids("shared_data", "connected_players")); }

    @Override
    public boolean hasConnectedPlayer(UUID playerUUID) { return ids("shared_data", "connected_players").contains(playerUUID); }

    @Override
    public ItemStack getDisplayedItem() {
        return part("shared_data").get("display_item") instanceof NbtCompound item ? CompatItems.copyOf(ItemNbtCodec.fromNbt(item)) : new ItemStack(org.bukkit.Material.AIR);
    }

    @Override
    public void setDisplayedItem(ItemStack displayedItem) {
        Preconditions.checkArgument(displayedItem != null, "displayedItem must not be null");
        NbtCompound c = editPart("shared_data");
        if (displayedItem.isEmpty()) c.remove("display_item");
        else c.putCompound("display_item", ItemNbtCodec.toNbt(CompatItems.toFurnace(displayedItem)));
    }
}

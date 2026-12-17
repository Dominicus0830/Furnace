package org.domi.furnace.compat.paper;

/** Paper CraftLootTable.bukkitToMinecraft/minecraftToBukkit 와 같은 키 변환(null 은 null). */
public final class CompatLoot {

    private CompatLoot() {}

    public static org.bukkit.loot.LootTable table(String key) {
        if (key == null) return null;
        return org.bukkit.Bukkit.getLootTable(org.bukkit.NamespacedKey.fromString(key));
    }

    public static String key(org.bukkit.loot.LootTable table) {
        return table == null ? null : table.getKey().toString();
    }

    /** 블록 상태(Paper CraftLootable): 사본 NBT 의 LootTable. */
    public static org.bukkit.loot.LootTable blockTable(org.bukkit.craftbukkit.block.CraftBlockEntityState s) {
        return s.furnaceSnapshotNbt().get("LootTable") instanceof String k ? table(k) : null;
    }

    /** 사본 NBT 에 표와 씨앗을 쓴다(null·0 이면 그 칸을 지운다). */
    public static void setBlockTable(org.bukkit.craftbukkit.block.CraftBlockEntityState s, org.bukkit.loot.LootTable table, long seed) {
        var nbt = s.furnaceSnapshotNbt();
        if (table == null) nbt.remove("LootTable");
        else nbt.putString("LootTable", table.getKey().toString());
        if (seed == 0L) nbt.remove("LootTableSeed");
        else nbt.putLong("LootTableSeed", seed);
    }

    public static long blockSeed(org.bukkit.craftbukkit.block.CraftBlockEntityState s) {
        return s.furnaceSnapshotNbt().get("LootTableSeed") instanceof Number n ? n.longValue() : 0L;
    }
}

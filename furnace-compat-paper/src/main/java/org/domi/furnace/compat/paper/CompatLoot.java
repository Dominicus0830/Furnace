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

    // ------------------------------------------------------------------ 다시 채우기 기록(Paper PaperLootableInventoryData)

    /** Paper lootableDataForAPI 자리: 용기 하나의 다시 채우기 기록. */
    public interface Data {
        long lastFill();

        long nextRefill();

        /** 바꾸고 이전 값을 돌려준다. */
        long setNextRefill(long at);

        /** 털어 간 때(밀리초, 없으면 null). */
        Long lastLooted(java.util.UUID player);

        /** Paper setPlayerLootedState: 넣으면 지금 시각, 빼면 지운다. */
        void setLooted(java.util.UUID player, boolean looted);
    }

    /** 서버 lootables.* 설정(서버가 없으면 Paper 기본값). */
    public static org.domi.furnace.api.world.LootableRules rules() {
        var f = org.domi.furnace.api.Furnace.serverOrNull();
        return f == null ? org.domi.furnace.api.world.LootableRules.PAPER_DEFAULT : f.lootableRules();
    }

    /** 상자 수레·상자 배: 살아 있는 엔티티 기록(VehicleState). */
    public static Data entityData(org.bukkit.craftbukkit.entity.CraftEntity e) {
        final Class<org.domi.furnace.api.entity.VehicleState> vs = org.domi.furnace.api.entity.VehicleState.class;
        return new Data() {
            public long lastFill() { return EntityStates.read(e.furnaceHandle(), vs, org.domi.furnace.api.entity.VehicleState::lootLastFill, -1L, "LootableInventory#getLastFilled"); }

            public long nextRefill() { return EntityStates.read(e.furnaceHandle(), vs, org.domi.furnace.api.entity.VehicleState::lootNextRefill, -1L, "LootableInventory#getNextRefill"); }

            public long setNextRefill(long at) {   // 이전 값이 필요하다 — 소유 스레드에서(읽기와 같은 규칙)
                return EntityStates.change(e.furnaceHandle(), vs, s -> s.setLootNextRefill(at), -1L, "LootableInventory#setNextRefill");
            }

            public Long lastLooted(java.util.UUID p) { return EntityStates.read(e.furnaceHandle(), vs, s -> s.lootLastLooted(p), null, "LootableInventory#getLastLooted"); }

            public void setLooted(java.util.UUID p, boolean looted) { EntityStates.write(e.furnaceHandle(), vs, s -> s.setLootLooted(p, looted), "LootableInventory#setHasPlayerLooted"); }
        };
    }

    private static final String ROOT = "Paper.LootableData";

    /** 블록 상태: 사본 NBT 의 Paper.LootableData(서버 저장 꼴과 같다 — update() 가 블록에 쓰면 서버가 읽는다). */
    public static Data blockData(org.bukkit.craftbukkit.block.CraftBlockEntityState s) {
        final org.domi.furnace.api.nbt.NbtCompound nbt = s.furnaceSnapshotNbt();
        return new Data() {
            private org.domi.furnace.api.nbt.NbtCompound root() { return nbt.get(ROOT) instanceof org.domi.furnace.api.nbt.NbtCompound c ? c : null; }

            private org.domi.furnace.api.nbt.NbtCompound rootForWrite() {
                var c = root();
                if (c == null) {
                    c = new org.domi.furnace.api.nbt.NbtCompound();
                    nbt.putCompound(ROOT, c);
                }
                return c;
            }

            /** Paper saveNbt: 기본값 칸·빈 루트는 쓰지 않는다. */
            private void tidy() {
                var c = root();
                if (c != null && c.isEmpty()) nbt.remove(ROOT);
            }

            public long lastFill() { var c = root(); return c != null && c.contains("lastFill") ? c.getLong("lastFill") : -1L; }

            public long nextRefill() { var c = root(); return c != null && c.contains("nextRefill") ? c.getLong("nextRefill") : -1L; }

            public long setNextRefill(long at) {
                long prev = nextRefill();
                if (at == -1) {
                    var c = root();
                    if (c != null) c.remove("nextRefill");
                } else {
                    rootForWrite().putLong("nextRefill", at);
                }
                tidy();
                return prev;
            }

            public Long lastLooted(java.util.UUID p) {
                var c = root();
                if (c == null || !(c.get("lootedPlayers") instanceof org.domi.furnace.api.nbt.NbtList list)) return null;
                for (Object o : list.values()) {
                    if (o instanceof org.domi.furnace.api.nbt.NbtCompound e && p.equals(uuid(e.getIntArray("UUID")))) return e.getLong("Time");
                }
                return null;
            }

            public void setLooted(java.util.UUID p, boolean looted) {
                var c = looted ? rootForWrite() : root();
                if (c == null) return;
                var list = c.get("lootedPlayers") instanceof org.domi.furnace.api.nbt.NbtList l ? l : null;
                if (list != null) {
                    for (int i = list.size() - 1; i >= 0; i--) {
                        if (list.get(i) instanceof org.domi.furnace.api.nbt.NbtCompound e && p.equals(uuid(e.getIntArray("UUID")))) list.remove(i);
                    }
                }
                if (looted) {
                    if (list == null) {
                        list = new org.domi.furnace.api.nbt.NbtList();
                        c.putList("lootedPlayers", list);
                    }
                    long m = p.getMostSignificantBits(), l = p.getLeastSignificantBits();
                    list.add(new org.domi.furnace.api.nbt.NbtCompound().putIntArray("UUID", new int[]{(int) (m >> 32), (int) m, (int) (l >> 32), (int) l})
                            .putLong("Time", System.currentTimeMillis()));
                } else if (list != null && list.isEmpty()) {
                    c.remove("lootedPlayers");
                }
                tidy();
            }
        };
    }

    private static java.util.UUID uuid(int[] a) {
        if (a.length != 4) return null;
        return new java.util.UUID((long) a[0] << 32 | a[1] & 0xFFFFFFFFL, (long) a[2] << 32 | a[3] & 0xFFFFFFFFL);
    }
}

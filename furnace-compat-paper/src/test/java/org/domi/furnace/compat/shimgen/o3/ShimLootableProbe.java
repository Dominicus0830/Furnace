package org.domi.furnace.compat.shimgen.o3;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.test.FurnaceTestServer;

/** 전리품 용기 다시 채우기 기록(lootableData, 2026-12-22): 껍데기의 Paper 몸통이 서버 상자에 묶여 도는가. {@link LootableShellTest} 가 전체 껍데기 로더에서 부른다. */
public final class ShimLootableProbe {
    private ShimLootableProbe() {}

    static void check(List<String> out, String what, Object expected, Object actual) {
        if (!Objects.equals(expected, actual)) out.add(what + ": expected <" + expected + "> but was <" + actual + ">");
    }

    /** Paper 의 패키지 전용 메서드는 이름·인자 수로 찾아 부른다. */
    static Object call(Object self, String name, Object... args) throws Exception {
        for (Class<?> c = self.getClass(); c != null; c = c.getSuperclass()) {
            for (java.lang.reflect.Method m : c.getDeclaredMethods()) {
                if (!m.getName().equals(name) || m.getParameterCount() != args.length || m.isSynthetic() || m.isBridge()) continue;
                m.setAccessible(true);
                try {
                    return m.invoke(self, args);
                } catch (java.lang.reflect.InvocationTargetException e) {
                    throw e.getCause() instanceof Exception x ? x : new RuntimeException(e.getCause());
                }
            }
        }
        throw new NoSuchMethodException(self.getClass().getName() + "#" + name + "/" + args.length);
    }

    public static List<String> run() throws Exception {
        FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        List<String> out = new ArrayList<>();
        try {
            Bukkit.setServer(CraftServer.INSTANCE);
            World w = Bukkit.getWorlds().get(0);
            server.loadChunk(0, 0);
            server.onRegion(new org.domi.furnace.api.world.BlockPos(3, 120, 3), () -> {
                try {
                    inRegion(out, w);
                } catch (Exception e) {
                    out.add("threw " + e);
                }
                return null;
            });
            server.tick(1);
        } finally {
            server.close();
        }
        return out;
    }

    static void inRegion(List<String> out, World w) throws Exception {
        w.getBlockAt(3, 120, 3).setType(Material.CHEST);
        ServerLevel level = ((CraftWorld) w).getHandle();
        var chest = level.getBlockEntity(new BlockPos(3, 120, 3));
        // 1.20.1 Paper 는 lootableData 가 필드다(메서드 없음) — 필드 리다이렉트가 주는 보기를 바로 받고, Paper 몸통(trySaveLootTable)이 같은 값을 쓰는지 본다
        Object data = org.domi.furnace.compat.nms.gen.FieldRedirects.get$RandomizableContainerBlockEntity$lootableData((net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity) chest);
        check(out, "same view each time", true, data == org.domi.furnace.compat.nms.gen.FieldRedirects.get$RandomizableContainerBlockEntity$lootableData((net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity) chest));
        check(out, "nextRefill start", -1L, call(data, "getNextRefill"));
        check(out, "setNextRefill returns previous", -1L, call(data, "setNextRefill", 12345L));
        check(out, "nextRefill set", 12345L, call(data, "getNextRefill"));
        UUID id = UUID.randomUUID();
        check(out, "not looted", false, call(data, "hasPlayerLooted", id));
        call(data, "setPlayerLootedState", id, true);
        check(out, "looted", true, call(data, "hasPlayerLooted", id));
        check(out, "last looted set", true, call(data, "getLastLooted", id) != null);
        CompoundTag saved = new CompoundTag();
        call(data, "saveNbt", saved);
        check(out, "saved nextRefill", 12345L, saved.getCompound("Paper.LootableData").getLong("nextRefill"));
        check(out, "saved looted list", 1, saved.getCompound("Paper.LootableData").getList("lootedPlayers", 10).size());
        CompoundTag byBody = new CompoundTag();
        call(chest, "trySaveLootTable", byBody);
        check(out, "paper body saves the same record", 12345L, byBody.getCompound("Paper.LootableData").getLong("nextRefill"));
        // loadNbt 는 있는 칸만 덮어쓴다
        CompoundTag in = new CompoundTag();
        CompoundTag root = new CompoundTag();
        root.putInt("numRefills", 4);
        in.put("Paper.LootableData", root);
        call(data, "loadNbt", in);
        CompoundTag after = new CompoundTag();
        call(data, "saveNbt", after);
        check(out, "load overwrote numRefills", 4, after.getCompound("Paper.LootableData").getInt("numRefills"));
        check(out, "load kept nextRefill", 12345L, call(data, "getNextRefill"));
        // 상자 수레(엔티티): 같은 보기가 서버 수레의 기록에 묶인다
        var cart = w.spawnEntity(new org.bukkit.Location(w, 5.5, 120, 5.5), org.bukkit.entity.EntityType.MINECART_CHEST);
        Object cartData = call(((org.bukkit.craftbukkit.entity.CraftEntity) cart).getHandle(), "getLootableData");
        check(out, "cart view same", true, cartData == call(((org.bukkit.craftbukkit.entity.CraftEntity) cart).getHandle(), "getLootableData"));
        check(out, "cart nextRefill start", -1L, call(cartData, "getNextRefill"));
        call(cartData, "setNextRefill", 777L);
        check(out, "cart nextRefill set", 777L, call(cartData, "getNextRefill"));
        CompoundTag cartSaved = new CompoundTag();
        call(cartData, "saveNbt", cartSaved);
        check(out, "cart saved nextRefill", 777L, cartSaved.getCompound("Paper.LootableData").getLong("nextRefill"));
    }
}

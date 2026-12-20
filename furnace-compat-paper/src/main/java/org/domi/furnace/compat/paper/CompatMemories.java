package org.domi.furnace.compat.paper;

import java.util.Optional;
import org.bukkit.Location;
import org.domi.furnace.api.entity.ai.brain.GlobalBlockPos;
import org.domi.furnace.api.entity.ai.brain.MemoryKey;
import org.domi.furnace.api.entity.ai.brain.MobBrain;

/** Paper CraftLivingEntity#getMemory·setMemory + CraftMemoryMapper: Bukkit 기억 이름표를 두뇌에 등록된 기억(이름·모양)으로 잇고 값을 바꾼다. */
public final class CompatMemories {

    private CompatMemories() {}

    /** 이 두뇌에 등록된 같은 이름의 기억(없으면 null — Paper 도 등록 안 된 기억은 읽기 null·쓰기 무시). */
    @SuppressWarnings({"unchecked", "rawtypes"})
    static MemoryKey<Object> apiKey(MobBrain brain, org.bukkit.entity.memory.MemoryKey<?> key) {
        String full = key.getKey().toString();
        for (var info : brain.memories()) {
            if (info.key().equals(full)) return (MemoryKey) MemoryKey.parse(full, (org.domi.furnace.api.entity.ai.brain.MemoryValueType) info.type());
        }
        return null;
    }

    /** CraftMemoryMapper.fromNms: 위치는 Location(정수 칸 좌표, 월드가 없으면 null), 숫자·UUID·불리언은 그대로, 그 밖은 UnsupportedOperationException. */
    static Object fromApi(Object value) {
        if (value instanceof GlobalBlockPos g) {
            var w = Compat.world(g.dimension());
            return w == null ? null : new Location(w, g.pos().x(), g.pos().y(), g.pos().z());
        }
        if (value instanceof Long || value instanceof java.util.UUID || value instanceof Boolean || value instanceof Integer) return value;
        throw new UnsupportedOperationException("Do not know how to map " + value);
    }

    /** CraftMemoryMapper.toNms. */
    static Object toApi(Object value) {
        if (value == null) return null;
        if (value instanceof Location l) {
            if (l.getWorld() == null) throw new NullPointerException("location world");
            return GlobalBlockPos.of(((org.bukkit.craftbukkit.CraftWorld) l.getWorld()).furnaceHandle().dimension(), l.getBlockX(), l.getBlockY(), l.getBlockZ());
        }
        if (value instanceof Long || value instanceof java.util.UUID || value instanceof Boolean || value instanceof Integer) return value;
        throw new UnsupportedOperationException("Do not know how to map " + value);
    }

    @SuppressWarnings("unchecked")
    public static <T> T get(org.domi.furnace.api.entity.Entity handle, org.bukkit.entity.memory.MemoryKey<T> key) {
        if (!(handle instanceof org.domi.furnace.api.entity.Mob mob)) return null;   // 몹이 아닌 생물의 두뇌는 비어 있다
        Optional<MobBrain> brain = mob.aiNow().flatMap(org.domi.furnace.api.entity.ai.MobAi::brain);
        if (brain.isEmpty()) return null;
        var k = apiKey(brain.get(), key);
        if (k == null) return null;
        return (T) brain.get().memory(k).map(CompatMemories::fromApi).orElse(null);
    }

    public static <T> void set(org.domi.furnace.api.entity.Entity handle, org.bukkit.entity.memory.MemoryKey<T> key, T value) {
        if (!(handle instanceof org.domi.furnace.api.entity.Mob mob)) return;
        var brain = mob.aiNow().flatMap(org.domi.furnace.api.entity.ai.MobAi::brain);
        if (brain.isEmpty()) return;
        var k = apiKey(brain.get(), key);
        if (k == null) return;
        brain.get().setMemory(k, toApi(value));
    }
}

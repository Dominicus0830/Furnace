package org.domi.furnace.compat.nms;

import java.util.Map;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import org.domi.furnace.api.internal.ChunkInternals.EntityEdit.OnSpawner;
import org.domi.furnace.api.nbt.NbtCompound;

/**
 * 스포너 블록 엔티티의 {@code getSpawner()} 보기({@link NmsLinkedSpawner})가 서 있는 곳(2026-12-20, 설계 docs/compat/base-spawner-bridge-2026-12-19.md 4단계).
 * 월드에 놓인 보기는 조작을 그 칸의 서버 스포너 블록 엔티티로 보낸다(주인 스레드 규칙은 블록 엔티티 저장과 같다). 아직 월드에 없는 보기는 서버 객체가 없어
 * 자기 내용(저장 꼴 NBT — 서버 스포너가 저장하는 키와 같다)을 바로 읽고 고친다 — 넣을 때 그 내용이 그대로 실려 따로 재생할 것이 없다.
 */
public final class NmsSpawnerBlockHost implements NmsLinkedSpawner.Host {

    /** 바닐라 {@code BaseSpawner} 필드 초기값(Paper 1.21.1) — 저장 키로. */
    private static final Map<String, Integer> DEFAULTS = Map.of(
            "Delay", 20, "MinSpawnDelay", 200, "MaxSpawnDelay", 800, "SpawnCount", 4, "MaxNearbyEntities", 6, "RequiredPlayerRange", 16, "SpawnRange", 4);
    private static final String[] KEYS = {"Delay", "MinSpawnDelay", "MaxSpawnDelay", "SpawnCount", "MaxNearbyEntities", "RequiredPlayerRange", "SpawnRange", "SpawnData", "SpawnPotentials"};

    private final SpawnerBlockEntity be;

    public NmsSpawnerBlockHost(SpawnerBlockEntity be) { this.be = be; }

    /** 이 호스트는 월드 밖이어도 자기 내용으로 돌므로 보기는 늘 "묶인" 쪽 길을 탄다. */
    @Override
    public boolean furnaceSpawnerDetached() { return false; }

    @Override
    public Object furnaceSpawnerEdit(String what, OnSpawner op) {
        var chunk = be.furnaceViewChunk();
        if (chunk != null) return chunk.furnaceBlockEntitySpawnerOp(be, what, op);
        return detached(what, op);
    }

    private Object detached(String what, OnSpawner op) {
        NbtCompound all = be.furnaceDetachedSave();
        switch (op.op()) {
            case "getInt" -> {
                return all.contains(op.key()) ? all.getInt(op.key()) : DEFAULTS.get(op.key());
            }
            case "setInt" -> {
                all.putShort(op.key(), (short) op.value());
                be.furnaceDetachedLoad(all);
                return null;
            }
            case "save" -> {
                var out = new NbtCompound();
                for (String k : KEYS) if (all.contains(k)) out.put(k, all.get(k));
                return out;
            }
            case "load" -> {
                for (String k : KEYS) all.remove(k);
                var from = op.tag();
                for (String k : KEYS) if (from.contains(k)) all.put(k, from.get(k));
                be.furnaceDetachedLoad(all);
                return null;
            }
            case "setNext" -> {
                all.putCompound("SpawnData", op.tag());
                be.furnaceDetachedLoad(all);
                return Boolean.TRUE;
            }
            case "setPotentials" -> {
                if (!(op.tag().get("SpawnPotentials") instanceof org.domi.furnace.api.nbt.NbtList l)) throw new IllegalArgumentException("SpawnPotentials list missing");
                all.putList("SpawnPotentials", l);
                be.furnaceDetachedLoad(all);
                return Boolean.TRUE;
            }
            case "setEntityId" -> {
                NbtCompound data = all.contains("SpawnData", org.domi.furnace.api.nbt.NbtType.COMPOUND) ? all.getCompound("SpawnData") : new NbtCompound();
                NbtCompound entity = data.contains("entity", org.domi.furnace.api.nbt.NbtType.COMPOUND) ? data.getCompound("entity") : new NbtCompound();
                entity.putString("id", op.text());
                data.putCompound("entity", entity);
                all.putCompound("SpawnData", data);
                be.furnaceDetachedLoad(all);
                return null;
            }
            default -> throw new UnsupportedNmsCall(what, "the spawner of a block entity that is not in a world cannot " + op.op());
        }
    }
}

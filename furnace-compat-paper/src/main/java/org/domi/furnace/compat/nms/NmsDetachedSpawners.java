package org.domi.furnace.compat.nms;

import java.util.List;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import org.domi.furnace.api.internal.ChunkInternals.EntityEdit.OnSpawner;
import org.domi.furnace.api.nbt.NbtCompound;

/**
 * 아직 월드에 없는 스포너 블록 엔티티의 {@code getSpawner()}(2026-12-20): 서버 스포너가 없으므로 블록 엔티티가 든 저장 꼴을 바로 읽고 고친다
 * (정수 칸·다음 스폰 데이터·후보 목록·save·load). 서버가 있어야 뜻이 있는 조작(근처 플레이어·틱·지연 다시 뽑기·종류 바꾸기·이벤트)은 UnsupportedNmsCall.
 * 저장 키는 서버 {@code BaseSpawner.save} 와 같다(지연이 short 를 넘으면 Paper.* int 키도 적는다).
 */
public final class NmsDetachedSpawners {
    private NmsDetachedSpawners() {}

    private static final List<String> KEYS = List.of("Delay", "MinSpawnDelay", "MaxSpawnDelay", "SpawnCount", "MaxNearbyEntities", "RequiredPlayerRange", "SpawnRange",
            "SpawnData", "SpawnPotentials", "Paper.Delay", "Paper.MinSpawnDelay", "Paper.MaxSpawnDelay");

    private static int intOf(NbtCompound tag, String key) {
        String paper = "Paper." + key;
        if ((key.equals("Delay") || key.equals("MinSpawnDelay") || key.equals("MaxSpawnDelay")) && tag.contains(paper)) return tag.getInt(paper);
        return tag.contains(key) ? tag.getInt(key) : NmsLinkedSpawner.defaultOf(key);
    }

    public static Object apply(SpawnerBlockEntity be, String what, OnSpawner op) {
        NbtCompound tag = be.furnaceDetachedSave();
        switch (op.op()) {
            case "getInt" -> { return intOf(tag, op.key()); }
            case "setInt" -> {
                String k = op.key();
                int v = op.value();
                switch (k) {
                    case "Delay" -> {
                        if (v > Short.MAX_VALUE) tag.putInt("Paper.Delay", v); else tag.remove("Paper.Delay");
                        tag.putShort("Delay", (short) Math.min(Short.MAX_VALUE, v));
                    }
                    case "MinSpawnDelay", "MaxSpawnDelay" -> {
                        int min = k.equals("MinSpawnDelay") ? v : intOf(tag, "MinSpawnDelay");
                        int max = k.equals("MaxSpawnDelay") ? v : intOf(tag, "MaxSpawnDelay");
                        if (min > Short.MAX_VALUE || max > Short.MAX_VALUE) {
                            tag.putInt("Paper.MinSpawnDelay", min);
                            tag.putInt("Paper.MaxSpawnDelay", max);
                        } else {
                            tag.remove("Paper.MinSpawnDelay");
                            tag.remove("Paper.MaxSpawnDelay");
                        }
                        tag.putShort("MinSpawnDelay", (short) Math.min(Short.MAX_VALUE, min));
                        tag.putShort("MaxSpawnDelay", (short) Math.min(Short.MAX_VALUE, max));
                    }
                    default -> tag.putShort(k, (short) v);
                }
                be.furnaceDetachedLoad(tag);
                return null;
            }
            case "save" -> {
                var out = new NbtCompound();
                for (String k : KEYS) if (tag.contains(k)) out.put(k, tag.get(k));
                return out.copy();
            }
            case "load" -> {
                for (String k : KEYS) if (op.tag().contains(k)) tag.put(k, op.tag().get(k));
                be.furnaceDetachedLoad(tag);
                return null;
            }
            case "setNext" -> {
                tag.put("SpawnData", op.tag().copy());
                be.furnaceDetachedLoad(tag);
                return null;
            }
            case "setPotentials" -> {
                tag.put("SpawnPotentials", op.tag().get("SpawnPotentials"));
                be.furnaceDetachedLoad(tag);
                return null;
            }
            default -> throw new UnsupportedNmsCall(what, "the spawner of a block entity that is not in a world cannot " + op.op());
        }
    }
}

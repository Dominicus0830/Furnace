package org.domi.furnace.compat.nms;

import it.unimi.dsi.fastutil.ints.AbstractInt2ObjectMap;
import it.unimi.dsi.fastutil.objects.AbstractObjectSet;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import it.unimi.dsi.fastutil.objects.ObjectSet;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.world.entity.Entity;

/**
 * 바닐라 {@code ChunkMap.entityMap}(엔티티 번호 → 추적 보기, 2026-12-18)의 서버 보기. 바닐라처럼 이 레벨에 들어와 있는 엔티티 가운데 추적되는 것
 * (추적 거리 0 인 표지 엔티티 빼고 — 바닐라 ChunkMap#addEntity)만 담는다. 값은 {@link ChunkMap.TrackedEntity}(번호로 같음을 본다).
 * 읽기 전용이다: 넣기·빼기는 서버가 엔티티를 레벨에 넣고 뺄 때 스스로 한다(바닐라도 ChunkMap 안에서만 바뀐다 — 플러그인이 넣으면 UnsupportedOperationException).
 * 찾기({@code get})는 {@code ServerLevel#getEntity(int)} 의 스레드 규칙, 크기·훑기는 Bukkit 월드 엔티티 목록 사본.
 */
public final class NmsTrackedEntities extends AbstractInt2ObjectMap<ChunkMap.TrackedEntity> {

    private final ChunkMap map;

    public NmsTrackedEntities(ChunkMap map) { this.map = map; }

    private static boolean tracked(org.bukkit.entity.Entity e) { return e.getType() != org.bukkit.entity.EntityType.MARKER; }

    @Override
    public ChunkMap.TrackedEntity get(int id) {
        Entity e = map.level.getEntity(id);
        if (e == null || !tracked(e.getBukkitEntity())) return defRetValue;
        return map.furnaceTracked(e);
    }

    /** 추적 보기를 만들지 않고 본다(보기의 serverEntity 는 처음 만들 때 엔티티를 읽는다 — 키만 볼 때는 엔티티 읽기 규칙을 타지 않게). */
    @Override
    public boolean containsKey(int id) {
        Entity e = map.level.getEntity(id);
        return e != null && tracked(e.getBukkitEntity());
    }

    private List<Entity> all() {
        List<Entity> out = new ArrayList<>();
        for (org.bukkit.entity.Entity e : map.level.getWorld().getEntities()) {
            if (tracked(e)) out.add(((org.bukkit.craftbukkit.entity.CraftEntity) e).getHandle());
        }
        return out;
    }

    @Override
    public int size() { return all().size(); }

    @Override
    public ObjectSet<Entry<ChunkMap.TrackedEntity>> int2ObjectEntrySet() {
        return new AbstractObjectSet<>() {
            @Override
            public ObjectIterator<Entry<ChunkMap.TrackedEntity>> iterator() {
                var it = all().iterator();
                return new ObjectIterator<>() {
                    @Override public boolean hasNext() { return it.hasNext(); }

                    @Override public Entry<ChunkMap.TrackedEntity> next() {
                        Entity e = it.next();
                        return new BasicEntry<>(e.getId(), null) {   // 값(추적 보기)은 물을 때 만든다 — 키만 훑으면 엔티티를 읽지 않는다
                            @Override
                            public ChunkMap.TrackedEntity getValue() {
                                if (value == null) value = map.furnaceTracked(e);
                                return value;
                            }
                        };
                    }
                };
            }

            @Override public int size() { return NmsTrackedEntities.this.size(); }
        };
    }
}

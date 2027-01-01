// EntityStore 구역 목록(자리 배열 + 위치 배열): 넣기·빼기·옮기기를 무작위로 거듭해도 찾는 순서가 "구역마다 넣은 순서" 그대로인가,
// 폭발용 찾기(collectBlast)가 거리 안 엔티티를 빠짐없이 같은 순서로 주는가.
package org.domi.furnace.server.entity;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.block.BlockPlacementTest;
import org.domi.furnace.server.item.ItemContext;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class EntityStoreSectionTest {
    @BeforeAll
    static void install() {
        ItemContext.install(new org.domi.furnace.server.data.TagRegistries(
                org.domi.furnace.server.net.registry.RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
    }

    @Test
    void orderSurvivesRandomEdits() {
        var level = new BlockPlacementTest.TestLevel();
        EntityStore store = new EntityStore();
        Map<Long, List<Entity>> model = new TreeMap<>();
        List<Entity> live = new ArrayList<>();
        Random r = new Random(11);
        String[] kinds = {"tnt", "tnt", "cow", "armor_stand"};
        for (int step = 0; step < 12_000; step++) {
            int op = r.nextInt(step < 6_000 ? 5 : 8);
            if (op < 2 || live.isEmpty()) {
                Entity e = Entities.create(level, "minecraft:" + kinds[r.nextInt(kinds.length)]);
                e.moveTo(r.nextDouble() * 40, 100 + r.nextDouble() * 40, r.nextDouble() * 40, 0, 0);
                store.add(e);
                live.add(e);
                model.computeIfAbsent(e.sectionKey(), k -> new ArrayList<>()).add(e);
            } else if (op < 4) {
                Entity e = live.get(r.nextInt(live.size()));
                long from = e.sectionKey();
                e.moveTo(e.x() + r.nextGaussian() * 3, e.y() + r.nextGaussian() * 3, e.z() + r.nextGaussian() * 3, 0, 0);
                store.moved(e);
                if (from != e.sectionKey()) {
                    model.get(from).remove(e);
                    model.computeIfAbsent(e.sectionKey(), k -> new ArrayList<>()).add(e);
                }
            } else {
                Entity e = live.remove(r.nextInt(live.size()));
                assertTrue(store.remove(e));
                model.get(e.sectionKey()).remove(e);
            }
            if (step % 40 == 0) check(store, model, r);
        }
    }

    /** 붐비는 구역(기둥 색인): 0 을 가로지르는 좁은 곳에 몰린 여러 크기의 엔티티 — 넣기·빼기·옮기기·크기 바꾸기를 섞어 상자 조회를 모델과 견준다. */
    @Test
    void crowdedSectionsKeepOrder() {
        var level = new BlockPlacementTest.TestLevel();
        EntityStore store = new EntityStore();
        Map<Long, List<Entity>> model = new TreeMap<>();
        List<Entity> live = new ArrayList<>();
        Random r = new Random(23);
        String[] kinds = {"experience_orb", "tnt", "cow", "armor_stand", "slime", "oak_boat", "minecart", "ghast"};
        for (int step = 0; step < 20_000; step++) {
            int op = r.nextInt(step < 6_000 ? 4 : step < 14_000 ? 10 : 16);
            if (op < 2 && live.size() < 1500 || live.isEmpty()) {
                Entity e = Entities.create(level, "minecraft:" + kinds[r.nextInt(kinds.length - (step < 9_000 ? 1 : 0))]);
                e.moveTo(r.nextDouble() * 24 - 12, r.nextDouble() * 20 - 10, r.nextDouble() * 24 - 12, 0, 0);
                store.add(e);
                live.add(e);
                model.computeIfAbsent(e.sectionKey(), k -> new ArrayList<>()).add(e);
            } else if (op < 7) {
                Entity e = live.get(r.nextInt(live.size()));
                if (e instanceof Slime s && r.nextBoolean()) {
                    s.setSize(1 + r.nextInt(4), false);
                    continue;
                }
                long from = e.sectionKey();
                double d = r.nextInt(4) == 0 ? 6 : 0.4;
                double nx = e.x() + r.nextGaussian() * d, nz = e.z() + r.nextGaussian() * d;
                if (r.nextInt(4) == 0) nx = Math.rint(nx);
                e.setPos(nx, e.y() + r.nextGaussian() * d, nz);
                store.moved(e);
                if (from != e.sectionKey()) {
                    model.get(from).remove(e);
                    model.computeIfAbsent(e.sectionKey(), k -> new ArrayList<>()).add(e);
                }
            } else {
                Entity e = live.remove(r.nextInt(live.size()));
                assertTrue(store.remove(e));
                model.get(e.sectionKey()).remove(e);
            }
            if (step % 4 != 0) continue;
            Entity c = live.isEmpty() ? null : live.get(r.nextInt(live.size()));
            if (c == null) continue;
            AABB box = r.nextBoolean() ? c.boundingBox() : c.boundingBox().inflate(r.nextInt(3) * 0.5, 0.5, r.nextInt(3) * 0.5);
            List<Entity> want = new ArrayList<>(), got = new ArrayList<>();
            for (int sx = Entity.floor(box.minX() - 2) >> 4; sx <= Entity.floor(box.maxX() + 2) >> 4; sx++)
                for (int sz : order(Entity.floor(box.minZ() - 2) >> 4, Entity.floor(box.maxZ() + 2) >> 4))
                    for (int sy : order(Entity.floor(box.minY() - 4) >> 4, Entity.floor(box.maxY()) >> 4))
                        for (Entity e : model.getOrDefault(Entity.sectionKey(sx, sy, sz), List.of())) if (e.boundingBox().intersects(box)) want.add(e);
            store.forEachInNoCopy(box, got::add);
            assertEquals(want, got, "단계 " + step);
            got.clear();
            store.forEachIn(box, got::add);
            assertEquals(want, got);
            for (Class<? extends Entity> cls : List.of(Mob.class, ExperienceOrb.class, LivingEntity.class)) {
                got.clear();
                store.forEachIn(box, cls, got::add);
                assertEquals(want.stream().filter(cls::isInstance).toList(), got);
            }
        }
    }

    private static void check(EntityStore store, Map<Long, List<Entity>> model, Random r) {
        double cx = r.nextDouble() * 40, cy = 100 + r.nextDouble() * 40, cz = r.nextDouble() * 40, reach = 1 + r.nextInt(12);
        AABB box = new AABB(cx - reach - 1, cy - reach - 1, cz - reach - 1, cx + reach + 1, cy + reach + 1, cz + reach + 1);
        List<Entity> all = new ArrayList<>(), tnt = new ArrayList<>(), near = new ArrayList<>();
        for (int sx = Entity.floor(box.minX() - 2) >> 4; sx <= Entity.floor(box.maxX() + 2) >> 4; sx++)
            for (int sz : order(Entity.floor(box.minZ() - 2) >> 4, Entity.floor(box.maxZ() + 2) >> 4))
                for (int sy : order(Entity.floor(box.minY() - 4) >> 4, Entity.floor(box.maxY()) >> 4))
                    for (Entity e : model.getOrDefault(Entity.sectionKey(sx, sy, sz), List.of())) {
                        if (!e.boundingBox().intersects(box)) continue;
                        all.add(e);
                        if (e instanceof PrimedTnt) tnt.add(e);
                        double dx = e.x() - cx, dy = e.y() - cy, dz = e.z() - cz;
                        if (Math.sqrt(dx * dx + dy * dy + dz * dz) / reach <= 1.0) near.add(e);
                    }
        List<Entity> got = new ArrayList<>();
        store.forEachIn(box, got::add);
        assertEquals(all, got);
        got.clear();
        store.forEachIn(box, PrimedTnt.class, got::add);
        assertEquals(tnt, got);
        got.clear();
        Entity[] rest = store.collectBlast(null, box, cx, cy, cz, reach, new Entity[2], got::add);
        for (int i = 0; rest[i] != null; i++) got.add(rest[i]);
        assertEquals(near, got);
        got.clear();
        store.beginPending();
        store.forEachPending(box, e -> {   // 열 색인: 순서만 없고 같은 엔티티를 한 번씩
            got.add(e);
            return e.id() % 3 == 0;
        });
        assertSameEntities(all, got);
        AABB far = new AABB(-300, -400, -300, 300, 700, 300);   // 열이 있는 것보다 많은 상자(있는 열을 도는 길)와 높이가 큰 상자
        got.clear();
        store.forEachPending(far, got::add);   // 앞에서 끝난 것만 빠진다. 여기서 모두 끝난다
        assertSameEntities(model.values().stream().flatMap(List::stream).filter(e -> e.id() % 3 != 0 || !all.contains(e)).toList(), got);
        got.clear();
        store.forEachPending(far, got::add);
        assertEquals(List.of(), got);
        store.beginPending();
        store.forEachPending(far, got::add);
        assertSameEntities(model.values().stream().flatMap(List::stream).toList(), got);
        int x0 = r.nextInt(6) - 2, z0 = r.nextInt(6) - 2, x1 = x0 + r.nextInt(3), z1 = z0 + r.nextInt(3);
        got.clear();
        store.forEachInColumns(x0, x1, z0, z1, got::add);
        assertSameEntities(model.values().stream().flatMap(List::stream)
                .filter(e -> e.chunkX() >= x0 && e.chunkX() <= x1 && e.chunkZ() >= z0 && e.chunkZ() <= z1).toList(), got);
    }

    private static void assertSameEntities(List<Entity> want, List<Entity> got) {
        assertEquals(want.stream().map(Entity::id).sorted().toList(), got.stream().map(Entity::id).sorted().toList());
    }

    /** 바닐라 LongSortedSet 순서: 음수는 비트를 자른 뒤라 뒤로 간다. */
    private static List<Integer> order(int lo, int hi) {
        List<Integer> out = new ArrayList<>();
        for (int i = lo; i <= hi; i++) if (i >= 0) out.add(i);
        for (int i = lo; i <= hi; i++) if (i < 0) out.add(i);
        return out;
    }
}

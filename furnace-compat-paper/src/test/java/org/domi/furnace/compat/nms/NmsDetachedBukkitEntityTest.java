package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.entity.CraftArmorStand;
import org.bukkit.craftbukkit.entity.CraftEntity;
import org.bukkit.craftbukkit.entity.CraftLivingEntity;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;
import org.domi.furnace.api.entity.ArmorStandState;
import org.domi.furnace.api.entity.EntityState;
import org.domi.furnace.api.entity.LivingEntityState;
import org.domi.furnace.api.entity.attribute.Attribute;
import org.domi.furnace.api.entity.attribute.AttributeInstance;
import org.domi.furnace.api.event.EventPriority;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.compat.paper.UnsupportedFeature;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/**
 * 월드 밖 NMS 엔티티의 Bukkit 엔티티(getBukkitEntity) — 설계 furnace/designs/detached-bukkit-entity-design-2026-11-27.md, 검토 필수 6개.
 * 월드 밖 쓰기는 기록해 두었다가 넣을 때 서버가 재생하고, 넣은 뒤에도 같은 CraftEntity 다.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class NmsDetachedBukkitEntityTest {

    FurnaceTestServer server;
    TestPlayer tp;
    ServerLevel level;
    CraftWorld world;
    BlockPos at;
    final List<Object> spawnSeen = new CopyOnWriteArrayList<>();
    volatile boolean cancelSpawns;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).multiWorld(true).plugin(CompatTestPlugin.class).start();
        Bukkit.setServer(CraftServer.INSTANCE);
        tp = server.join("Detached");
        server.tick(3);
        var loc = tp.player().location();
        at = new BlockPos((int) Math.floor(loc.x()) + 2, (int) Math.floor(loc.y()) + 1, (int) Math.floor(loc.z()) + 2);
        world = (CraftWorld) Compat.player(tp.player()).getWorld();
        level = world.getHandle();
        server.api().events().subscribe(server.plugin(CompatTestPlugin.class), org.domi.furnace.api.event.entity.CreatureSpawnEvent.class,
                EventPriority.NORMAL, false, e -> {
                    // 스폰 이벤트 처리기가 Bukkit 엔티티를 얻는 길: 플레이어 이벤트 브리지와 같은 Compat.entity
                    spawnSeen.add(Compat.entity(e.entity()));
                    if (cancelSpawns) e.setCancelled(true);
                });
    }

    @AfterAll
    void stop() { server.close(); }

    @BeforeEach
    void reset() {
        spawnSeen.clear();
        cancelSpawns = false;
    }

    <T> T on(java.util.function.Supplier<T> task) { return server.onRegion(at, task); }

    Entity create(String id, double dx, double dz) {
        Entity e = EntityType.byString(id).orElseThrow().create(level, EntitySpawnReason.COMMAND);
        e.absSnapTo(at.x() + dx, at.y(), at.z() + dz, 0, 0);
        return e;
    }

    org.domi.furnace.server.entity.Entity serverEntity(UUID id) {
        return on(() -> {
            var b = Bukkit.getEntity(id);
            return b == null ? null : org.domi.furnace.api.internal.Internals.get().entityNow(((CraftEntity) b).furnaceHandle(), org.domi.furnace.server.entity.Entity.class);
        });
    }

    // ------------------------------------------------------------------ 모양

    @Test
    void getBukkitEntityOfADetachedEntityHasTheKindOfCraftEntityAndIsNotValid() {
        Entity pig = create("minecraft:pig", 0.5, 20.5);
        CraftEntity b = pig.getBukkitEntity();
        assertInstanceOf(org.bukkit.craftbukkit.entity.CraftPig.class, b);
        assertSame(b, pig.getBukkitEntity(), "같은 엔티티는 같은 객체");
        assertSame(pig, b.getHandle(), "getHandle 은 그 NMS 엔티티 자신");
        assertFalse(b.isValid());
        assertEquals(org.bukkit.entity.EntityType.PIG, b.getType());
        Location l = b.getLocation();
        assertEquals(at.x() + 0.5, l.getX());
        assertEquals(at.z() + 20.5, l.getZ());
        assertEquals(world, l.getWorld());
        assertInstanceOf(CraftLivingEntity.class, create("minecraft:cow", 0, 0).getBukkitEntity());
        assertFalse(create("minecraft:item", 0, 0).getBukkitEntity() instanceof CraftLivingEntity);
        assertInstanceOf(CraftArmorStand.class, create("minecraft:armor_stand", 0, 0).getBukkitEntity());
        assertTrue(b.getEntityId() > 0, "번호는 만들 때 받는다");
    }

    @Test
    void theEntityIdIsTakenWhenCreatedAndKeptAfterAdding() {
        Entity first = create("minecraft:cow", 0.5, 40.5);
        Entity second = create("minecraft:cow", 0.5, 41.5);
        int a = first.getId();
        int b = second.getId();
        assertEquals(a, first.getBukkitEntity().getEntityId(), "NMS 와 Bukkit 이 같은 번호");
        assertEquals(a + 1, b, "만든 차례대로 번호를 받는다(바닐라 생성자)");
        assertEquals(a, first.getId(), "읽을 때마다 같다");
        assertTrue(on(() -> level.addFreshEntity(first, SpawnReason.CUSTOM)));
        assertEquals(a, first.getId(), "넣은 뒤에도 같은 번호");
        assertEquals(a, first.getBukkitEntity().getEntityId());
        assertEquals(a, serverEntity(first.getUUID()).id(), "서버 엔티티의 번호도 같다");
        on(() -> { first.getBukkitEntity().remove(); return null; });
    }

    /** 엔더 드래곤은 본체+파트 8 개를 연달아 잡는다(바닐라 생성자): 다음 엔티티는 N+9, 넣은 뒤에도 본체 번호는 그대로. */
    @Test
    void theEnderDragonTakesABlockOfNineIdsAndKeepsItsIdWhenAdded() {
        Entity dragon = create("minecraft:ender_dragon", 0.5, 42.5);
        int n = dragon.getId();
        Entity next = create("minecraft:cow", 0.5, 43.5);
        assertEquals(n + 9, next.getId(), "본체 + 파트 8 = 9 개를 잡은 다음 번호");
        assertTrue(on(() -> level.addFreshEntity(dragon, SpawnReason.CUSTOM)));
        assertEquals(n, dragon.getId(), "넣은 뒤에도 같은 번호");
        assertEquals(n, serverEntity(dragon.getUUID()).id());
        assertEquals(n + 10, create("minecraft:cow", 0.5, 44.5).getId(), "넣어도 번호 발급기는 더 쓰이지 않는다");
        on(() -> { dragon.getBukkitEntity().remove(); return null; });
    }

    /** Paper CraftEntity#teleport: EntityTeleportEvent 를 내고(바꾸거나 취소할 수 있다) moveTo·머리 각도를 맞춘다. 넣을 때 그 자리에서 나온다. */
    /** 월드 밖 엔티티의 영속 데이터: 읽고 쓰고, 넣은 뒤에도 같은 값. 콜백이 던지면 아무것도 바뀌지 않는다. */
    @Test
    void persistentDataOfADetachedEntityIsKeptWhenAdded() {
        Entity pig = create("minecraft:pig", 0.5, 10.5);
        CraftEntity b = pig.getBukkitEntity();
        var key = new org.bukkit.NamespacedKey("furnace", "detached_test");
        var other = new org.bukkit.NamespacedKey("furnace", "other");
        var pdc = b.getPersistentDataContainer();
        assertFalse(pdc.has(key, org.bukkit.persistence.PersistentDataType.STRING));
        pdc.set(key, org.bukkit.persistence.PersistentDataType.STRING, "hello");
        pdc.set(other, org.bukkit.persistence.PersistentDataType.INTEGER, 7);
        assertEquals("hello", pdc.get(key, org.bukkit.persistence.PersistentDataType.STRING));
        pdc.remove(other);
        assertFalse(pdc.has(other, org.bukkit.persistence.PersistentDataType.INTEGER));
        assertSame(pdc, b.getPersistentDataContainer(), "엔티티당 하나");
        // 월드 밖에서도 저장 NBT 에 BukkitValues 가 들어간다
        var tag = new net.minecraft.nbt.CompoundTag();
        assertTrue(pig.furnaceSave(tag));
        assertTrue(tag.getCompoundOrEmpty("BukkitValues").contains("furnace:detached_test"), tag.toString());
        assertTrue(on(() -> level.addFreshEntity(pig, SpawnReason.CUSTOM)));
        assertEquals("hello", on(() -> b.getPersistentDataContainer().get(key, org.bukkit.persistence.PersistentDataType.STRING)), "넣은 뒤에도 같은 값");
        on(() -> { b.remove(); return null; });
    }

    @Test
    void aThrowingPersistentDataEditLeavesTheDetachedEntityUnchanged() {
        Entity cow = create("minecraft:cow", 0.5, 11.5);
        var key = new org.bukkit.NamespacedKey("furnace", "atomic");
        var pdc = cow.getBukkitEntity().getPersistentDataContainer();
        pdc.set(key, org.bukkit.persistence.PersistentDataType.INTEGER, 1);
        var handle = cow.getBukkitEntity().furnaceHandle();
        assertThrows(IllegalStateException.class, () -> handle.editPersistentDataNow(c -> {
            c.set(key.toString(), org.domi.furnace.api.persistence.PersistentDataType.INTEGER, 2);
            throw new IllegalStateException("boom");
        }));
        assertEquals(1, pdc.get(key, org.bukkit.persistence.PersistentDataType.INTEGER), "던진 콜백은 반영되지 않는다");
        assertTrue(on(() -> level.addFreshEntity(cow, SpawnReason.CUSTOM)));
        assertEquals(1, on(() -> cow.getBukkitEntity().getPersistentDataContainer().get(key, org.bukkit.persistence.PersistentDataType.INTEGER)), "넣은 엔티티도 던지기 전 값");
        on(() -> { cow.getBukkitEntity().remove(); return null; });
    }

    /** Entity#save·saveWithoutId: 월드 밖에서도 서버가 넣은 뒤 저장하는 꼴(id·자리·UUID·이름). */
    @Test
    void saveOfADetachedEntityGivesTheServerNbt() {
        Entity pig = create("minecraft:pig", 0.5, 54.5);
        pig.getBukkitEntity().setCustomName("Saved");
        var tag = new net.minecraft.nbt.CompoundTag();
        assertTrue(pig.furnaceSave(tag));
        assertEquals("minecraft:pig", tag.getStringOr("id", ""));
        assertTrue(tag.contains("CustomName"), tag.toString());
        assertEquals(pig.getUUID(), NbtUuids.get(tag, "UUID"), "저장한 UUID 가 그 엔티티의 UUID");
        assertEquals(at.x() + 0.5, tag.getListOrEmpty("Pos").getDoubleOr(0, 0.0), 1e-9);
        assertEquals(at.z() + 54.5, tag.getListOrEmpty("Pos").getDoubleOr(2, 0.0), 1e-9);
        var without = pig.furnaceSaveWithoutId(new net.minecraft.nbt.CompoundTag());
        assertFalse(without.contains("id"), "saveWithoutId 에는 id 가 없다");
        assertTrue(without.contains("CustomName"));
        pig.discard();
        assertFalse(pig.furnaceSave(new net.minecraft.nbt.CompoundTag()), "지운 엔티티는 저장하지 않는다");
    }

    /** Paper: 월드 밖 엔티티도 원인 있는 지우기 직전에 EntityRemoveEvent(Bukkit remove = PLUGIN, 생성 중이면 없음, 원인 없는 discard 는 없음). */
    @Test
    void removingADetachedEntityFiresEntityRemoveEventLikePaper() {
        List<String> seen = new CopyOnWriteArrayList<>();
        List<Object> entities = new CopyOnWriteArrayList<>();
        var rl = new org.bukkit.plugin.RegisteredListener(new org.bukkit.event.Listener() {}, (l, e) -> {
            var ev = (org.bukkit.event.entity.EntityRemoveEvent) e;
            seen.add(ev.getCause().name());
            entities.add(ev.getEntity());
        }, org.bukkit.event.EventPriority.NORMAL, NmsBlockPlaceTest.fakePlugin(), false);
        org.bukkit.event.entity.EntityRemoveEvent.getHandlerList().register(rl);
        try {
            Entity a = create("minecraft:pig", 0.5, 56.5);
            CraftEntity ab = a.getBukkitEntity();
            ab.remove();
            assertEquals(List.of("PLUGIN"), seen, "Bukkit remove 는 원인 PLUGIN");
            assertSame(ab, entities.get(0), "이벤트의 엔티티가 그 Bukkit 엔티티");
            assertTrue(a.isRemoved());
            assertFalse(on(() -> level.addFreshEntity(a, SpawnReason.CUSTOM)), "지운 엔티티는 넣지 않는다");
            ab.remove();
            assertEquals(List.of("PLUGIN", "PLUGIN"), seen, "이미 지워진 엔티티도 원인이 있으면 다시 낸다(Paper setRemoved)");

            seen.clear();
            Entity b = create("minecraft:cow", 0.5, 57.5);
            b.discard();
            assertEquals(List.of(), seen, "원인 없는 discard 는 이벤트 없음");
            Entity c = create("minecraft:cow", 0.5, 58.5);
            c.discard(org.bukkit.event.entity.EntityRemoveEvent.Cause.DESPAWN);
            assertEquals(List.of("DESPAWN"), seen);
            assertTrue(c.isRemoved());

            seen.clear();
            Entity g = create("minecraft:cow", 0.5, 59.5);
            g.furnaceSetGenerationField(true);
            g.getBukkitEntity().remove();
            assertEquals(List.of(), seen, "월드 생성 중에는 원인이 없다(Paper CraftEntity#remove)");
            assertTrue(g.isRemoved());
        } finally {
            org.bukkit.event.entity.EntityRemoveEvent.getHandlerList().unregister(rl);
        }
    }

    /** Paper: 월드 밖 엔티티의 효과 변경도 부른 때 EntityPotionEffectEvent 를 낸다(취소·덮기). 넣을 때는 그 결정을 이벤트 없이 쓴다 — 한 번만 난다. */
    @Test
    void potionEffectEventsFireWhenCalledAndAreNotRefiredWhenAdded() {
        Entity cow = create("minecraft:cow", -6.5, 3.5);
        var b = (org.bukkit.craftbukkit.entity.CraftLivingEntity) cow.getBukkitEntity();
        List<String> seen = new CopyOnWriteArrayList<>();
        boolean[] cancelSlow = {true};
        var rl = new org.bukkit.plugin.RegisteredListener(new org.bukkit.event.Listener() {}, (l, e) -> {
            var ev = (org.bukkit.event.entity.EntityPotionEffectEvent) e;
            seen.add(ev.getAction() + ":" + ev.getCause() + ":" + ev.getModifiedType().getKey().getKey());
            if (cancelSlow[0] && ev.getModifiedType() == org.bukkit.potion.PotionEffectType.SLOWNESS) ev.setCancelled(true);
        }, org.bukkit.event.EventPriority.NORMAL, NmsBlockPlaceTest.fakePlugin(), false);
        org.bukkit.event.entity.EntityPotionEffectEvent.getHandlerList().register(rl);
        try (var main = org.domi.furnace.compat.thread.PrimaryThread.enter()) {   // Paper 주 스레드에서 도는 플러그인 코드처럼(동기 이벤트를 부른다)
            assertTrue(b.addPotionEffect(new org.bukkit.potion.PotionEffect(org.bukkit.potion.PotionEffectType.SPEED, 200, 1)));
            assertTrue(b.addPotionEffect(new org.bukkit.potion.PotionEffect(org.bukkit.potion.PotionEffectType.SLOWNESS, 200, 0)), "Paper addPotionEffect 는 취소돼도 true");
            assertTrue(b.hasPotionEffect(org.bukkit.potion.PotionEffectType.SPEED));
            assertFalse(b.hasPotionEffect(org.bukkit.potion.PotionEffectType.SLOWNESS), "취소한 효과는 없다");
            assertEquals(List.of("ADDED:PLUGIN:speed", "ADDED:PLUGIN:slowness"), seen);

            seen.clear();
            assertTrue(on(() -> level.addFreshEntity(cow, SpawnReason.CUSTOM)));
            assertEquals(List.of(), seen, "넣을 때 효과 이벤트를 다시 내지 않는다");
            var world = on(() -> new org.bukkit.potion.PotionEffectType[] {
                    b.hasPotionEffect(org.bukkit.potion.PotionEffectType.SPEED) ? org.bukkit.potion.PotionEffectType.SPEED : null,
                    b.hasPotionEffect(org.bukkit.potion.PotionEffectType.SLOWNESS) ? org.bukkit.potion.PotionEffectType.SLOWNESS : null});
            assertEquals(org.bukkit.potion.PotionEffectType.SPEED, world[0], "넣은 엔티티에 걸린 효과");
            assertEquals(null, world[1], "취소한 효과는 넣은 엔티티에도 없다(그때의 결정을 쓴다)");
            on(() -> { b.remove(); return null; });
        } finally {
            org.bukkit.event.entity.EntityPotionEffectEvent.getHandlerList().unregister(rl);
        }
    }

    /** 덮기 결정(override)도 넣을 때 그대로 재생된다 — 처리기가 덮기를 막은 결과가 넣은 엔티티에 남고 이벤트는 다시 나지 않는다. */
    @Test
    void potionOverrideDecisionIsReplayedWhenAdded() {
        Entity cow = create("minecraft:cow", -6.5, 3.5);
        var b = (org.bukkit.craftbukkit.entity.CraftLivingEntity) cow.getBukkitEntity();
        List<String> seen = new CopyOnWriteArrayList<>();
        var rl = new org.bukkit.plugin.RegisteredListener(new org.bukkit.event.Listener() {}, (l, e) -> {
            var ev = (org.bukkit.event.entity.EntityPotionEffectEvent) e;
            seen.add(ev.getAction() + ":" + ev.isOverride());
            ev.setOverride(false);   // 센 효과가 덮을 때지만 처리기가 막는다
        }, org.bukkit.event.EventPriority.NORMAL, NmsBlockPlaceTest.fakePlugin(), false);
        org.bukkit.event.entity.EntityPotionEffectEvent.getHandlerList().register(rl);
        try (var main = org.domi.furnace.compat.thread.PrimaryThread.enter()) {   // Paper 주 스레드에서 도는 플러그인 코드처럼(동기 이벤트를 부른다)
            b.addPotionEffect(new org.bukkit.potion.PotionEffect(org.bukkit.potion.PotionEffectType.SPEED, 100, 0));
            b.addPotionEffect(new org.bukkit.potion.PotionEffect(org.bukkit.potion.PotionEffectType.SPEED, 200, 3));
            assertEquals(0, b.getPotionEffect(org.bukkit.potion.PotionEffectType.SPEED).getAmplifier(), "덮기를 막아 약한 효과가 남는다");
            seen.clear();
            assertTrue(on(() -> level.addFreshEntity(cow, SpawnReason.CUSTOM)));
            assertEquals(List.of(), seen);
            assertEquals(0, on(() -> b.getPotionEffect(org.bukkit.potion.PotionEffectType.SPEED).getAmplifier()), "넣은 엔티티에도 덮은 결과");
            on(() -> { b.remove(); return null; });
        } finally {
            org.bukkit.event.entity.EntityPotionEffectEvent.getHandlerList().unregister(rl);
        }
    }

    /**
     * 비동기 작업에서 월드 밖 엔티티 효과를 바꾸면 효과 이벤트는 세션 잠금 안에서 난다 — 넘기면 처리기가 그 엔티티를 읽으며 같은 잠금을 기다려 전역이 멈춘다.
     * 잠금을 쥔 스레드는 넘기지 않으므로 Paper 처럼 예외로 곧 끝난다(PR 706 재검토 필수 1).
     */
    @Test
    void aDetachedPotionChangeOnAnAsyncThreadDoesNotStallTheServer() throws Exception {
        Entity cow = create("minecraft:cow", -6.5, 3.5);
        var b = (org.bukkit.craftbukkit.entity.CraftLivingEntity) cow.getBukkitEntity();
        var rl = new org.bukkit.plugin.RegisteredListener(new org.bukkit.event.Listener() {}, (l, e) -> ((org.bukkit.event.entity.EntityPotionEffectEvent) e).getEntity().getLocation(),
                org.bukkit.event.EventPriority.NORMAL, NmsBlockPlaceTest.fakePlugin(), false);
        org.bukkit.event.entity.EntityPotionEffectEvent.getHandlerList().register(rl);
        try {
            var outcome = java.util.concurrent.CompletableFuture.supplyAsync(() -> {
                try {
                    return b.addPotionEffect(new org.bukkit.potion.PotionEffect(org.bukkit.potion.PotionEffectType.SPEED, 200, 1)) ? "added" : "refused";
                } catch (IllegalStateException e) {
                    return e.getMessage();
                }
            }, r -> new Thread(r, "plugin-async").start()).get(10, java.util.concurrent.TimeUnit.SECONDS);
            assertEquals("EntityPotionEffectEvent may only be triggered synchronously.", outcome);
            assertEquals("ok", server.onGlobal(() -> "ok"), "전역이 멈추지 않았다");
            assertEquals("ok", on(() -> "ok"), "region 이 멈추지 않았다");
        } finally {
            org.bukkit.event.entity.EntityPotionEffectEvent.getHandlerList().unregister(rl);
        }
    }

    /** 이벤트로 취소한 효과를 가진 채 넣지 않고 지워도(제거) 세션은 멀쩡하고 이벤트는 다시 나지 않는다. */
    @Test
    void detachedEntityWithPotionDecisionsCanBeRemovedWithoutAdding() {
        Entity cow = create("minecraft:cow", -6.5, 3.5);
        var b = (org.bukkit.craftbukkit.entity.CraftLivingEntity) cow.getBukkitEntity();
        List<String> seen = new CopyOnWriteArrayList<>();
        var rl = new org.bukkit.plugin.RegisteredListener(new org.bukkit.event.Listener() {}, (l, e) -> seen.add("x"),
                org.bukkit.event.EventPriority.NORMAL, NmsBlockPlaceTest.fakePlugin(), false);
        org.bukkit.event.entity.EntityPotionEffectEvent.getHandlerList().register(rl);
        try (var main = org.domi.furnace.compat.thread.PrimaryThread.enter()) {   // Paper 주 스레드에서 도는 플러그인 코드처럼(동기 이벤트를 부른다)
            b.addPotionEffect(new org.bukkit.potion.PotionEffect(org.bukkit.potion.PotionEffectType.SPEED, 200, 1));
            assertEquals(1, seen.size());
            b.remove();
            assertTrue(b.isDead() || !b.isValid());
            assertEquals(1, seen.size(), "제거가 효과 이벤트를 다시 내지 않는다");
            assertTrue(b.hasPotionEffect(org.bukkit.potion.PotionEffectType.SPEED), "제거해도 읽기는 그대로");
        } finally {
            org.bukkit.event.entity.EntityPotionEffectEvent.getHandlerList().unregister(rl);
        }
    }

    @Test
    void teleportOfADetachedEntityFollowsPaper() {
        Entity pig = create("minecraft:pig", 0.5, 50.5);
        CraftEntity b = pig.getBukkitEntity();
        List<org.bukkit.event.entity.EntityTeleportEvent> seen = new CopyOnWriteArrayList<>();
        org.bukkit.Location[] redirect = {null};
        boolean[] cancel = {false};
        var rl = new org.bukkit.plugin.RegisteredListener(new org.bukkit.event.Listener() {}, (l, e) -> {
            var ev = (org.bukkit.event.entity.EntityTeleportEvent) e;
            seen.add(ev);
            if (cancel[0]) ev.setCancelled(true);
            if (redirect[0] != null) ev.setTo(redirect[0]);
        }, org.bukkit.event.EventPriority.NORMAL, NmsBlockPlaceTest.fakePlugin(), false);
        org.bukkit.event.entity.EntityTeleportEvent.getHandlerList().register(rl);
        try {
            var from = b.getLocation();
            var to = new org.bukkit.Location(world, at.x() + 3.5, at.y() + 2, at.z() + 4.5, 90f, 10f);
            assertTrue(b.teleport(to));
            assertEquals(1, seen.size());
            assertSame(b, seen.get(0).getEntity());
            assertEquals(from.getX(), seen.get(0).getFrom().getX());
            assertEquals(to.getX(), b.getLocation().getX());
            assertEquals(to.getY(), b.getLocation().getY());
            assertEquals(to.getZ(), b.getLocation().getZ());
            assertEquals(90f, b.getLocation().getYaw());
            assertEquals(10f, b.getLocation().getPitch());

            cancel[0] = true;
            assertFalse(b.teleport(new org.bukkit.Location(world, at.x() + 9.5, at.y(), at.z() + 9.5)), "취소하면 거짓·그대로");
            assertEquals(to.getX(), b.getLocation().getX());
            cancel[0] = false;

            redirect[0] = new org.bukkit.Location(world, at.x() + 6.5, at.y(), at.z() + 7.5, 45f, 0f);
            assertTrue(b.teleport(new org.bukkit.Location(world, at.x() + 9.5, at.y(), at.z() + 9.5)));
            assertEquals(at.x() + 6.5, b.getLocation().getX(), "이벤트가 바꾼 도착 위치를 쓴다");
            redirect[0] = null;

            assertThrows(IllegalArgumentException.class, () -> b.teleport((org.bukkit.Location) null));
            assertTrue(on(() -> level.addFreshEntity(pig, SpawnReason.CUSTOM)));
            assertEquals(at.x() + 6.5, b.getLocation().getX(), 0.001, "넣은 뒤에도 옮긴 자리");
            assertEquals(45f, b.getLocation().getYaw(), 0.001f);
            on(() -> { b.remove(); return null; });
        } finally {
            org.bukkit.event.entity.EntityTeleportEvent.getHandlerList().unregister(rl);
        }
    }

    /** Paper teleportAsync: 목적지 칸을 읽은 뒤 teleport 한다(같은 월드는 옮김, 지워졌으면 거짓, 다른 월드는 teleport 와 같은 결과). */
    @Test
    void teleportAsyncOfADetachedEntityLoadsTheChunksThenTeleports() throws Exception {
        Entity pig = create("minecraft:pig", 0.5, 8.5);
        CraftEntity b = pig.getBukkitEntity();
        var to = new org.bukkit.Location(world, at.x() + 5.5, at.y() + 1, at.z() + 6.5, 30f, 5f);
        assertTrue(b.teleportAsync(to).get(30, java.util.concurrent.TimeUnit.SECONDS));
        assertEquals(to.getX(), b.getLocation().getX(), 1e-9);
        assertEquals(to.getZ(), b.getLocation().getZ(), 1e-9);
        assertThrows(IllegalArgumentException.class, () -> b.teleportAsync(null));
        // 전역(주) 스레드에서 끝난다 — 칸 읽기 스레드가 아니다
        java.util.concurrent.atomic.AtomicBoolean primary = new java.util.concurrent.atomic.AtomicBoolean();
        var ev = new org.bukkit.plugin.RegisteredListener(new org.bukkit.event.Listener() {}, (l, e) -> primary.set(Bukkit.isPrimaryThread()),
                org.bukkit.event.EventPriority.NORMAL, NmsBlockPlaceTest.fakePlugin(), false);
        org.bukkit.event.entity.EntityTeleportEvent.getHandlerList().register(ev);
        try {
            assertTrue(b.teleportAsync(to).get(30, java.util.concurrent.TimeUnit.SECONDS));
            assertTrue(primary.get(), "EntityTeleportEvent 는 주 스레드 구간에서 난다");
        } finally {
            org.bukkit.event.entity.EntityTeleportEvent.getHandlerList().unregister(ev);
        }
        b.remove();
        assertFalse(b.teleportAsync(to).get(30, java.util.concurrent.TimeUnit.SECONDS), "지워졌으면 거짓");
    }

    @Test
    void teleportOfARemovedDetachedEntityIsFalseAndToAnotherWorldIsPapersNoOpTrue() {
        Entity cow = create("minecraft:cow", 0.5, 9.5);
        CraftEntity b = cow.getBukkitEntity();
        var other = java.util.Optional.of(org.bukkit.Bukkit.getWorlds().stream().filter(w -> !w.equals(world)).findFirst()
                .orElseGet(() -> new org.bukkit.WorldCreator("tp_other").type(org.bukkit.WorldType.FLAT).createWorld()));   // 다른 월드가 늘 있게
        var before = b.getLocation();
        // Paper: 월드 밖(valid 아님) 엔티티의 다른 월드 teleport 는 changeDimension 이 "Illegal Entity Teleport" 경고만 남기고 안 옮긴다 — teleport 는 참
        other.ifPresent(w -> assertTrue(b.teleport(new org.bukkit.Location(w, 0, 80, 0))));
        assertEquals(before.getX(), b.getLocation().getX(), "옮겨지지 않는다");
        assertEquals(world, b.getWorld());
        b.remove();
        assertFalse(b.teleport(new org.bukkit.Location(world, at.x() + 1.5, at.y(), at.z() + 1.5)), "지워진 엔티티는 거짓");
        other.ifPresent(w -> assertFalse(b.teleport(new org.bukkit.Location(w, 0, 80, 0)), "지워진 엔티티는 다른 월드라도 거짓(Paper 순서)"));
    }

    @Test
    void writesAreReadBackAndReplayedWhenTheEntityIsAdded() {
        Entity stand = create("minecraft:armor_stand", 0.5, 21.5);
        CraftArmorStand b = (CraftArmorStand) stand.getBukkitEntity();
        b.setCustomName("Held");
        b.setInvulnerable(true);
        b.setSmall(true);
        b.setSilent(true);
        assertEquals("Held", b.getCustomName(), "월드 밖 읽기가 쓴 값을 본다");
        assertTrue(b.isInvulnerable());
        assertTrue(b.isSmall());
        assertTrue(on(() -> level.addFreshEntity(stand, SpawnReason.CUSTOM)));
        assertSame(b, stand.getBukkitEntity(), "넣은 뒤에도 같은 CraftEntity");
        assertSame(b, Bukkit.getEntity(b.getUniqueId()), "UUID 로 찾으면 같은 객체");
        var s = serverEntity(b.getUniqueId());
        assertNotNull(s);
        assertEquals("Held", on(b::getCustomName));
        assertTrue(s.isInvulnerable());
        assertTrue(s.isSilent());
        assertTrue(on(b::isSmall));
        assertTrue(on(b::isValid));
        on(() -> { b.remove(); return null; });
    }

    // ------------------------------------------------------------------ 필수 1: 넣기 전 예약

    @Test
    void theSpawnEventSeesTheSameObjectThePluginHeld() {
        Entity pig = create("minecraft:pig", 0.5, 22.5);
        CraftEntity held = pig.getBukkitEntity();
        UUID before = held.getUniqueId();
        assertTrue(on(() -> level.addFreshEntity(pig, SpawnReason.CUSTOM)));
        assertEquals(List.of(held), new ArrayList<>(spawnSeen), "스폰 이벤트의 getEntity() 가 플러그인이 쥔 그 객체");
        assertSame(held, spawnSeen.get(0));
        assertEquals(before, held.getUniqueId(), "UUID 는 넣기 전에 정해져 넣은 엔티티와 같다");
        on(() -> { held.remove(); return null; });
    }

    @Test
    void theUuidChosenBeforeAddingIsTheOneOfTheAddedEntity() {
        Entity cow = create("minecraft:cow", 0.5, 23.5);
        UUID id = cow.getBukkitEntity().getUniqueId();
        assertTrue(on(() -> level.addFreshEntity(cow, SpawnReason.CUSTOM)));
        assertEquals(id, cow.getUUID());
        assertNotNull(serverEntity(id));
        on(() -> { cow.getBukkitEntity().remove(); return null; });
    }

    @Test
    void setUuidAfterTheBukkitEntityWasMadeIsFollowed() {
        Entity cow = create("minecraft:cow", 0.5, 24.5);
        CraftEntity b = cow.getBukkitEntity();
        UUID forced = UUID.randomUUID();
        cow.setUUID(forced);
        assertEquals(forced, b.getUniqueId());
        assertTrue(on(() -> level.addFreshEntity(cow, SpawnReason.CUSTOM)));
        assertSame(b, Bukkit.getEntity(forced));
        on(() -> { b.remove(); return null; });
    }

    // ------------------------------------------------------------------ 필수 2: 넣기 취소

    @Test
    void aCancelledAddKeepsTheDetachedBukkitEntityUsable() {
        Entity pig = create("minecraft:pig", 0.5, 25.5);
        CraftEntity b = pig.getBukkitEntity();
        b.setCustomName("Kept");
        cancelSpawns = true;
        assertFalse(on(() -> level.addFreshEntity(pig, SpawnReason.CUSTOM)), "이벤트 취소");
        assertSame(b, spawnSeen.get(0), "처리기가 본 것도 같은 객체");
        assertFalse(b.isValid());
        assertSame(b, pig.getBukkitEntity());
        assertTrue(b.furnaceHandle() instanceof DetachedEntityHandle, "핸들이 다시 월드 밖 핸들");
        assertNull_(Bukkit.getEntity(b.getUniqueId()), "월드에 없다");
        assertNull_(Compat.cachedEntity(b.getUniqueId()), "취소된 엔티티가 UUID 표에 남지 않는다");
        assertEquals("Kept", b.getCustomName());
        b.setCustomName("Still writable");
        assertEquals("Still writable", b.getCustomName(), "취소 뒤에도 읽고 쓸 수 있다");
    }

    @Test
    void aDuplicateUuidAddKeepsTheExistingEntitiesSlot() {
        CraftEntity existing = on(() -> (CraftEntity) world.spawnEntity(new Location(world, at.x() + 0.5, at.y(), at.z() + 30.5), org.bukkit.entity.EntityType.COW));
        UUID id = existing.getUniqueId();
        Entity dup = create("minecraft:cow", 1.5, 30.5);
        CraftEntity d = dup.getBukkitEntity();
        dup.setUUID(id);
        assertFalse(on(() -> level.addFreshEntity(dup, SpawnReason.CUSTOM)), "같은 UUID 라 넣기 실패");
        assertSame(existing, Compat.cachedEntity(id), "이미 월드에 있던 엔티티의 표 칸을 잃지 않는다");
        assertSame(existing, Bukkit.getEntity(id));
        assertTrue(d.furnaceHandle() instanceof DetachedEntityHandle);
        on(() -> { existing.remove(); return null; });
    }

    // ------------------------------------------------------------------ 플러그인 하위 클래스 생성자가 넣기 전에 부르는 것 (GSit /sit)

    @Test
    void getAttributeOfADetachedLivingEntityReadsWritesAndReplaysWhenAdded() {
        var pig = (net.minecraft.world.entity.LivingEntity) create("minecraft:pig", 0.5, 28.5);
        var max = net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH;
        var inst = pig.getAttribute(max);
        assertNotNull(inst, "월드 밖 엔티티도 종류가 가진 속성을 준다");
        assertEquals(10.0, inst.getBaseValue(), "돼지 기본 체력");
        inst.setBaseValue(33.0);
        assertEquals(33.0, pig.getAttributeValue(max), "월드 밖 읽기");
        assertNull_(pig.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.FLYING_SPEED), "가지지 않은 속성은 null");
        assertTrue(on(() -> level.addFreshEntity(pig, SpawnReason.CUSTOM)));
        var s = (org.domi.furnace.server.entity.LivingEntity) serverEntity(pig.getBukkitEntity().getUniqueId());
        assertEquals(33.0, s.attributes().get(org.domi.furnace.server.attribute.Attribute.MAX_HEALTH).baseValue(), "재생된 값");
        on(() -> { pig.getBukkitEntity().remove(); return null; });
    }

    @Test
    void setNoAiOfADetachedMobIsReplayedWhenAdded() {
        var pig = (net.minecraft.world.entity.Mob) create("minecraft:pig", 0.5, 29.5);
        pig.setNoAi(true);
        assertTrue(on(() -> level.addFreshEntity(pig, SpawnReason.CUSTOM)));
        var s = (org.domi.furnace.server.entity.Mob) serverEntity(pig.getBukkitEntity().getUniqueId());
        assertTrue(on(s::isNoAi), "넣을 때 재생된 setNoAi");
        on(() -> { pig.getBukkitEntity().remove(); return null; });
    }

    @Test
    void playerStandingDimensionsAndResetPositionExist() throws Exception {
        // 필드는 늘 있다(GSit 같은 하위 클래스가 getstatic). 값은 EntityDimensions 몸통이 살아 있는 빌드에서만 채워진다(아니면 null — Player 초기화 보호)
        var field = net.minecraft.world.entity.Avatar.class.getDeclaredField("STANDING_DIMENSIONS");   // 1.21.9 부터 Avatar 의 protected
        field.setAccessible(true);
        assertTrue(java.lang.reflect.Modifier.isStatic(field.getModifiers()) && java.lang.reflect.Modifier.isFinal(field.getModifiers()));
        var dims = (net.minecraft.world.entity.EntityDimensions) field.get(null);
        if (dims != null) {
            assertEquals(0.6F, dims.width(), 0.0F);
            assertEquals(1.8F, dims.height(), 0.0F);
            assertEquals(1.62F, dims.eyeHeight(), 0.0F);
        }
        var handle = ((org.bukkit.craftbukkit.entity.CraftPlayer) Compat.player(tp.player())).getHandle();
        var sp = ((org.domi.furnace.server.plugin.PlayerHandle) tp.player()).handle();
        try {
            Object st = sp.moveState;
            var f = st.getClass().getDeclaredField("lastGoodX");
            f.setAccessible(true);
            f.setDouble(st, -12345.0);
            handle.connection.resetPosition();
            assertEquals(sp.x(), f.getDouble(st), 1.0E-9, "처음·마지막 좋은 위치가 지금 위치로");
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    private static void assertNull_(Object o, String msg) { org.junit.jupiter.api.Assertions.assertNull(o, msg); }

    // ------------------------------------------------------------------ 필수 3: 봉인 — 쥐고 있던 속성 객체의 쓰기

    @Test
    void anAttributeInstanceHeldBeforeAddingWritesToTheAddedEntity() {
        Entity pig = create("minecraft:pig", 0.5, 26.5);
        CraftEntity b = pig.getBukkitEntity();
        var state = (LivingEntityState) ((DetachedEntityHandle) b.furnaceHandle()).stateNow().orElseThrow();
        AttributeInstance held = state.attribute(Attribute.MAX_HEALTH).orElseThrow();
        held.setBaseValue(33.0);
        assertEquals(33.0, held.baseValue());
        assertEquals(33.0, state.attribute(Attribute.MAX_HEALTH).orElseThrow().baseValue(), "월드 밖 읽기");
        assertTrue(on(() -> level.addFreshEntity(pig, SpawnReason.CUSTOM)));
        var s = (org.domi.furnace.server.entity.LivingEntity) serverEntity(b.getUniqueId());
        assertEquals(33.0, s.attributes().get(org.domi.furnace.server.attribute.Attribute.MAX_HEALTH).baseValue(), "재생된 값");
        // 넣은 뒤 쥐고 있던 객체의 쓰기는 새 엔티티로 간다(주인 스레드에서)
        on(() -> { held.setBaseValue(41.0); return null; });
        assertEquals(41.0, s.attributes().get(org.domi.furnace.server.attribute.Attribute.MAX_HEALTH).baseValue());
        assertEquals(41.0, on(held::baseValue));
        on(() -> { b.remove(); return null; });
    }

    @Test
    void writesRecordedAreFrozenCopies() {
        Entity stand = create("minecraft:armor_stand", 0.5, 27.5);
        var h = (DetachedEntityHandle) stand.getBukkitEntity().furnaceHandle();
        var state = (LivingEntityState) h.stateNow().orElseThrow();
        var mod = new org.domi.furnace.api.entity.attribute.AttributeModifier("a", 2.0, org.domi.furnace.api.item.AttributeModifiers.Operation.ADD_VALUE);
        state.attribute(Attribute.ARMOR).orElseThrow().addModifier(mod);
        assertEquals(1, state.attribute(Attribute.ARMOR).orElseThrow().modifiers().size());
    }

    // ------------------------------------------------------------------ 필수 5: 서버 입구

    @Test
    void aDetachedEntityPassedToTheServerGivesAClearError() {
        Entity detached = create("minecraft:pig", 0.5, 28.5);
        CraftEntity d = detached.getBukkitEntity();
        CraftEntity vehicle = on(() -> (CraftEntity) world.spawnEntity(new Location(world, at.x() + 0.5, at.y(), at.z() + 29.5), org.bukkit.entity.EntityType.OAK_BOAT));
        var ex = assertThrows(UnsupportedOperationException.class, () -> on(() -> vehicle.addPassenger(d)));
        assertTrue(ex.getMessage().contains("not in a world yet"), ex.getMessage());
        on(() -> { vehicle.remove(); return null; });
        // 월드 밖 승객이 월드 탈것에 타거나 월드 승객이 월드 밖 탈것에 타는 것(섞임)은 아직 못 한다
        Entity other = create("minecraft:cow", 1.5, 28.5);
        CraftEntity inWorld = on(() -> (CraftEntity) world.spawnEntity(new Location(world, at.x() + 0.5, at.y(), at.z() + 30.5), org.bukkit.entity.EntityType.COW));
        assertThrows(UnsupportedFeature.class, () -> other.getBukkitEntity().addPassenger(inWorld));
        on(() -> { inWorld.remove(); return null; });
        assertEquals(List.of(), d.getPassengers());
    }

    /** Paper: 월드 밖 엔티티끼리의 강제 태우기·내리기·내보내기(탑승 이벤트 없음 — valid 가 아니다), 순환·같은 탈것은 거짓, teleport 는 탄 것은 내리고 탈것은 거짓. */
    @Test
    void detachedEntitiesCanRideEachOtherLikePaper() {
        Entity boat = create("minecraft:oak_boat", 4.5, 12.5), pig = create("minecraft:pig", 4.5, 13.5), cow = create("minecraft:cow", 5.5, 13.5);
        CraftEntity vb = boat.getBukkitEntity(), vp = pig.getBukkitEntity(), vc = cow.getBukkitEntity();
        List<String> events = new CopyOnWriteArrayList<>();
        server.api().events().subscribe(server.plugin(CompatTestPlugin.class), org.domi.furnace.api.event.entity.EntityMountEvent.class,
                org.domi.furnace.api.event.EventPriority.NORMAL, false, e -> events.add("mount"));
        server.api().events().subscribe(server.plugin(CompatTestPlugin.class), org.domi.furnace.api.event.entity.EntityDismountEvent.class,
                org.domi.furnace.api.event.EventPriority.NORMAL, false, e -> events.add("dismount"));
        try {
            assertTrue(vb.addPassenger(vp));
            assertFalse(vb.addPassenger(vp), "같은 탈것이면 거짓");
            assertTrue(vb.addPassenger(vc));
            assertEquals(List.of(vp, vc), vb.getPassengers());
            assertSame(vb, vp.getVehicle());
            assertTrue(vp.isInsideVehicle());
            assertFalse(vb.isEmpty());
            assertFalse(vp.addPassenger(vb), "탈것 사슬에 자기가 있으면 거짓");
            assertEquals(List.of(), events, "월드 밖은 valid 가 아니라 탑승·내림 이벤트가 없다");

            // 저장: Passengers 에 탄 순서로(승객은 id 포함)
            var tag = new net.minecraft.nbt.CompoundTag();
            assertTrue(boat.furnaceSave(tag));
            var list = tag.getListOrEmpty("Passengers");
            assertEquals(2, list.size());
            assertEquals("minecraft:pig", list.getCompoundOrEmpty(0).getStringOr("id", ""));
            assertEquals("minecraft:cow", list.getCompoundOrEmpty(1).getStringOr("id", ""));
            assertFalse(pig.furnaceSave(new net.minecraft.nbt.CompoundTag()), "탄 엔티티의 save 는 거짓(saveAsPassenger 는 된다)");
            assertTrue(pig.furnaceSaveAsPassenger(new net.minecraft.nbt.CompoundTag()));

            // teleport: 탈것은 거짓, 승객은 내려서 옮긴다
            var to = new Location(world, at.x() + 8.5, at.y(), at.z() + 8.5);
            assertFalse(vb.teleport(to));
            assertTrue(vp.teleport(to));
            assertFalse(vp.isInsideVehicle());
            assertEquals(List.of(vc), vb.getPassengers());

            assertTrue(vb.eject());
            assertFalse(vb.eject());
            assertEquals(List.of(), vb.getPassengers());
            assertFalse(vc.isInsideVehicle());
            assertTrue(vb.addPassenger(vp));
            assertTrue(vb.removePassenger(vp));
            assertFalse(vp.isInsideVehicle());
            assertEquals(List.of(), events);
        } finally {
            events.add("done");
        }
    }

    /** 지워진 승객은 저장(Passengers)에서 빠지고, 승객이 지워져도 연결을 내려 teleport 가 탈것 분기를 타지 않는다. */
    @Test
    void removedPassengerIsSkippedInSaveAndRiderTeleportDismounts() {
        Entity boat = create("minecraft:oak_boat", 7.5, 12.5), pig = create("minecraft:pig", 7.5, 13.5), cow = create("minecraft:cow", 8.5, 13.5);
        CraftEntity vb = boat.getBukkitEntity(), vp = pig.getBukkitEntity(), vc = cow.getBukkitEntity();
        assertTrue(vb.addPassenger(vp));
        assertTrue(vb.addPassenger(vc));
        vp.remove();
        var tag = new net.minecraft.nbt.CompoundTag();
        assertTrue(boat.furnaceSave(tag));
        assertEquals(1, tag.getListOrEmpty("Passengers").size(), "지워진 승객은 저장에서 빠진다");
        assertEquals("minecraft:cow", tag.getListOrEmpty("Passengers").getCompoundOrEmpty(0).getStringOr("id", ""));
        // 탄 승객 teleport: 탈것 분기(거짓)를 타지 않고 내려서 옮긴다
        assertTrue(vc.teleport(new Location(world, at.x() + 9.5, at.y(), at.z() + 9.5)));
        assertFalse(vc.isInsideVehicle());
        // 승객이 없어진 탈것은 비어 있다
        vb.eject();
        assertTrue(vb.isEmpty());
        assertTrue(vb.teleport(new Location(world, at.x() + 9.5, at.y(), at.z() + 10.5)));
    }

    /** 강제 없는 startRiding 도 서버 규칙 그대로: 보트는 둘까지, 수레는 하나, 내린 뒤에는 다시 타기 기다림(월드 밖은 틱이 없어 그대로) — 강제는 규칙을 건너뛴다. */
    @Test
    void unforcedRidingBetweenDetachedEntitiesFollowsTheServerRules() {
        Entity boat = create("minecraft:oak_boat", 12.5, 12.5), p1 = create("minecraft:pig", 12.5, 13.5), p2 = create("minecraft:pig", 13.5, 13.5),
                p3 = create("minecraft:pig", 14.5, 13.5), cart = create("minecraft:minecart", 12.5, 14.5), c1 = create("minecraft:cow", 13.5, 14.5);
        assertTrue(p1.startRiding(boat));
        assertTrue(p2.startRiding(boat));
        assertFalse(p3.startRiding(boat), "보트는 둘까지");
        assertEquals(List.of(p1.getBukkitEntity(), p2.getBukkitEntity()), boat.getBukkitEntity().getPassengers());
        assertTrue(p3.startRiding(boat, true), "강제는 규칙을 건너뛴다");
        assertEquals(3, boat.getBukkitEntity().getPassengers().size());

        assertTrue(c1.startRiding(cart));
        assertFalse(p1.startRiding(cart), "수레는 하나 — 이미 보트에 탄 승객이어도 판정은 수레 쪽 규칙");
        assertEquals(boat.getBukkitEntity(), p1.getBukkitEntity().getVehicle());

        p1.stopRiding();
        assertFalse(p1.startRiding(boat), "내린 뒤에는 다시 타기 기다림(60틱) — 월드 밖은 틱이 없어 풀리지 않는다");
        assertTrue(p1.startRiding(boat, true));
        assertTrue(boat.getBukkitEntity().eject());
        assertTrue(boat.getBukkitEntity().isEmpty());
        assertFalse(p2.startRiding(boat), "내보낸 승객도 다시 타기 기다림");
        // 한쪽만 월드 밖이면 분명한 오류
        CraftEntity inWorld = on(() -> (CraftEntity) world.spawnEntity(new Location(world, at.x() + 0.5, at.y(), at.z() + 31.5), org.bukkit.entity.EntityType.OAK_BOAT));
        assertThrows(UnsupportedNmsCall.class, () -> p2.startRiding(inWorld.getHandle()));
        on(() -> { inWorld.remove(); return null; });
    }

    /** 여러 스레드가 한 보트에 동시에 강제 없이 타도 서버 규칙(둘까지)이 지켜지고 목록·저장이 어긋나지 않는다. */
    @Test
    void concurrentUnforcedRidingKeepsTheBoatLimit() throws Exception {
        Entity boat = create("minecraft:oak_boat", 17.5, 12.5);
        List<Entity> pigs = new ArrayList<>();
        for (int i = 0; i < 8; i++) pigs.add(create("minecraft:pig", 17.5 + (i % 3) * 0.5, 13.5));
        var pool = java.util.concurrent.Executors.newFixedThreadPool(8);
        try {
            var start = new java.util.concurrent.CountDownLatch(1);
            List<java.util.concurrent.Future<Boolean>> results = new ArrayList<>();
            for (Entity p : pigs) results.add(pool.submit(() -> { start.await(); return p.startRiding(boat); }));
            start.countDown();
            int ok = 0;
            for (var f : results) if (f.get(30, java.util.concurrent.TimeUnit.SECONDS)) ok++;
            assertEquals(2, ok, "보트는 둘까지");
            assertEquals(2, boat.getBukkitEntity().getPassengers().size());
            assertEquals(2, boat.furnaceSaveWithoutId(new net.minecraft.nbt.CompoundTag()).getListOrEmpty("Passengers").size(), "서버 세션의 연결도 둘");
        } finally {
            pool.shutdownNow();
        }
    }

    /** Paper setRemoved: 탈것을 지우면 승객이 내리고, 승객을 지우면 탈것에서 내린다. saveWithoutId 도 Passengers 를 담는다. */
    @Test
    void removingADetachedVehicleOrPassengerUnlinksThem() {
        Entity boat = create("minecraft:oak_boat", 15.5, 12.5), pig = create("minecraft:pig", 15.5, 13.5), cow = create("minecraft:cow", 16.5, 13.5);
        CraftEntity vb = boat.getBukkitEntity(), vp = pig.getBukkitEntity(), vc = cow.getBukkitEntity();
        assertTrue(vb.addPassenger(vp));
        assertTrue(vb.addPassenger(vc));
        var noId = boat.furnaceSaveWithoutId(new net.minecraft.nbt.CompoundTag());
        assertEquals(2, noId.getListOrEmpty("Passengers").size(), "saveWithoutId 도 Passengers");
        vc.remove();
        assertEquals(List.of(vp), vb.getPassengers());
        vb.remove();
        assertFalse(vp.isInsideVehicle(), "탈것을 지우면 승객이 내린다");
        assertTrue(vb.isEmpty());
    }

    /** 월드 밖에서 태운 묶음은 넣을 때 그대로 타 있다. */
    @Test
    void detachedRidingGroupKeepsItsLinksWhenAdded() {
        Entity boat = create("minecraft:oak_boat", 6.5, 12.5), pig = create("minecraft:pig", 6.5, 13.5);
        CraftEntity vb = boat.getBukkitEntity(), vp = pig.getBukkitEntity();
        assertTrue(vb.addPassenger(vp));
        on(() -> { level.addFreshEntityWithPassengers(boat, SpawnReason.CUSTOM); return null; });
        assertEquals(List.of(vp), on(vb::getPassengers));
        assertSame(vb, on(vp::getVehicle));
        on(() -> { vp.remove(); vb.remove(); return null; });
    }

    // ------------------------------------------------------------------ 필수 6: 기록 방식·분류표

    @Test
    void everyStateMethodHasExactlyOnePolicy() {
        List<String> missing = new ArrayList<>();
        List<String> known = new ArrayList<>();
        for (Class<?> c : new Class<?>[] {EntityState.class, org.domi.furnace.api.entity.EntityValues.class, LivingEntityState.class, org.domi.furnace.api.entity.LivingValues.class, ArmorStandState.class, org.domi.furnace.api.entity.MobState.class, org.domi.furnace.api.entity.ExplosiveState.class, AttributeInstance.class,
                org.domi.furnace.api.entity.AreaEffectCloudState.class, org.domi.furnace.api.entity.DisplayState.class, org.domi.furnace.api.entity.EvokerFangsState.class, org.domi.furnace.api.entity.ExperienceOrbState.class, org.domi.furnace.api.entity.LeashableState.class, org.domi.furnace.api.entity.LightningState.class, org.domi.furnace.api.entity.ObjectState.class, org.domi.furnace.api.entity.ProjectileState.class, org.domi.furnace.api.entity.VehicleState.class}) {
            for (Method m : c.getDeclaredMethods()) {
                if (Modifier.isStatic(m.getModifiers())) continue;
                String k = DetachedEntityHandle.key(m);
                known.add(k);
                if (!DetachedEntityHandle.POLICY.containsKey(k)) missing.add(k);
            }
        }
        assertTrue(missing.isEmpty(), "분류표에 없는 상태 메서드(월드 밖에서 조용히 잃을 수 있다): " + missing);
        List<String> stale = new ArrayList<>(DetachedEntityHandle.POLICY.keySet());
        stale.removeAll(known);
        assertTrue(stale.isEmpty(), "없는 메서드의 분류: " + stale);
    }

    @Test
    void callsMustBeApiInterfaceMethods() throws Exception {
        Method implMethod = String.class.getMethod("length");
        var bad = new org.domi.furnace.api.internal.ChunkInternals.EntityOp.StateCall(
                List.of(new org.domi.furnace.api.internal.ChunkInternals.Call(implMethod, List.of())));
        var session = org.domi.furnace.api.internal.Internals.get().chunks().openDetachedEntityData("minecraft:cow", List.of());
        assertThrows(IllegalArgumentException.class, () -> session.apply(bad));
        // 인자는 기록할 때 복사한다
        List<Object> mutable = new ArrayList<>(List.of("x"));
        var c = new org.domi.furnace.api.internal.ChunkInternals.Call(EntityState.class.getMethod("isSilent"), mutable);
        mutable.add("y");
        assertEquals(1, c.args().size());
    }

    // ------------------------------------------------------------------ 필수 3: 넣는 중과 넣은 뒤의 길(가짜 뒷받침)

    @Test
    void writesWhileBeingAddedOnAnotherThreadThrowAndWritesAfterTheTargetIsKnownAreForwarded() {
        var fakeSession = new org.domi.furnace.api.internal.ChunkInternals.DetachedEntityData() {
            @Override public List<org.domi.furnace.api.internal.ChunkInternals.EntityDataSlot> slots() { return List.of(); }

            @Override public List<org.domi.furnace.api.internal.ChunkInternals.EntityDataSlot> apply(org.domi.furnace.api.internal.ChunkInternals.EntityOp op) { return List.of(); }

            @Override public List<Class<?>> stateTypes() { return List.of(EntityState.class); }
        };
        var calls = new ArrayList<String>();
        EntityState recording = (EntityState) java.lang.reflect.Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[] {EntityState.class}, (p, m, a) -> {
            calls.add(m.getName());
            return m.getReturnType() == boolean.class ? Boolean.FALSE : null;
        });
        var target = (org.domi.furnace.api.entity.Entity) java.lang.reflect.Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[] {org.domi.furnace.api.entity.Entity.class}, (p, m, a) -> switch (m.getName()) {
            case "isOwnedByCurrentThread" -> true;
            case "stateNow" -> java.util.Optional.of(recording);
            case "isValid" -> true;
            case "uniqueId" -> UUID.nameUUIDFromBytes(new byte[] {1});
            default -> throw new UnsupportedOperationException(m.getName());
        });
        var fake = new FakeBacking(fakeSession);
        var handle = DetachedEntityHandle.create(fake);
        EntityState st = handle.stateNow().orElseThrow();
        fake.adding = true;   // 조작 목록을 가져간 뒤, 서버 엔티티가 정해지기 전
        assertThrows(UnsupportedFeature.class, () -> st.setSilent(true), "조용히 사라지지 않고 던진다");
        fake.target = target;   // 서버가 넣을 엔티티를 알렸다
        st.setSilent(true);
        assertEquals(List.of("setSilent"), calls, "새 엔티티로 넘긴다");
        fake.adding = false;   // 넣기가 끝난 뒤(봉인)
        st.setNoGravity(true);
        assertEquals(List.of("setSilent", "setNoGravity"), calls, "옛 핸들의 쓰기도 새 엔티티로");
        assertEquals(1, fake.recorded.size(), "넣는 중의 쓰기는 넣기가 취소될 때를 위해 월드 밖 기록에도 남는다");
    }

    private static final class FakeBacking implements DetachedEntityHandle.Backing {
        final org.domi.furnace.api.internal.ChunkInternals.DetachedEntityData session;
        volatile boolean adding;
        volatile org.domi.furnace.api.entity.Entity target;
        final List<Object> recorded = new ArrayList<>();

        FakeBacking(org.domi.furnace.api.internal.ChunkInternals.DetachedEntityData session) { this.session = session; }

        @Override public Object lock() { return this; }

        @Override public UUID uuid() { return UUID.nameUUIDFromBytes(new byte[] {1}); }

        @Override public String kind() { return "minecraft:cow"; }
        @Override public int entityId() { return 77; }
        @Override public void recordApplied(org.domi.furnace.api.internal.ChunkInternals.EntityOp op) { }

        @Override public org.domi.furnace.api.world.Location location() { return new org.domi.furnace.api.world.Location("minecraft:overworld", 0, 0, 0, 0, 0); }

        @Override public org.domi.furnace.api.internal.ChunkInternals.DetachedEntityData session() { return session; }

        @Override
        public Object recordForResult(org.domi.furnace.api.internal.ChunkInternals.EntityOp op) {
            recorded.add(op);
            return null;
        }

        @Override public org.domi.furnace.api.entity.Entity target() { return target; }

        @Override public boolean adding() { return adding; }

        @Override public boolean removed() { return false; }

        @Override public void markRemoved() {}

        @Override public boolean hasLinks() { return false; }
        @Override public List<org.domi.furnace.api.entity.Entity> linkedPassengers() { return List.of(); }
        @Override public org.domi.furnace.api.entity.Entity linkedVehicle() { return null; }
        @Override public boolean linkRide(DetachedEntityHandle.Backing vehicle, boolean force) { return false; }
        @Override public DeferredEntityTasks deferredTasks() { return new DeferredEntityTasks(); }
        @Override public void retireTasks() {}
        @Override public Object bukkitEntity() { return null; }
        @Override public boolean linkDismount() { return false; }
        @Override public boolean linkEject() { return false; }
    }
}

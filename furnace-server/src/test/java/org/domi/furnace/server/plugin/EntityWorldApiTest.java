// 플러그인 API 1단계: 월드 블록 접근(비동기·소유 스레드 위반 거부)·엔티티 핸들·ItemStack 변환·서버 발화 지점(취소 포함).
package org.domi.furnace.server.plugin;

import org.domi.furnace.api.GameVersion;
import static org.junit.jupiter.api.Assertions.*;

import io.netty.channel.embedded.EmbeddedChannel;
import org.domi.furnace.server.ConcurrentEmbeddedChannel;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import org.domi.furnace.api.concurrent.ThreadOwnershipException;
import org.domi.furnace.api.event.entity.EntityDamageEvent;
import org.domi.furnace.api.event.entity.EntityDeathEvent;
import org.domi.furnace.api.event.entity.EntitySpawnEvent;
import org.domi.furnace.api.event.player.PlayerDropItemEvent;
import org.domi.furnace.api.event.player.PlayerMoveEvent;
import org.domi.furnace.api.event.player.PlayerPickupItemEvent;
import org.domi.furnace.api.event.world.ChunkLoadEvent;
import org.domi.furnace.api.world.BlockData;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.server.ServerCore;
import org.domi.furnace.server.TestServers;
import org.domi.furnace.server.data.TagRegistries;
import org.domi.furnace.server.entity.Cow;
import org.domi.furnace.server.entity.ItemEntity;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.entity.PlayerInventory;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;
import org.domi.furnace.server.world.ChunkPos;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class EntityWorldApiTest {

    private static final ChunkPos C00 = new ChunkPos(0, 0);

    @TempDir Path tmp;
    private FurnaceSchedulerImpl sched;
    private ServerCore core;
    private PluginHost host;
    private final TestPlugins.Gamma plugin = new TestPlugins.Gamma();

    @BeforeAll
    static void install() {
        ItemContext.install(new TagRegistries(RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
    }

    @BeforeEach
    void setUp() throws Exception {
        sched = new FurnaceSchedulerImpl(50_000_000L, 1);
        core = TestServers.core(tmp, sched);
        host = core.plugins();
        core.world().setRegistries(org.domi.furnace.server.world.BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt"), org.domi.furnace.server.world.ItemRegistry.load("items/" + GameVersion.RESOURCE_TAG + ".txt"));
        plugin.setEnabled(true);   // 켜진 플러그인의 처리기만 불린다
        core.world().submitAtChunk(C00, r -> r.chunkAtBlocking(C00)).get(30, TimeUnit.SECONDS);
    }

    @AfterEach
    void tearDown() throws Exception {
        host.eventsImpl().unregisterAll(plugin);
        host.close();
        sched.close();
        TestServers.drainIoPools();
    }

    private org.domi.furnace.api.world.World api() { return host.world("minecraft:overworld"); }

    // ------------------------------------------------------------------ 월드

    @Test
    void worldConstantsAndRules() {
        var w = api();
        assertEquals("minecraft:overworld", w.dimension());
        assertEquals("world", w.name());
        assertEquals(1234L, w.seed());
        assertEquals("true", w.gameRule("doDaylightCycle"));
        assertNull(w.gameRule("noSuchRule"));
        assertSame(w, host.world("minecraft:overworld"), "핸들은 캐시된다");
        assertNull(host.world("minecraft:nowhere"));
        assertEquals("minecraft:overworld", host.worlds().get(0).dimension());
    }

    @Test
    void blockAtAndSetBlockRoundTripThroughRegionThread() throws Exception {
        var w = api();
        BlockPos pos = new BlockPos(3, 10, 4);
        assertEquals(BlockData.AIR, w.blockAt(pos).get(10, TimeUnit.SECONDS).orElseThrow().data());
        assertTrue(w.setBlock(pos, BlockData.parse("oak_stairs[facing=north,half=top]")).get(10, TimeUnit.SECONDS));
        var b = w.blockAt(pos).get(10, TimeUnit.SECONDS).orElseThrow();
        assertEquals("minecraft:oak_stairs", b.type());
        assertEquals("north", b.data().properties().get("facing"));
        assertEquals("top", b.data().properties().get("half"));
        assertEquals("minecraft:overworld", b.world());
        assertTrue(w.setBlock(pos, BlockData.of("air")).get(10, TimeUnit.SECONDS));
        assertTrue(w.blockAt(pos).get().orElseThrow().data().isAir());
    }

    @Test
    void unknownBlockIsRejectedAndUnloadedChunkIsNotCreated() throws Exception {
        var w = api();
        var ex = assertThrows(ExecutionException.class, () -> w.setBlock(new BlockPos(1, 10, 1), BlockData.of("minecraft:not_a_block")).get());
        assertInstanceOf(IllegalArgumentException.class, ex.getCause());
        var badProp = assertThrows(ExecutionException.class, () -> w.setBlock(new BlockPos(1, 10, 1), BlockData.parse("oak_stairs[facing=up]")).get());
        assertInstanceOf(IllegalArgumentException.class, badProp.getCause(), "없는 속성값은 근사하지 않고 거부한다");
        BlockPos far = new BlockPos(16 * 500, 10, 16 * 500);
        int before = core.world().loadedChunkCount();
        assertEquals(Optional.empty(), w.blockAt(far).get(10, TimeUnit.SECONDS));
        assertFalse(w.setBlock(far, BlockData.of("stone")).get(10, TimeUnit.SECONDS));
        assertEquals(before, core.world().loadedChunkCount(), "읽기·쓰기가 청크를 만들면 안 된다");
        assertEquals(Optional.empty(), w.blockAt(new BlockPos(1, 5000, 1)).get(10, TimeUnit.SECONDS), "높이 밖");
    }

    @Test
    void blockNowIsRejectedOffOwnerThreadAndAllowedOnIt() throws Exception {
        var w = api();
        BlockPos pos = new BlockPos(1, 10, 1);
        assertThrows(ThreadOwnershipException.class, () -> w.blockNow(pos), "테스트(비소유) 스레드에서는 거부");
        assertTrue(w.scheduler(pos).submit(() -> w.blockNow(pos)).get(10, TimeUnit.SECONDS).isPresent(), "소유 region 스레드에서는 읽는다");
        // 다른 region 의 칸은 소유 스레드가 아니다
        BlockPos farOwned = new BlockPos(16 * 40, 10, 0);
        var ex = assertThrows(ExecutionException.class, () -> w.scheduler(pos).submit(() -> w.blockNow(farOwned)).get(10, TimeUnit.SECONDS));
        assertInstanceOf(ThreadOwnershipException.class, ex.getCause(), "region 안에서도 남의 칸을 동기로 읽을 수 없다");
    }

    @Test
    void regionInfoApiReportsOwnerOfLoadedChunk() throws Exception {
        var w = api();
        var info = w.regionAt(0, 0).orElseThrow();
        assertEquals("minecraft:overworld", info.dimension());
        assertTrue(info.chunkCount() >= 1);
        assertTrue(info.boundsContain(0, 0));
        assertTrue(info.lastTickNanos() >= 0 && info.maxTickNanos() >= info.lastTickNanos());
        assertTrue(Double.isNaN(info.tps()) || info.tps() >= 0, "tps 는 NaN 이거나 음수가 아니다");
        assertEquals(info.id(), w.regionAt(new BlockPos(5, 10, 5)).orElseThrow().id(), "블록 좌표 편의 메서드");
        assertTrue(w.regions().stream().anyMatch(r -> r.id() == info.id()));
        assertTrue(w.regions().stream().allMatch(r -> r.dimension().equals("minecraft:overworld")));
        assertEquals(Optional.empty(), w.regionAt(500_000, 500_000), "구역이 없는 먼 청크");
        // 소유 스레드 이름은 틱 중일 때만 있다 — 값이 있으면 비어 있지 않다
        for (var r : w.regions()) if (r.ownerThread() != null) assertFalse(r.ownerThread().isEmpty());
    }

    // ------------------------------------------------------------------ 아이템 변환

    @Test
    void itemStackConvertsBothWaysWithoutNumericIds() {
        var items = core.world().itemRegistry();
        var api = new org.domi.furnace.api.item.ItemStack("diamond_sword", 1).withComponent("minecraft:damage", "5");
        var server = ApiConvert.item(api, items);
        assertEquals(1, server.count());
        var back = ApiConvert.item(server, items);
        assertEquals("minecraft:diamond_sword", back.type());
        assertEquals(1, back.amount());
        assertEquals(5, back.damage());
        assertTrue(ApiConvert.item(org.domi.furnace.server.entity.ItemStack.EMPTY, items).isEmpty());
        assertThrows(IllegalArgumentException.class, () -> ApiConvert.item(new org.domi.furnace.api.item.ItemStack("minecraft:no_item", 1), items));
    }

    /** 봇 시험(2026-11-06): 마법 부여 컴포넌트의 정규 값은 Map 이라 그대로 SNBT 로 쓰면 실패했다(/give 마법 부여 철퇴 + 드롭 구독 플러그인). */
    @Test
    void enchantedItemConvertsToApi() {
        var items = core.world().itemRegistry();
        var server = new org.domi.furnace.server.entity.ItemStack(items.idOf("minecraft:mace"), 1,
                org.domi.furnace.server.item.ComponentPatch.of(Map.of("minecraft:enchantments", Map.of("levels", Map.of("minecraft:wind_burst", 1)))));
        var api = ApiConvert.item(server, items);
        String ench = api.components().get("minecraft:enchantments");
        assertNotNull(ench);
        assertTrue(ench.contains("minecraft:wind_burst") && ench.contains("1"), ench);
        assertEquals(server.patch(), ApiConvert.item(api, items).patch());   // 되돌려도 같은 패치
    }

    // ------------------------------------------------------------------ 엔티티·이벤트

    /** 스폰 이벤트 도중(아직 레벨 목록에 오르기 전)에도 영속 데이터와 서버 엔티티를 바로 읽고 쓴다(Paper 와 같다). 다른 스레드는 여전히 거절된다. */
    @Test
    void entityIsWritableInsideItsSpawnEvent() throws Exception {
        List<String> log = new ArrayList<>();
        var key = org.domi.furnace.api.persistence.PersistentDataType.INTEGER;
        var seen = new org.domi.furnace.api.entity.Entity[1];
        host.eventsImpl().subscribe(plugin, EntitySpawnEvent.class, e -> {
            seen[0] = e.entity();
            assertTrue(e.entity().editPersistentDataNow(c -> c.set("t:x", key, 7)));
            log.add(host.internalsQuiet().entityNow(e.entity(), Object.class).getClass().getSimpleName());
        });
        Integer kept = core.world().submitAtChunk(C00, r -> {
            var level = r.level();
            var item = new ItemEntity(level, level.nextEntityId(), 8, -50, 8, new org.domi.furnace.server.entity.ItemStack(1, 1));
            assertTrue(level.addFreshEntity(item));
            return EntityHandle.of(host, item).persistentData().get("t:x", key);
        }).get(30, TimeUnit.SECONDS);
        assertEquals(7, kept);
        assertEquals(List.of("ItemEntity"), log);
        assertThrows(ThreadOwnershipException.class, () -> seen[0].editPersistentDataNow(c -> c.set("t:x", key, 8)));
        assertThrows(ThreadOwnershipException.class, () -> host.internalsQuiet().entityNow(seen[0], Object.class));
    }

    @Test
    void spawnDamageDeathEventsAndCancellation() throws Exception {
        List<String> log = new ArrayList<>();
        var bus = host.eventsImpl();
        bus.subscribe(plugin, EntitySpawnEvent.class, e -> {
            log.add("spawn:" + e.entity().type());
            if (e.entity().customName() != null) e.setCancelled(true);
        });
        bus.subscribe(plugin, EntityDamageEvent.class, e -> {
            log.add("damage:" + e.cause() + ":" + e.damage());
            if (e.damage() >= 100f) e.setCancelled(true);
        });
        bus.subscribe(plugin, EntityDeathEvent.class, e -> log.add("death:" + e.entity().type() + ":" + (e.entity().health() > 0)));

        Object[] out = core.world().submitAtChunk(C00, r -> {
            var level = r.level();
            Cow cow = new Cow(level, level.nextEntityId());
            cow.moveTo(8, -50, 8, 0, 0);
            boolean added = level.addFreshEntity(cow);
            Cow named = new Cow(level, level.nextEntityId());
            named.setCustomName(org.domi.furnace.api.text.Text.text("blocked"));
            boolean addedNamed = level.addFreshEntity(named);
            float h0 = cow.health();
            cow.hurt(org.domi.furnace.server.entity.Entity.Damage.GENERIC_KILL, 1000f);   // 취소(>=100)
            float h1 = cow.health();
            cow.kill();                                                                    // 취소 -> 살아 있다
            boolean aliveAfterCancel = !cow.isDeadOrDying();
            return new Object[] {added, addedNamed, h0 == h1, aliveAfterCancel};
        }).get(30, TimeUnit.SECONDS);
        assertEquals(true, out[0]);
        assertEquals(false, out[1], "EntitySpawnEvent 취소 = 월드에 넣지 않는다");
        assertEquals(true, out[2], "EntityDamageEvent 취소 = 체력 그대로");
        assertEquals(true, out[3]);
        assertTrue(log.contains("spawn:minecraft:cow"));
        assertTrue(log.stream().anyMatch(s -> s.startsWith("damage:minecraft:generic_kill") || s.startsWith("damage:")), log.toString());

        // 피해 값을 바꾸면 이후 계산에 쓰인다 + 죽음 이벤트
        bus.unregisterAll(plugin);
        bus.subscribe(plugin, EntityDeathEvent.class, e -> log.add("death:" + e.entity().type()));
        bus.subscribe(plugin, EntityDamageEvent.class, e -> e.setDamage(0f));
        Object[] out2 = core.world().submitAtChunk(C00, r -> {
            var level = r.level();
            Cow cow = new Cow(level, level.nextEntityId());
            cow.moveTo(8, -50, 8, 0, 0);
            level.addFreshEntity(cow);
            cow.hurt(new org.domi.furnace.server.entity.Entity.Damage("fall", false, false, false), 5f);
            boolean full = cow.health() == cow.maxHealth();
            bus.unregisterAll(plugin);
            bus.subscribe(plugin, EntityDeathEvent.class, e -> log.add("death:" + e.entity().type()));
            cow.kill();
            return new Object[] {full, cow.isDeadOrDying()};
        }).get(30, TimeUnit.SECONDS);
        assertEquals(true, out2[0], "setDamage(0) 면 체력이 줄지 않는다");
        assertEquals(true, out2[1]);
        assertTrue(log.contains("death:minecraft:cow"), log.toString());
    }

    /**
     * 몹 EntityDeathEvent(Paper 1.21.1): 죽을 때 나올 아이템(장비·안장)과 경험치가 실리고, 바꾼 목록대로 떨어진다.
     * 취소하면 죽지 않고 체력이 reviveHealth 가 되며 아이템이 하나도 안 나오고 장비·안장이 그대로 남는다.
     */
    @Test
    void entityDeathEventCarriesDropsAndCancelKeepsMobAliveWithGear() throws Exception {
        var bus = host.eventsImpl();
        List<String> log = new ArrayList<>();
        boolean[] cancel = {true};
        bus.subscribe(plugin, EntityDeathEvent.class, e -> {
            var names = new ArrayList<String>();
            for (var d : e.drops()) names.add(d.type() + "x" + d.amount());
            log.add(names + " exp=" + e.droppedExp() + " revive=" + e.reviveHealth());
            if (cancel[0]) {
                assertThrows(IllegalArgumentException.class, () -> e.reviveHealth(0f), "0 이하는 Paper 처럼 거부");
                e.setCancelled(true);
                e.reviveHealth(4f);
            } else {
                e.drops().removeIf(d -> d.type().equals("minecraft:saddle"));
                e.drops().add(new org.domi.furnace.api.item.ItemStack("minecraft:gold_ingot", 3));
                e.droppedExp(7);
            }
        });
        var helmet = new org.domi.furnace.server.entity.ItemStack(ItemContext.id("minecraft:item", "minecraft:diamond_helmet"), 1);
        Object[] out = core.world().submitAtChunk(C00, r -> {
            var level = r.level();
            var pig = new org.domi.furnace.server.entity.Pig(level, level.nextEntityId());
            pig.moveTo(8, -50, 8, 0, 0);
            level.addFreshEntity(pig);
            pig.setItemSlotAndDropWhenKilled(org.domi.furnace.server.entity.EquipmentSlot.SADDLE,   // 1.21.5: 안장은 장비 칸(플레이어가 씌우면 꼭 떨굼)
                    new org.domi.furnace.server.entity.ItemStack(ItemContext.id("minecraft:item", "minecraft:saddle"), 1));
            pig.setItemSlotAndDropWhenKilled(org.domi.furnace.server.entity.EquipmentSlot.HEAD, helmet);
            pig.kill();
            var box = new org.domi.furnace.server.entity.AABB(-8, -70, -8, 24, -30, 24);
            Object[] o = new Object[8];
            o[0] = !pig.isDeadOrDying() && !pig.isRemoved();
            o[1] = pig.health();
            o[2] = level.getEntitiesOfClass(ItemEntity.class, box, x -> true).size();
            o[3] = pig.getItemBySlot(org.domi.furnace.server.entity.EquipmentSlot.HEAD).equals(helmet) && pig.isSaddled();
            cancel[0] = false;
            var pig2 = new org.domi.furnace.server.entity.Pig(level, level.nextEntityId());
            pig2.moveTo(8, -50, 8, 0, 0);
            level.addFreshEntity(pig2);
            pig2.setSaddled(true);
            pig2.setItemSlotAndDropWhenKilled(org.domi.furnace.server.entity.EquipmentSlot.HEAD, helmet);
            pig2.kill();
            var names = new java.util.TreeMap<String, Integer>();
            for (var ie : level.getEntitiesOfClass(ItemEntity.class, box, x -> true)) {
                names.merge(core.world().itemRegistry().nameOf(ie.getItem().itemId()), ie.getItem().count(), Integer::sum);
            }
            o[4] = names;
            o[5] = pig2.isDeadOrDying();
            o[6] = level.getEntitiesOfClass(org.domi.furnace.server.entity.ExperienceOrb.class, box, x -> true).stream()
                    .mapToInt(x -> x.value() * Math.max(1, x.count())).sum();
            o[7] = pig2.getItemBySlot(org.domi.furnace.server.entity.EquipmentSlot.HEAD).isEmpty();
            return o;
        }).get(30, TimeUnit.SECONDS);
        assertEquals(true, out[0], "취소 → 살아 있다");
        assertEquals(4f, out[1], "reviveHealth");
        assertEquals(0, out[2], "취소 → 드롭 없음");
        assertEquals(true, out[3], "취소 → 투구·안장 그대로");
        assertEquals(2, log.size(), log.toString());
        assertTrue(log.get(0).contains("minecraft:diamond_helmetx1") && log.get(0).contains("minecraft:saddlex1"), log.toString());
        assertTrue(log.get(0).endsWith("exp=0 revive=10.0"), "플레이어가 잡지 않았으면 경험치 0, 되살릴 체력 기본 = 최대 체력: " + log);
        @SuppressWarnings("unchecked") var floor = (Map<String, Integer>) out[4];
        assertEquals(1, floor.get("minecraft:diamond_helmet"), floor.toString());
        assertEquals(3, floor.get("minecraft:gold_ingot"), floor.toString());
        assertNull(floor.get("minecraft:saddle"), "목록에서 뺀 안장은 안 나온다: " + floor);
        assertEquals(true, out[5]);
        assertEquals(7, out[6], "droppedExp(7) — 플레이어가 잡지 않아도 플러그인이 정한 양(CraftBukkit expToDrop)");
        assertEquals(true, out[7], "취소하지 않으면 떨군 투구 칸은 비운다");
    }

    /** 피해 계산 단계 이벤트: 플러그인 핸들·원인이 실리고, 바꾼 단계가 체력에 반영된다. 구독을 풀면 바닐라 계산. */
    @Test
    void damageCalculateEventExposesStagesAndAppliesChanges() throws Exception {
        List<String> log = new ArrayList<>();
        var bus = host.eventsImpl();
        bus.subscribe(plugin, org.domi.furnace.api.event.entity.EntityDamageCalculateEvent.class, e -> {
            log.add(e.entity().type() + ":" + e.cause() + ":" + e.base() + ":" + (e.attacker() == null ? "-" : e.attacker().type()));
            e.setBase(e.base() * 2f);
            e.skip(org.domi.furnace.api.event.entity.DamageStage.ARMOR);
        });
        Object[] out = core.world().submitAtChunk(C00, r -> {
            var level = r.level();
            Cow cow = new Cow(level, level.nextEntityId());
            cow.moveTo(8, -50, 8, 0, 0);
            level.addFreshEntity(cow);
            Cow attacker = new Cow(level, level.nextEntityId());
            attacker.moveTo(9, -50, 8, 0, 0);
            level.addFreshEntity(attacker);
            float h0 = cow.health();
            cow.hurtBy(new org.domi.furnace.server.entity.Entity.Damage("mob_attack", false, false, false), 3f, attacker);
            float lost = h0 - cow.health();
            bus.unregisterAll(plugin);
            Cow plain = new Cow(level, level.nextEntityId());
            plain.moveTo(10, -50, 8, 0, 0);
            level.addFreshEntity(plain);
            plain.hurt(new org.domi.furnace.server.entity.Entity.Damage("mob_attack", false, false, false), 3f);
            return new Object[] {lost, plain.maxHealth() - plain.health()};
        }).get(30, TimeUnit.SECONDS);
        assertEquals(6f, (float) out[0], 0f, "base 2배 + 방어력 건너뛰기");
        assertEquals(3f, (float) out[1], 0f, "구독 해제 뒤는 바닐라(소는 방어력 0)");
        assertEquals(List.of("minecraft:cow:minecraft:mob_attack:3.0:minecraft:cow"), log);
    }

    @Test
    void entityHandleMutationsRunOnOwningRegionAndRefreshSeesNewState() throws Exception {
        UUID[] id = new UUID[1];
        org.domi.furnace.api.entity.Entity[] handle = new org.domi.furnace.api.entity.Entity[1];
        core.world().submitAtChunk(C00, r -> {
            var level = r.level();
            Cow cow = new Cow(level, level.nextEntityId());
            cow.moveTo(8, -50, 8, 0, 0);
            level.addFreshEntity(cow);
            id[0] = cow.uuid();
            handle[0] = EntityHandle.of(host, cow);
            return null;
        }).get(30, TimeUnit.SECONDS);
        var living = assertInstanceOf(org.domi.furnace.api.entity.LivingEntity.class, handle[0]);
        assertEquals(id[0], living.uniqueId());
        assertEquals("minecraft:cow", living.type());
        assertEquals(10f, living.maxHealth());
        assertEquals(8.0, living.location().x());
        assertTrue(living.isValid());

        living.updateHealth(3f).get(10, TimeUnit.SECONDS);
        var fresh = (org.domi.furnace.api.entity.LivingEntity) living.refresh().get(10, TimeUnit.SECONDS);
        assertEquals(3f, fresh.health());
        assertEquals(10f, living.health(), "기존 핸들은 만든 시점 값 그대로(스냅샷)");

        assertTrue(living.teleport(new org.domi.furnace.api.world.Location("minecraft:overworld", 4, -50, 4)).get(10, TimeUnit.SECONDS));
        assertEquals(4.0, living.refresh().get(10, TimeUnit.SECONDS).location().x());
        assertFalse(living.teleport(new org.domi.furnace.api.world.Location("minecraft:the_nether", 4, 64, 4)).get(10, TimeUnit.SECONDS), "없는 월드로는 옮기지 않는다");
        assertTrue(living.teleport(new org.domi.furnace.api.world.Location("minecraft:overworld", 16 * 40, -50, 4)).get(10, TimeUnit.SECONDS),
                "다른 region 으로도 옮긴다(T-196 — 그 region 이 같은 객체를 이어 받는다)");
        assertEquals(16 * 40.0, living.refresh().get(10, TimeUnit.SECONDS).location().x(), "옛 핸들의 refresh 가 옮겨 간 region 에서 찾는다");

        assertTrue(living.remove().get(10, TimeUnit.SECONDS));
        assertNull(living.refresh().get(10, TimeUnit.SECONDS), "사라진 엔티티는 null");
        assertFalse(living.remove().get(10, TimeUnit.SECONDS));
    }

    /** H3: 동기판 spawnEntityNow·nearbyEntitiesNow·editPersistentDataNow — 소유 region 스레드에서만, 곧바로. */
    @Test
    void synchronousTwinsRunOnlyOnTheOwningThread() throws Exception {
        var w = api();
        var at = new org.domi.furnace.api.world.Location("minecraft:overworld", 8.5, -50, 8.5);
        assertThrows(ThreadOwnershipException.class, () -> w.spawnEntityNow("minecraft:cow", at), "비소유 스레드는 거부");
        assertThrows(ThreadOwnershipException.class, () -> w.nearbyEntitiesNow(at, 4), "비소유 스레드는 거부");
        var key = "furnace:mark";
        var cow = w.scheduler(new BlockPos(8, -50, 8)).submit(() -> {
            var e = w.spawnEntityNow("minecraft:cow", at);
            assertNotNull(e);
            assertEquals("minecraft:cow", e.type());
            assertTrue(w.nearbyEntitiesNow(at, 3).stream().anyMatch(n -> n.uniqueId().equals(e.uniqueId())), "방금 만든 소는 바로 보인다");
            assertTrue(w.nearbyEntitiesNow(new org.domi.furnace.api.world.Location("minecraft:overworld", 8.5, -50, 8.5), 0).size() <= 1);
            // 영속 데이터: 같은 스레드에서 쓰고 곧바로 읽는다
            assertTrue(e.editPersistentDataNow(c -> c.set(key, org.domi.furnace.api.persistence.PersistentDataType.STRING, "x")));
            var seen = new String[1];
            assertTrue(e.editPersistentDataNow(c -> seen[0] = c.get(key, org.domi.furnace.api.persistence.PersistentDataType.STRING)));
            assertEquals("x", seen[0]);
            return e;
        }).get(10, TimeUnit.SECONDS);
        assertThrows(ThreadOwnershipException.class, () -> cow.editPersistentDataNow(c -> {}), "비소유 스레드는 거부");
        var bad = assertThrows(ExecutionException.class, () -> w.scheduler(new BlockPos(8, -50, 8)).submit(() -> w.spawnEntityNow("minecraft:player", at)).get(10, TimeUnit.SECONDS));
        assertInstanceOf(IllegalArgumentException.class, bad.getCause(), "플레이어는 소환할 수 없다");
    }

    @Test
    void chunkLoadEventFiresOnOwningRegion() throws Exception {
        List<String> got = new java.util.concurrent.CopyOnWriteArrayList<>();
        host.eventsImpl().subscribe(plugin, ChunkLoadEvent.class, e -> got.add(e.world() + ":" + e.chunkX() + "," + e.chunkZ() + (e.newChunk() ? ":new" : "")));
        ChunkPos cp = new ChunkPos(2, 2);
        core.world().runAtChunk(cp, r -> r.loadChunk(cp));
        long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(30);
        while (got.isEmpty() && System.nanoTime() < end) Thread.sleep(20);
        assertEquals(List.of("minecraft:overworld:2,2:new"), got, "저장된 적 없는 청크는 새로 만든 것이다(A15-04)");
    }

    @Test
    void playerMoveDropAndPickupEventsCanCancel() throws Exception {
        var bus = host.eventsImpl();
        List<String> log = new ArrayList<>();
        bus.subscribe(plugin, PlayerDropItemEvent.class, e -> { log.add("drop:" + e.item().type()); e.setCancelled(true); });
        bus.subscribe(plugin, PlayerPickupItemEvent.class, e -> { log.add("pickup:" + e.item().type()); e.setCancelled(true); });
        Player p = new Player(core.world().entityIds().next(), UUID.randomUUID(), "A", new ConcurrentEmbeddedChannel());
        p.inventory(new PlayerInventory());
        p.applyMove(8.5, -60, 8.5, 0, 0, true);
        Object[] out = core.world().submitAtChunk(C00, r -> {
            r.adopt(p);
            var level = r.level();
            var stack = org.domi.furnace.server.block.B.stack("minecraft:dirt", 3);
            var dropped = r.playerDrop(p, stack, false, true);
            int inInv = 0;
            for (int s = 0; s < PlayerInventory.SIZE; s++) inInv += p.inventory().get(s).count();
            var item = new ItemEntity(level, level.nextEntityId(), 8.5, -59.5, 8.5, org.domi.furnace.server.block.B.stack("minecraft:stone", 2), 0, 0, 0);
            item.setNoPickUpDelay();
            level.addFreshEntity(item);
            item.playerTouch(p);
            return new Object[] {dropped, inInv, item.isRemoved()};
        }).get(30, TimeUnit.SECONDS);
        assertNull(out[0], "드롭 취소 = 바닥 아이템 없음");
        assertEquals(3, out[1], "취소하면 인벤토리로 돌아온다");
        assertEquals(false, out[2], "줍기 취소 = 아이템이 남는다");
        assertEquals(List.of("drop:minecraft:dirt", "pickup:minecraft:stone"), log);
    }

    /** Paper 순서: 시도 → 옛 PlayerPickupItemEvent → EntityPickupItemEvent. 시도 취소는 줍지 않고, 가득 차면 시도만 불리고 줍기 지연이 -1 이 된다. */
    @Test
    void pickupEventsFollowPaperOrderAndCancelStopsPickup() throws Exception {
        var bus = host.eventsImpl();
        List<String> log = new java.util.concurrent.CopyOnWriteArrayList<>();
        boolean[] cancelAttempt = {false};
        bus.subscribe(plugin, org.domi.furnace.api.event.player.PlayerAttemptPickupItemEvent.class, e -> {
            log.add("attempt:" + e.remaining());
            if (cancelAttempt[0]) e.setCancelled(true);
        });
        bus.subscribe(plugin, PlayerPickupItemEvent.class, e -> log.add("legacy:" + e.item().amount() + ":" + e.remaining()));
        bus.subscribe(plugin, org.domi.furnace.api.event.entity.EntityPickupItemEvent.class, e -> log.add("entity:" + e.remaining()));
        Player p = new Player(core.world().entityIds().next(), UUID.randomUUID(), "B", new ConcurrentEmbeddedChannel());
        p.inventory(new PlayerInventory());
        p.applyMove(8.5, -60, 8.5, 0, 0, true);
        Object[] out = core.world().submitAtChunk(C00, r -> {
            r.adopt(p);
            var level = r.level();
            var ok = new ItemEntity(level, level.nextEntityId(), 8.5, -59.5, 8.5, org.domi.furnace.server.block.B.stack("minecraft:stone", 2), 0, 0, 0);
            ok.setNoPickUpDelay();
            level.addFreshEntity(ok);
            ok.playerTouch(p);
            var denied = new ItemEntity(level, level.nextEntityId(), 8.5, -59.5, 8.5, org.domi.furnace.server.block.B.stack("minecraft:dirt", 2), 0, 0, 0);
            denied.setNoPickUpDelay();
            level.addFreshEntity(denied);
            cancelAttempt[0] = true;
            denied.playerTouch(p);
            cancelAttempt[0] = false;
            for (int s = 9; s <= 44; s++) if (p.inventory().get(s).isEmpty()) p.inventory().set(s, org.domi.furnace.server.block.B.stack("minecraft:bedrock", 1));
            var full = new ItemEntity(level, level.nextEntityId(), 8.5, -59.5, 8.5, org.domi.furnace.server.block.B.stack("minecraft:emerald", 2), 0, 0, 0);
            full.setNoPickUpDelay();
            level.addFreshEntity(full);
            full.playerTouch(p);
            return new Object[] {ok.isRemoved(), denied.isRemoved(), full.isRemoved(), full.pickupDelay()};
        }).get(30, TimeUnit.SECONDS);
        assertEquals(List.of("attempt:0", "legacy:2:0", "entity:0", "attempt:0", "attempt:2"), log);
        assertEquals(true, out[0]);
        assertEquals(false, out[1], "시도 취소 = 아이템이 남는다");
        assertEquals(false, out[2]);
        assertEquals(-1, out[3], "Paper: 한 개도 못 넣으면 줍기 지연이 -1");
    }

    /** Paper HangingBreakEvent: 맞아서 부서질 때 원인 ENTITY·부순 쪽, 취소하면 그대로, 취소하지 않으면 부서진다. */
    @Test
    void hangingBreakEventCancelKeepsFrameAndCarriesRemover() throws Exception {
        var bus = host.eventsImpl();
        List<String> log = new java.util.concurrent.CopyOnWriteArrayList<>();
        boolean[] cancel = {true};
        bus.subscribe(plugin, org.domi.furnace.api.event.hanging.HangingBreakEvent.class, e -> {
            log.add(e.cause() + ":" + (e.remover() != null));
            e.setCancelled(cancel[0]);
        });
        Player p = new Player(core.world().entityIds().next(), UUID.randomUUID(), "C", new ConcurrentEmbeddedChannel());
        p.inventory(new PlayerInventory());
        p.applyMove(8.5, -60, 8.5, 0, 0, true);
        Object[] out = core.world().submitAtChunk(C00, r -> {
            r.adopt(p);
            var level = r.level();
            var frame = new org.domi.furnace.server.entity.ItemFrame(level, level.nextEntityId(), new org.domi.furnace.server.block.Pos(9, -60, 9), 2, false);
            level.addFreshEntity(frame);
            frame.skipAttackInteraction(p);
            boolean keptWhenCancelled = !frame.isRemoved();
            cancel[0] = false;
            frame.skipAttackInteraction(p);
            return new Object[] {keptWhenCancelled, frame.isRemoved()};
        }).get(30, TimeUnit.SECONDS);
        assertEquals(true, out[0], "취소하면 액자가 남는다");
        assertEquals(true, out[1], "취소하지 않으면 부서진다");
        assertEquals(List.of("ENTITY:true", "ENTITY:true"), log);
    }

    /** Paper VehicleDamageEvent·VehicleDestroyEvent: 피해 취소는 수레를 그대로, 피해량 변경은 쌓이는 값에, 부수기 취소는 피해량을 40 으로 고정한다. */
    @Test
    void vehicleDamageAndDestroyEventsCancelAndCarryDamage() throws Exception {
        var bus = host.eventsImpl();
        List<String> log = new java.util.concurrent.CopyOnWriteArrayList<>();
        boolean[] cancelDamage = {true};
        boolean[] cancelDestroy = {true};
        bus.subscribe(plugin, org.domi.furnace.api.event.vehicle.VehicleDamageEvent.class, e -> {
            log.add("damage:" + e.damage() + ":" + (e.attacker() != null));
            if (cancelDamage[0]) e.setCancelled(true); else e.setDamage(5.0);
        });
        bus.subscribe(plugin, org.domi.furnace.api.event.vehicle.VehicleDestroyEvent.class, e -> {
            log.add("destroy");
            e.setCancelled(cancelDestroy[0]);
        });
        Player p = new Player(core.world().entityIds().next(), UUID.randomUUID(), "D", new ConcurrentEmbeddedChannel());
        p.inventory(new PlayerInventory());
        p.applyMove(8.5, -60, 8.5, 0, 0, true);
        Object[] out = core.world().submitAtChunk(C00, r -> {
            r.adopt(p);
            var level = r.level();
            var cart = new org.domi.furnace.server.entity.Minecart(level, level.nextEntityId());
            level.addFreshEntity(cart);
            boolean hurt1 = cart.hurtBy(org.domi.furnace.server.entity.Entity.Damage.playerAttack(p), 1.0F, p);
            float afterCancelled = cart.getDamage();
            cancelDamage[0] = false;
            cart.hurtBy(org.domi.furnace.server.entity.Entity.Damage.playerAttack(p), 1.0F, p);   // 피해량 5 로 바뀌어 50 > 40 → 부수기 이벤트(취소)
            float afterDestroyCancel = cart.getDamage();
            boolean keptAfterDestroyCancel = !cart.isRemoved();
            cancelDestroy[0] = false;
            cart.hurtBy(org.domi.furnace.server.entity.Entity.Damage.playerAttack(p), 1.0F, p);
            return new Object[] {hurt1, afterCancelled, afterDestroyCancel, keptAfterDestroyCancel, cart.isRemoved()};
        }).get(30, TimeUnit.SECONDS);
        assertEquals(false, out[0], "피해 취소 = false");
        assertEquals(0.0F, out[1], "피해 취소 = 피해량 그대로");
        assertEquals(40.0F, out[2], "부수기 취소 = 피해량 40 고정");
        assertEquals(true, out[3]);
        assertEquals(true, out[4], "취소하지 않으면 부서진다");
        assertEquals(List.of("damage:1.0:true", "damage:1.0:true", "destroy", "damage:1.0:true", "destroy"), log);
    }

    /** Paper PlayerItemFrameChangeEvent: 넣기(PLACE) 취소는 그대로, 아이템을 바꾸면 바뀐 것이 들어간다, 빼기(REMOVE)·돌리기(ROTATE)도 같은 이벤트. */
    @Test
    void itemFrameChangeEventCancelsAndReplacesItem() throws Exception {
        var bus = host.eventsImpl();
        List<String> log = new java.util.concurrent.CopyOnWriteArrayList<>();
        boolean[] cancel = {true};
        bus.subscribe(plugin, org.domi.furnace.api.event.player.PlayerItemFrameChangeEvent.class, e -> {
            log.add(e.action() + ":" + e.item().type());
            if (cancel[0]) e.setCancelled(true);
            else if (e.action() == org.domi.furnace.api.event.player.PlayerItemFrameChangeEvent.Action.PLACE) e.setItem(org.domi.furnace.api.item.ItemStack.of("minecraft:dirt"));
        });
        Player p = new Player(core.world().entityIds().next(), UUID.randomUUID(), "E", new ConcurrentEmbeddedChannel());
        p.inventory(new PlayerInventory());
        p.applyMove(8.5, -60, 8.5, 0, 0, true);
        Object[] out = core.world().submitAtChunk(C00, r -> {
            r.adopt(p);
            var level = r.level();
            p.inventory().set(p.inventory().heldWindowSlot(), org.domi.furnace.server.block.B.stack("minecraft:stone", 2));
            var frame = new org.domi.furnace.server.entity.ItemFrame(level, level.nextEntityId(), new org.domi.furnace.server.block.Pos(9, -60, 9), 2, false);
            level.addFreshEntity(frame);
            frame.interact(p, 0);
            boolean emptyAfterCancel = frame.getItem().isEmpty();
            cancel[0] = false;
            frame.interact(p, 0);
            String placed = org.domi.furnace.server.item.ItemTools.itemName(frame.getItem());
            int heldLeft = p.inventory().get(p.inventory().heldWindowSlot()).count();
            cancel[0] = true;
            int rot = frame.rotation();
            frame.interact(p, 0);
            boolean rotatedBlocked = frame.rotation() == rot;
            return new Object[] {emptyAfterCancel, placed, heldLeft, rotatedBlocked};
        }).get(30, TimeUnit.SECONDS);
        assertEquals(true, out[0], "넣기 취소 = 빈 액자");
        assertEquals("minecraft:dirt", out[1], "바꾼 아이템이 들어간다");
        assertEquals(1, out[2], "손에서는 한 개 줄어든다");
        assertEquals(true, out[3], "돌리기 취소 = 그대로");
        assertEquals(List.of("PLACE:minecraft:stone", "PLACE:minecraft:stone", "ROTATE:minecraft:dirt"), log);
    }

    /** /give 의 가짜 아이템(줍는 연출)은 CraftBukkit 처럼 PlayerDropItemEvent 를 부르지 않는다(SPIGOT-2942). */
    @Test
    void giveFakeDropDoesNotFireDropEvent() throws Exception {
        List<String> log = new java.util.concurrent.CopyOnWriteArrayList<>();
        host.eventsImpl().subscribe(plugin, PlayerDropItemEvent.class, e -> log.add("drop:" + e.item().type()));
        Player p = new Player(core.world().entityIds().next(), UUID.randomUUID(), "A", new ConcurrentEmbeddedChannel());
        p.inventory(new PlayerInventory());
        p.applyMove(8.5, -60, 8.5, 0, 0, true);
        Object fake = core.world().submitAtChunk(C00, r -> {
            r.adopt(p);
            var ie = r.playerDrop(p, org.domi.furnace.server.block.B.stack("minecraft:dirt", 1), false, false, false);
            r.playerDrop(p, org.domi.furnace.server.block.B.stack("minecraft:stone", 1), false, false);
            return ie;
        }).get(30, TimeUnit.SECONDS);
        assertNotNull(fake, "이벤트 없이도 아이템은 떨어진다");
        assertEquals(List.of("drop:minecraft:stone"), log);
    }

    @Test
    void playerMoveEventFiresForCheckedMoveAndCancelRestores() throws Exception {
        List<String> log = new ArrayList<>();
        host.eventsImpl().subscribe(plugin, PlayerMoveEvent.class, e -> {
            log.add(String.format("%.1f->%.1f", e.from().x(), e.to().x()));
            e.setCancelled(e.to().x() > 12);
        });
        Player p = new Player(core.world().entityIds().next(), UUID.randomUUID(), "A", new ConcurrentEmbeddedChannel());
        p.inventory(new PlayerInventory());
        p.applyMove(8.5, -60, 8.5, 0, 0, true);
        // processMoves 는 private — Region.tick 이 대기열을 비운다. 첫 샘플은 기준점(이벤트 없음)
        double[] anchorX = new double[1];
        core.world().submitAtChunk(C00, r -> {
            r.adopt(p);
            p.pushMove(8.5, -60, 8.5, true);
            p.pushMove(9.5, -60, 8.5, true);
            p.pushMove(13.5, -60, 8.5, true);
            r.tick();
            anchorX[0] = p.moveAnchor().x();
            return null;
        }).get(30, TimeUnit.SECONDS);
        assertEquals(List.of("8.5->9.5", "9.5->13.5"), log);
        assertEquals(9.5, anchorX[0], "취소된 이동은 기준점이 되지 않는다");
    }

    // ------------------------------------------------------------------ 후속 검토 반영

    @Test
    void passengerSpawnCancelIsAllOrNothingAndRestoresLevel() throws Exception {
        host.eventsImpl().subscribe(plugin, EntitySpawnEvent.class, e -> e.setCancelled(e.entity().customName() != null));
        Object[] out = core.world().submitAtChunk(C00, r -> {
            var level = r.level();
            Cow vehicle = new Cow(level, level.nextEntityId());
            vehicle.moveTo(8, -50, 8, 0, 0);
            var rider = new org.domi.furnace.server.entity.Zombie(level, level.nextEntityId());
            rider.moveTo(8, -50, 8, 0, 0);
            rider.setCustomName(org.domi.furnace.api.text.Text.text("no"));
            rider.startRiding(vehicle, true);
            boolean cancelled = level.addFreshEntityWithPassengers(vehicle);
            boolean vehicleIn = level.entities().contains(vehicle);
            boolean riderIn = level.entities().contains(rider);
            rider.setCustomName(null);
            boolean ok = level.addFreshEntityWithPassengers(vehicle);
            return new Object[] {cancelled, vehicleIn, riderIn, ok, level.entities().contains(vehicle), level.entities().contains(rider)};
        }).get(30, TimeUnit.SECONDS);
        assertEquals(false, out[0], "승객 하나라도 취소되면 전체 실패");
        assertEquals(false, out[1], "탈것도 들어가지 않는다");
        assertEquals(false, out[2]);
        assertEquals(true, out[3], "취소 사유가 사라지면 정상 추가");
        assertEquals(true, out[4]);
        assertEquals(true, out[5]);
    }

    @Test
    void cancelledMoveOnCheckedPathCorrectsOnceBypassingTeleportEvent() throws Exception {
        List<String> teleportEvents = new ArrayList<>();
        List<double[]> corrections = new java.util.concurrent.CopyOnWriteArrayList<>();
        int[] moveEvents = {0};
        host.eventsImpl().subscribe(plugin, PlayerMoveEvent.class, e -> { moveEvents[0]++; e.setCancelled(true); });
        host.eventsImpl().subscribe(plugin, org.domi.furnace.api.event.player.PlayerTeleportEvent.class, e -> { teleportEvents.add("tp"); e.setCancelled(true); });
        Player p = new Player(core.world().entityIds().next(), UUID.randomUUID(), "A", new ConcurrentEmbeddedChannel());
        p.inventory(new PlayerInventory());
        p.applyMove(8.5, -60, 8.5, 0, 0, true);
        p.teleporter(t -> { corrections.add(t); p.clearMoves(); });   // 연결이 하는 일: 보정을 보내고 대기열·hold 를 비운다
        Object[] out = core.world().submitAtChunk(C00, r -> {
            r.adopt(p);
            p.pushMove(8.5, -60, 8.5, true);   // 기준점
            p.pushCheckedMove(new org.domi.furnace.server.entity.PlayerMoveValidator.Check(true, false, 8.7, -60, 8.5, 0, 0), true);
            r.tick();
            double x1 = p.x();
            int c1 = corrections.size();
            r.tick();   // 이동 없음 — 보정이 되풀이되면 안 된다
            r.tick();
            return new Object[] {x1, c1, corrections.size(), p.moveRejectHold};
        }).get(30, TimeUnit.SECONDS);
        assertEquals(8.5, (double) out[0], 1e-9, "취소하면 서버 위치도 이전 자리로 돌아간다(검증기가 옮겨 둔 값을 되돌림)");
        assertEquals(1, (int) out[1], "보정은 정확히 한 번");
        assertEquals(1, (int) out[2], "무한 보정 루프 없음");
        assertEquals(false, out[3], "hold 는 연결이 대기열을 비울 때 풀린다");
        assertEquals(1, moveEvents[0]);
        assertTrue(teleportEvents.isEmpty(), "보정은 PlayerTeleportEvent 를 거치지 않는다(취소돼도 사라지지 않는다)");
        assertEquals(5, corrections.get(0).length, "회전까지 담은 보정");
        assertEquals(8.5, corrections.get(0)[0], 1e-9);
    }

    @Test
    void futureGetOnServerThreadIsRejected() throws Exception {
        var w = api();
        BlockPos pos = new BlockPos(1, 10, 1);
        Object r = w.scheduler(pos).submit(() -> {
            var pending = w.blockAt(new BlockPos(2, 10, 2));   // 이 작업이 끝난 뒤에야 돈다 -> 아직 미완료
            try {
                pending.get();
                return "no-throw";
            } catch (IllegalStateException e) {
                return "rejected";
            } catch (Exception e) {
                return e.toString();
            }
        }).get(10, TimeUnit.SECONDS);
        assertEquals("rejected", r, "region 스레드에서 미완료 Future 를 get() 하면 데드락이므로 거부");
        assertTrue(w.blockAt(new BlockPos(2, 10, 2)).get(10, TimeUnit.SECONDS).isPresent(), "일반 스레드에서는 기다릴 수 있다");
    }

    @Test
    void playerInventorySetRunsOnOwnerAndCancelledDeathListenerExceptionIsIsolated() throws Exception {
        Player p = new Player(core.world().entityIds().next(), UUID.randomUUID(), "A", new ConcurrentEmbeddedChannel());
        p.inventory(new PlayerInventory());
        p.applyMove(8.5, -60, 8.5, 0, 0, true);
        var inv = host.player(p).inventory();
        host.eventsImpl().subscribe(plugin, EntityDeathEvent.class, e -> { throw new IllegalStateException("리스너 고장"); });
        Object[] out = core.world().submitAtChunk(C00, r -> {
            r.adopt(p);
            r.tick();   // 소유 region 표시
            var f = inv.set(0, new org.domi.furnace.api.item.ItemStack("minecraft:dirt", 4));
            r.tick();
            var level = r.level();
            Cow cow = new Cow(level, level.nextEntityId());
            cow.moveTo(8, -50, 8, 0, 0);
            level.addFreshEntity(cow);
            cow.kill();
            return new Object[] {f.isDone() && !f.isCompletedExceptionally(), p.inventory().get(36).count(), cow.isDeadOrDying()};
        }).get(30, TimeUnit.SECONDS);
        assertEquals(true, out[0], "쓰기 Future 는 소유 스레드에서 완료");
        assertEquals(4, out[1]);
        assertEquals(true, out[2], "죽음 리스너 예외가 죽음 처리를 막지 않는다");
        assertEquals(4, inv.get(0).get(10, TimeUnit.SECONDS).amount());
        assertTrue(inv.set(99, org.domi.furnace.api.item.ItemStack.EMPTY).isCompletedExceptionally());
    }

    @Test
    void cancelledAirInteractResyncsHeldSlot() throws Exception {
        host.eventsImpl().subscribe(plugin, org.domi.furnace.api.event.player.PlayerInteractEvent.class, e -> e.setCancelled(true));
        EmbeddedChannel ch = new ConcurrentEmbeddedChannel();
        Player p = new Player(core.world().entityIds().next(), UUID.randomUUID(), "A", ch);
        PlayerInventory inv = new PlayerInventory();
        p.inventory(inv);
        inv.set(36, org.domi.furnace.server.block.B.stack("minecraft:dirt", 3));
        p.inventoryHost(new Player.InventoryHost() {
            public org.domi.furnace.server.entity.ItemStack slot(int w) { return inv.get(w); }
            public int selected() { return 0; }
            public void replace(int w, org.domi.furnace.server.entity.ItemStack expect, org.domi.furnace.server.entity.ItemStack now) { inv.replace(w, expect, now); }
            public int permissionLevel() { return 0; }
        });
        p.applyMove(8.5, -60, 8.5, 0, 0, true);
        core.world().submitAtChunk(C00, r -> {
            r.adopt(p);
            r.handleUseItem(p, 0, 1, 0f, 0f);
            return null;
        }).get(30, TimeUnit.SECONDS);
        ch.runPendingTasks();
        ch.flushOutbound();
        assertFalse(ch.outboundMessages().isEmpty(), "취소하면 손 슬롯을 다시 보내는 패킷이 나간다");
        assertEquals(3, inv.get(36).count(), "서버 아이템은 그대로");
    }
}

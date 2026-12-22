// 공개 API CustomEntities: 바탕 종류로 소환·틱/피해 걸개·저장 → 불러오기 다시 달기·등록한 플러그인이 없으면 보관·플러그인 꺼짐 뒤 떨어짐.
package org.domi.furnace.server.plugin;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.api.entity.custom.CustomEntity;
import org.domi.furnace.api.entity.custom.CustomEntityBehavior;
import org.domi.furnace.api.entity.custom.CustomEntityDamage;
import org.domi.furnace.api.nbt.NbtCompound;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.api.world.Location;
import org.domi.furnace.server.ServerCore;
import org.domi.furnace.server.TestPluginContexts;
import org.domi.furnace.server.TestServers;
import org.domi.furnace.server.data.TagRegistries;
import org.domi.furnace.server.entity.Entity;
import org.domi.furnace.server.entity.EntityHooks;
import org.domi.furnace.api.entity.custom.MoverType;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;
import org.domi.furnace.server.world.ChunkPos;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CustomEntitiesTest {

    private static final ChunkPos C00 = new ChunkPos(0, 0);
    private static final BlockPos AT = new BlockPos(8, -50, 8);

    @TempDir Path tmp;
    private FurnaceSchedulerImpl sched;
    private ServerCore core;
    private PluginHost host;
    private final TestPlugins.Gamma plugin = new TestPlugins.Gamma();
    private final List<String> log = new CopyOnWriteArrayList<>();

    @BeforeAll
    static void install() {
        ItemContext.install(new TagRegistries(RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
    }

    @BeforeEach
    void setUp() throws Exception {
        sched = new FurnaceSchedulerImpl(50_000_000L, 1);
        core = TestServers.core(tmp, sched);
        host = core.plugins();
        core.world().setRegistries(org.domi.furnace.server.world.BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt"),
                org.domi.furnace.server.world.ItemRegistry.load("items/" + GameVersion.RESOURCE_TAG + ".txt"));
        TestPluginContexts.init(plugin, host, "guards", tmp);
        plugin.setEnabled(true);
        core.world().submitAtChunk(C00, r -> r.chunkAtBlocking(C00)).get(30, TimeUnit.SECONDS);
    }

    @AfterEach
    void tearDown() throws Exception {
        host.close();
        sched.close();
        TestServers.drainIoPools();
    }

    /** 틱·피해 반감·데이터 저장을 기록하는 동작. */
    private final class Guard implements CustomEntityBehavior {
        int alerts;

        @Override public void attach(CustomEntity e, NbtCompound data) { alerts = data.getInt("alerts"); log.add("attach:" + alerts); }
        @Override public void spawn(CustomEntity e) { log.add("spawn:" + e.entity().type()); }
        @Override public void save(CustomEntity e, NbtCompound data) { data.putInt("alerts", alerts); }
        @Override public void tick(CustomEntity e) { log.add("tick"); e.tickDefault(); }
        @Override public void detach(CustomEntity e) { log.add("detach"); }

        @Override
        public boolean interact(CustomEntity e, org.domi.furnace.api.entity.Player p, org.domi.furnace.api.entity.Hand hand) {
            log.add("interact:" + p.name() + ":" + hand);
            return hand == org.domi.furnace.api.entity.Hand.MAIN_HAND;
        }

        @Override
        public boolean hurt(CustomEntity e, CustomEntityDamage d) {
            alerts++;
            log.add("hurt:" + d.type() + ":" + d.amount());
            return e.hurtDefault(d, d.amount() / 2);
        }
    }

    private <T> T onRegion(java.util.function.Supplier<T> task) throws Exception {
        return host.world("minecraft:overworld").scheduler(AT).submit(task::get).get(10, TimeUnit.SECONDS);
    }

    @Test
    void spawnsAsBaseTypeRunsHooksAndReattachesAfterLoad() throws Exception {
        var api = host.customEntities();
        var type = api.register(plugin, "guard", "zombie", Guard::new);
        assertEquals("guards:guard", type.key());
        assertEquals("minecraft:zombie", type.base());
        assertThrows(IllegalArgumentException.class, () -> api.register(plugin, "guard", "minecraft:zombie", Guard::new), "같은 키");
        assertThrows(IllegalArgumentException.class, () -> api.register(plugin, "npc", "minecraft:player", Guard::new), "플레이어는 바탕이 못 된다");

        var at = new Location("minecraft:overworld", 8.5, -50, 8.5);
        var level = new org.domi.furnace.server.block.ChunkLevel[1];
        var tag = onRegion(() -> {
            var h = api.spawnNow(type, at);
            assertEquals("minecraft:zombie", h.type(), "클라이언트·서버 모두 바탕 종류");
            var se = (Entity) host.internals().entityNow(h, Object.class);
            assertEquals(List.of("attach:0", "spawn:minecraft:zombie"), log, "처음 만들 때 attach 다음 spawn");
            assertSame(api.ofNow(h).orElseThrow().type(), type);

            se.tickEntry();
            assertTrue(log.contains("tick"), "바닐라 틱 자리에서 동작의 tick");
            float hp = ((org.domi.furnace.server.entity.LivingEntity) se).health();
            assertTrue(se.hurt(ApiDamage.of("generic", null), 4f));
            assertTrue(log.contains("hurt:minecraft:generic:4.0"));
            assertEquals(hp - 2f, ((org.domi.furnace.server.entity.LivingEntity) se).health(), 1e-4, "동작이 피해를 반으로");

            var saved = se.save();
            level[0] = se.level();
            se.setRemoved(Entity.RemovalReason.UNLOADED_TO_CHUNK);
            assertTrue(log.contains("detach"));
            return saved;
        });
        var pdc = (org.domi.furnace.server.net.io.nbt.NbtCompound) tag.tags().get("BukkitValues");
        assertEquals("guards:guard", pdc.tags().get(Entity.CUSTOM_TYPE), "종류 키는 영속 데이터에(Paper 로 옮겨도 남는다)");
        assertEquals("minecraft:zombie", tag.getString("id"));

        log.clear();
        onRegion(() -> {
            var loaded = org.domi.furnace.server.entity.Entities.load(level[0], tag);
            assertTrue(level[0].addFreshEntity(loaded));
            assertEquals(List.of("attach:1"), log, "불러오면 저장된 데이터로 attach, spawn 은 다시 안 부른다");
            assertInstanceOf(CustomEntityHooks.class, loaded.overrides);
            return null;
        });
    }

    @Test
    void unregisteredTypeStaysVanillaAndDisabledPluginDetaches() throws Exception {
        var api = host.customEntities();
        var type = api.register(plugin, "guard", "minecraft:zombie", Guard::new);
        var at = new Location("minecraft:overworld", 8.5, -50, 8.5);
        onRegion(() -> {
            var h = api.spawnNow(type, at);
            var se = (Entity) host.internals().entityNow(h, Object.class);
            api.removeAll(plugin);   // 플러그인 꺼짐
            log.clear();
            se.tickEntry();
            assertNull(se.overrides, "등록이 지워지면 다음 입구에서 떨어진다");
            assertEquals(List.of(), log, "꺼진 플러그인의 코드는 부르지 않는다");
            var saved = se.save();
            assertEquals("guards:guard", ((org.domi.furnace.server.net.io.nbt.NbtCompound) saved.tags().get("BukkitValues")).tags().get(Entity.CUSTOM_TYPE),
                    "키는 보관");
            se.setRemoved(Entity.RemovalReason.DISCARDED);
            var loaded = org.domi.furnace.server.entity.Entities.load(se.level(), saved);
            assertTrue(se.level().addFreshEntity(loaded));
            assertNull(loaded.overrides, "등록이 없으면 바닐라 바탕 종류 그대로");
            return null;
        });
    }

    /** move·rideTick 등은 재정의한 것만 걸린다. move 를 줄이면 그만큼만 가고, affectedByFluids 는 동작 값이다. */
    @Test
    void moveAndOtherHooksOnlyWhenOverridden() throws Exception {
        var api = host.customEntities();
        var slow = api.register(plugin, "slow", "minecraft:zombie", () -> new CustomEntityBehavior() {
            @Override public void move(CustomEntity e, MoverType mover, double dx, double dy, double dz) {
                log.add("move:" + mover);
                e.moveDefault(mover, dx / 2, dy / 2, dz / 2);
            }
            @Override public boolean affectedByFluids(CustomEntity e) { return false; }
        });
        var plain = api.register(plugin, "guard", "minecraft:zombie", Guard::new);
        var at = new Location("minecraft:overworld", 8.5, -50, 8.5);
        onRegion(() -> {
            var se = (org.domi.furnace.server.entity.LivingEntity) host.internals().entityNow(api.spawnNow(slow, at), Object.class);
            double x = se.x();
            se.move(Entity.MOVER_SELF, 1.0, 0, 0);
            assertEquals(x + 0.5, se.x(), 1e-6);
            assertEquals(List.of("move:SELF"), log);
            assertTrue(se.overrides.has(EntityHooks.AFFECTED_BY_FLUIDS));
            assertFalse(se.overrides.isAffectedByFluids());
            assertFalse(se.overrides.has(EntityHooks.RIDE_TICK) || se.overrides.has(EntityHooks.HANDLE_PORTAL));
            var other = (Entity) host.internals().entityNow(api.spawnNow(plain, at), Object.class);
            assertEquals(EntityHooks.TICK | EntityHooks.HURT, other.overrides.mask(), "재정의하지 않으면 바닐라 길 그대로");
            return null;
        });
    }

    @Test
    void interactTakesOverOnlyWhenBehaviorSaysSo() throws Exception {
        var api = host.customEntities();
        var type = api.register(plugin, "guard", "minecraft:zombie", Guard::new);
        var at = new Location("minecraft:overworld", 8.5, -50, 8.5);
        var p = new org.domi.furnace.server.entity.Player(core.world().entityIds().next(), java.util.UUID.randomUUID(), "A",
                new org.domi.furnace.server.ConcurrentEmbeddedChannel());
        onRegion(() -> {
            var se = (Entity) host.internals().entityNow(api.spawnNow(type, at), Object.class);
            assertTrue(se.overrides.interact(p, 0), "주 손: 동작이 다 처리");
            assertFalse(se.overrides.interact(p, 1), "보조 손: 바닐라 상호작용으로");
            assertTrue(log.contains("interact:A:MAIN_HAND") && log.contains("interact:A:OFF_HAND"));
            return null;
        });
    }

    @Test
    void registeringAttachesToAlreadyLoadedEntities() throws Exception {
        var api = host.customEntities();
        var at = new Location("minecraft:overworld", 8.5, -50, 8.5);
        var w = host.world("minecraft:overworld");
        // 등록 전에 불러온 엔티티(키만 있는 좀비)
        Entity plain = onRegion(() -> {
            var se = (Entity) host.internals().entityNow(w.spawnEntityNow("minecraft:zombie", at), Object.class);
            se.persistentData(true).putString(Entity.CUSTOM_TYPE, "guards:guard");
            return se;
        });
        var type = api.register(plugin, "guard", "minecraft:zombie", Guard::new);
        onRegion(() -> {   // 등록이 건 region 작업 뒤에 돈다
            assertInstanceOf(CustomEntityHooks.class, plain.overrides, "등록하면 이미 불러온 엔티티에 곧바로 붙는다");
            assertEquals(List.of("attach:0"), log);
            return null;
        });
        // 플러그인 다시 읽기: 지워진 등록의 걸개가 남은 엔티티는 새 등록으로 바꿔 단다
        api.removeAll(plugin);
        var old = plain.overrides;
        log.clear();
        api.register(plugin, "guard", "minecraft:zombie", Guard::new);
        onRegion(() -> {
            assertNotSame(old, plain.overrides);
            assertFalse(((CustomEntityHooks) plain.overrides).retired());
            assertEquals(List.of("attach:0"), log);
            return null;
        });
        assertNotNull(type);
    }
}

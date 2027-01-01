// 플러그인 API 3단계 이벤트: 스폰 하위 이벤트(투사체·아이템), 폭발(엔티티·블록), 투사체 적중, 길들이기, 번식, 대상 지정,
// 킥, 경험치 구슬, 레벨 변화, 서버 목록 핑. 패킷으로만 일어나는 것(웅크림·달리기·비행·칸·손 바꾸기)은 봇 시험(tools/bot-test/round4).
package org.domi.furnace.server.plugin;

import org.domi.furnace.api.GameVersion;
import static org.junit.jupiter.api.Assertions.*;

import io.netty.channel.embedded.EmbeddedChannel;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import org.domi.furnace.api.event.block.BlockExplodeEvent;
import org.domi.furnace.api.event.entity.EntityBreedEvent;
import org.domi.furnace.api.event.entity.EntityExplodeEvent;
import org.domi.furnace.api.event.entity.EntitySpawnEvent;
import org.domi.furnace.api.event.entity.EntityTameEvent;
import org.domi.furnace.api.event.entity.EntityPoseChangeEvent;
import org.domi.furnace.api.event.entity.EntityToggleSitEvent;
import org.domi.furnace.api.event.entity.EntityTargetEvent;
import org.domi.furnace.api.event.entity.ItemSpawnEvent;
import org.domi.furnace.api.event.entity.ProjectileHitEvent;
import org.domi.furnace.api.event.entity.ProjectileLaunchEvent;
import org.domi.furnace.api.event.player.PlayerExpChangeEvent;
import org.domi.furnace.api.event.player.PlayerKickEvent;
import org.domi.furnace.api.event.server.ServerListPingEvent;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.server.ServerCore;
import org.domi.furnace.server.TestServers;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockInfo;
import org.domi.furnace.server.block.Explosion;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.data.TagRegistries;
import org.domi.furnace.server.entity.Cow;
import org.domi.furnace.server.entity.ExperienceOrb;
import org.domi.furnace.server.entity.ItemEntity;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.entity.PlayerInventory;
import org.domi.furnace.server.entity.Snowball;
import org.domi.furnace.server.entity.Fox;
import org.domi.furnace.server.entity.Wolf;
import org.domi.furnace.server.entity.Zombie;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;
import org.domi.furnace.server.world.ChunkPos;
import org.domi.furnace.server.world.Region;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PluginApiStage3Test {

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
        plugin.setEnabled(true);
        core.world().submitAtChunk(C00, r -> r.chunkAtBlocking(C00)).get(30, TimeUnit.SECONDS);
    }

    @AfterEach
    void tearDown() throws Exception {
        host.eventsImpl().unregisterAll(plugin);
        host.close();
        sched.close();
        TestServers.drainIoPools();
    }

    private <T> T at(java.util.function.Function<Region, T> f) throws Exception {
        return core.world().submitAtChunk(C00, f).get(30, TimeUnit.SECONDS);
    }

    private <E extends org.domi.furnace.api.event.Event> void on(Class<E> type, java.util.function.Consumer<? super E> h) {
        host.eventsImpl().subscribe(plugin, type, h);
    }

    private Player player(double x, double y, double z) {
        Player p = new Player(core.world().entityIds().next(), UUID.randomUUID(), "A", new EmbeddedChannel());
        p.inventory(new PlayerInventory());
        p.vitals().env(core.vitalsEnv());
        p.applyMove(x, y, z, 0, 0, true);
        return p;
    }

    // ------------------------------------------------------------------ 스폰 하위 이벤트

    @Test
    void projectileAndItemSpawnAreSubEventsOfEntitySpawn() throws Exception {
        List<String> log = new CopyOnWriteArrayList<>();
        on(EntitySpawnEvent.class, e -> log.add("spawn:" + e.getClass().getSimpleName() + ":" + e.entity().type()));
        on(ProjectileLaunchEvent.class, e -> {
            log.add("launch:" + e.entity().type());
            e.setCancelled(true);
        });
        on(ItemSpawnEvent.class, e -> log.add("item:" + e.entity().type()));
        boolean[] added = at(r -> {
            var level = r.level();
            Snowball s = new Snowball(level, level.nextEntityId());
            s.moveTo(8, -50, 8, 0, 0);
            boolean snow = level.addFreshEntity(s);
            var item = new ItemEntity(level, level.nextEntityId(), 8, -50, 8, B.stack("minecraft:stick", 1));
            boolean it = level.addFreshEntity(item);
            Cow cow = new Cow(level, level.nextEntityId());
            cow.moveTo(8, -50, 8, 0, 0);
            boolean c = level.addFreshEntity(cow);
            return new boolean[] {snow, it, c};
        });
        assertFalse(added[0], "ProjectileLaunchEvent 취소면 넣지 않는다");
        assertTrue(added[1]);
        assertTrue(added[2]);
        assertTrue(log.contains("launch:minecraft:snowball"));
        assertTrue(log.contains("spawn:ProjectileLaunchEvent:minecraft:snowball"), "EntitySpawnEvent 구독자도 투사체를 받는다: " + log);
        assertTrue(log.contains("item:minecraft:item"));
        assertTrue(log.contains("spawn:ItemSpawnEvent:minecraft:item"));
        assertTrue(log.contains("spawn:CreatureSpawnEvent:minecraft:cow"), "생물은 EntitySpawnEvent 의 하위 CreatureSpawnEvent 로 온다: " + log);
        assertFalse(log.contains("item:minecraft:cow"));
    }

    // ------------------------------------------------------------------ 발사체 던지기·겉날개 부스트(Paper)

    /** PlayerLaunchProjectileEvent: 쏜 직후 월드에 넣기 전에 불리고, 취소하면 던지지 않고, consumeItem 을 끄면 던져도 아이템이 남는다. */
    @Test
    void launchEventCanCancelOrKeepTheItem() throws Exception {
        int[] mode = {1};   // 1 취소, 2 소모 안 함, 3 그대로
        List<String> log = new CopyOnWriteArrayList<>();
        on(org.domi.furnace.api.event.player.PlayerLaunchProjectileEvent.class, e -> {
            log.add(e.projectile().type() + ":" + e.item().type());
            if (mode[0] == 1) e.setCancelled(true);
            if (mode[0] == 2) e.consumeItem(false);
        });
        Player p = player(8.5, -60, 8.5);
        int[] count = new int[3];
        boolean[] added = new boolean[3];
        at(r -> {
            r.adopt(p);
            var actor = new org.domi.furnace.server.block.PlayerActor(p);
            for (int i = 1; i <= 3; i++) {
                mode[0] = i;
                var res = org.domi.furnace.server.block.ItemUse.use(r.level(), actor, 0, B.stack("minecraft:snowball", 5));
                count[i - 1] = left(res, 5);
                added[i - 1] = res != org.domi.furnace.server.block.InteractionResult.FAIL;
            }
            return null;
        });
        assertEquals(List.of("minecraft:snowball:minecraft:snowball", "minecraft:snowball:minecraft:snowball", "minecraft:snowball:minecraft:snowball"), log);
        assertEquals(5, count[0], "취소하면 소모 없음");
        assertFalse(added[0], "취소하면 FAIL");
        assertEquals(5, count[1], "consumeItem 을 끄면 아이템이 남는다");
        assertTrue(added[1]);
        assertEquals(4, count[2], "그대로면 하나 줄어든다");
    }

    /** 쓴 뒤 손에 남는 개수: 결과가 바뀐 스택을 들고 있지 않으면 쓰기 전 그대로. */
    private static int left(org.domi.furnace.server.block.InteractionResult r, int before) {
        return r instanceof org.domi.furnace.server.block.InteractionResult.Success s && s.heldItemTransformedTo() != null ? s.heldItemTransformedTo().count() : before;
    }

    /** PlayerElytraBoostEvent: 겉날개로 나는 중 폭죽을 쓰면 만든 직후 월드에 넣기 전에 불리고, 취소하면 넣지 않고, consumeItem 을 끄면 남는다. */
    @Test
    void elytraBoostEventCanCancelOrKeepTheItem() throws Exception {
        int[] mode = {1};
        List<String> log = new CopyOnWriteArrayList<>();
        on(org.domi.furnace.api.event.player.PlayerElytraBoostEvent.class, e -> {
            log.add(e.firework().type() + ":" + e.hand());
            if (mode[0] == 1) e.setCancelled(true);
            if (mode[0] == 2) e.consumeItem(false);
        });
        Player p = player(8.5, -60, 8.5);
        p.setFallFlying(true);
        int[] count = new int[3];
        at(r -> {
            r.adopt(p);
            var actor = new org.domi.furnace.server.block.PlayerActor(p);
            for (int i = 1; i <= 3; i++) {
                mode[0] = i;
                count[i - 1] = left(org.domi.furnace.server.block.ItemUse.use(r.level(), actor, 0, B.stack("minecraft:firework_rocket", 5)), 5);
            }
            return null;
        });
        assertEquals(3, log.size());
        assertEquals("minecraft:firework_rocket:MAIN_HAND", log.get(0));
        assertEquals(5, count[0]);
        assertEquals(5, count[1]);
        assertEquals(4, count[2]);
    }

    // ------------------------------------------------------------------ 구성 단계 서버 링크(Paper PlayerLinksSendEvent)

    /** 이 접속자에게 보낼 링크 사본을 플러그인이 바꾼다 — 서버 전체 목록은 그대로. 구독자가 없으면 받은 목록 그대로. */
    @Test
    void linksSendEventLetsPluginChangeTheListForOnePlayer() throws Exception {
        var base = java.util.List.of(org.domi.furnace.api.net.ServerLinks.Link.known(org.domi.furnace.api.net.ServerLinks.KnownType.WEBSITE, java.net.URI.create("https://a.example")));
        Player p = player(8.5, -60, 8.5);
        assertSame(base, host.gameEvents().playerLinksSend(p, base), "구독자가 없으면 그대로");
        List<String> seen = new CopyOnWriteArrayList<>();
        on(org.domi.furnace.api.event.player.PlayerLinksSendEvent.class, e -> {
            seen.add(e.player().name() + ":" + e.links().size());
            var more = new java.util.ArrayList<>(e.links());
            more.add(org.domi.furnace.api.net.ServerLinks.Link.known(org.domi.furnace.api.net.ServerLinks.KnownType.SUPPORT, java.net.URI.create("https://b.example")));
            e.links(more);
        });
        var out = host.gameEvents().playerLinksSend(p, base);
        assertEquals(1, seen.size());
        assertTrue(seen.get(0).endsWith(":1"), "받은 목록은 서버 목록의 사본(링크 1개)");
        assertEquals(2, out.size());
        assertEquals(1, base.size(), "서버 목록은 그대로");
    }

    /** Paper BeaconBlockEntity.setRemoved: 신호기를 치우면 BeaconDeactivatedEvent(점검 주기와 상관없이) — 한 번만. */
    @Test
    void removingABeaconFiresDeactivatedOnce() throws Exception {
        List<String> log = new CopyOnWriteArrayList<>();
        on(org.domi.furnace.api.event.block.BeaconDeactivatedEvent.class, e -> log.add(e.world() + "@" + e.pos()));
        at(r -> {
            var pos = new Pos(8, -50, 8);
            r.level().setBlock(pos, B.defaultState("minecraft:beacon"), 3);
            r.level().setBlock(pos, B.defaultState("minecraft:air"), 3);
            return null;
        });
        assertEquals(1, log.size(), "신호기를 치우면 한 번 알린다: " + log);
    }

    // ------------------------------------------------------------------ 폭발

    private static final int STONE = B.defaultState("minecraft:stone");
    private static final int DIRT = B.defaultState("minecraft:dirt");

    private void fillStone(Region r, int cx, int cy, int cz) {
        for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) for (int dz = -1; dz <= 1; dz++) {
            r.level().setBlock(new Pos(cx + dx, cy + dy, cz + dz), DIRT, 3);
        }
    }

    @Test
    void entityExplodeCanEditListAndCancel() throws Exception {
        List<String> log = new CopyOnWriteArrayList<>();
        List<BlockPos> rest = new CopyOnWriteArrayList<>();
        Pos keep = new Pos(8, -50, 8);
        on(EntityExplodeEvent.class, e -> {
            log.add(e.entity().type() + ":" + e.location().y());
            assertTrue(e.blocks().remove(new BlockPos(8, -50, 8)), "중심 칸이 목록에 있다");
            rest.addAll(e.blocks());
        });
        boolean[] res = at(r -> {
            fillStone(r, 8, -50, 8);
            Zombie z = new Zombie(r.level(), r.level().nextEntityId());
            z.moveTo(8.5, -50, 8.5, 0, 0);
            r.level().addFreshEntity(z);
            r.level().explode(z, 8.5, -49.5, 8.5, 4.0F, false, Explosion.BlockInteraction.DESTROY);
            boolean kept = r.level().getBlockState(keep) == DIRT;
            boolean othersGone = true;
            for (BlockPos b : rest) othersGone &= BlockInfo.get().isAir(r.level().getBlockState(new Pos(b.x(), b.y(), b.z())));
            return new boolean[] {kept, othersGone};
        });
        assertEquals(List.of("minecraft:zombie:-49.5"), log);
        assertFalse(rest.isEmpty(), "중심 말고도 부서질 칸이 있다");
        assertTrue(res[0], "목록에서 뺀 칸은 남는다");
        assertTrue(res[1], "목록의 나머지는 부서진다");

        host.eventsImpl().unregisterAll(plugin);
        on(EntityExplodeEvent.class, e -> e.setCancelled(true));
        boolean allKept = at(r -> {
            fillStone(r, 3, -50, 12);
            Zombie z = new Zombie(r.level(), r.level().nextEntityId());
            z.moveTo(3.5, -50, 12.5, 0, 0);
            r.level().addFreshEntity(z);
            r.level().explode(z, 3.5, -49.5, 12.5, 4.0F, false, Explosion.BlockInteraction.DESTROY);
            return r.level().getBlockState(new Pos(3, -49, 12)) == DIRT && r.level().getBlockState(new Pos(3, -50, 12)) == DIRT;
        });
        assertTrue(allKept, "취소하면 하나도 부서지지 않는다");
    }

    @Test
    void blockExplodeNamesTheBedAndKeepEntityExplodeQuiet() throws Exception {
        List<String> log = new CopyOnWriteArrayList<>();
        on(BlockExplodeEvent.class, e -> {
            log.add(e.blockType() + "@" + e.pos());
            e.setCancelled(true);
        });
        on(EntityExplodeEvent.class, e -> log.add("entity"));
        boolean kept = at(r -> {
            fillStone(r, 8, -50, 8);
            int bed = B.defaultState("minecraft:red_bed");
            r.level().explodeBadRespawnPoint(8.5, -48.5, 8.5, null, 0.0F, bed);
            return r.level().getBlockState(new Pos(8, -49, 8)) == DIRT;
        });
        assertEquals(List.of("minecraft:red_bed@" + new BlockPos(8, -49, 8)), log);
        assertTrue(kept);
    }

    /** Paper Explosion.explode: 생물 밀림마다 EntityKnockbackEvent(EXPLOSION) — 바꾸면 그 벡터, 취소하면 밀리지 않는다. 원인 둘은 폭발 엔티티(Bukkit)·피해 원인 없으면 폭발 엔티티(Paper). */
    @Test
    void explosionKnockbackEventChangesOrCancelsThePush() throws Exception {
        List<String> log = new CopyOnWriteArrayList<>();
        on(org.domi.furnace.api.event.entity.EntityKnockbackEvent.class, e -> {
            log.add(e.cause() + ":" + e.entity().type() + ":" + (e.attacker() == null ? "-" : e.attacker().type()) + ":" + (e.damager() == null ? "-" : e.damager().type()));
            if (e.knockback()[0] > 0) e.setKnockback(0.0, 2.0, 0.0);   // 동쪽 소: 위로만
            else e.setCancelled(true);                                  // 서쪽 소: 취소
        });
        double[][] v = at(r -> {
            var level = r.level();
            Cow east = new Cow(level, level.nextEntityId());
            east.moveTo(11.5, -50, 8.5, 0, 0);
            level.addFreshEntity(east);
            Cow west = new Cow(level, level.nextEntityId());
            west.moveTo(5.5, -50, 8.5, 0, 0);
            level.addFreshEntity(west);
            Cow tnt = new Cow(level, level.nextEntityId());   // 폭발 엔티티(밀림 대상에서 빠지지 않게 다른 자리)
            tnt.moveTo(8.5, -40, 8.5, 0, 0);
            level.addFreshEntity(tnt);
            east.setDeltaMovement(0, 0, 0);
            west.setDeltaMovement(0, 0, 0);
            level.explode(tnt, 8.5, -49.5, 8.5, 2.0F, false, Explosion.BlockInteraction.KEEP);
            return new double[][] {{east.vx(), east.vy(), east.vz()}, {west.vx(), west.vy(), west.vz()}};
        });
        assertEquals(List.of("EXPLOSION:minecraft:cow:minecraft:cow:minecraft:cow", "EXPLOSION:minecraft:cow:minecraft:cow:minecraft:cow"), log);
        assertArrayEquals(new double[] {0.0, 2.0, 0.0}, v[0], 0.0);
        assertArrayEquals(new double[] {0.0, 0.0, 0.0}, v[1], 0.0);
    }

    // ------------------------------------------------------------------ 투사체 적중

    /** Paper ProjectileCollideEvent: 엔티티에 맞으면 먼저 불리고, 취소하면 뒤이은 ProjectileHitEvent 가 취소된 채 시작한다. */
    @Test
    void cancelledCollideCancelsTheHit() throws Exception {
        List<String> log = new CopyOnWriteArrayList<>();
        on(org.domi.furnace.api.event.entity.ProjectileCollideEvent.class, e -> {
            log.add("collide " + e.collidedWith().type());
            e.setCancelled(true);
        });
        on(ProjectileHitEvent.class, e -> log.add("hit " + e.hitEntity().type() + " " + e.isCancelled()));
        boolean alive = at(r -> {
            var cow = new Cow(r.level(), r.level().nextEntityId());
            cow.moveTo(8.5, -45, 8.5, 0, 0);
            r.level().addFreshEntity(cow);
            Snowball s = new Snowball(r.level(), r.level().nextEntityId());
            s.moveTo(8.5, -43.0, 8.5, 0, 0);
            s.setDeltaMovement(0, -1.0, 0);
            r.level().addFreshEntity(s);
            s.tick();
            return !s.isRemoved();
        });
        assertEquals(List.of("collide minecraft:cow", "hit minecraft:cow true"), log);
        assertTrue(alive);
    }

    @Test
    void projectileHitCancelLetsSnowballFlyOn() throws Exception {
        List<String> log = new CopyOnWriteArrayList<>();
        on(ProjectileHitEvent.class, e -> {
            log.add(e.entity().type() + ":" + (e.hitBlock() == null ? "-" : e.hitBlock().type() + "/" + e.hitFace()));
            e.setCancelled(true);
        });
        boolean alive = at(r -> {
            r.level().setBlock(new Pos(8, -45, 8), STONE, 3);
            Snowball s = new Snowball(r.level(), r.level().nextEntityId());
            s.moveTo(8.5, -43.5, 8.5, 0, 0);
            s.setDeltaMovement(0, -1.0, 0);
            r.level().addFreshEntity(s);
            for (int i = 0; i < 3; i++) s.tick();
            return !s.isRemoved();
        });
        assertFalse(log.isEmpty());
        assertEquals("minecraft:snowball:minecraft:stone/up", log.get(0));
        assertTrue(alive, "취소하면 눈덩이가 사라지지 않는다");

        host.eventsImpl().unregisterAll(plugin);
        boolean gone = at(r -> {
            Snowball s = new Snowball(r.level(), r.level().nextEntityId());
            s.moveTo(8.5, -43.5, 8.5, 0, 0);
            s.setDeltaMovement(0, -1.0, 0);
            r.level().addFreshEntity(s);
            for (int i = 0; i < 3; i++) s.tick();
            return s.isRemoved();
        });
        assertTrue(gone, "구독자가 없으면 맞고 사라진다");
    }

    // ------------------------------------------------------------------ 길들이기·번식·대상

    @Test
    void tameCancelKeepsWolfWild() throws Exception {
        List<String> log = new CopyOnWriteArrayList<>();
        on(EntityTameEvent.class, e -> {
            log.add(e.entity().type() + ":" + e.owner().name());
            e.setCancelled(true);
        });
        Player p = player(8.5, -60, 8.5);
        p.vitals().setGameMode(org.domi.furnace.server.world.GameMode.CREATIVE);   // 뼈가 줄지 않는다
        boolean tamed = at(r -> {
            r.adopt(p);
            Wolf w = new Wolf(r.level(), r.level().nextEntityId());
            w.moveTo(9, -60, 9, 0, 0);
            r.level().addFreshEntity(w);
            var bone = B.stack("minecraft:bone", 1);
            for (int i = 0; i < 40; i++) w.interact(p, 0, bone, r);
            return w.isTame();
        });
        assertFalse(log.isEmpty(), "40번 중 한 번은 확률에 성공한다");
        assertEquals("minecraft:wolf:A", log.get(0));
        assertFalse(tamed, "취소하면 길들지 않는다");
    }

    @Test
    void toggleSitCancelKeepsPoseAndLoadDoesNotFire() throws Exception {
        List<String> log = new CopyOnWriteArrayList<>();
        on(EntityToggleSitEvent.class, e -> {
            log.add(e.entity().type() + ":" + e.sitting());
            e.setCancelled(true);
        });
        boolean[] res = at(r -> {
            Wolf w = new Wolf(r.level(), r.level().nextEntityId());
            w.moveTo(9, -60, 9, 0, 0);
            r.level().addFreshEntity(w);
            w.setInSittingPose(true);                 // Paper: 이벤트 → 취소 → 그대로
            boolean wolfCancelled = w.isInSittingPose();
            w.setInSittingPose(true, false);          // 이벤트 없이 앉는다
            boolean wolfQuiet = w.isInSittingPose();
            var tag = w.saveWithoutId(new org.domi.furnace.server.net.io.nbt.NbtCompound());
            tag.putBoolean("Sitting", true);         // 저장된 앉으라는 명령(orderedToSit)
            Wolf loaded = new Wolf(r.level(), r.level().nextEntityId());
            loaded.load(tag);                         // 불러오기는 이벤트를 내지 않는다
            Fox f = new Fox(r.level(), r.level().nextEntityId());
            f.moveTo(10, -60, 10, 0, 0);
            r.level().addFreshEntity(f);
            f.setSitting(true);
            boolean foxCancelled = f.isSitting();
            f.setSitting(true, false);
            return new boolean[] {wolfCancelled, wolfQuiet, loaded.isInSittingPose(), foxCancelled, f.isSitting()};
        });
        assertEquals(List.of("minecraft:wolf:true", "minecraft:fox:true"), log, "한 인자 꼴만 이벤트를 낸다");
        assertFalse(res[0], "취소하면 늑대가 앉지 않는다");
        assertTrue(res[1], "이벤트 없는 꼴은 앉는다");
        assertTrue(res[2], "불러온 늑대는 저장된 앉음 그대로");
        assertFalse(res[3], "취소하면 여우가 앉지 않는다");
        assertTrue(res[4], "이벤트 없는 꼴은 여우도 앉는다");
    }

    @Test
    void poseChangeEventAndFixedPose() throws Exception {
        List<String> log = new CopyOnWriteArrayList<>();
        on(EntityPoseChangeEvent.class, e -> log.add(e.entity().pose() + ">" + e.pose()));
        int[] res = at(r -> {
            Cow c = new Cow(r.level(), r.level().nextEntityId());
            c.moveTo(11, -60, 11, 0, 0);
            r.level().addFreshEntity(c);
            c.setPose(org.domi.furnace.server.entity.Entity.POSE_SITTING);       // 이벤트 → 바뀜
            c.setPose(org.domi.furnace.server.entity.Entity.POSE_SITTING);       // 같은 자세: 이벤트 없음
            c.fixedPose = true;
            c.setPose(org.domi.furnace.server.entity.Entity.POSE_STANDING);      // 고정: 그대로, 이벤트 없음
            int fixed = c.getPose();
            c.fixedPose = false;
            c.setPose(org.domi.furnace.server.entity.Entity.POSE_STANDING);
            return new int[] {fixed, c.getPose()};
        });
        assertEquals(List.of("STANDING>SITTING", "SITTING>STANDING"), log, "바뀔 때만, 고정이면 내지 않는다(엔티티는 바뀌기 전 자세)");
        assertEquals(org.domi.furnace.server.entity.Entity.POSE_SITTING, res[0], "고정된 자세는 setPose 로 안 바뀐다");
        assertEquals(org.domi.furnace.server.entity.Entity.POSE_STANDING, res[1]);
    }

    @Test
    void breedCancelKeepsParentsInLoveAndNoChild() throws Exception {
        List<String> log = new CopyOnWriteArrayList<>();
        on(EntityBreedEvent.class, e -> {
            log.add(e.entity().type() + ":" + e.mother().type() + ":" + e.father().type() + ":" + (e.breeder() == null));
            e.setCancelled(true);
        });
        Object[] res = at(r -> {
            var level = r.level();
            Cow a = new Cow(level, level.nextEntityId());
            a.moveTo(8, -60, 8, 0, 0);
            Cow b = new Cow(level, level.nextEntityId());
            b.moveTo(9, -60, 8, 0, 0);
            level.addFreshEntity(a);
            level.addFreshEntity(b);
            a.setInLove(null);
            b.setInLove(null);
            int before = level.entities().size();
            a.spawnChildFromBreeding(level, b);
            return new Object[] {a.isInLove() && b.isInLove(), level.entities().size() - before};
        });
        assertEquals(List.of("minecraft:cow:minecraft:cow:minecraft:cow:true"), log);
        assertEquals(true, res[0], "취소하면 사랑 상태가 남는다");
        assertEquals(0, res[1], "새끼가 없다");
    }

    @Test
    void breedEventCarriesFoodAndExperienceAndHandlerCanChangeIt() throws Exception {
        List<String> log = new CopyOnWriteArrayList<>();
        on(EntityBreedEvent.class, e -> {
            log.add(e.bredWith() == null ? "null" : e.bredWith().type());
            e.setExperience(5);
        });
        int[] res = at(r -> {
            var level = r.level();
            Cow a = new Cow(level, level.nextEntityId());
            a.moveTo(8, -60, 8, 0, 0);
            Cow b = new Cow(level, level.nextEntityId());
            b.moveTo(9, -60, 8, 0, 0);
            level.addFreshEntity(a);
            level.addFreshEntity(b);
            a.setInLove(null, B.stack("minecraft:wheat", 1));
            b.setInLove(null);
            a.spawnChildFromBreeding(level, b);
            int xp = 0;
            for (var o : level.getEntitiesOfClass(ExperienceOrb.class, org.domi.furnace.server.entity.AABB.of(0, -70, 0, 20, -50, 20), t -> true)) xp += o.value();
            return new int[] {xp};
        });
        assertEquals(List.of("minecraft:wheat"), log, "사랑 모드로 만든 먹이가 실린다");
        assertEquals(5, res[0], "처리기가 바꾼 경험치로 구슬이 나온다");
    }

    @Test
    void targetEventFiresOnChangeOnlyAndCancelKeepsOldTarget() throws Exception {
        List<String> log = new CopyOnWriteArrayList<>();
        boolean[] cancel = {false};
        org.domi.furnace.api.entity.Entity[] redirect = {null};
        on(EntityTargetEvent.class, e -> {
            log.add(e.entity().type() + "->" + (e.target() == null ? "null" : e.target().type()) + ":" + e.reason());
            e.setCancelled(cancel[0]);
            if (redirect[0] != null) e.target(redirect[0]);
        });
        Object[] res = at(r -> {
            var level = r.level();
            Zombie z = new Zombie(level, level.nextEntityId());
            z.moveTo(8, -60, 8, 0, 0);
            Cow c = new Cow(level, level.nextEntityId());
            c.moveTo(10, -60, 8, 0, 0);
            Cow c2 = new Cow(level, level.nextEntityId());
            c2.moveTo(12, -60, 8, 0, 0);
            level.addFreshEntity(z);
            level.addFreshEntity(c);
            level.addFreshEntity(c2);
            boolean first = z.setTarget(c);
            boolean same = z.setTarget(c);   // 같은 대상: 묻지 않고 false(Paper)
            cancel[0] = true;
            boolean cleared = z.setTarget(null);
            boolean keptOld = z.getTarget() == c;
            cancel[0] = false;
            boolean reason = z.setTarget(null, EntityTargetEvent.TargetReason.CUSTOM, true);
            redirect[0] = EntityHandle.of(core.plugins(), c2);
            boolean redirected = z.setTarget(c, EntityTargetEvent.TargetReason.CLOSEST_ENTITY, true);
            String now = z.getTarget() == c2 ? "c2" : "?";
            boolean silent = z.setTarget(c, EntityTargetEvent.TargetReason.CUSTOM, false);
            return new Object[] {first, same, cleared, keptOld, reason, redirected, now, silent, z.getTarget() == c};
        });
        assertEquals(List.of("minecraft:zombie->minecraft:cow:UNKNOWN", "minecraft:zombie->null:FORGOT_TARGET", "minecraft:zombie->null:CUSTOM",
                "minecraft:zombie->minecraft:cow:CLOSEST_ENTITY"), log, "같은 대상·이벤트 없이 정하기는 묻지 않는다. 대상을 잃으면 UNKNOWN 대신 FORGOT_TARGET");
        assertEquals(true, res[0]);
        assertEquals(false, res[1], "같은 대상이면 false(Paper)");
        assertEquals(false, res[2], "취소되면 false");
        assertEquals(true, res[3], "취소되면 이전 대상이 남는다");
        assertEquals(true, res[4]);
        assertEquals(true, res[5]);
        assertEquals("c2", res[6], "처리기가 바꾼 대상");
        assertEquals(true, res[7]);
        assertEquals(true, res[8], "fireEvent 거짓이면 이벤트 없이 바로");
    }

    // ------------------------------------------------------------------ 플레이어

    @Test
    void kickEventChangesReasonOrCancels() throws Exception {
        on(PlayerKickEvent.class, e -> {
            if (e.reason().plainText().equals("stay")) e.setCancelled(true);
            else e.setReason(Text.text("bye!"));
        });
        var ch = new EmbeddedChannel();
        Player p = new Player(core.world().entityIds().next(), UUID.randomUUID(), "A", ch);
        p.inventory(new PlayerInventory());
        p.vitals().env(core.vitalsEnv());
        p.kick(new org.domi.furnace.server.net.protocol.play.Disconnect(Text.text("stay")));
        ch.runPendingTasks();
        assertTrue(ch.isOpen(), "취소하면 끊지 않는다");
        p.kick(new org.domi.furnace.server.net.protocol.play.Disconnect(Text.text("go")));
        ch.runPendingTasks();
        assertFalse(ch.isOpen());
        assertEquals("bye!", p.kickReason().plainText(), "바뀐 사유로 끊는다");
    }

    @Test
    void kickEventCarriesCauseAndCancelReturnsFalse() throws Exception {
        var seen = new java.util.ArrayList<PlayerKickEvent.Cause>();
        on(PlayerKickEvent.class, e -> {
            seen.add(e.cause());
            if (e.cause() == PlayerKickEvent.Cause.DUPLICATE_LOGIN) e.setCancelled(true);
        });
        var ch = new EmbeddedChannel();
        Player p = new Player(core.world().entityIds().next(), UUID.randomUUID(), "A", ch);
        p.inventory(new PlayerInventory());
        p.vitals().env(core.vitalsEnv());
        assertFalse(p.kick(new org.domi.furnace.server.net.protocol.play.Disconnect(Text.text("dup")), PlayerKickEvent.Cause.DUPLICATE_LOGIN),
                "중복 로그인 킥을 플러그인이 취소하면 false(호출 쪽이 새 접속을 막는다)");
        ch.runPendingTasks();
        assertTrue(ch.isOpen());
        assertTrue(p.kick(new org.domi.furnace.server.net.protocol.play.Disconnect(Text.text("t")), PlayerKickEvent.Cause.TIMEOUT));
        assertEquals(java.util.List.of(PlayerKickEvent.Cause.DUPLICATE_LOGIN, PlayerKickEvent.Cause.TIMEOUT), seen);
    }

    @Test
    void mendEventAdjustsOrCancelsRepair() throws Exception {
        List<String> log = new CopyOnWriteArrayList<>();
        int[] mode = {0};   // 0 그대로 · 1 고칠 양 4 로 · 2 취소
        on(org.domi.furnace.api.event.player.PlayerItemMendEvent.class, e -> {
            log.add(e.slot() + " " + e.repairAmount() + "/" + e.consumedExperience());
            if (mode[0] == 1) e.setRepairAmount(4);
            if (mode[0] == 2) e.setCancelled(true);
        });
        Player p = player(8.5, -60, 8.5);
        var items = core.world().itemRegistry();
        Object[] out = at(r -> {
            r.adopt(p);
            p.currentLevel = r.level();
            var pick = new org.domi.furnace.server.entity.ItemStack(items.idOf("minecraft:diamond_pickaxe"), 1, org.domi.furnace.server.item.ComponentPatch.of(
                    java.util.Map.of("minecraft:enchantments", java.util.Map.of("levels", java.util.Map.of("minecraft:mending", 1)), "minecraft:damage", 100)));
            int ws = p.inventory().heldWindowSlot();
            p.inventory().set(ws, pick);
            int[] rest = new int[3];
            int[] dmg = new int[3];
            for (int i = 0; i < 3; i++) {
                mode[0] = i;
                p.inventory().set(ws, pick);
                rest[i] = org.domi.furnace.server.entity.ExperienceOrb.applyMendingOnce(p, 10);
                dmg[i] = org.domi.furnace.server.item.ItemTools.damage(p.inventory().get(ws));
            }
            return new Object[] {rest, dmg};
        });
        assertArrayEquals(new int[] {0, 0, 10}, (int[]) out[0], "쓴 경험치는 이벤트가 알려 준 값 그대로, 취소면 그대로 돌려준다");
        assertArrayEquals(new int[] {80, 96, 100}, (int[]) out[1], "20 고침 · 바꾼 4만 고침 · 취소면 그대로");
        assertEquals(3, log.size());
        assertTrue(log.get(0).endsWith("MAIN_HAND 20/10"), log.get(0));
    }

    @Test
    void spectateEventsCancelKeepCamera() throws Exception {
        List<String> log = new CopyOnWriteArrayList<>();
        boolean[] cancel = {true};
        on(org.domi.furnace.api.event.player.PlayerStartSpectatingEntityEvent.class, e -> {
            log.add("start");
            if (cancel[0]) e.setCancelled(true);
        });
        on(org.domi.furnace.api.event.player.PlayerStopSpectatingEntityEvent.class, e -> {
            log.add("stop");
            if (cancel[0]) e.setCancelled(true);
        });
        Player p = player(8.5, -60, 8.5);
        Object[] cams = at(r -> {
            r.adopt(p);
            Cow cow = new Cow(r.level(), r.level().nextEntityId());
            cow.moveTo(9.5, -60, 9.5, 0, 0);
            r.level().addFreshEntity(cow);
            r.setCamera(p, cow);
            Object cancelledStart = p.cameraTarget();       // 취소하면 그대로(null)
            cancel[0] = false;
            r.setCamera(p, cow);
            Object started = p.cameraTarget();
            cancel[0] = true;
            r.setCamera(p, null);
            Object cancelledStop = p.cameraTarget();         // 취소하면 소 시점 그대로
            cancel[0] = false;
            r.setCamera(p, null);
            return new Object[] {cancelledStart, started, cancelledStop, p.cameraTarget(), cow};
        });
        assertNull(cams[0]);
        assertSame(cams[4], cams[1]);
        assertSame(cams[4], cams[2]);
        assertNull(cams[3]);
        assertEquals(List.of("start", "start", "stop", "stop"), log);
    }

    @Test
    void ridingPlayerPicksUpItemsWithinVehicleBox() throws Exception {
        Player p = player(8.5, -60, 8.5);
        boolean[] taken = at(r -> {
            r.adopt(p);
            var level = r.level();
            var item = new org.domi.furnace.server.entity.ItemEntity(level, level.nextEntityId(), 10.1, -60, 8.5,
                    new org.domi.furnace.server.entity.ItemStack(org.domi.furnace.server.item.ItemContext.id("minecraft:item", "minecraft:stone"), 1), 0, 0, 0);
            item.setNoPickUpDelay();
            level.addFreshEntity(item);
            r.tick();
            boolean walking = item.isRemoved();   // 걸어서는 상자 밖
            var boat = new org.domi.furnace.server.entity.Boat(level, level.nextEntityId());
            boat.setPos(8.5, -60, 8.5);
            level.addFreshEntity(boat);
            p.startRiding(boat, true);
            r.tick();
            return new boolean[] {walking, item.isRemoved()};
        });
        assertArrayEquals(new boolean[] {false, true}, taken);
    }

    @Test
    void arrivingFromAnotherDimensionLowersShield() throws Exception {
        Player p = player(8.5, -60, 8.5);
        boolean[] blocking = at(r -> {
            p.inventory().set(p.inventory().heldWindowSlot(), new org.domi.furnace.server.entity.ItemStack(
                    org.domi.furnace.server.item.ItemContext.id("minecraft:item", "minecraft:shield"), 1, null));
            assertTrue(org.domi.furnace.server.entity.Shields.tryStart(p, 0, p.inventory().get(p.inventory().heldWindowSlot())));
            p.usingTicks -= 5;
            boolean before = p.isBlocking();
            r.adoptAfterDimensionChange(p, new org.domi.furnace.server.entity.TeleportTransition(r.level(), 8.5, -60, 8.5, 0, 0, 0, 0, 0), "minecraft:the_nether");
            return new boolean[] {before, p.isBlocking()};
        });
        assertArrayEquals(new boolean[] {true, false}, blocking);
    }

    @Test
    void expOrbAmountCanBeChanged() throws Exception {
        on(PlayerExpChangeEvent.class, e -> e.setAmount(e.amount() * 10));
        Player p = player(8.5, -60, 8.5);
        int total = at(r -> {
            r.adopt(p);
            var orb = new ExperienceOrb(r.level(), r.level().nextEntityId(), 8.5, -60, 8.5, 3);
            r.level().addFreshEntity(orb);
            p.takeXpDelay = 0;
            orb.playerTouch(p);
            return p.vitals().xpTotal();
        });
        assertEquals(30, total);
    }

    @Test
    void pickupExperienceCancelKeepsOrbAndCooldown() throws Exception {
        on(org.domi.furnace.api.event.player.PlayerPickupExperienceEvent.class, e -> e.setCancelled(true));
        Player p = player(8.5, -60, 8.5);
        int[] res = at(r -> {
            r.adopt(p);
            var orb = new ExperienceOrb(r.level(), r.level().nextEntityId(), 8.5, -60, 8.5, 3);
            r.level().addFreshEntity(orb);
            p.takeXpDelay = 0;
            orb.playerTouch(p);
            return new int[] {p.vitals().xpTotal(), p.takeXpDelay, orb.isRemoved() ? 1 : 0};
        });
        assertArrayEquals(new int[] {0, 0, 0}, res, "취소하면 경험치도 대기 시간도 구슬도 그대로");
    }

    @Test
    void regainHealthCancelKeepsHealthAndAmountIsUsed() throws Exception {
        List<String> log = new CopyOnWriteArrayList<>();
        on(org.domi.furnace.api.event.entity.EntityRegainHealthEvent.class, e -> {
            log.add(e.reason() + ":" + e.amount());
            if (e.reason() == org.domi.furnace.api.event.entity.EntityRegainHealthEvent.RegainReason.MAGIC) e.setCancelled(true);
            else e.amount(4.0);
        });
        float[] res = at(r -> {
            Cow c = new Cow(r.level(), r.level().nextEntityId());
            c.moveTo(12, -60, 12, 0, 0);
            r.level().addFreshEntity(c);
            c.setHealth(5.0F);
            c.heal(2.0F, org.domi.furnace.api.event.entity.EntityRegainHealthEvent.RegainReason.MAGIC);
            float cancelled = c.health();
            c.heal(1.0F);
            return new float[] {cancelled, c.health()};
        });
        assertEquals(List.of("MAGIC:2.0", "CUSTOM:1.0"), log);
        assertEquals(5.0F, res[0], "취소하면 회복하지 않는다");
        assertEquals(9.0F, res[1], "처리기가 바꾼 양만큼");
    }

    @Test
    void explosionPrimeCancelKeepsCreeperAndTntIsStillRemoved() throws Exception {
        List<String> log = new CopyOnWriteArrayList<>();
        on(org.domi.furnace.api.event.entity.ExplosionPrimeEvent.class, e -> {
            log.add(e.entity().type() + ":" + e.radius() + ":" + e.fire());
            e.setCancelled(true);
        });
        boolean[] res = at(r -> {
            var c = new org.domi.furnace.server.entity.Creeper(r.level(), r.level().nextEntityId());
            c.moveTo(13, -60, 13, 0, 0);
            r.level().addFreshEntity(c);
            c.setIgnited(true);
            c.setSwell(20);
            c.explodeCreeper();
            var t = new org.domi.furnace.server.entity.PrimedTnt(r.level(), r.level().nextEntityId(), 14.5, -60, 14.5, null);
            r.level().addFreshEntity(t);
            t.setFuse(1);
            t.tick();
            return new boolean[] {c.isRemoved(), c.isIgnited(), c.swell() == 0, t.isRemoved()};
        });
        assertEquals(List.of("minecraft:creeper:3.0:false", "minecraft:tnt:4.0:false"), log);
        assertFalse(res[0], "취소하면 크리퍼가 남는다");
        assertFalse(res[1], "취소하면 점화가 꺼진다");
        assertTrue(res[2], "취소하면 도화선이 처음으로");
        assertTrue(res[3], "취소해도 TNT 는 사라진다(Paper)");
    }

    @Test
    void creeperPowerAndIgniteCancelKeepState() throws Exception {
        List<String> log = new CopyOnWriteArrayList<>();
        on(org.domi.furnace.api.event.entity.CreeperPowerEvent.class, e -> {
            log.add("power:" + e.cause() + ":" + (e.lightning() != null));
            e.setCancelled(true);
        });
        on(org.domi.furnace.api.event.entity.CreeperIgniteEvent.class, e -> {
            log.add("ignite:" + e.ignited());
            e.setCancelled(true);
        });
        boolean[] res = at(r -> {
            var c = new org.domi.furnace.server.entity.Creeper(r.level(), r.level().nextEntityId());
            c.moveTo(15, -60, 15, 0, 0);
            r.level().addFreshEntity(c);
            var bolt = new org.domi.furnace.server.entity.LightningBolt(r.level(), r.level().nextEntityId());
            bolt.moveTo(15, -60, 15, 0, 0);
            c.thunderHit(r.level(), bolt);
            boolean powered = c.isPowered();
            c.ignite();
            boolean ignited = c.isIgnited();
            var tag = new org.domi.furnace.server.net.io.nbt.NbtCompound();
            tag.putBoolean("ignited", true);
            var loaded = new org.domi.furnace.server.entity.Creeper(r.level(), r.level().nextEntityId());
            loaded.load(tag);                         // 불러오기는 이벤트를 내지 않는다
            return new boolean[] {powered, ignited, loaded.isIgnited()};
        });
        assertEquals(List.of("power:LIGHTNING:true", "ignite:true"), log);
        assertFalse(res[0], "취소하면 충전되지 않는다");
        assertFalse(res[1], "취소하면 점화되지 않는다");
        assertTrue(res[2], "불러온 크리퍼는 저장된 점화 그대로");
    }

    @Test
    void pigZombieAngerCancelClearsTargetAndSetsTime() throws Exception {
        List<String> log = new CopyOnWriteArrayList<>();
        java.util.concurrent.atomic.AtomicBoolean cancel = new java.util.concurrent.atomic.AtomicBoolean();
        on(org.domi.furnace.api.event.entity.PigZombieAngerEvent.class, e -> {
            log.add("anger:" + (e.newAnger() >= 400 && e.newAnger() <= 780) + ":" + (e.target() != null));
            if (cancel.get()) e.setCancelled(true);
            else e.newAnger(1234);
        });
        Object[] res = at(r -> {
            var z = new org.domi.furnace.server.entity.ZombifiedPiglin(r.level(), r.level().nextEntityId());
            z.moveTo(15, -60, 15, 0, 0);
            r.level().addFreshEntity(z);
            var cow = new org.domi.furnace.server.entity.Cow(r.level(), r.level().nextEntityId());
            cow.moveTo(16, -60, 15, 0, 0);
            r.level().addFreshEntity(cow);
            z.setPersistentAngerTarget(cow.uuid());
            z.startPersistentAngerTimer();
            int time = z.getRemainingPersistentAngerTime();
            cancel.set(true);
            z.setRemainingPersistentAngerTime(0);
            z.startPersistentAngerTimer();
            return new Object[] {time, z.getPersistentAngerTarget(), z.getRemainingPersistentAngerTime()};
        });
        assertEquals(List.of("anger:true:true", "anger:true:true"), log);
        assertEquals(1234, res[0], "처리기가 정한 화남 시간");
        assertEquals(null, res[1], "취소하면 화난 대상을 지운다");
        assertEquals(0, res[2], "취소하면 화남 시간은 그대로");
    }

    @Test
    void dragonChangePhaseCancelKeepsPhaseAndPluginCanPickAnother() throws Exception {
        List<String> log = new CopyOnWriteArrayList<>();
        java.util.concurrent.atomic.AtomicInteger mode = new java.util.concurrent.atomic.AtomicInteger();
        on(org.domi.furnace.api.event.entity.EnderDragonChangePhaseEvent.class, e -> {
            log.add("phase:" + e.currentPhase() + "->" + e.newPhase());
            if (mode.get() == 1) e.setCancelled(true);
            if (mode.get() == 2) e.newPhase(4);
        });
        Object[] res = at(r -> {
            var d = new org.domi.furnace.server.entity.EnderDragon(r.level(), r.level().nextEntityId());
            d.moveTo(15, -60, 15, 0, 0);
            r.level().addFreshEntity(d);
            var pm = d.getPhaseManager();
            pm.setPhase(org.domi.furnace.server.entity.DragonPhase.LANDING_APPROACH);
            int first = pm.getCurrentPhase().id();
            mode.set(1);
            pm.setPhase(org.domi.furnace.server.entity.DragonPhase.LANDING);
            int cancelled = pm.getCurrentPhase().id();
            mode.set(2);
            pm.setPhase(org.domi.furnace.server.entity.DragonPhase.CHARGING_PLAYER);
            int swapped = pm.getCurrentPhase().id();
            pm.setPhase(org.domi.furnace.server.entity.DragonPhase.TAKEOFF);   // 이미 그 단계 — 이벤트 없음
            return new Object[] {first, cancelled, swapped};
        });
        assertEquals(2, res[0], "처리기가 손대지 않으면 그 단계로");
        assertEquals(2, res[1], "취소하면 단계는 그대로");
        assertEquals(4, res[2], "처리기가 새 단계를 바꾼다");
        assertEquals(List.of("phase:10->2", "phase:2->3", "phase:2->8"), log);
    }

    // ------------------------------------------------------------------ 서버 목록

    @Test
    void serverListPingOverridesMotdAndCounts() throws Exception {
        var ctx = org.domi.furnace.server.net.ServerLoginContextAccess.offline("hello");
        String plain = org.domi.furnace.server.net.ServerLoginContextAccess.statusJson(ctx, host.gameEvents());
        assertTrue(plain.contains("\"description\":\"hello\""), plain);
        on(ServerListPingEvent.class, e -> {
            assertEquals("hello", e.motd().plainText());
            e.setMotd(Text.text("plugin motd"));
            e.setMaxPlayers(5);
            e.setNumPlayers(3);
        });
        String json = org.domi.furnace.server.net.ServerLoginContextAccess.statusJson(ctx, host.gameEvents());
        assertTrue(json.contains("plugin motd"), json);
        assertTrue(json.contains("\"max\":5"), json);
        assertTrue(json.contains("\"online\":3"), json);
    }

    @Test
    void serverListPingSeesHandshakeAndEditsSampleAndCancels() throws Exception {
        var ctx = org.domi.furnace.server.net.ServerLoginContextAccess.offline("hello");
        var a = new org.domi.furnace.server.players.GameProfile(java.util.UUID.randomUUID(), "Alice");
        on(ServerListPingEvent.class, e -> {
            assertEquals("play.example.org", e.hostname());
            assertEquals(25570, e.hostPort());
            assertEquals(765, e.clientProtocol());
            assertEquals(1, e.sample().size());
            e.sample().clear();
            e.setVersionName("MyProxy 1.0");
            e.setProtocol(7);
        });
        String json = org.domi.furnace.server.net.ServerLoginContextAccess.statusJson(ctx, host.gameEvents(), "play.example.org", 25570, 765, java.util.List.of(a));
        assertTrue(json.contains("MyProxy 1.0") && json.contains("\"protocol\":7"), json);
        assertFalse(json.contains("Alice"), json);
        on(ServerListPingEvent.class, e -> e.setCancelled(true));
        assertNull(org.domi.furnace.server.net.ServerLoginContextAccess.statusJson(ctx, host.gameEvents(), "h", 1, 1, java.util.List.of()));
    }

    @Test
    void unknownCommandEventCanReplaceOrSilenceTheFailure() throws Exception {
        var out = new java.util.ArrayList<String>();
        host.core().addConsoleListener(t -> out.add(t.getString()));
        var run = (java.util.function.Consumer<String>) c -> host.core().commands().performPrefixedCommandAsync(
                org.domi.furnace.server.command.CommandSource.console(host.core()), c).join();
        on(org.domi.furnace.api.event.server.UnknownCommandEvent.class, e -> {
            assertEquals("nope", e.commandLine());
            e.message(e.commandLine().equals("nope") ? Text.text("custom") : null);
        });
        run.accept("nope");
        assertEquals(java.util.List.of("custom"), out);
        out.clear();
        on(org.domi.furnace.api.event.server.UnknownCommandEvent.class, e -> e.message(null));
        run.accept("nope");
        assertTrue(out.isEmpty(), out.toString());
    }
}

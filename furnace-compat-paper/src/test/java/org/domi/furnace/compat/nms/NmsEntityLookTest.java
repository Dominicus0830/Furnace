package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.entity.CraftEntity;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/** NMS shim 5번 묶음 앞부분: 엔티티·플레이어 모습과 탑승 읽기(Axiom 엔티티 조작·voxy 먼 플레이어 모습이 부르는 것). */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class NmsEntityLookTest {

    FurnaceTestServer server;
    TestPlayer tp;
    CraftPlayer bukkit;
    CraftWorld world;
    org.domi.furnace.api.world.BlockPos at;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        Bukkit.setServer(CraftServer.INSTANCE);
        tp = server.join("Looker");
        server.tick(3);
        bukkit = (CraftPlayer) Compat.player(tp.player());
        world = (CraftWorld) bukkit.getWorld();
        var loc = tp.player().location();
        at = new org.domi.furnace.api.world.BlockPos((int) Math.floor(loc.x()) + 3, (int) Math.floor(loc.y()) + 1, (int) Math.floor(loc.z()) + 3);
    }

    @AfterAll
    void stop() { server.close(); }

    <T> T on(java.util.function.Supplier<T> task) { return server.onRegion(at, task); }

    void command(int action) {
        int id = bukkit.getEntityId();
        tp.sendPacket(org.domi.furnace.server.net.protocol.PacketIds.PLAY_SERVERBOUND_PLAYER_COMMAND, buf -> {   // player_command: 엔티티 번호, 동작, 점프 세기
            org.domi.furnace.server.net.io.Types.writeVarInt(buf, id);
            org.domi.furnace.server.net.io.Types.writeVarInt(buf, action);
            org.domi.furnace.server.net.io.Types.writeVarInt(buf, 0);
        });
        server.tick(2);
    }

    @Test
    void playerLookFromAnyThread() throws Exception {
        ServerPlayer p = bukkit.getHandle();
        var loc = tp.player().location();
        assertEquals((int) Math.floor(loc.x()), p.getBlockX());
        assertEquals((int) Math.floor(loc.z()), p.getBlockZ());
        assertFalse(p.isCrouching());
        assertFalse(p.isSwimming());
        assertFalse(p.isInvisible());
        assertFalse(p.isFallFlying());
        assertFalse(p.isSpectator());
        assertFalse(p.isPassenger());
        assertNull(p.getVehicle());
        assertFalse(p.hasDisconnected());
        assertTrue(p.hasPermissions(0));
        assertFalse(p.hasPermissions(1), "op 가 아니면 권한 단계 0");
        assertEquals("Looker", p.getName().getString());
        assertSame(net.minecraft.core.RegistryAccess.SERVER, p.registryAccess());
        command(0);   // PRESS_SHIFT_KEY — 다음 틱에 웅크림 자세
        assertTrue(p.isCrouching(), "시험 스레드(틱 스레드 아님)에서도 플레이어는 최근 값");
        command(1);   // RELEASE_SHIFT_KEY
        assertFalse(p.isCrouching());
        on(() -> {
            bukkit.setGameMode(org.bukkit.GameMode.SPECTATOR);
            return null;
        });
        server.tick(1);
        assertTrue(p.isSpectator());
        on(() -> {
            bukkit.setGameMode(org.bukkit.GameMode.SURVIVAL);
            return null;
        });
        server.tick(1);
        assertFalse(p.isSpectator());
    }

    /** 몸 크기(바닐라 getBbWidth·getBbHeight·getEyeHeight): 플레이어 자세, 월드의 좀비(아기 칸), 아직 월드에 없는 엔티티(기록 재생 — 아기·작은 갑옷 거치대). */
    @Test
    void dimensionsFollowPoseAndData() {
        ServerPlayer p = bukkit.getHandle();
        assertEquals(0.6F, p.getBbWidth());
        assertEquals(1.8F, p.getBbHeight());
        assertEquals(1.62F, p.getEyeHeight(), "서기 — 시험 스레드에서도 플레이어는 최근 값");
        command(0);   // 웅크림
        assertEquals(1.5F, p.getBbHeight());
        assertEquals(1.27F, p.getEyeHeight());
        command(1);
        assertEquals(1.62F, p.getEyeHeight());

        CraftEntity zombie = on(() -> (CraftEntity) world.spawnEntity(new Location(world, at.x() + 0.5, at.y(), at.z() + 0.5), org.bukkit.entity.EntityType.ZOMBIE));
        Entity z = zombie.getHandle();
        on(() -> {
            // 스폰한 좀비는 바닐라처럼 확률로 아기다 — 어른으로 맞춰 두고 시작한다
            org.domi.furnace.api.internal.Internals.get().entityNow(zombie.furnaceHandle(), org.domi.furnace.server.entity.Zombie.class).setBaby(false);
            assertEquals(0.6F, z.getBbWidth());
            assertEquals(1.95F, z.getBbHeight());
            assertEquals(1.74F, z.getEyeHeight());
            org.domi.furnace.api.internal.Internals.get().entityNow(zombie.furnaceHandle(), org.domi.furnace.server.entity.Zombie.class).setBaby(true);   // 서버 좀비의 아기 칸(onSyncedDataUpdated → refreshDimensions)
            assertEquals(0.3F, z.getBbWidth());
            assertEquals(0.975F, z.getBbHeight());
            assertEquals(0.93F, z.getEyeHeight(), "아기 좀비(Zombie.BABY_DIMENSIONS)");
            zombie.remove();
            return null;
        });

        Level level = world.getHandle();
        Entity fresh = EntityType.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
        assertEquals(1.74F, fresh.getEyeHeight(), "월드에 없는 엔티티는 바닐라 생성자의 크기");
        var baby = new net.minecraft.nbt.CompoundTag();
        baby.putBoolean("IsBaby", true);
        fresh.furnaceLoad(baby);
        assertEquals(0.93F, fresh.getEyeHeight(), "load 가 아기로 바꾸면 크기도 따라 바뀐다(서버 규칙 재생)");
        assertEquals(0.975F, fresh.getBbHeight());
        Entity stand = EntityType.ARMOR_STAND.create(level, EntitySpawnReason.COMMAND);
        assertEquals(1.975F, stand.getBbHeight());
        var small = new net.minecraft.nbt.CompoundTag();
        small.putBoolean("Small", true);
        stand.furnaceLoad(small);
        assertEquals(0.5F, stand.getBbWidth());
        assertEquals(0.9875F, stand.getBbHeight());
        assertEquals(0.88875F, stand.getEyeHeight());
        // 자세 칸: 워든이 땅에서 나오는 자세면 키 1.0·눈 0.85(Warden.getDefaultDimensions)
        Entity warden = EntityType.WARDEN.create(level, EntitySpawnReason.COMMAND);
        assertEquals(2.9F, warden.getBbHeight());
        // 플러그인처럼 보호된 칸 상수를 리플렉션으로 꺼내 쓴다(바닐라 setPose 는 shim 에 아직 없다)
        @SuppressWarnings("unchecked")
        var pose = (net.minecraft.network.syncher.EntityDataAccessor<net.minecraft.world.entity.Pose>) poseAccessor();
        warden.getEntityData().set(pose, net.minecraft.world.entity.Pose.EMERGING);
        assertEquals(1.0F, warden.getBbHeight());
        assertEquals(0.85F, warden.getEyeHeight());
        // 크기 칸: 저장의 Size 2 는 크기 3 — 0.52·3 너비·키, 눈 0.325·3
        Entity slime = EntityType.SLIME.create(level, EntitySpawnReason.COMMAND);
        var size = new net.minecraft.nbt.CompoundTag();
        size.putInt("Size", 2);
        slime.furnaceLoad(size);
        assertEquals(0.52F * 3, slime.getBbWidth());
        assertEquals(0.52F * 3, slime.getBbHeight());
        assertEquals(0.325F * 3, slime.getEyeHeight());
    }

    /** 충돌 상자(바닐라 getBoundingBox — EntityDimensions.makeBoundingBox: 발 가운데에서 너비 반씩·키만큼): 플레이어, 월드의 좀비, 월드 밖 좀비(자리·아기 재생). */
    @Test
    void boundingBoxFollowsPositionAndSize() {
        ServerPlayer p = bukkit.getHandle();
        assertBox(p.getBoundingBox(), p.getX(), p.getY(), p.getZ(), 0.6F, p.getBbHeight());

        CraftEntity zombie = on(() -> (CraftEntity) world.spawnEntity(new Location(world, at.x() + 0.5, at.y(), at.z() + 0.5), org.bukkit.entity.EntityType.ZOMBIE));
        Entity z = zombie.getHandle();
        on(() -> {
            org.domi.furnace.api.internal.Internals.get().entityNow(zombie.furnaceHandle(), org.domi.furnace.server.entity.Zombie.class).setBaby(false);
            assertBox(z.getBoundingBox(), at.x() + 0.5, at.y(), at.z() + 0.5, 0.6F, 1.95F);
            z.setPos(at.x() + 1.25, at.y() + 2, at.z() - 0.5);
            assertBox(z.getBoundingBox(), at.x() + 1.25, at.y() + 2, at.z() - 0.5, 0.6F, 1.95F);
            zombie.remove();
            return null;
        });

        Entity fresh = EntityType.ZOMBIE.create(world.getHandle(), EntitySpawnReason.COMMAND);
        assertBox(fresh.getBoundingBox(), 0, 0, 0, 0.6F, 1.95F);
        fresh.setPos(10.5, 64, -3.25);
        assertBox(fresh.getBoundingBox(), 10.5, 64, -3.25, 0.6F, 1.95F);
        var baby = new net.minecraft.nbt.CompoundTag();
        baby.putBoolean("IsBaby", true);
        fresh.furnaceLoad(baby);
        // 바닐라 load 는 Pos 가 없으면 자리를 0 으로 되돌린다(빈 목록의 getDouble = 0)
        assertEquals(0.0, fresh.getX());
        assertBox(fresh.getBoundingBox(), 0, 0, 0, 0.3F, 0.975F);
    }

    private static void assertBox(net.minecraft.world.phys.AABB b, double x, double y, double z, float width, float height) {
        float f = width / 2.0F;
        assertEquals(new net.minecraft.world.phys.AABB(x - f, y, z - f, x + f, y + height, z + f), b);
    }

    /** 아이템 사용(바닐라 isUsingItem·getUsedItemHand·Paper startUsingItem(hand, force)·stopUsingItem)과 맞은 흔들림(animateHurt): 플레이어·월드 좀비·월드 밖 좀비. */
    @Test
    void useItemAndHurtAnimation() {
        ServerPlayer p = bukkit.getHandle();
        assertFalse(p.isUsingItem());
        assertSame(net.minecraft.world.InteractionHand.MAIN_HAND, p.getUsedItemHand());
        assertThrows(UnsupportedNmsCall.class, () -> p.stopUsingItem(), "접속한 플레이어는 이 길로 바꾸지 않는다");

        CraftEntity zombie = on(() -> (CraftEntity) world.spawnEntity(new Location(world, at.x() + 0.5, at.y(), at.z() + 0.5), org.bukkit.entity.EntityType.ZOMBIE));
        var z = (net.minecraft.world.entity.LivingEntity) zombie.getHandle();
        on(() -> {
            var server = org.domi.furnace.api.internal.Internals.get().entityNow(zombie.furnaceHandle(), org.domi.furnace.server.entity.Zombie.class);
            server.setItemSlot(org.domi.furnace.server.entity.EquipmentSlot.MAINHAND,
                    new org.domi.furnace.server.entity.ItemStack(org.domi.furnace.server.item.ItemContext.id("minecraft:item", "bow"), 1));
            assertFalse(z.isUsingItem());
            z.startUsingItem(net.minecraft.world.InteractionHand.MAIN_HAND);
            assertTrue(z.isUsingItem(), "활을 든 손");
            assertSame(net.minecraft.world.InteractionHand.MAIN_HAND, z.getUsedItemHand());
            z.stopUsingItem();
            assertFalse(z.isUsingItem());
            z.startUsingItem(net.minecraft.world.InteractionHand.OFF_HAND);
            assertFalse(z.isUsingItem(), "빈 손은 force 없이 시작하지 않는다");
            z.startUsingItem(net.minecraft.world.InteractionHand.OFF_HAND, true);
            assertTrue(z.isUsingItem(), "Paper forceUpdate");
            assertSame(net.minecraft.world.InteractionHand.OFF_HAND, z.getUsedItemHand());
            assertEquals(0, server.hurtTime);
            z.animateHurt(90.0F);
            assertEquals(10, server.hurtTime);
            assertEquals(10, server.hurtDuration);
            zombie.remove();
            return null;
        });

        var fresh = (net.minecraft.world.entity.LivingEntity) EntityType.ZOMBIE.create(world.getHandle(), EntitySpawnReason.COMMAND);
        assertFalse(fresh.isUsingItem());
        fresh.startUsingItem(net.minecraft.world.InteractionHand.MAIN_HAND);
        assertFalse(fresh.isUsingItem(), "월드 밖 좀비도 빈 손이면 시작하지 않는다");
        fresh.startUsingItem(net.minecraft.world.InteractionHand.OFF_HAND, true);
        assertTrue(fresh.isUsingItem());
        assertSame(net.minecraft.world.InteractionHand.OFF_HAND, fresh.getUsedItemHand());
        assertEquals((byte) 3, livingFlags(fresh), "칸(FancyNpcs 가 패킷으로 보낸다): 사용 1·다른 손 2");
        fresh.stopUsingItem();
        assertFalse(fresh.isUsingItem());
        assertEquals((byte) 2, livingFlags(fresh), "손 비트는 바닐라처럼 남는다");
        fresh.animateHurt(0.0F);
    }

    /** 낙타 앉기·서기(바닐라 sitDown·standUp·standUpInstantly): 월드 밖 낙타는 칸(자세·자세 바꾼 틱)으로, 월드의 낙타는 서버 낙타로. */
    @Test
    void camelSitsAndStands() {
        server.tick(3);   // 게임 시간이 0 이면 −0 = 0 이라 앉음(틱 < 0)을 가릴 수 없다
        long time = world.getGameTime();
        assertTrue(time > 0L);
        var fresh = (net.minecraft.world.entity.animal.camel.Camel) EntityType.CAMEL.create(world.getHandle(), EntitySpawnReason.COMMAND);
        @SuppressWarnings("unchecked")
        var pose = (net.minecraft.network.syncher.EntityDataAccessor<net.minecraft.world.entity.Pose>) poseAccessor();
        fresh.sitDown();
        assertSame(net.minecraft.world.entity.Pose.SITTING, fresh.getEntityData().get(pose));
        assertEquals(-time, lastPoseTick(fresh), "앉으면 자세 바꾼 틱이 −(월드 게임 시간) — 샌드박스 시간이 아니다");
        assertTrue(lastPoseTick(fresh) < 0L, "isCamelSitting");
        fresh.standUpInstantly();
        assertSame(net.minecraft.world.entity.Pose.STANDING, fresh.getEntityData().get(pose));

        CraftEntity camel = on(() -> (CraftEntity) world.spawnEntity(new Location(world, at.x() + 0.5, at.y(), at.z() + 0.5), org.bukkit.entity.EntityType.CAMEL));
        var c = (net.minecraft.world.entity.animal.camel.Camel) camel.getHandle();
        on(() -> {
            var server = org.domi.furnace.api.internal.Internals.get().entityNow(camel.furnaceHandle(), org.domi.furnace.server.entity.Camel.class);
            assertFalse(server.isCamelSitting());
            c.sitDown();
            assertTrue(server.isCamelSitting());
            c.standUp();
            assertFalse(server.isCamelSitting());
            camel.remove();
            return null;
        });
    }

    /** 염소 뿔 달기·떼기(바닐라 addHorns·removeHorns — 두 칸 차례로 쓰기): 월드 밖 염소는 칸으로, 월드의 염소는 서버 염소 칸으로. */
    @Test
    void goatAddsAndRemovesHorns() {
        var fresh = (net.minecraft.world.entity.animal.goat.Goat) EntityType.GOAT.create(world.getHandle(), EntitySpawnReason.COMMAND);
        fresh.removeHorns();
        assertEquals(Boolean.FALSE, goatSlot(fresh, "DATA_HAS_LEFT_HORN"));
        assertEquals(Boolean.FALSE, goatSlot(fresh, "DATA_HAS_RIGHT_HORN"));
        fresh.addHorns();
        assertEquals(Boolean.TRUE, goatSlot(fresh, "DATA_HAS_LEFT_HORN"));
        assertEquals(Boolean.TRUE, goatSlot(fresh, "DATA_HAS_RIGHT_HORN"));

        CraftEntity goat = on(() -> (CraftEntity) world.spawnEntity(new Location(world, at.x() + 0.5, at.y(), at.z() + 0.5), org.bukkit.entity.EntityType.GOAT));
        var g = (net.minecraft.world.entity.animal.goat.Goat) goat.getHandle();
        on(() -> {
            var server = org.domi.furnace.api.internal.Internals.get().entityNow(goat.furnaceHandle(), org.domi.furnace.server.entity.Goat.class);
            g.removeHorns();
            assertEquals(Boolean.FALSE, server.entityData().get(org.domi.furnace.server.entity.Goat.DATA_HAS_LEFT_HORN));
            assertEquals(Boolean.FALSE, server.entityData().get(org.domi.furnace.server.entity.Goat.DATA_HAS_RIGHT_HORN));
            g.addHorns();
            assertEquals(Boolean.TRUE, server.entityData().get(org.domi.furnace.server.entity.Goat.DATA_HAS_LEFT_HORN));
            assertEquals(Boolean.TRUE, server.entityData().get(org.domi.furnace.server.entity.Goat.DATA_HAS_RIGHT_HORN));
            goat.remove();
            return null;
        });
    }

    /**
     * 앉은 자세(Paper setInSittingPose·setSitting): 두 인자 꼴(false)은 이벤트 없이, 한 인자 꼴은 EntityToggleSitEvent 를 내고 취소면 그대로.
     * 월드 밖 엔티티도 Bukkit 엔티티로 이벤트를 낸다(취소면 그대로).
     */
    @Test
    void tamableAndFoxSitLikePaper() {
        try (var main = org.domi.furnace.compat.thread.PrimaryThread.enter()) {   // Paper 주 스레드에서 도는 플러그인 코드처럼(동기 이벤트를 부른다)
            var fresh = (net.minecraft.world.entity.animal.wolf.Wolf) EntityType.WOLF.create(world.getHandle(), EntitySpawnReason.COMMAND);
            fresh.setInSittingPose(true, false);
            assertEquals(1, ((Byte) tamableFlags(fresh)) & 1, "월드 밖 늑대 앉음 깃발");
            var freshFox = (net.minecraft.world.entity.animal.Fox) EntityType.FOX.create(world.getHandle(), EntitySpawnReason.COMMAND);
            freshFox.setSitting(true, false);   // 기록·재생(예외 없음)
            // 월드 밖 엔티티도 Bukkit 엔티티가 있다: 한 인자 꼴은 그 객체로 Bukkit EntityToggleSitEvent 를 내고, 취소면 그대로, 아니면 이벤트 없이 기록한다
            List<Object> bukkitSeen = new java.util.concurrent.CopyOnWriteArrayList<>();
            boolean[] cancel = {true};
            var rl = new org.bukkit.plugin.RegisteredListener(new org.bukkit.event.Listener() {}, (l, e) -> {
                var ev = (io.papermc.paper.event.entity.EntityToggleSitEvent) e;
                bukkitSeen.add(ev.getEntity());
                if (cancel[0]) ev.setCancelled(true);
            }, org.bukkit.event.EventPriority.NORMAL, NmsBlockPlaceTest.fakePlugin(), false);
            io.papermc.paper.event.entity.EntityToggleSitEvent.getHandlerList().register(rl);
            try {
                fresh.setInSittingPose(false);
                assertEquals(1, ((Byte) tamableFlags(fresh)) & 1, "취소하면 월드 밖 늑대는 그대로 앉아 있다");
                cancel[0] = false;
                fresh.setInSittingPose(false);
                assertEquals(0, ((Byte) tamableFlags(fresh)) & 1, "취소하지 않으면 일어선다(이벤트를 한 번만 낸다)");
                freshFox.setSitting(false);
                assertEquals(3, bukkitSeen.size());
                assertSame(fresh.getBukkitEntity(), bukkitSeen.get(0), "이벤트의 엔티티가 그 NMS 엔티티의 Bukkit 엔티티");
                assertSame(fresh.getBukkitEntity(), bukkitSeen.get(1));
                assertSame(freshFox.getBukkitEntity(), bukkitSeen.get(2));
            } finally {
                io.papermc.paper.event.entity.EntityToggleSitEvent.getHandlerList().unregister(rl);
            }

            List<String> seen = new java.util.concurrent.CopyOnWriteArrayList<>();
            // 서버 이벤트를 취소하는 구독(Bukkit EntityToggleSitEvent 로 잇는 다리는 EventBridgeTest 가 본다)
            var sub = server.api().events().subscribe(server.plugin(org.domi.furnace.compat.CompatTestPlugin.class),
                    org.domi.furnace.api.event.entity.EntityToggleSitEvent.class, org.domi.furnace.api.event.EventPriority.NORMAL, false, e -> {
                        seen.add(e.entity().type() + ":" + e.sitting());
                        e.setCancelled(true);
                    });
            try {
                CraftEntity wolf = on(() -> (CraftEntity) world.spawnEntity(new Location(world, at.x() + 0.5, at.y(), at.z() + 0.5), org.bukkit.entity.EntityType.WOLF));
                CraftEntity fox = on(() -> (CraftEntity) world.spawnEntity(new Location(world, at.x() + 0.5, at.y(), at.z() + 0.5), org.bukkit.entity.EntityType.FOX));
                var w = (net.minecraft.world.entity.animal.wolf.Wolf) wolf.getHandle();
                var f = (net.minecraft.world.entity.animal.Fox) fox.getHandle();
                on(() -> {
                    var sw = org.domi.furnace.api.internal.Internals.get().entityNow(wolf.furnaceHandle(), org.domi.furnace.server.entity.Wolf.class);
                    var sf = org.domi.furnace.api.internal.Internals.get().entityNow(fox.furnaceHandle(), org.domi.furnace.server.entity.Fox.class);
                    w.setInSittingPose(true);
                    assertFalse(sw.isInSittingPose(), "취소하면 앉지 않는다");
                    w.setInSittingPose(true, false);
                    assertTrue(sw.isInSittingPose(), "이벤트 없는 꼴은 앉는다");
                    f.setSitting(true);
                    assertFalse(sf.isSitting(), "취소하면 여우도 앉지 않는다");
                    f.setSitting(true, false);
                    assertTrue(sf.isSitting());
                    wolf.remove();
                    fox.remove();
                    return null;
                });
                assertEquals(List.of("minecraft:wolf:true", "minecraft:fox:true"), seen, "한 인자 꼴만 이벤트를 낸다");
            } finally {
                sub.unsubscribe();
            }
        }
    }

    /**
     * 자세(Paper Entity#setPose): 같은 자세는 무시, 바뀌면 EntityPoseChangeEvent(엔티티는 바뀌기 전 자세), 고정 자세(fixedPose — 서버 같은 이름 필드)면 그대로.
     * Bukkit setPose(pose, fixed)·hasFixedPose·getPose 도 같은 서버 값. 월드 밖 엔티티는 기록했다가 재생한다.
     */
    @Test
    void setPoseFollowsPaperFixedPoseAndEvent() {
        var fresh = EntityType.COW.create(world.getHandle(), EntitySpawnReason.COMMAND);
        fresh.setPose(net.minecraft.world.entity.Pose.SLEEPING);   // 월드 밖: 기록·재생(예외 없음)
        assertSame(net.minecraft.world.entity.Pose.SLEEPING, poseOf(fresh));

        List<String> seen = new java.util.concurrent.CopyOnWriteArrayList<>();
        // 서버 이벤트 구독(Bukkit EntityPoseChangeEvent 로 잇는 다리는 EventBridgeTest 가 본다)
        var sub = server.api().events().subscribe(server.plugin(org.domi.furnace.compat.CompatTestPlugin.class),
                org.domi.furnace.api.event.entity.EntityPoseChangeEvent.class, org.domi.furnace.api.event.EventPriority.NORMAL, false,
                e -> seen.add(e.entity().pose() + ">" + e.pose()));
        try {
            CraftEntity cow = on(() -> (CraftEntity) world.spawnEntity(new Location(world, at.x() + 0.5, at.y(), at.z() + 0.5), org.bukkit.entity.EntityType.COW));
            var c = cow.getHandle();
            on(() -> {
                var sc = org.domi.furnace.api.internal.Internals.get().entityNow(cow.furnaceHandle(), org.domi.furnace.server.entity.Cow.class);
                c.setPose(net.minecraft.world.entity.Pose.SITTING);
                c.setPose(net.minecraft.world.entity.Pose.SITTING);   // 같은 자세: 이벤트 없음
                assertEquals(org.domi.furnace.server.entity.Entity.POSE_SITTING, sc.getPose());
                assertSame(net.minecraft.world.entity.Pose.SITTING, poseOf(c));
                sc.fixedPose = true;   // 플러그인 바이트코드의 fixedPose 쓰기는 NmsEntityNamedFieldTest 가 본다
                c.setPose(net.minecraft.world.entity.Pose.STANDING);  // 고정: 그대로
                assertSame(net.minecraft.world.entity.Pose.SITTING, poseOf(c));
                sc.fixedPose = false;
                return null;
            });
            CraftEntity pinned = on(() -> {
                cow.setPose(org.bukkit.entity.Pose.SLEEPING, true);   // Paper 처럼 주인 스레드에서
                var sc = org.domi.furnace.api.internal.Internals.get().entityNow(cow.furnaceHandle(), org.domi.furnace.server.entity.Cow.class);
                assertTrue(sc.fixedPose, "Bukkit setPose(pose, true) 는 고정");
                assertEquals(org.domi.furnace.server.entity.Entity.POSE_SLEEPING, sc.getPose());
                return (CraftEntity) world.getEntity(cow.getUniqueId());
            });
            assertEquals(org.bukkit.entity.Pose.SLEEPING, pinned.getPose());
            assertTrue(pinned.hasFixedPose());
            assertEquals(List.of("STANDING>SITTING", "SITTING>SLEEPING"), seen, "바뀔 때만 이벤트, 고정이면 없음");
        } finally {
            for (var e : on(() -> world.getEntitiesByClass(org.bukkit.entity.Cow.class))) on(() -> { e.remove(); return null; });
            sub.unsubscribe();
        }
    }

    @SuppressWarnings("unchecked")
    static net.minecraft.world.entity.Pose poseOf(Entity e) {
        return e.getEntityData().get((net.minecraft.network.syncher.EntityDataAccessor<net.minecraft.world.entity.Pose>) poseAccessor());
    }

    /** Bukkit Projectile#canHitEntity(Paper: getHandle().canHitEntity) — 서버 투사체의 종류별 재정의를 따른다. */
    @Test
    void projectileCanHitEntityFollowsTheServerProjectile() {
        var loc = new Location(world, at.x() + 0.5, at.y(), at.z() + 0.5);
        on(() -> {
            var zombie = world.spawnEntity(loc, org.bukkit.entity.EntityType.ZOMBIE);
            var item = world.dropItem(loc, new org.bukkit.inventory.ItemStack(org.bukkit.Material.STONE));
            var snowball = (org.bukkit.entity.Projectile) world.spawnEntity(loc.clone().add(0, 3, 0), org.bukkit.entity.EntityType.SNOWBALL);
            var crystal = world.spawnEntity(loc.clone().add(2, 0, 0), org.bukkit.entity.EntityType.END_CRYSTAL);
            var wind = (org.bukkit.entity.Projectile) world.spawnEntity(loc.clone().add(0, 3, 0), org.bukkit.entity.EntityType.WIND_CHARGE);
            assertTrue(snowball.canHitEntity(zombie));
            assertFalse(snowball.canHitEntity(item), "아이템은 맞출 수 없다");
            assertTrue(snowball.canHitEntity(crystal));
            assertFalse(wind.canHitEntity(crystal), "바람 돌격은 엔드 수정 제외");
            for (var e : List.of(zombie, item, snowball, crystal, wind)) e.remove();
            return null;
        });
    }

    static Object tamableFlags(net.minecraft.world.entity.TamableAnimal e) {
        try {
            var f = net.minecraft.world.entity.TamableAnimal.class.getDeclaredField("DATA_FLAGS_ID");
            f.setAccessible(true);
            return e.getEntityData().get((net.minecraft.network.syncher.EntityDataAccessor<?>) f.get(null));
        } catch (ReflectiveOperationException ex) {
            throw new AssertionError(ex);
        }
    }

    static Object goatSlot(net.minecraft.world.entity.animal.goat.Goat e, String field) {
        try {
            var f = net.minecraft.world.entity.animal.goat.Goat.class.getDeclaredField(field);
            f.setAccessible(true);
            return e.getEntityData().get((net.minecraft.network.syncher.EntityDataAccessor<?>) f.get(null));
        } catch (ReflectiveOperationException ex) {
            throw new AssertionError(ex);
        }
    }

    static long lastPoseTick(net.minecraft.world.entity.animal.camel.Camel e) {
        try {
            var f = net.minecraft.world.entity.animal.camel.Camel.class.getDeclaredField("LAST_POSE_CHANGE_TICK");
            f.setAccessible(true);
            @SuppressWarnings("unchecked")
            var a = (net.minecraft.network.syncher.EntityDataAccessor<Long>) f.get(null);
            return e.getEntityData().get(a);
        } catch (ReflectiveOperationException ex) {
            throw new AssertionError(ex);
        }
    }

    static byte livingFlags(net.minecraft.world.entity.LivingEntity e) {
        try {
            var f = net.minecraft.world.entity.LivingEntity.class.getDeclaredField("DATA_LIVING_ENTITY_FLAGS");
            f.setAccessible(true);
            @SuppressWarnings("unchecked")
            var a = (net.minecraft.network.syncher.EntityDataAccessor<Byte>) f.get(null);
            return e.getEntityData().get(a);
        } catch (ReflectiveOperationException ex) {
            throw new AssertionError(ex);
        }
    }

    static Object poseAccessor() {
        try {
            var f = Entity.class.getDeclaredField("DATA_POSE");
            f.setAccessible(true);
            return f.get(null);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    @Test
    void ridingOnTheOwnerAndFromAnotherThread() throws Exception {
        CraftEntity boat = on(() -> (CraftEntity) world.spawnEntity(new Location(world, at.x() + 0.5, at.y(), at.z() + 0.5), org.bukkit.entity.EntityType.OAK_BOAT));
        CraftEntity pig = on(() -> (CraftEntity) world.spawnEntity(new Location(world, at.x() + 0.5, at.y(), at.z() + 0.5), org.bukkit.entity.EntityType.PIG));
        CraftEntity chick = on(() -> (CraftEntity) world.spawnEntity(new Location(world, at.x() + 0.5, at.y(), at.z() + 0.5), org.bukkit.entity.EntityType.CHICKEN));
        Entity b = boat.getHandle(), p = pig.getHandle(), c = chick.getHandle();
        on(() -> {
            assertTrue(boat.addPassenger(pig));
            assertTrue(pig.addPassenger(chick));
            assertTrue(b.hasPassenger(e -> e == p));
            assertFalse(b.hasPassenger(e -> e == c), "바로 탄 승객만");
            assertTrue(p.isPassenger());
            assertSame(b, p.getVehicle());
            assertSame(p, c.getVehicle());
            assertEquals(List.of(b, p, c), b.getSelfAndPassengers().toList());
            List<Entity> indirect = new java.util.ArrayList<>();
            b.getIndirectPassengers().forEach(indirect::add);
            assertEquals(List.of(p, c), indirect);
            assertFalse(p.isInvisible());
            assertFalse(p.isCrouching());
            assertEquals(b.getBlockY(), (int) Math.floor(b.getY()));
            return null;
        });
        // 탄 엔티티의 움직임은 첫 틱 뒤 매 틱 같다(바닐라 rideTick 이 0 으로 되돌린 뒤 중력 한 번) — 그 뒤 값을 기준으로
        server.tick(3);
        // 다른 스레드의 물음은 틱 사이 어느 때 답한다 — 그동안 지나간 모든 상태의 값 중 하나여야 한다(엔티티가 아직 자리 잡는 중이면 틱마다 바뀐다)
        var owner = new java.util.LinkedHashSet<String>();
        owner.add(on(() -> p.getKnownMovement().toString()));
        // 다른 스레드(틱 스레드 아님): 주인 region 에 물어 같은 답
        var seen = new AtomicReference<Object>();
        var t = new Thread(() -> {
            try {
                seen.set(List.of(p.getVehicle() == b, b.getSelfAndPassengers().count(), p.getKnownMovement().toString()));
            } catch (Throwable e) {
                seen.set(e);
            }
        });
        t.start();
        for (int i = 0; i < 200 && t.isAlive(); i++) {
            server.tick(1);
            owner.add(on(() -> p.getKnownMovement().toString()));
            t.join(50);
        }
        assertTrue(seen.get() instanceof List<?> l && l.size() == 3 && Boolean.TRUE.equals(l.get(0)) && Long.valueOf(3).equals(l.get(1)) && owner.contains(l.get(2)),
                () -> seen.get() + " / 주인 값 " + owner);
        on(() -> {
            chick.remove();
            pig.remove();
            boat.remove();
            return null;
        });
    }

    /** 서버가 저장한 속도(바닐라 getDeltaMovement 와 같은 값, NBT "Motion") — 같은 주인 작업 안에서 읽는다. */
    static String motion(Entity e) {
        var tag = new net.minecraft.nbt.CompoundTag();
        assertTrue(e.furnaceSave(tag));
        var m = tag.getListOrEmpty("Motion");
        return new net.minecraft.world.phys.Vec3(m.getDoubleOr(0, 0.0), m.getDoubleOr(1, 0.0), m.getDoubleOr(2, 0.0)).toString();
    }

    @Test
    void sharedFlagsAndKnownMovementMatchVanilla() {
        ServerPlayer me = bukkit.getHandle();
        // 공유 플래그가 참인 경우: 투명 효과 → 바닐라 updateInvisibilityStatus 가 플래그 5 를 켠다(다음 틱)
        CraftEntity pig = on(() -> (CraftEntity) world.spawnEntity(new Location(world, at.x() + 0.5, at.y() + 3, at.z() + 0.5), org.bukkit.entity.EntityType.PIG));
        Entity p = pig.getHandle();
        var invisible = new org.bukkit.potion.PotionEffect(org.bukkit.potion.PotionEffectType.INVISIBILITY, 400, 0);
        on(() -> ((org.bukkit.entity.LivingEntity) pig).addPotionEffect(invisible));
        server.onGlobal(() -> Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "effect give Looker minecraft:invisibility 20 0 true"));
        server.tick(3);
        assertTrue(on(p::isInvisible));
        assertTrue(me.isInvisible(), "플레이어도 공유 플래그 5(아무 스레드에서 최근 값)");
        // 조종하는 플레이어가 없으면 지금 속도 — 공중에서 떨어지는 돼지
        var pigSeen = on(() -> List.of(p.getKnownMovement().toString(), motion(p)));
        assertEquals(pigSeen.get(1), pigSeen.get(0));
        assertFalse(new net.minecraft.world.phys.Vec3(0, 0, 0).toString().equals(pigSeen.get(0)), "떨어지는 중이라 0 이 아니다");
        // 배를 조종하는 플레이어가 있으면 배의 움직임은 그 플레이어가 알린 움직임(배 자신의 속도가 아니다)
        var loc = bukkit.getLocation();
        tp.moveTo(loc.getX() + 0.3, loc.getY(), loc.getZ(), true);   // 플레이어가 알린 움직임을 0 이 아니게(마지막 이동 패킷 거리)
        server.tick(2);
        CraftEntity boat = on(() -> (CraftEntity) world.spawnEntity(loc, org.bukkit.entity.EntityType.OAK_BOAT));
        Entity b = boat.getHandle();
        var seen = on(() -> {
            assertTrue(boat.addPassenger(bukkit));
            return List.of(b.getKnownMovement().toString(), me.getKnownMovement().toString(), motion(b), me.getVehicle() == b, me.isPassenger());
        });
        assertEquals(seen.get(1), seen.get(0));
        assertFalse(seen.get(2).equals(seen.get(0)), "배 자신의 속도가 아니다: " + seen);
        assertEquals(List.of(true, true), seen.subList(3, 5));
        on(() -> {
            boat.eject();
            boat.remove();
            pig.remove();
            return null;
        });
        server.onGlobal(() -> Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "effect clear Looker minecraft:invisibility"));
        server.tick(5);
        assertFalse(me.isInvisible(), "효과를 지우면 플래그도 꺼진다");
    }

    @Test
    void wrongThreadIsNotHiddenByTheLastLook() {
        CraftEntity cow = on(() -> (CraftEntity) world.spawnEntity(new Location(world, at.x() + 0.5, at.y(), at.z() + 0.5), org.bukkit.entity.EntityType.COW));
        Entity c = cow.getHandle();
        assertFalse(on(c::isInvisible));   // 주인 스레드에서 한 번 읽어 둔다
        // 전역 스레드는 다른 region 을 기다릴 수 없다 — 읽어 둔 값을 조용히 주지 않고 ThreadOwnershipException
        var err = assertThrows(IllegalStateException.class, () -> server.onGlobal(c::isInvisible));
        assertTrue(err instanceof org.domi.furnace.api.concurrent.ThreadOwnershipException
                || err.getCause() instanceof org.domi.furnace.api.concurrent.ThreadOwnershipException, String.valueOf(err));
        on(() -> {
            cow.remove();
            return null;
        });
    }

    @Test
    void smallVanillaShapes() {
        assertEquals("minecraft:player", EntityType.getKey(EntityType.PLAYER).toString());
        assertFalse(EntityType.PLAYER.canSerialize());
        assertFalse(EntityType.byString("lightning_bolt").orElseThrow().canSerialize());
        assertTrue(EntityType.byString("pig").orElseThrow().canSerialize());
        assertTrue(Entity.RemovalReason.KILLED.shouldDestroy());
        assertFalse(Entity.RemovalReason.KILLED.shouldSave());
        assertTrue(Entity.RemovalReason.UNLOADED_TO_CHUNK.shouldSave());
        assertFalse(Entity.RemovalReason.CHANGED_DIMENSION.shouldDestroy());
        assertTrue(Level.isInSpawnableBounds(new BlockPos(29_999_999, 19_999_999, -30_000_000)));
        assertFalse(Level.isInSpawnableBounds(new BlockPos(30_000_000, 0, 0)));
        assertFalse(Level.isInSpawnableBounds(new BlockPos(0, -20_000_001, 0)));
        var age = net.minecraft.world.level.block.state.properties.BlockStateProperties.AGE_7;
        assertEquals(0, age.min);
        assertEquals(7, age.max);
        var set = net.minecraft.core.HolderSet.direct(Blocks.STONE.builtInRegistryHolder());
        assertTrue(Blocks.STONE.defaultBlockState().is(set));
        assertFalse(Blocks.DIRT.defaultBlockState().is(set));
        // 두 조회 사이에 청크가 로드·언로드되지 않게 그 칸의 주인 스레드에서 함께 본다(시험 스레드에서는 사이에 비동기 로드가 끝날 수 있다)
        on(() -> {
            assertSame(world.getHandle().getChunkIfLoaded(at.x() >> 4, at.z() >> 4),
                    world.getHandle().getChunkIfLoaded(new BlockPos(at.x(), at.y(), at.z())));
            return null;
        });
    }
}

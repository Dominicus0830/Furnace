// 바닐라 1.20.1 ServerEntity: 스폰 묶음은 지금 값(걸린 엔티티는 블록 자리)을 싣고, 갱신은 종류별 조건과 순서를 지킨다.
package org.domi.furnace.server.entity;

import static org.junit.jupiter.api.Assertions.*;

import org.domi.furnace.server.block.BlockPlacementTest;
import java.util.ArrayList;
import java.util.List;
import org.domi.furnace.server.ConcurrentEmbeddedChannel;
import org.domi.furnace.server.block.Dir;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.net.io.Types;
import org.domi.furnace.server.net.protocol.play.AddEntity;
import org.domi.furnace.server.net.protocol.play.SetEntityData;
import org.domi.furnace.server.net.protocol.play.SetEntityMotion;
import org.domi.furnace.server.net.protocol.play.UpdateAttributes;
import org.domi.furnace.server.net.protocol.PacketIds;
import org.junit.jupiter.api.Test;

class EntityTrackerPacketsTest {

    private final BlockPlacementTest.TestLevel level = new BlockPlacementTest.TestLevel();

    @Test
    void spawnPacketCarriesTheCurrentValuesNotTheLastSentOnes() {
        LivingEntity pig = (LivingEntity) Entities.create(level, "minecraft:pig");
        pig.moveTo(1.5, 64.0, 1.5, 0.0F, 0.0F);
        EntityTracker tracker = new EntityTracker(pig, 64);
        pig.moveTo(2.25, 65.0, 3.5, 90.0F, 45.0F);
        pig.yHeadRot = 180.0F;
        pig.setDeltaMovement(0.1, 0.2, 0.3);
        AddEntity add = (AddEntity) tracker.pairingPackets().get(0);
        assertEquals(new AddEntity(pig.id(), pig.uuid(), pig.type().id(), 2.25, 65.0, 3.5, 32, 64, 128, 0, 0.1, 0.2, 0.3), add);
        double[] sent = tracker.sentState();
        assertArrayEquals(new double[] {1.5, 64.0, 1.5}, java.util.Arrays.copyOf(sent, 3), "위치 기준은 그대로");
        assertArrayEquals(new double[] {0.1, 0.2, 0.3}, java.util.Arrays.copyOfRange(sent, 3, 6), "속도는 보낸 값이 된다");
        assertEquals(128, sent[8], "머리 각도도 보낸 값이 된다");
    }

    @Test
    void onlyArrowsMoveOnTheFirstUpdate() {
        for (String type : new String[] {"minecraft:pig", "minecraft:arrow"}) {
            Entity e = Entities.create(level, type);
            e.moveTo(1.5, 64.0, 1.5, 0.0F, 0.0F);
            EntityTracker tracker = new EntityTracker(e, 64);
            e.setPos(2.5, 64.0, 1.5);
            tracker.sendChanges();
            assertEquals(type.equals("minecraft:arrow") ? 2.5 : 1.5, tracker.sentState()[0], type);
        }
    }

    /** 늘 보는 사람 하나를 붙인 추적기. */
    private final ConcurrentEmbeddedChannel channel = new ConcurrentEmbeddedChannel();
    private final Player viewer = new Player(9000, java.util.UUID.randomUUID(), "Viewer", channel);

    private EntityTracker watched(Entity e) {
        viewer.applyMove(e.x(), e.y(), e.z(), 0, 0, true);
        EntityTracker tracker = new EntityTracker(e, 64);
        tracker.updatePlayer(viewer, new EntityTracker.Viewers() {
            @Override public int viewDistance(Player p) { return 10; }

            @Override public boolean chunkTracked(Player p, int chunkX, int chunkZ) { return true; }
        });
        assertTrue(tracker.isSeenBy(viewer));
        sentIds();
        return tracker;
    }

    /** 그사이 보는 사람에게 나간 패킷 번호. */
    private List<Integer> sentIds() {
        channel.runPendingTasks();
        List<Integer> ids = new ArrayList<>();
        Object o;
        while ((o = channel.readOutbound()) != null) {
            if (o instanceof io.netty.buffer.ByteBuf b) {
                ids.add(Types.readVarInt(b));
                b.release();
            }
        }
        return ids;
    }

    @Test
    void arrowsAlwaysSendPositionAndRotationTogether() {
        for (String type : new String[] {"minecraft:pig", "minecraft:arrow"}) {
            Entity e = Entities.create(level, type);
            e.moveTo(1.5, 64.0, 1.5, 0.0F, 0.0F);
            EntityTracker tracker = watched(e);
            for (int i = 0; i < e.type().updateInterval(); i++) tracker.sendChanges();
            sentIds();
            e.setPos(2.5, 64.0, 1.5);
            tracker.sendChanges();
            assertEquals(List.of(type.equals("minecraft:arrow") ? PacketIds.PLAY_CLIENTBOUND_MOVE_ENTITY_POS_ROT : PacketIds.PLAY_CLIENTBOUND_MOVE_ENTITY_POS), sentIds(), type);
        }
    }

    @Test
    void entityDataGoesBeforeAttributes() {
        LivingEntity bat = (LivingEntity) Entities.create(level, "minecraft:bat");   // 속도를 늘 보내지는 않는 종류
        bat.moveTo(1.5, 64.0, 1.5, 0.0F, 0.0F);
        EntityTracker tracker = watched(bat);
        bat.setHealth(1.0F);
        bat.attributes().get(org.domi.furnace.server.attribute.Attribute.MAX_HEALTH).setBaseValue(30.0);
        tracker.sendChanges();
        assertEquals(List.of(SetEntityData.ID, UpdateAttributes.ID), sentIds());
    }

    @Test
    void aGlidingLivingEntitySendsItsVelocity() {
        for (boolean gliding : new boolean[] {false, true}) {
            LivingEntity bat = (LivingEntity) Entities.create(level, "minecraft:bat");
            bat.moveTo(1.5, 64.0, 1.5, 0.0F, 0.0F);
            bat.setFallFlyingFlag(gliding);
            EntityTracker tracker = watched(bat);
            for (int i = 0; i < bat.type().updateInterval(); i++) tracker.sendChanges();
            sentIds();
            bat.setDeltaMovement(0.5, 0.0, 0.0);
            bat.hasImpulse = false;
            tracker.sendChanges();
            assertEquals(gliding, sentIds().contains(SetEntityMotion.ID), "gliding=" + gliding);
        }
    }

    @Test
    void hangingEntitiesSpawnAtTheirBlock() {
        Pos at = new Pos(3, 65, -4);
        Painting painting = new Painting(level, 1);
        painting.setPos(at.x(), at.y(), at.z());
        painting.setDirection(Dir.NORTH);
        painting.setVariant("minecraft:pointer");   // 4×4: 가운데가 블록 밖으로 반 칸 나간다
        assertNotEquals(at.y() + 0.5, painting.y());
        assertSpawnsAt(at, Dir.NORTH, painting);
        assertSpawnsAt(at, Dir.UP, new ItemFrame(level, 2, at, Dir.UP, false));
        assertSpawnsAt(at, 0, new LeashFenceKnotEntity(level, 3, at));

        EntityTracker tracker = watched(painting);
        for (int i = 0; i < painting.type().updateInterval() && i < 100; i++) tracker.sendChanges();
        painting.setVariant("minecraft:kebab");
        double[] sent = tracker.sentState();
        assertArrayEquals(new double[] {at.x(), at.y(), at.z()}, java.util.Arrays.copyOf(sent, 3), "이동은 블록 자리로 잰다");
    }

    private static void assertSpawnsAt(Pos at, int data, Entity e) {
        AddEntity add = (AddEntity) new EntityTracker(e, 64).pairingPackets().get(0);
        assertArrayEquals(new double[] {at.x(), at.y(), at.z(), data}, new double[] {add.x(), add.y(), add.z(), add.data()}, e.type().name());
    }

    @Test
    void anEmergingWardenSaysSoInItsSpawnPacket() {
        Warden warden = new Warden(level, 1);
        assertEquals(0, ((AddEntity) new EntityTracker(warden, 64).pairingPackets().get(0)).data());
        warden.setPose(Entity.POSE_EMERGING);
        assertEquals(1, ((AddEntity) new EntityTracker(warden, 64).pairingPackets().get(0)).data());
    }
}

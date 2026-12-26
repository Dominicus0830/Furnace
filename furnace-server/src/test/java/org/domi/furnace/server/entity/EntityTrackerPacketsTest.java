// 바닐라 1.20.1 ServerEntity: 스폰 묶음은 지금 값을 싣고, 첫 갱신에서는 화살만 위치·회전을 보낸다.
package org.domi.furnace.server.entity;

import static org.junit.jupiter.api.Assertions.*;

import org.domi.furnace.server.block.BlockPlacementTest;
import org.domi.furnace.server.net.protocol.play.AddEntity;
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
}

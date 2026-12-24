// 페어링 패킷을 바닐라 1.21.1 에 맞춘 것: 속성은 만들어진 것만, 배열 값 메타데이터(갑옷 거치대 자세)는 내용으로 견줘 기본값이면 보내지 않는다.
package org.domi.furnace.server.entity;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.attribute.Attribute;
import org.domi.furnace.server.block.BlockPlacementTest;
import org.domi.furnace.server.data.TagRegistries;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.net.protocol.play.SetEntityData;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class PacketParityTest {

    @BeforeAll
    static void install() { ItemContext.install(new TagRegistries(RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt"))); }

    @Test
    void armorStandSendsOnlyTouchedAttributeAndNoDefaultPose() {
        var level = new BlockPlacementTest.TestLevel();
        ArmorStand stand = new ArmorStand(level, level.nextEntityId());
        stand.moveTo(0.5, -60, 0.5, 0, 0);
        level.addFreshEntity(stand);
        stand.tick();
        assertEquals(List.of(Attribute.MOVEMENT_SPEED), stand.attributes().syncable().stream().map(i -> i.attribute()).toList());
        var values = stand.entityData.nonDefaultValues();
        if (values != null) assertTrue(values.stream().noneMatch(v -> v.serializer() == SetEntityData.SERIALIZER_ROTATIONS), values.toString());
    }

    @Test
    void poseEqualToDefaultByValueIsNotSent() {
        var level = new BlockPlacementTest.TestLevel();
        ArmorStand stand = new ArmorStand(level, level.nextEntityId());
        stand.moveTo(0.5, -60, 0.5, 0, 0);
        int id = ArmorStand.DATA_HEAD_POSE;
        float[] def = (float[]) stand.entityData.get(id);
        stand.entityData.set(id, new float[] {10, 0, 0});
        assertTrue(stand.entityData.nonDefaultValues().stream().anyMatch(v -> v.index() == id));
        stand.entityData.set(id, new float[] {def[0], -0.0F, def[2]});
        var values = stand.entityData.nonDefaultValues();
        assertTrue(values == null || values.stream().noneMatch(v -> v.index() == id), "Rotations.equals 는 == 비교");
    }
}

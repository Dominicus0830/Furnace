// 경험치 구슬: 값 단계 나누기, 같은 값 구슬 합치기(count), 저장/불러오기, 틱하면 떨어진다.
package org.domi.furnace.server.entity;

import org.domi.furnace.api.GameVersion;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.domi.furnace.server.block.BlockPlacementTest;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.junit.jupiter.api.Test;

class ExperienceOrbTest {

    @org.junit.jupiter.api.BeforeAll
    static void install() {
        org.domi.furnace.server.item.ItemContext.install(new org.domi.furnace.server.data.TagRegistries(
                org.domi.furnace.server.net.registry.RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
    }

    static List<ExperienceOrb> orbs(BlockPlacementTest.TestLevel level) {
        return level.getEntitiesOfClass(ExperienceOrb.class, new AABB(-50, -80, -50, 50, 80, 50), o -> true);
    }

    @Test
    void awardSplitsIntoSizeTiers() {
        var level = new BlockPlacementTest.TestLevel();
        ExperienceOrb.award(level, 0.5, -55, 0.5, 1000);
        var list = orbs(level);
        assertEquals(List.of(3, 73, 307, 617), list.stream().map(ExperienceOrb::value).sorted().toList());
        assertEquals(1000, list.stream().mapToInt(o -> o.value() * o.count()).sum());
    }

    @Test
    void sameValueOrbsMergeInsteadOfStackingEntities() {
        var level = new BlockPlacementTest.TestLevel();
        for (int i = 0; i < 6; i++) ExperienceOrb.award(level, 0.5, -55, 0.5, 1);
        int entities = orbs(level).size();
        int total = orbs(level).stream().mapToInt(o -> o.value() * o.count()).sum();
        assertEquals(6, total);
        assertTrue(entities <= 6);
    }

    @Test
    void getExperienceValueTiers() {
        assertEquals(1, ExperienceOrb.getExperienceValue(2));
        assertEquals(3, ExperienceOrb.getExperienceValue(6));
        assertEquals(7, ExperienceOrb.getExperienceValue(16));
        assertEquals(17, ExperienceOrb.getExperienceValue(36));
        assertEquals(2477, ExperienceOrb.getExperienceValue(100000));
    }

    @Test
    void savesAndLoads() {
        var level = new BlockPlacementTest.TestLevel();
        var orb = new ExperienceOrb(level, level.nextEntityId(), 1, -55, 1, 37);
        NbtCompound tag = orb.saveWithoutId(new NbtCompound());
        var back = new ExperienceOrb(level, level.nextEntityId());
        back.load(tag);
        assertEquals(37, back.value());
        assertEquals(1, back.count());
    }

    @Test
    void paperExpDataSpawnReasonRoundTrips() {
        var level = new BlockPlacementTest.TestLevel();
        var trigger = java.util.UUID.randomUUID();
        var source = java.util.UUID.randomUUID();
        var orb = new ExperienceOrb(level, level.nextEntityId(), 1, -55, 1, 7, ExperienceOrb.FISHING, trigger, source);
        NbtCompound tag = orb.saveWithoutId(new NbtCompound());
        NbtCompound paper = tag.getCompound("Paper.ExpData");
        assertEquals("FISHING", paper.getString("reason"));
        assertTrue(paper.tags().get("trigger") instanceof int[] u && u.length == 4);
        var back = new ExperienceOrb(level, level.nextEntityId());
        back.load(tag);
        assertEquals(ExperienceOrb.FISHING, back.spawnReason());
        assertEquals(trigger, back.triggerEntityId());
        assertEquals(source, back.sourceEntityId());

        // 까닭 없는 구슬은 UNKNOWN 이고 빈 Paper.ExpData 만 남긴다(Paper savePaperNBT)
        var plain = new ExperienceOrb(level, level.nextEntityId(), 1, -55, 1, 3);
        NbtCompound t2 = plain.saveWithoutId(new NbtCompound());
        assertTrue(t2.tags().get("Paper.ExpData") instanceof NbtCompound c && c.tags().isEmpty());
        assertEquals(ExperienceOrb.UNKNOWN, plain.spawnReason());
    }

    @Test
    void awardCarriesReasonToNewOrbs() {
        var level = new BlockPlacementTest.TestLevel();
        var who = java.util.UUID.randomUUID();
        ExperienceOrb.award(level, 0.5, -55, 0.5, 10, ExperienceOrb.EXP_BOTTLE, who, null);
        for (ExperienceOrb o : orbs(level)) {
            assertEquals(ExperienceOrb.EXP_BOTTLE, o.spawnReason());
            assertEquals(who, o.triggerEntityId());
            assertNull(o.sourceEntityId());
        }
    }

    @Test
    void fallsWithGravityWhenTicked() {
        var level = new BlockPlacementTest.TestLevel();
        var orb = new ExperienceOrb(level, level.nextEntityId(), 0.5, -40, 0.5, 5);
        level.addFreshEntity(orb);
        double y0 = orb.y();
        for (int i = 0; i < 60; i++) {
            orb.setOldPosAndRot();
            orb.tickCount++;
            orb.tick();
        }
        assertTrue(orb.y() < y0, "중력으로 떨어진다 y0=" + y0 + " y=" + orb.y() + " vy=" + orb.vy() + " removed=" + orb.isRemoved() + " " + orb.removalReason());
    }
}

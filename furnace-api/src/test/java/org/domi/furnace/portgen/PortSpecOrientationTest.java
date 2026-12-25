package org.domi.furnace.portgen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/** 1.21.2~ 인자 둘: 레드스톤 방향(Orientation, 번호 + 1 로 건넘)과 엔티티 줄의 제 레벨(ServerLevel, 확인만 하고 건너지 않음). */
class PortSpecOrientationTest {

    static final String NEIGHBOR = "  neighborChanged(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;"
            + "Lnet/minecraft/world/level/block/Block;Lnet/minecraft/world/level/redstone/Orientation;Z)V -> neighborChanged check=pos";
    static final String REST = "  isPreventingPlayerRest(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/player/Player;)Z -> isPreventingPlayerRest check=entity";

    @Test
    void orientationCrossesAsANumber() {
        PortSpec s = PortSpecTest.spec(PortSpecTest.HEAD, "class net.minecraft.world.level.block.CopperBulbBlock = block.types.CopperBulbBlock kind=block", NEIGHBOR);
        assertEquals(List.of(), s.problems);
        String server = String.join("\n", PortGen.generate("server", List.of(s)).values());
        String compat = String.join("\n", PortGen.generate("compat", List.of(s)).values());
        assertTrue(server.contains("PortKinds.orientation(a4)"), server);
        assertTrue(compat.contains("Peers.orientation(a4, "), compat);
    }

    @Test
    void theEntitysOwnLevelIsCheckedAndNotPassed() {
        PortSpec s = PortSpecTest.spec(PortSpecTest.HEAD, "class net.minecraft.world.entity.monster.ZombifiedPiglin = entity.ZombifiedPiglin kind=entity", REST);
        assertEquals(List.of(), s.problems);
        String server = String.join("\n", PortGen.generate("server", List.of(s)).values());
        String compat = String.join("\n", PortGen.generate("compat", List.of(s)).values());
        assertTrue(compat.contains("Peers.ownLevel(self, a0, "), compat);
        assertTrue(server.contains(".isPreventingPlayerRest(PortGuards.entityArg(a1, "), server);
        assertFalse(server.contains(" a0"), server);
    }

    @Test
    void otherLevelTypesOnEntityLinesAreRefused() {
        PortSpec s = PortSpecTest.spec(PortSpecTest.HEAD, "class net.minecraft.world.entity.monster.ZombifiedPiglin = entity.ZombifiedPiglin kind=entity",
                "  a(Lnet/minecraft/world/level/Level;)Z -> a check=entity");
        assertFalse(s.problems.isEmpty());
    }
}

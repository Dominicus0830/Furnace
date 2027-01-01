package org.domi.furnace.portgen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.domi.furnace.portgen.PortSpecTest.spec;

import java.util.List;
import org.junit.jupiter.api.Test;

/** {@code detached=read|write} 줄: 월드 밖 엔티티도 받는 줄의 규칙과 생성물 모양. */
class PortSpecDetachedLineTest {

    static final String H = PortSpecDetachedSetterTest.H;
    static final String FOX = "class net.minecraft.world.entity.animal.Fox = entity.Fox kind=entity";

    @Test
    void markedLinesTakeTheDetachedReceiver() {
        PortSpec s = spec(H, FOX, "  isDefending()Z -> isDefending check=entity detached=read", "  setDefending(Z)V -> setDefending check=entity detached=write",
                "  isFlying()Z -> isFlying check=entity");
        assertEquals(List.of(), s.problems);
        String stubs = PortGen.generate("compat", List.of(s)).get("org/domi/furnace/compat/nms/port/gen/EntityCorePorts.java");
        assertTrue(stubs.contains("Peers.entityOrDetached(self, W0)"), stubs);
        assertTrue(stubs.contains("Peers.entityOrDetached(self, W1)"), stubs);
        assertTrue(stubs.contains("Peers.entity(self, W2)"), stubs);
        assertFalse(stubs.contains("deferDetached"), "표시한 설정자는 넣을 때까지 미루지 않고 바로 한다");
        String server = PortGen.generate("server", List.of(s)).values().stream().reduce("", String::concat);
        assertTrue(server.contains("PortGuards.onEntityOrDetached(self, W0, false, "), server);
        assertTrue(server.contains("PortGuards.onEntityOrDetached(self, W1, true, "), server);
        assertTrue(server.contains("PortGuards.onEntity(self, W2, "), server);
    }

    @Test
    void misplacedMarksAreProblems() {
        assertProblem("void method", "  setDefending(Z)V -> setDefending check=entity detached=read");
        assertProblem("exclude each other", "  isDefending()Z -> isDefending check=entity detached=read detached=write");
        assertProblem("no entity arguments", "  canRide(Lnet/minecraft/world/entity/Entity;)Z -> canRide check=entity detached=read");
        PortSpec player = spec(H, "class net.minecraft.server.level.ServerPlayer = entity.Player kind=player", "  isBlocking()Z -> isBlocking check=entity detached=read");
        assertTrue(player.problems.stream().anyMatch(p -> p.contains("only goes on instance check=entity lines")), player.problems::toString);
    }

    private static void assertProblem(String want, String line) {
        PortSpec s = spec(H, FOX, line);
        assertTrue(s.problems.stream().anyMatch(p -> p.contains(want)), s.problems::toString);
    }
}

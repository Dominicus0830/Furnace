package org.domi.furnace.portgen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.domi.furnace.portgen.PortSpecTest.problem;
import static org.domi.furnace.portgen.PortSpecTest.spec;

import java.util.List;
import org.junit.jupiter.api.Test;

/** {@code null=<n>} 표지(2026-12-06): 바닐라가 null 을 받는 엔티티 인자 — 규칙과 호환·서버 생성물 모양. */
class PortSpecNullArgTest {

    static final String H = "#furnace-ports 1 1.21.1 area=2";
    static final String ENT = "class net.minecraft.world.entity.Entity = entity.Entity kind=entity";

    @Test
    void onlyEntityArguments() {
        assertEquals(List.of(), spec(H, ENT, "  hasPassenger(Lnet/minecraft/world/entity/Entity;)Z -> hasPassenger check=entity null=0").problems);
        problem("null=<n> needs the number of an entity argument", H, ENT, "  a(I)V -> a check=entity null=0");
        problem("null=<n> needs the number of an entity argument", H, ENT, "  b(Lnet/minecraft/world/entity/Entity;)V -> b check=entity null=1");
    }

    @Test
    void generatedShapesPassNullThrough() {
        PortSpec s = spec(H, ENT, "  hasPassenger(Lnet/minecraft/world/entity/Entity;)Z -> hasPassenger check=entity null=0");
        assertEquals(List.of(), s.problems);
        String impl = PortGen.generate("server", List.of(s)).get("org/domi/furnace/server/port/gen/EntityCorePortImpl.java");
        assertTrue(impl.contains(".hasPassenger(PortGuards.entityArgOrNull(a0, W0));"), impl);
        String stubs = PortGen.generate("compat", List.of(s)).get("org/domi/furnace/compat/nms/port/gen/EntityCorePorts.java");
        assertTrue(stubs.contains("b().entity$hasPassenger(Peers.entity(self, W0), Peers.entityOrNull(a0, W0));"), stubs);
    }
}

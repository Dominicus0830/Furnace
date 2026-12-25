package org.domi.furnace.portgen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.domi.furnace.portgen.PortSpecTest.spec;

import java.util.List;
import org.junit.jupiter.api.Test;

/** 월드 밖 엔티티 설정자(T-212·T-237): kind=entity 의 void set* 스텁만 기록·재생 줄을 앞에 둔다. */
class PortSpecDetachedSetterTest {

    static final String H = "#furnace-ports 1 1.21.3 area=2";
    static final String AS = "class net.minecraft.world.entity.decoration.ArmorStand = entity.ArmorStand kind=entity";
    static final String SP = "class net.minecraft.server.level.ServerPlayer = entity.Player kind=player";

    @Test
    void voidSettersOnEntityLinesDeferWhileDetached() {
        PortSpec s = spec(H, AS, "  setSmall(Z)V -> setSmall check=entity", "  isSmall()Z -> isSmall check=entity",
                "  setYBodyRot(F)V -> setYBodyRot check=entity", "  swing(Z)V -> swing check=entity");
        assertEquals(List.of(), s.problems);
        String stubs = PortGen.generate("compat", List.of(s)).get("org/domi/furnace/compat/nms/port/gen/EntityCorePorts.java");
        assertTrue(stubs.contains("if (Peers.deferDetached(self, W0, () -> ArmorStand$setSmall(self, a0))) return;"), stubs);
        assertTrue(stubs.contains("if (Peers.deferDetached(self, W2, () -> ArmorStand$setYBodyRot(self, a0))) return;"), stubs);
        assertFalse(stubs.contains("deferDetached(self, W1"), "읽기는 기록하지 않는다");
        assertFalse(stubs.contains("deferDetached(self, W3"), "설정자가 아닌 동작은 기록하지 않는다");
    }

    @Test
    void playerLinesDoNotDefer() {
        PortSpec s = spec("#furnace-ports 1 1.21.3 area=8", SP, "  setCamera(Lnet/minecraft/world/entity/Entity;)V -> setCamera check=entity");
        assertEquals(List.of(), s.problems);
        String stubs = PortGen.generate("compat", List.of(s)).values().stream().reduce("", String::concat);
        assertFalse(stubs.contains("deferDetached"), stubs);
    }
}

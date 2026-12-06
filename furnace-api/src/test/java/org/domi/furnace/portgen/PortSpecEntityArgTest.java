package org.domi.furnace.portgen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.domi.furnace.portgen.PortSpecTest.problem;
import static org.domi.furnace.portgen.PortSpecTest.spec;

import java.util.List;
import org.junit.jupiter.api.Test;

/** K5 엔티티 인자·반환(설계 port-kinds-batch-2026-12-05): check=entity 줄에서 받는 규칙과 세 생성물 모양. */
class PortSpecEntityArgTest {

    static final String H = "#furnace-ports 1 1.21.1 area=2";
    static final String ENT = "class net.minecraft.world.entity.Entity = entity.Entity kind=entity";
    static final String SP = "class net.minecraft.server.level.ServerPlayer = entity.Player kind=player";

    @Test
    void entityArgumentsAndReturnsOnEntityLines() {
        assertEquals(List.of(), spec(H, ENT, "  hasPassenger(Lnet/minecraft/world/entity/Entity;)Z -> hasPassenger check=entity",
                "  getRootVehicle()Lnet/minecraft/world/entity/Entity; -> rootVehicle check=entity",
                "  a(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/server/level/ServerPlayer;)V -> a check=entity",
                "  b()Lnet/minecraft/world/entity/LivingEntity; -> b check=entity").problems);
        assertEquals(List.of(), spec("#furnace-ports 1 1.21.1 area=8", SP, "  c(Lnet/minecraft/world/entity/Entity;)Z -> c check=entity menulock").problems);
        problem("an entity return needs check=pos or check=entity", "#furnace-ports 1 1.21.1 area=1",
                "class net.minecraft.world.level.block.SlimeBlock = block.types.SlimeBlock kind=block", "  static a()Lnet/minecraft/world/entity/Entity; -> a check=pure");
        problem("an entity argument needs check=pos, check=entity or check=menu", "#furnace-ports 1 1.21.1 area=1",
                "class net.minecraft.world.level.block.SlimeBlock = block.types.SlimeBlock kind=block", "  static a(Lnet/minecraft/world/entity/player/Player;)V -> a check=pure");
    }

    @Test
    void generatedShapes() {
        PortSpec s = spec(H, ENT, "  hasPassenger(Lnet/minecraft/world/entity/Entity;)Z -> hasPassenger check=entity",
                "  getControllingPassenger()Lnet/minecraft/world/entity/LivingEntity; -> getControllingPassenger check=entity");
        assertEquals(List.of(), s.problems);
        String iface = PortGen.generate("api", List.of(s)).get("org/domi/furnace/api/internal/port/EntityCorePort.java");
        assertTrue(iface.contains("boolean entity$hasPassenger(org.domi.furnace.api.entity.Entity self, org.domi.furnace.api.entity.Entity a0);"), iface);
        assertTrue(iface.contains("org.domi.furnace.api.entity.Entity entity$getControllingPassenger(org.domi.furnace.api.entity.Entity self);"), iface);
        String impl = PortGen.generate("server", List.of(s)).get("org/domi/furnace/server/port/gen/EntityCorePortImpl.java");
        // 인자: 주인 스레드에 온 뒤 바꾼다(다른 region 이면 빌림), 서버 메서드가 받는 형식은 호출 자리에서 추론
        assertTrue(impl.contains("PortKinds.entity(e, org.domi.furnace.server.entity.Entity.class, W0).hasPassenger(PortGuards.entityArg(a0, W0));"), impl);
        assertTrue(impl.contains("return PortKinds.entityOut(PortKinds.entity(e, org.domi.furnace.server.entity.Entity.class, W1).getControllingPassenger(), W1);"), impl);
        String stubs = PortGen.generate("compat", List.of(s)).get("org/domi/furnace/compat/nms/port/gen/EntityCorePorts.java");
        assertTrue(stubs.contains("b().entity$hasPassenger(Peers.entity(self, W0), Peers.entity(a0, W0));"), stubs);
        assertTrue(stubs.contains("public static net.minecraft.world.entity.LivingEntity Entity$getControllingPassenger(Object self)"), stubs);
        assertTrue(stubs.contains("return Peers.entityOf(net.minecraft.world.entity.LivingEntity.class, b().entity$getControllingPassenger(Peers.entity(self, W1)), W1);"), stubs);
        assertTrue(!stubs.contains("org.domi.furnace.server."), stubs);
    }
}

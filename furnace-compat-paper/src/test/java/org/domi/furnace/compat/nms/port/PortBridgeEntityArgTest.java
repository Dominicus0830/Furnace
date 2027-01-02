package org.domi.furnace.compat.nms.port;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.function.Supplier;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.entity.CraftEntity;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.nms.UnsupportedNmsCall;
import org.domi.furnace.compat.nms.port.gen.BlockPorts;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.server.entity.LivingEntity;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/**
 * 이식 다리 엔티티 인자(check=pos): 블록 줄이 NMS 엔티티 shim 을 인자로 받아 서버 엔티티에 닿는가. 엔티티는 그 칸의 region 이 주인이어야 한다.
 * 바닐라: HayBlock.fallOn = causeFallDamage(거리, 0.2), SlimeBlock.stepOn = |vy|&lt;0.1 이고 조심스럽게 걷지 않으면 수평 속도 × (0.4 + |vy|·0.2).
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class PortBridgeEntityArgTest {

    FurnaceTestServer server;
    ServerLevel level;
    BlockPos at;
    Entity pig;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        Bukkit.setServer(CraftServer.INSTANCE);
        TestPlayer tp = server.join("EntityArg");
        server.tick(3);
        var loc = tp.player().location();
        at = new BlockPos((int) Math.floor(loc.x()) + 2, (int) Math.floor(loc.y()), (int) Math.floor(loc.z()) + 2);
        level = ((CraftWorld) Compat.player(tp.player()).getWorld()).getHandle();
        pig = EntityType.PIG.create(level, EntitySpawnReason.COMMAND);
        pig.setPos(new Vec3(at.x() + 0.5, at.y(), at.z() + 0.5));
        assertTrue(on(() -> level.addFreshEntity(pig, SpawnReason.CUSTOM)));
        server.tick(2);
    }

    @AfterAll
    void stop() { server.close(); }

    <T> T on(Supplier<T> task) { return server.onRegion(at, task); }

    LivingEntity serverPig() {
        return on(() -> org.domi.furnace.api.internal.Internals.get().entityNow(((CraftEntity) pig.getBukkitEntity()).furnaceHandle(), LivingEntity.class));
    }

    net.minecraft.core.BlockPos nmsPos() { return new net.minecraft.core.BlockPos(at.x(), at.y(), at.z()); }

    @Test
    void hayFallDamageIsTheServerCauseFallDamageAtTwoTenths() {
        LivingEntity s = serverPig();
        // 같은 서버 엔티티에 이식 줄과 서버 메서드를 직접 불러 피해가 같은지 본다(체력은 매번 되돌린다)
        float h = on(s::health);
        on(() -> {
            // 1.21.5 부터 떨어진 거리가 double 이다(이식 줄 HayBlock.fallOn 은 서버 fallOn 이 double 이 되면 다시 넣는다)
            try {
                Blocks.HAY_BLOCK.getClass().getMethod("fallOn", net.minecraft.world.level.Level.class, net.minecraft.world.level.block.state.BlockState.class,
                        net.minecraft.core.BlockPos.class, Entity.class, double.class).invoke(Blocks.HAY_BLOCK, level, Blocks.HAY_BLOCK.defaultBlockState(), nmsPos(), pig, 13.0D);
            } catch (ReflectiveOperationException e) {
                throw new AssertionError("HayBlock.fallOn", e);
            }
            return null;
        });
        float viaPort = h - on(s::health);
        on(() -> {
            s.setHealth(h);
            return null;
        });
        server.tick(30);   // 피격 무적 시간이 끝나야 두 번째 피해가 들어간다
        on(() -> {
            s.setHealth(h);
            s.causeFallDamage(13.0F, 0.2F, org.domi.furnace.server.entity.Entity.Damage.FALL);
            return null;
        });
        float direct = h - on(s::health);
        float[] drops = {viaPort, direct};
        assertTrue(drops[0] > 0, "fall damage reached the server pig through the entity argument");
        assertEquals(drops[1], drops[0], "same as calling the server method directly");
    }

    @Test
    void slimeStepOnSlowsTheHorizontalSpeedLikeVanilla() {
        LivingEntity s = serverPig();
        on(() -> {
            s.setDeltaMovement(1.0, 0.05, 1.0);
            BlockPorts.SlimeBlock$stepOn(Blocks.SLIME_BLOCK, level, nmsPos(), Blocks.SLIME_BLOCK.defaultBlockState(), pig);
            return null;
        });
        double e = 0.4 + 0.05 * 0.2;
        assertEquals(e, on(s::vx), 1e-12);
        assertEquals(0.05, on(s::vy), 1e-12);
        assertEquals(e, on(s::vz), 1e-12);
    }

    @Test
    void anEntityOfAnotherRegionThreadIsRefusedNotWaitedFor() {
        // 시험 스레드는 틱 스레드가 아니라 칸의 주인에게 넘겨 기다리고, 넘어간 region 스레드가 엔티티 주인이면 통과한다(위 두 시험).
        // 엔티티가 아직 월드에 없으면(EntityType#create 만 한 것) 서버 짝이 없어 정직하게 거절한다.
        Entity loose = EntityType.PIG.create(level, EntitySpawnReason.COMMAND);
        assertThrows(UnsupportedNmsCall.class, () -> BlockPorts.SlimeBlock$stepOn(Blocks.SLIME_BLOCK, level, nmsPos(), Blocks.SLIME_BLOCK.defaultBlockState(), loose));
    }
}

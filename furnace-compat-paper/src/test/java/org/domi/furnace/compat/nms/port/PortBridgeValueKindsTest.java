package org.domi.furnace.compat.nms.port;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.entity.CraftEntity;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;
import org.domi.furnace.api.internal.port.PortRefused;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.nms.UnsupportedNmsCall;
import org.domi.furnace.compat.nms.port.gen.BlockPorts;
import org.domi.furnace.compat.nms.port.gen.EntityCorePorts;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.server.block.BlockBehaviors;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.port.PortKinds;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/**
 * 이식 다리 값 kind(설계 docs/roadmap/port-kinds-batch-2026-12-05.md K1): dir·enum·vec3 인자·반환, state·pos 반환.
 * 실제 줄(레드스톤 신호, 엔티티 자리·방향)은 스텁으로 부른 값이 서버를 직접 부른 값과 같은가, 바꾸기는 왕복이 같은가를 본다.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class PortBridgeValueKindsTest {

    FurnaceTestServer server;
    ServerLevel level;
    org.domi.furnace.api.world.BlockPos at;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        Bukkit.setServer(CraftServer.INSTANCE);
        TestPlayer tp = server.join("ValueKinds");
        server.tick(3);
        var loc = tp.player().location();
        at = new org.domi.furnace.api.world.BlockPos((int) Math.floor(loc.x()) + 3, (int) Math.floor(loc.y()), (int) Math.floor(loc.z()) + 3);
        level = ((CraftWorld) Compat.player(tp.player()).getWorld()).getHandle();
    }

    @AfterAll
    void stop() { server.close(); }

    <T> T on(Supplier<T> task) { return server.onRegion(at, task); }

    static BlockState named(String block, String... props) {
        var b = org.domi.furnace.server.block.Blocks.get();
        int s = b.defaultState(block);
        for (int i = 0; i < props.length; i += 2) s = b.prop(props[i]).with(s, props[i + 1]);
        return Block.stateById(s);
    }

    org.domi.furnace.server.block.BlockLevel serverLevel() {
        return server.internals().world().regionizer().ownerOf(at.x() >> 4, at.z() >> 4).level();
    }

    /** 신호 줄: 여섯 방향과 null 방향(바닐라는 null 을 비교만 한다 — 서버 −1 과 같은 결과)에서 스텁 = 서버 직접. */
    void sameSignals(BlockState state, boolean direct) {
        BlockPos p = new BlockPos(at.x(), at.y(), at.z());
        Pos sp = new Pos(at.x(), at.y(), at.z());
        int id = state.furnaceStateId();
        Direction[] dirs = {Direction.DOWN, Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST, null};
        int lit = 0;
        for (Direction d : dirs) {
            int n = d == null ? -1 : d.ordinal();
            int port = on(() -> direct ? signal(state, true, p, d) : signal(state, false, p, d));
            int srv = on(() -> direct ? BlockBehaviors.of(id).getDirectSignal(id, serverLevel(), sp, n) : BlockBehaviors.of(id).getSignal(id, serverLevel(), sp, n));
            assertEquals(srv, port, state + " " + (direct ? "direct " : "") + "signal toward " + d);
            if (port == 15) lit++;
        }
        assertTrue(lit > 0, state + " gives some signal");
    }

    int signal(BlockState s, boolean direct, BlockPos p, Direction d) {
        Block b = s.getBlock();
        String n = b.getClass().getSimpleName();
        return switch (n + (direct ? "#direct" : "")) {
            case "LeverBlock" -> BlockPorts.LeverBlock$getSignal(b, s, level, p, d);
            case "LeverBlock#direct" -> BlockPorts.LeverBlock$getDirectSignal(b, s, level, p, d);
            case "ButtonBlock" -> BlockPorts.ButtonBlock$getSignal(b, s, level, p, d);
            case "ButtonBlock#direct" -> BlockPorts.ButtonBlock$getDirectSignal(b, s, level, p, d);
            case "RedstoneTorchBlock" -> BlockPorts.RedstoneTorchBlock$getSignal(b, s, level, p, d);
            case "RedstoneTorchBlock#direct", "RedstoneWallTorchBlock#direct" -> BlockPorts.RedstoneTorchBlock$getDirectSignal(b, s, level, p, d);
            case "RedstoneWallTorchBlock" -> BlockPorts.RedstoneWallTorchBlock$getSignal(b, s, level, p, d);
            case "TripWireHookBlock" -> BlockPorts.TripWireHookBlock$getSignal(b, s, level, p, d);
            case "TripWireHookBlock#direct" -> BlockPorts.TripWireHookBlock$getDirectSignal(b, s, level, p, d);
            default -> throw new AssertionError("no line for " + n);
        };
    }

    @Test
    void redstoneSignalsWithDirectionArgumentsMatchTheServer() {
        sameSignals(named("minecraft:lever", "face", "wall", "facing", "east", "powered", "true"), false);
        sameSignals(named("minecraft:lever", "face", "floor", "facing", "north", "powered", "true"), true);
        sameSignals(named("minecraft:stone_button", "face", "ceiling", "facing", "south", "powered", "true"), true);
        sameSignals(named("minecraft:oak_button", "face", "wall", "facing", "west", "powered", "true"), false);
        sameSignals(named("minecraft:redstone_torch", "lit", "true"), false);
        sameSignals(named("minecraft:redstone_torch", "lit", "true"), true);
        sameSignals(named("minecraft:redstone_wall_torch", "facing", "north", "lit", "true"), false);
        sameSignals(named("minecraft:redstone_wall_torch", "facing", "north", "lit", "true"), true);
        sameSignals(named("minecraft:tripwire_hook", "facing", "south", "powered", "true", "attached", "true"), false);
        sameSignals(named("minecraft:tripwire_hook", "facing", "south", "powered", "true", "attached", "true"), true);
        // 꺼진 것은 0, 방향 인자가 Direction 이 아니면 정직하게 거절
        BlockState off = named("minecraft:lever", "face", "wall", "facing", "east", "powered", "false");
        BlockPos p = new BlockPos(at.x(), at.y(), at.z());
        assertEquals(0, (int) on(() -> BlockPorts.LeverBlock$getSignal(off.getBlock(), off, level, p, Direction.EAST)));
        assertThrows(UnsupportedNmsCall.class, () -> on(() -> BlockPorts.LeverBlock$getSignal(off.getBlock(), off, level, p, "east")));
    }

    Entity spawn(EntityType<?> type) {
        Entity e = type.create(level);
        e.setPos(new Vec3(at.x() + 0.5, at.y(), at.z() + 0.5));
        assertTrue(on(() -> level.addFreshEntity(e, SpawnReason.CUSTOM)));
        server.tick(1);
        return e;
    }

    <T extends org.domi.furnace.server.entity.Entity> T serverOf(Entity e, Class<T> c) {
        return on(() -> org.domi.furnace.api.internal.Internals.get().entityNow(((CraftEntity) e.getBukkitEntity()).furnaceHandle(), c));
    }

    @Test
    void entityPositionAndDirectionReturnsMatchTheServer() {
        Entity zombie = spawn(EntityType.ZOMBIE);
        var sZombie = serverOf(zombie, org.domi.furnace.server.entity.Mob.class);
        BlockPos onPos = on(() -> EntityCorePorts.Entity$getOnPos(zombie));
        Pos sOn = on(sZombie::getOnPos);
        assertEquals(new BlockPos(sOn.x(), sOn.y(), sOn.z()), onPos);
        BlockPos center = on(() -> EntityCorePorts.Mob$getRestrictCenter(zombie));
        assertEquals(BlockPos.ZERO, center, "vanilla restrictCenter starts at ZERO");
        on(() -> {
            sZombie.restrictTo(new Pos(at.x() + 2, at.y(), at.z() - 1), 8);
            return null;
        });
        assertEquals(new BlockPos(at.x() + 2, at.y(), at.z() - 1), on(() -> EntityCorePorts.Mob$getRestrictCenter(zombie)));

        Entity cart = spawn(EntityType.MINECART);
        var sCart = serverOf(cart, org.domi.furnace.server.entity.AbstractMinecart.class);
        for (float yaw : new float[] {0F, 90F, 180F, 270F, 45F}) {
            Direction d = on(() -> {
                sCart.setYRot(yaw);
                return EntityCorePorts.AbstractMinecart$getMotionDirection(cart);
            });
            int n = on(sCart::getMotionDirection);
            assertSame(Direction.values()[n], d, "yaw " + yaw);
        }
    }

    @Test
    void valueConversionsRoundTrip() {
        // dir: 서수 = 서버 Dir 번호, null ↔ −1
        for (Direction d : Direction.values()) assertSame(d, Peers.dirOf(Peers.dir(d, "t")));
        assertEquals(-1, Peers.dir(null, "t"));
        assertNull(Peers.dirOf(-1));
        assertEquals(org.domi.furnace.server.block.Dir.EAST, Peers.dir(Direction.EAST, "t"));
        // enum: 이름으로 건너 양쪽 valueOf
        for (InteractionResult r : InteractionResult.values()) {
            String n = Peers.enumName(r, InteractionResult.class, "t");
            var s = PortKinds.enumValue(org.domi.furnace.server.block.InteractionResult.class, n, "t");
            assertSame(r, Peers.enumOf(InteractionResult.class, PortKinds.enumName(s), "t"));
        }
        assertNull(Peers.enumName(null, InteractionResult.class, "t"));
        assertNull(PortKinds.enumValue(org.domi.furnace.server.block.InteractionResult.class, null, "t"));
        assertThrows(PortRefused.class, () -> PortKinds.enumValue(org.domi.furnace.server.block.InteractionResult.class, "NOPE", "t"));
        assertThrows(UnsupportedNmsCall.class, () -> Peers.enumName(Direction.UP, InteractionResult.class, "t"));
        // vec3: 성분 그대로, 서버 인자는 새 배열
        Vec3 v = new Vec3(1.25, -64.5, 3e7);
        double[] arr = PortKinds.vec3(Peers.vec3(v, "t"));
        assertEquals(3, arr.length);
        Vec3 back = Peers.vec3Of(PortKinds.vec3Out(arr));
        assertEquals(v.x, back.x);
        assertEquals(v.y, back.y);
        assertEquals(v.z, back.z);
        assertEquals(new org.domi.furnace.api.math.Vector3d(1, 2, 3), PortKinds.vec3Out(new org.domi.furnace.server.entity.Vec3(1, 2, 3)));
        assertNull(Peers.vec3Of(PortKinds.vec3Out((double[]) null)));
        // state·pos 반환
        BlockState lever = named("minecraft:lever", "powered", "true");
        assertSame(lever, Peers.stateOf(lever.furnaceStateId(), "t"));
        assertThrows(UnsupportedNmsCall.class, () -> Peers.stateOf(-5, "t"));
        assertEquals(new BlockPos(1, -2, 3), Peers.posOf(PortKinds.posOut(new Pos(1, -2, 3))));
        assertNull(Peers.posOf(PortKinds.posOut(null)));
    }
}

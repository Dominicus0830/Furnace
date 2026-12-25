package org.domi.furnace.compat.nms.port;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.function.Supplier;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.DyeColor;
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
            case "LeverBlock#direct" -> BlockPorts.LeverBlock$getDirectSignal(b, s, level, p, d);
            case "ButtonBlock#direct" -> BlockPorts.ButtonBlock$getDirectSignal(b, s, level, p, d);
            case "RedstoneTorchBlock" -> BlockPorts.RedstoneTorchBlock$getSignal(b, s, level, p, d);
            case "RedstoneTorchBlock#direct", "RedstoneWallTorchBlock#direct" -> BlockPorts.RedstoneTorchBlock$getDirectSignal(b, s, level, p, d);
            case "RedstoneWallTorchBlock" -> BlockPorts.RedstoneWallTorchBlock$getSignal(b, s, level, p, d);
            case "TripWireHookBlock#direct" -> BlockPorts.TripWireHookBlock$getDirectSignal(b, s, level, p, d);
            default -> throw new AssertionError("no line for " + n);
        };
    }

    @Test
    void redstoneSignalsWithDirectionArgumentsMatchTheServer() {
        // 레버·버튼·걸쇠 getSignal 은 상태만 보는 자동 연결(@idiom, 1-block.auto.links)이 이미 있어 이식 줄은 방향 쓰는 getDirectSignal 만
        sameSignals(named("minecraft:lever", "face", "wall", "facing", "east", "powered", "true"), true);
        sameSignals(named("minecraft:lever", "face", "floor", "facing", "north", "powered", "true"), true);
        sameSignals(named("minecraft:stone_button", "face", "ceiling", "facing", "south", "powered", "true"), true);
        sameSignals(named("minecraft:oak_button", "face", "wall", "facing", "west", "powered", "true"), true);
        sameSignals(named("minecraft:redstone_torch", "lit", "true"), false);
        sameSignals(named("minecraft:redstone_torch", "lit", "true"), true);
        sameSignals(named("minecraft:redstone_wall_torch", "facing", "north", "lit", "true"), false);
        sameSignals(named("minecraft:redstone_wall_torch", "facing", "north", "lit", "true"), true);
        sameSignals(named("minecraft:tripwire_hook", "facing", "south", "powered", "true", "attached", "true"), true);
        // 꺼진 것은 0, 방향 인자가 Direction 이 아니면 정직하게 거절
        BlockState off = named("minecraft:lever", "face", "wall", "facing", "east", "powered", "false");
        BlockPos p = new BlockPos(at.x(), at.y(), at.z());
        assertEquals(0, (int) on(() -> BlockPorts.LeverBlock$getDirectSignal(off.getBlock(), off, level, p, Direction.EAST)));
        assertThrows(UnsupportedNmsCall.class, () -> on(() -> BlockPorts.LeverBlock$getDirectSignal(off.getBlock(), off, level, p, "east")));
    }

    @Test
    void soundAndTextLinesMatchTheServer() {
        // 소리 반환: 서버 이름 → 등록된 소리(SoundEvents 상수와 같은 객체). 물 밖 돌고래는 바닐라처럼 entity.dolphin.ambient(난수 없음)
        Entity dolphin = spawn(EntityType.DOLPHIN);
        net.minecraft.sounds.SoundEvent s = on(() -> EntityCorePorts.Dolphin$getAmbientSound(dolphin));
        assertSame(net.minecraft.sounds.SoundEvents.DOLPHIN_AMBIENT, s);
        var sd = serverOf(dolphin, org.domi.furnace.server.entity.Dolphin.class);
        assertEquals(on(() -> sd.getAmbientSound()), s.getLocation().getPath());
        assertEquals("entity.dolphin.ambient", Peers.soundName(s, "t"), "minecraft sounds cross as their path, like the server's names");
        assertNull(Peers.soundOf(null, "t"));
        // 등록 안 된 이름은 범위 고정 없는 새 소리
        assertEquals("plugin:custom", Peers.soundOf("plugin:custom", "t").getLocation().toString());
        // 블록 소리: 수상한 모래의 솔질 소리 = 서버 블록 정의 값(1.21.3 바닐라는 다 솔질한 소리에도 같은 소리를 넣는다)
        BlockState sand = named("minecraft:suspicious_sand");
        assertEquals("item.brush.brushing.sand", BlockPorts.BrushableBlock$getBrushSound(sand.getBlock()).getLocation().getPath());
        assertEquals("item.brush.brushing.sand", BlockPorts.BrushableBlock$getBrushCompletedSound(sand.getBlock()).getLocation().getPath());
        // 글: 상자 이름(사용자 이름 없음) = 서버 번역 키, 왕복
        BlockPos p = new BlockPos(at.x(), at.y() + 2, at.z());
        on(() -> level.setBlock(p, net.minecraft.world.level.block.Blocks.CHEST.defaultBlockState(), 2 | 16));
        var be = on(() -> level.getBlockEntity(p));
        net.minecraft.network.chat.Component name = on(() -> BlockPorts.BaseContainerBlockEntity$getDisplayName(be));
        assertEquals(org.domi.furnace.api.text.Text.translatable("container.chest"), net.minecraft.network.chat.Component.furnace(name));
        var t = org.domi.furnace.api.text.Text.translatable("container.chest");
        assertEquals(t, Peers.text(Peers.textOf(t), "t"));
        assertNull(Peers.text(null, "t"));
    }

    Entity spawn(EntityType<?> type) {
        Entity e = type.create(level, EntitySpawnReason.COMMAND);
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

    static net.minecraft.world.item.ItemStack stack(String item) {
        return net.minecraft.world.item.ItemStack.fromFurnace(new org.domi.furnace.api.item.ItemStack(item, 1), 1);
    }

    /** 아이템 인자(K3): 동물 먹이 판정이 서버 직접 호출과 같다(먹이 태그). 아이템 반환은 새 스택, NBT 인자(K2)는 읽어 적용. */
    @Test
    void itemAndNbtLinesMatchTheServer() {
        String[][] foods = {{"COW", "minecraft:wheat"}, {"PIG", "minecraft:carrot"}, {"CHICKEN", "minecraft:wheat_seeds"}, {"SHEEP", "minecraft:wheat"},
                {"WOLF", "minecraft:beef"}, {"CAT", "minecraft:cod"}, {"RABBIT", "minecraft:dandelion"}, {"TURTLE", "minecraft:seagrass"}, {"FOX", "minecraft:sweet_berries"},
                {"BEE", "minecraft:poppy"}, {"FROG", "minecraft:slime_ball"}, {"CAMEL", "minecraft:cactus"}, {"ARMADILLO", "minecraft:spider_eye"},
                {"OCELOT", "minecraft:salmon"}, {"PANDA", "minecraft:bamboo"}};
        for (String[] f : foods) {
            EntityType<?> type = (EntityType<?>) readStatic(EntityType.class, f[0]);
            Entity e = spawn(type);
            var se = serverOf(e, org.domi.furnace.server.entity.Animal.class);
            for (String item : new String[] {f[1], "minecraft:stone"}) {
                var nms = stack(item);
                boolean port = on(() -> isFood(e, nms));
                boolean srv = on(() -> se.isFood(org.domi.furnace.server.plugin.ApiConvert.item(nms.furnaceValue())));
                assertEquals(srv, port, f[0] + " eats " + item);
                assertEquals(!item.equals("minecraft:stone"), port, f[0] + " food tag for " + item);
                assertEquals(1, nms.getCount(), "the argument stack is not changed");
            }
            on(() -> {
                e.discard();
                return null;
            });
        }
        Entity cod = spawn(EntityType.COD);
        var bucket = on(() -> EntityCorePorts.Cod$getBucketItemStack(cod));
        assertEquals(net.minecraft.world.item.Items.COD_BUCKET, bucket.getItem());
        assertEquals(1, bucket.getCount());
        assertTrue(bucket != on(() -> EntityCorePorts.Cod$getBucketItemStack(cod)), "copy: a new stack each call");

        Entity tadpole = spawn(EntityType.TADPOLE);
        var sTadpole = serverOf(tadpole, org.domi.furnace.server.entity.Tadpole.class);
        net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
        tag.putBoolean("Silent", true);
        tag.putFloat("Health", 3F);
        on(() -> {
            EntityCorePorts.Tadpole$loadFromBucketTag(tadpole, tag);
            return null;
        });
        assertTrue(on(sTadpole::isSilent));
        assertEquals(3F, (float) on(sTadpole::health));
        assertEquals(2, tag.getAllKeys().size(), "a read-only line leaves the tag as it was");
    }

    static boolean isFood(Entity e, Object stack) {
        return switch (e.getClass().getSimpleName()) {
            case "Cow" -> EntityCorePorts.Cow$isFood(e, stack);
            case "Pig" -> EntityCorePorts.Pig$isFood(e, stack);
            case "Chicken" -> EntityCorePorts.Chicken$isFood(e, stack);
            case "Sheep" -> EntityCorePorts.Sheep$isFood(e, stack);
            case "Wolf" -> EntityCorePorts.Wolf$isFood(e, stack);
            case "Cat" -> EntityCorePorts.Cat$isFood(e, stack);
            case "Rabbit" -> EntityCorePorts.Rabbit$isFood(e, stack);
            case "Turtle" -> EntityCorePorts.Turtle$isFood(e, stack);
            case "Fox" -> EntityCorePorts.Fox$isFood(e, stack);
            case "Bee" -> EntityCorePorts.Bee$isFood(e, stack);
            case "Frog" -> EntityCorePorts.Frog$isFood(e, stack);
            case "Camel" -> EntityCorePorts.Camel$isFood(e, stack);
            case "Armadillo" -> EntityCorePorts.Armadillo$isFood(e, stack);
            case "Ocelot" -> EntityCorePorts.Ocelot$isFood(e, stack);
            case "Panda" -> EntityCorePorts.Panda$isFood(e, stack);
            default -> throw new AssertionError(e.getClass().getName());
        };
    }

    static Object readStatic(Class<?> c, String field) {
        try {
            return c.getField(field).get(null);
        } catch (ReflectiveOperationException ex) {
            throw new AssertionError(ex);
        }
    }

    @Test
    void nbtInoutWritesBackLikeVanilla() {
        // 바닐라 addAdditionalSaveData 처럼: 있던 키는 남고, 서버가 쓴 키는 더해지거나 덮어쓴다
        net.minecraft.nbt.CompoundTag t = new net.minecraft.nbt.CompoundTag();
        t.putInt("Keep", 7);
        t.putInt("Over", 1);
        var neutral = Peers.nbt(t, "t");
        var server = PortKinds.nbt(neutral);
        server.putInt("Over", 2);
        server.putString("New", "x");
        PortKinds.nbtBack(server, neutral);
        Peers.nbtBack(neutral, t);
        assertEquals(7, t.getInt("Keep"));
        assertEquals(2, t.getInt("Over"));
        assertEquals("x", t.getString("New"));
        assertEquals(3, t.getAllKeys().size());
        assertNull(Peers.nbtOf(PortKinds.nbtOut(null)));
        assertNull(Peers.nbt(null, "t"));
        assertThrows(UnsupportedNmsCall.class, () -> Peers.nbt("tag", "t"));
        // 아이템: 빈 값은 바닐라 EMPTY, 모르는 아이템은 거절
        assertSame(net.minecraft.world.item.ItemStack.EMPTY, Peers.itemOf(PortKinds.itemOut(org.domi.furnace.server.entity.ItemStack.EMPTY)));
        assertThrows(PortRefused.class, () -> PortKinds.item(new org.domi.furnace.api.item.ItemStack("minecraft:no_such_item", 1), "t"));
    }

    @Test
    void valueConversionsRoundTrip() {
        // dir: 서수 = 서버 Dir 번호, null ↔ −1
        for (Direction d : Direction.values()) assertSame(d, Peers.dirOf(Peers.dir(d, "t")));
        assertEquals(-1, Peers.dir(null, "t"));
        assertNull(Peers.dirOf(-1));
        assertEquals(org.domi.furnace.server.block.Dir.EAST, Peers.dir(Direction.EAST, "t"));
        // enum: 이름으로 건너 양쪽 valueOf
        for (DyeColor r : DyeColor.values()) {
            String n = Peers.enumName(r, DyeColor.class, "t");
            var s = PortKinds.enumValue(org.domi.furnace.server.entity.DyeColor.class, n, "t");
            assertSame(r, Peers.enumOf(DyeColor.class, PortKinds.enumName(s), "t"));
        }
        assertNull(Peers.enumName(null, DyeColor.class, "t"));
        assertNull(PortKinds.enumValue(org.domi.furnace.server.entity.DyeColor.class, null, "t"));
        assertThrows(PortRefused.class, () -> PortKinds.enumValue(org.domi.furnace.server.entity.DyeColor.class, "NOPE", "t"));
        assertThrows(UnsupportedNmsCall.class, () -> Peers.enumName(Direction.UP, DyeColor.class, "t"));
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

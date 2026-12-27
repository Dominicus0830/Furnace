package org.domi.furnace.compat.shimgen.o3;

import static org.domi.furnace.compat.shimgen.o3.ShimChunkEngineProbe.OUT;
import static org.domi.furnace.compat.shimgen.o3.ShimChunkEngineProbe.at;
import static org.domi.furnace.compat.shimgen.o3.ShimChunkEngineProbe.call;
import static org.domi.furnace.compat.shimgen.o3.ShimChunkEngineProbe.check;
import static org.domi.furnace.compat.shimgen.o3.ShimChunkEngineProbe.part;
import static org.domi.furnace.compat.shimgen.o3.ShimChunkEngineProbe.refused;
import static org.domi.furnace.compat.shimgen.o3.ShimChunkEngineProbe.waitFor;

import java.lang.reflect.Proxy;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LightChunk;
import net.minecraft.world.level.chunk.LightChunkGetter;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.level.lighting.LevelLightEngine;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.entity.CraftEntity;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.entity.EntityType;
import org.domi.furnace.api.packet.PacketTypes;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;

/** 바닐라 내부 조각(엔티티 추적 표에서 빼고 넣기, 플러그인이 만든 추적기·빛 엔진·엔티티 관리자) — shim 쪽. {@link ChunkEngineShellTest} 가 따로 된 로더에서 부른다. */
public final class ShimVanillaPartsProbe {
    private ShimVanillaPartsProbe() {}

    public static List<String> run() {
        OUT.clear();
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start()) {
            Bukkit.setServer(CraftServer.INSTANCE);
            TestPlayer alice = server.join("Alice"), bob = server.join("Bob");
            server.awaitPlayersTicking();
            CraftPlayer a = (CraftPlayer) Bukkit.getPlayer(alice.uuid()), b = (CraftPlayer) Bukkit.getPlayer(bob.uuid());
            ServerLevel level = ((CraftWorld) a.getWorld()).getHandle();
            ChunkPos here = a.getHandle().chunkPosition();
            part("mob tracking", () -> mobTracking(server, level, here, alice, a));
            part("player tracking", () -> playerTracking(server, level, here, alice, a, bob, b));
            part("own tracker", () -> ownTracker(server, level, here, alice, a));
            part("pending changes", () -> pendingChanges(server, level, here));
            part("own light engine", () -> ownLight(level));
            part("own entity manager", () -> ownManager(server, level, here));
            part("registry bootstrap", ShimVanillaPartsProbe::bootstrap);
        } catch (Throwable t) {
            part("setup", () -> { throw new RuntimeException(t); });
        }
        return List.copyOf(OUT);
    }

    // ───── 추적 표 ─────

    private static Entity spawn(FurnaceTestServer server, ServerLevel level, ChunkPos here, CraftPlayer near, EntityType type) throws Exception {
        Entity[] out = {null};
        Location at = near.getLocation().clone().add(2, 0, 0);
        at(server, level, new ChunkPos(at.getBlockX() >> 4, at.getBlockZ() >> 4), () -> {
            var e = at.getWorld().spawnEntity(at, type);
            e.setPersistent(true);
            if (e instanceof org.bukkit.entity.Mob m) m.setAI(false);
            out[0] = ((CraftEntity) e).getHandle();
        });
        return out[0];
    }

    private static boolean shown(TestPlayer p, int id) {
        p.sync();
        return p.received(PacketTypes.Clientbound.ADD_ENTITY).stream().anyMatch(x -> x.entityId() == id)
                || p.received(PacketTypes.Clientbound.ADD_PLAYER).stream().anyMatch(x -> x.entityId() == id);
    }

    private static boolean hidden(TestPlayer p, int id) {
        p.sync();
        return p.received(PacketTypes.Clientbound.REMOVE_ENTITIES).stream().anyMatch(x -> x.entityIds().contains(id));
    }

    private static void untrack(ChunkMap map, Entity e) throws Exception { call(map, ChunkMap.class, "removeEntity", new Class<?>[] {Entity.class}, e); }

    /** 바닐라 removeEntity 는 보던 사람에게 지우고, addEntity 까지 다시 보이지 않는다. */
    private static void mobTracking(FurnaceTestServer server, ServerLevel level, ChunkPos here, TestPlayer alice, CraftPlayer a) throws Exception {
        ChunkMap map = level.getChunkSource().chunkMap;
        Entity cow = spawn(server, level, here, a, EntityType.COW);
        int id = cow.getId();
        waitFor(server, () -> shown(alice, id));
        check("a new mob is shown", true, shown(alice, id));
        alice.clearReceived();
        at(server, level, cow.chunkPosition(), () -> untrack(map, cow));
        server.tick(5);
        check("removeEntity hides it", true, hidden(alice, id));
        at(server, level, cow.chunkPosition(), () -> {
            check("not in the tracking table", false, map.entityMap.containsKey(id));
            check("no tracker", null, map.entityMap.get(id));
            check("but still in the level", cow, level.getEntity(id));
        });
        alice.clearReceived();
        server.tick(40);
        check("it stays hidden", false, shown(alice, id));
        at(server, level, cow.chunkPosition(), () -> map.addEntity(cow));
        waitFor(server, () -> shown(alice, id));
        check("addEntity shows it again", true, shown(alice, id));
        at(server, level, cow.chunkPosition(), () -> {
            check("back in the tracking table", true, map.entityMap.containsKey(id));
            map.addEntity(cow);   // Paper: 이미 있으면 오류만 적는다
            cow.discard();
        });
        server.tick(2);
    }

    private static void playerTracking(FurnaceTestServer server, ServerLevel level, ChunkPos here, TestPlayer alice, CraftPlayer a, TestPlayer bob, CraftPlayer b) throws Exception {
        ChunkMap map = level.getChunkSource().chunkMap;
        ServerPlayer who = b.getHandle();
        int id = b.getEntityId();
        at(server, level, who.chunkPosition(), () -> check("players see each other", true, map.entityMap.get(id).seenBy.contains(a.getHandle().connection)));
        alice.clearReceived();
        bob.clearReceived();
        at(server, level, who.chunkPosition(), () -> untrack(map, who));
        server.tick(5);
        check("removeEntity hides a player", true, hidden(alice, id));
        check("and hides the others from it", true, hidden(bob, a.getEntityId()));
        alice.clearReceived();
        bob.clearReceived();
        server.tick(20);
        check("a hidden player stays hidden", false, shown(alice, id));
        at(server, level, who.chunkPosition(), () -> map.addEntity(who));
        waitFor(server, () -> shown(alice, id) && shown(bob, a.getEntityId()));
        check("addEntity shows a player again", true, shown(alice, id));
        check("and the others to it", true, shown(bob, a.getEntityId()));
        check("still connected", true, bob.isConnected());
    }

    /** 플러그인이 바닐라 생성자로 만든 추적기(하위 클래스)를 표에 끼우면 서버 대신 그것이 돈다. */
    private static final class Counting {
        int updates, broadcasts;
    }

    private static ChunkMap.TrackedEntity counting(ChunkMap map, Entity e, Counting n) {
        return map.new TrackedEntity(e, 64, 3, true) {
            @Override
            public void updatePlayer(ServerPlayer player) {
                n.updates++;
                super.updatePlayer(player);
            }

            @Override
            public void broadcast(net.minecraft.network.protocol.Packet<?> packet) {
                n.broadcasts++;
                super.broadcast(packet);
            }
        };
    }

    private static void ownTracker(FurnaceTestServer server, ServerLevel level, ChunkPos here, TestPlayer alice, CraftPlayer a) throws Exception {
        ChunkMap map = level.getChunkSource().chunkMap;
        Entity pig = spawn(server, level, here, a, EntityType.PIG);
        int id = pig.getId();
        waitFor(server, () -> shown(alice, id));
        alice.clearReceived();
        Counting n = new Counting();
        ChunkMap.TrackedEntity[] made = {null}, before = {null};
        at(server, level, pig.chunkPosition(), () -> {
            before[0] = map.entityMap.get(id);
            made[0] = counting(map, pig, n);
            check("put gives the old tracker", before[0], map.entityMap.put(id, made[0]));
            check("the table holds the new one", true, map.entityMap.get(id) == made[0]);
        });
        waitFor(server, () -> shown(alice, id));
        check("the old tracker let go", true, hidden(alice, id));
        check("the new tracker shows the mob", true, shown(alice, id));
        check("it holds the viewer", true, made[0].seenBy.contains(a.getHandle().connection));
        check("it is asked every tick", true, n.updates > 0);
        alice.clearReceived();
        at(server, level, pig.chunkPosition(), () -> pig.setCustomName(net.minecraft.network.chat.Component.literal("Truffle")));
        server.tick(6);
        alice.sync();
        check("changes go through the new tracker", true, n.broadcasts > 0);
        check("and reach the viewer", true, alice.received(PacketTypes.Clientbound.SET_ENTITY_DATA).stream().anyMatch(p -> p.entityId() == id));
        // 서버 추적기를 도로 넣으면 원래대로
        alice.clearReceived();
        at(server, level, pig.chunkPosition(), () -> check("put back gives the plugin tracker", true, map.entityMap.put(id, before[0]) == made[0]));
        waitFor(server, () -> shown(alice, id));
        check("the server tracker shows it again", true, shown(alice, id));
        check("the plugin tracker is empty", true, made[0].seenBy.isEmpty());
        int asked = n.updates;
        server.tick(5);
        check("the plugin tracker is no longer asked", asked, n.updates);
        // 엔티티가 사라지면 끼운 추적기도 표에서 빠진다
        at(server, level, pig.chunkPosition(), () -> {
            map.entityMap.put(id, counting(map, pig, n));
            pig.discard();
        });
        waitFor(server, () -> !map.entityMap.containsKey(id));
        check("a gone mob leaves the table", false, map.entityMap.containsKey(id));
        at(server, level, here, () -> refused("the tracker of a player", UnsupportedOperationException.class,
                () -> map.entityMap.put(a.getEntityId(), counting(map, a.getHandle(), n))));
    }

    private static void pendingChanges(FurnaceTestServer server, ServerLevel level, ChunkPos here) throws Exception {
        server.tick(3);
        var holder = level.getChunkSource().chunkMap.getVisibleChunkIfPresent(here.toLong());
        BlockPos pos = new BlockPos(here.getMiddleBlockX(), level.getMinBuildHeight() + 5, here.getMiddleBlockZ());
        at(server, level, here, () -> {
            boolean before = holder.needsBroadcastChanges();
            level.setBlock(pos, Blocks.DIAMOND_BLOCK.defaultBlockState(), 3);
            check("a changed block waits to be sent (before: " + before + ")", true, holder.needsBroadcastChanges());
        });
        server.tick(3);
        at(server, level, here, () -> check("nothing waits after the tick", false, holder.needsBroadcastChanges()));
    }

    // ───── 플러그인이 만든 빛 엔진 ─────

    private static void set(ProtoChunk chunk, BlockPos at, net.minecraft.world.level.block.Block block) throws Exception {
        call(chunk, ProtoChunk.class, "setBlockState", new Class<?>[] {BlockPos.class, net.minecraft.world.level.block.state.BlockState.class, boolean.class}, at, block.defaultBlockState(), false);
    }

    private static void ownLight(ServerLevel level) throws Exception {
        ChunkPos pos = new ChunkPos(700, 700);
        ProtoChunk chunk = new ProtoChunk(pos, UpgradeData.EMPTY, level, level.registryAccess().registryOrThrow(Registries.BIOME), null);
        int y = 64;
        for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) set(chunk, new BlockPos(pos.getMinBlockX() + x, y, pos.getMinBlockZ() + z), Blocks.STONE);
        BlockPos lamp = new BlockPos(pos.getMinBlockX() + 8, y - 4, pos.getMinBlockZ() + 8);
        set(chunk, lamp, Blocks.GLOWSTONE);
        chunk.initializeLightSources();
        LevelLightEngine engine = new LevelLightEngine(new LightChunkGetter() {
            @Override
            public LightChunk getChunkForLighting(int x, int z) { return x == pos.x && z == pos.z ? chunk : null; }

            @Override
            public BlockGetter getLevel() { return level; }
        }, true, true);
        check("a new engine has no work", false, engine.hasLightWork());
        for (int i = 0; i < chunk.getSectionsCount(); i++) engine.updateSectionStatus(SectionPos.of(pos, chunk.getSectionYFromSectionIndex(i)), chunk.getSection(i).hasOnlyAir());
        engine.setLightEnabled(pos, true);
        engine.propagateLightSources(pos);
        check("the engine has work", true, engine.hasLightWork());
        check("the engine works", true, engine.runLightUpdates() > 0);
        var block = engine.getLayerListener(LightLayer.BLOCK);
        var sky = engine.getLayerListener(LightLayer.SKY);
        check("light of the lamp", 15, block.getLightValue(lamp));
        check("one block away", 14, block.getLightValue(lamp.above()));
        check("three blocks away", 12, block.getLightValue(lamp.offset(2, 1, 0)));
        check("sky above the roof", 15, sky.getLightValue(new BlockPos(lamp.getX(), y + 1, lamp.getZ())));
        check("dark under the roof", 0, sky.getLightValue(lamp));
        check("raw brightness", 14, engine.getRawBrightness(lamp.above(), 0));
        check("raw brightness at night", 11, engine.getRawBrightness(new BlockPos(lamp.getX(), y + 1, lamp.getZ()), 4));
        // 지붕을 뚫으면 하늘빛이 내려온다
        BlockPos hole = new BlockPos(lamp.getX() + 5, y, lamp.getZ());
        set(chunk, hole, Blocks.AIR);
        call(chunk.getSkyLightSources(), chunk.getSkyLightSources().getClass(), "update", new Class<?>[] {BlockGetter.class, int.class, int.class, int.class},
                chunk, hole.getX() & 15, hole.getY(), hole.getZ() & 15);
        engine.checkBlock(hole);
        engine.runLightUpdates();
        check("sky through the hole", 15, sky.getLightValue(hole.below()));
        check("sky beside the hole", 14, sky.getLightValue(hole.below().west()));
        // 등을 끄면 어두워진다
        set(chunk, lamp, Blocks.AIR);
        engine.checkBlock(lamp);
        engine.runLightUpdates();
        check("the lamp is gone", 0, block.getLightValue(lamp.above()));
        check("no work left", false, engine.hasLightWork());
    }

    // ───── 플러그인이 만든 엔티티 관리자 ─────

    private static void ownManager(FurnaceTestServer server, ServerLevel level, ChunkPos here) throws Exception {
        ClassLoader loader = ShimVanillaPartsProbe.class.getClassLoader();
        Class<?> manager = Class.forName("net.minecraft.world.level.entity.PersistentEntitySectionManager", true, loader);
        Class<?> callback = Class.forName("net.minecraft.world.level.entity.LevelCallback", true, loader);
        Class<?> storage = Class.forName("net.minecraft.world.level.entity.EntityPersistentStorage", true, loader);
        java.util.List<String> calls = new java.util.ArrayList<>();
        Object back = Proxy.newProxyInstance(loader, new Class<?>[] {callback}, (p, m, args) -> { calls.add(m.getName()); return null; });
        Object store = Proxy.newProxyInstance(loader, new Class<?>[] {storage}, (p, m, args) -> m.getName().equals("loadEntities") ? new java.util.concurrent.CompletableFuture<>() : null);
        Object own = manager.getConstructor(Class.class, callback, storage).newInstance(Entity.class, back, store);
        at(server, level, here, () -> {
            Entity cow = net.minecraft.world.entity.EntityType.COW.create(level), twin = net.minecraft.world.entity.EntityType.COW.create(level);
            cow.moveTo(here.getMiddleBlockX(), 100, here.getMiddleBlockZ(), 0, 0);
            twin.moveTo(here.getMiddleBlockX(), 100, here.getMiddleBlockZ(), 0, 0);
            twin.setUUID(cow.getUUID());
            Class<?>[] one = {net.minecraft.world.level.entity.EntityAccess.class};
            check("a new entity is taken", true, call(own, manager, "addNewEntity", one, cow));
            check("the same uuid is not", false, call(own, manager, "addNewEntity", one, twin));
            check("it is known", true, call(own, manager, "isLoaded", new Class<?>[] {java.util.UUID.class}, cow.getUUID()));
            check("the callback heard of it", true, calls.contains("onCreated"));
        });
    }

    /** 이미 채운 등록 표를 다시 채우면 Paper 처럼 던진다(등록이 끝난 뒤에는 새로 넣지 못한다). */
    private static void bootstrap() throws Exception {
        refused("BuiltInRegistries.bootStrap", IllegalStateException.class, () -> call(null, BuiltInRegistries.class, "bootStrap", new Class<?>[0]));
        Class<?> poi = net.minecraft.world.entity.ai.village.poi.PoiTypes.class;
        refused("PoiTypes.bootstrap", IllegalStateException.class,
                () -> call(null, poi, "bootstrap", new Class<?>[] {net.minecraft.core.Registry.class}, BuiltInRegistries.POINT_OF_INTEREST_TYPE));
    }
}

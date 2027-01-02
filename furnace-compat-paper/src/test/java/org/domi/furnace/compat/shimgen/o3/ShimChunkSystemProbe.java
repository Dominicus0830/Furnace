package org.domi.furnace.compat.shimgen.o3;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.TickingBlockEntity;
import net.minecraft.world.level.border.WorldBorder;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.persistence.PersistentDataType;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.nms.NmsBlockTickers;
import org.domi.furnace.compat.nms.NmsLevelFields;
import org.domi.furnace.compat.nms.UnsupportedNmsCall;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.test.FurnaceTestServer;

/**
 * 청크 시스템의 남은 자리(2026-12-23) — shim 쪽. {@link ChunkSystemShellTest} 가 전체 껍데기 로더에 올려 부른다. 블록 엔티티 틱 목록에 넣은 것을 서버가 돌리는지,
 * 청크 영속 데이터 칸이 Bukkit 쪽과 같은 값인지, 빛이 바뀌었다고 알리면 보는 사람에게 가는지, 청크 직렬화가 그 값을 싣는지 본다.
 */
public final class ShimChunkSystemProbe {

    private ShimChunkSystemProbe() {}

    private static final class Ticker implements TickingBlockEntity {
        final BlockPos pos;
        final boolean broken;
        final AtomicInteger ticks = new AtomicInteger();
        volatile boolean removed;

        Ticker(BlockPos pos, boolean broken) {
            this.pos = pos;
            this.broken = broken;
        }

        @Override
        public void tick() {
            ticks.incrementAndGet();
            if (broken) throw new IllegalStateException("probe ticker fails on purpose");
        }

        @Override
        public boolean isRemoved() { return removed; }

        @Override
        public BlockPos getPos() { return pos; }

        @Override
        public String getType() { return "probe:ticker"; }
    }

    static void check(List<String> out, String what, Object expected, Object actual) {
        if (!Objects.equals(expected, actual)) out.add(what + ": expected <" + expected + "> but was <" + actual + ">");
    }

    static void refused(List<String> out, String what, Runnable call) {
        try {
            call.run();
            out.add(what + ": was not refused");
        } catch (UnsupportedNmsCall expected) {
            // 거절해야 맞다
        }
    }

    public static List<String> run() throws Exception {
        var server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        List<String> out = new ArrayList<>();
        try {
            Bukkit.setServer(CraftServer.INSTANCE);
            // 저장된 청크를 읽으려면 구조물 자료(데이터 팩)가 있어야 한다
            var data = org.domi.furnace.server.world.storage.LevelData.create("world", 1234L, true, false, org.domi.furnace.server.world.GameMode.SURVIVAL, false,
                    org.domi.furnace.server.world.Difficulty.EASY, List.of("vanilla"), List.of());
            server.internals().dataPacks(org.domi.furnace.server.data.DataPackManager.start(java.nio.file.Path.of("../tools/vanilla-data/server-" + org.domi.furnace.api.GameVersion.MINECRAFT),
                    java.nio.file.Files.createTempDirectory("chunk-packs"), data,
                    org.domi.furnace.server.net.registry.RegistrySet.load("registries/" + org.domi.furnace.api.GameVersion.RESOURCE_TAG + ".txt"), true, List.of("vanilla"), List.of()));
            var tp = server.join("ChunkProbe");
            server.awaitPlayersTicking();
            var loc = tp.player().location();
            var at = new org.domi.furnace.api.world.BlockPos((int) Math.floor(loc.x()) + 2, (int) Math.floor(loc.y()) + 3, (int) Math.floor(loc.z()) + 2);
            var pos = new BlockPos(at.x(), at.y(), at.z());
            ServerLevel level = ((CraftWorld) Compat.player(tp.player()).getWorld()).getHandle();

            tickers(server, level, pos, out);
            persistentData(server, level, at, pos, out);

            server.onRegion(at, () -> {
                var chunk = level.getChunkAt(pos);
                var section = chunk.getSection(chunk.getSectionIndex(pos.getY()));
                level.setBlock(pos, Blocks.OAK_FENCE.defaultBlockState(), 2);
                check(out, "a fence is a special colliding block", true, section.moonrise$hasSpecialCollidingBlocks());
                return null;
            });

            server.tick(2);
            tp.sync();
            tp.clearReceived();
            // 바닐라처럼 빛 갱신은 그 청크가 시야 끝인 사람에게만 간다(안쪽은 손님이 스스로 계산한다)
            var map = level.getChunkSource().chunkMap;
            net.minecraft.world.level.ChunkPos edge = null, center = new net.minecraft.world.level.ChunkPos(pos);
            for (int dx = -16; dx <= 16 && edge == null; dx++) {
                var c = new net.minecraft.world.level.ChunkPos(center.x + dx, center.z);
                if (!map.getPlayers(c, true).isEmpty()) edge = c;
            }
            var target = edge;
            check(out, "an edge chunk exists", true, target != null);
            level.getChunkSource().onLightUpdate(LightLayer.SKY, SectionPos.of(center, pos.getY() >> 4));
            level.getChunkSource().onLightUpdate(LightLayer.SKY, SectionPos.of(target, pos.getY() >> 4));
            server.tick(2);
            tp.sync();
            var lights = tp.received(org.domi.furnace.api.packet.PacketTypes.Clientbound.LIGHT_UPDATE);
            check(out, "light sent again", List.of(target), lights.stream().map(p -> new net.minecraft.world.level.ChunkPos(p.x(), p.z())).toList());

            check(out, "nothing waits for the main thread", 0, level.getChunkSource().getPendingTasksCount());
            var structures = NmsLevelFields.structureCheck(level);
            check(out, "one structure check per level", structures, NmsLevelFields.structureCheck(level));

            check(out, "players by chunk", 1, NmsLevelFields.playersPerChunk(map.getDistanceManager()).size());
            events(level, out);
            border(level, out);
        } finally {
            server.close();
        }
        return out;
    }

    private static void tickers(FurnaceTestServer server, ServerLevel level, BlockPos pos, List<String> out) {
        var at = new org.domi.furnace.api.world.BlockPos(pos.getX(), pos.getY(), pos.getZ());
        BlockPos furnace = pos.above(2);
        server.onRegion(at, () -> level.setBlock(furnace, Blocks.FURNACE.defaultBlockState(), 3));
        server.tick(1);
        Ticker good = new Ticker(pos, false), bad = new Ticker(pos, true);
        server.onRegion(at, () -> {
            level.addBlockEntityTicker(good);
            NmsBlockTickers.of(level).add(bad);
            return null;
        });
        server.tick(3);
        check(out, "the server ticks it", 3, good.ticks.get());
        check(out, "a failing ticker is dropped", 1, bad.ticks.get());
        List<TickingBlockEntity> now = NmsBlockTickers.of(level);
        check(out, "listed as the same object", true, now.contains(good));
        check(out, "failed one is gone", false, now.contains(bad));
        var stove = now.stream().filter(t -> t.getPos().equals(furnace)).toList();
        check(out, "server furnace listed", List.of("minecraft:furnace"), stove.stream().map(TickingBlockEntity::getType).toList());
        refused(out, "removing a server ticker", () -> now.remove(stove.getFirst()));
        check(out, "removed by the plugin", true, now.remove(good));
        server.tick(2);
        check(out, "no more ticks", 3, good.ticks.get());
        check(out, "no longer listed", false, NmsBlockTickers.of(level).contains(good));
        Ticker over = new Ticker(pos, false);
        level.addBlockEntityTicker(over);   // 다른 스레드
        server.tick(1);
        over.removed = true;
        int seen = over.ticks.get();
        server.tick(2);
        check(out, "ticked after an off-thread add", true, seen >= 1);
        check(out, "isRemoved ends it", seen, over.ticks.get());
        check(out, "and it leaves the list", false, NmsBlockTickers.of(level).contains(over));
        refused(out, "a ticker in an unloaded chunk", () -> level.addBlockEntityTicker(new Ticker(pos.offset(100_000, 0, 0), false)));
    }

    private static void persistentData(FurnaceTestServer server, ServerLevel level, org.domi.furnace.api.world.BlockPos at, BlockPos pos, List<String> out) {
        NamespacedKey key = new NamespacedKey("probe", "chunk");
        // Dynmap 류: 주인이 아닌 스레드에서도 서버가 디스크에 쓰는 꼴로 직렬화한다
        CompoundTag outside = ChunkCodec.write(level, server.onRegion(at, () -> level.getChunkAt(pos)));
        check(out, "serialized off the owner thread", "minecraft:full", outside.getString("Status"));
        check(out, "data version and sections", true, outside.contains("DataVersion") && !outside.getListOrEmpty("sections").isEmpty());
        server.onRegion(at, () -> {
            var chunk = level.getChunkAt(pos);
            var bukkit = level.getWorld().getChunkAt(pos.getX() >> 4, pos.getZ() >> 4).getPersistentDataContainer();
            chunk.persistentDataContainer.set(key, PersistentDataType.INTEGER, 7);
            check(out, "Bukkit sees the field", 7, bukkit.get(key, PersistentDataType.INTEGER));
            check(out, "marked dirty", true, chunk.persistentDataContainer.dirty());
            bukkit.set(key, PersistentDataType.INTEGER, 8);
            check(out, "the field sees Bukkit", 8, chunk.persistentDataContainer.get(key, PersistentDataType.INTEGER));
            CompoundTag saved = ChunkCodec.write(level, chunk);
            check(out, "serialized with the chunk", 8, saved.getCompoundOrEmpty("ChunkBukkitValues").getIntOr("probe:chunk", 0));
            check(out, "serialized position", pos.getX() >> 4, saved.getInt("xPos"));
            // 저장 꼴을 다시 읽으면 같은 블록·같은 플러그인 값의 떨어진 청크가 된다
            var back = ChunkCodec.read(level, chunk.getPos(), saved);
            check(out, "read back data", 8, back.persistentDataContainer.get(key, PersistentDataType.INTEGER));
            check(out, "read back block", chunk.getBlockState(pos.below(3)), back.getBlockState(pos.below(3)));
            saved.putInt("DataVersion", 99_999);
            try {
                ChunkCodec.read(level, chunk.getPos(), saved);
                out.add("a chunk from a newer version was accepted");
            } catch (IllegalStateException expected) {
                check(out, "refused instead of stopping the server", true, expected.toString().contains("Furnace keeps running"));
            }
            var there = new org.bukkit.craftbukkit.CraftChunk(chunk);
            check(out, "Bukkit chunk of an NMS chunk", chunk.getPos(), new net.minecraft.world.level.ChunkPos(there.getX(), there.getZ()));
            return null;
        });
    }

    /** 청크 직렬화(1.21.2~ SerializableChunkData). 껍데기에만 있는 클래스라 반사로. */
    private static final class ChunkCodec {
        private static final String DATA = "net.minecraft.world.level.chunk.storage.SerializableChunkData";

        static net.minecraft.world.level.chunk.ChunkAccess read(ServerLevel level, net.minecraft.world.level.ChunkPos pos, CompoundTag tag) {
            try {
                Class<?> data = Class.forName(DATA);
                Object parsed = data.getMethod("parse", net.minecraft.world.level.LevelHeightAccessor.class, net.minecraft.core.RegistryAccess.class, CompoundTag.class)
                        .invoke(null, level, level.registryAccess(), tag);
                for (var m : data.getMethods()) {
                    if (!m.getName().equals("read") || m.getParameterCount() != 4) continue;
                    Object storage = m.getParameterTypes()[2].getConstructor(String.class, net.minecraft.resources.ResourceKey.class, String.class)
                            .newInstance("probe", level.dimension(), "chunk");
                    return (net.minecraft.world.level.chunk.ChunkAccess) m.invoke(parsed, level, level.getPoiManager(), storage, pos);
                }
                throw new IllegalStateException("no SerializableChunkData.read");
            } catch (ReflectiveOperationException e) {
                throw e.getCause() instanceof RuntimeException r ? r : new IllegalStateException(e.getCause() == null ? e : e.getCause());
            }
        }

        static CompoundTag write(ServerLevel level, net.minecraft.world.level.chunk.ChunkAccess chunk) {
            try {
                Class<?> data = Class.forName(DATA);
                return (CompoundTag) data.getMethod("write").invoke(
                        data.getMethod("copyOf", ServerLevel.class, net.minecraft.world.level.chunk.ChunkAccess.class).invoke(null, level, chunk));
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e.getCause() == null ? e : e.getCause());
            }
        }
    }

    private static void events(ServerLevel level, List<String> out) {
        for (org.bukkit.GameEvent e : org.bukkit.GameEvent.values()) {
            var nms = org.bukkit.craftbukkit.CraftGameEvent.bukkitToMinecraft(e);
            check(out, "game event " + e.getKey(), e, org.bukkit.craftbukkit.CraftGameEvent.minecraftToBukkit(nms));
            check(out, "radius of " + e.getKey(), e.getRange(), nms.notificationRadius());
        }
        check(out, "wire handler per level", true, level.furnaceWireHandler() == NmsLevelFields.wireHandler(level));
        long tick = level.getLagCompensationTick();
        check(out, "wall clock tick", true, tick >= 0 && level.getLagCompensationTick() >= tick);
    }

    private static void border(ServerLevel level, List<String> out) {
        WorldBorder own = new WorldBorder();
        own.setCenter(10, -20);
        own.setSize(300);
        own.setWarningBlocks(9);
        CompoundTag tag = new CompoundTag();
        own.createSettings().write(tag);
        check(out, "saved center", "10.0/-20.0", tag.getDouble("BorderCenterX") + "/" + tag.getDouble("BorderCenterZ"));
        check(out, "saved size", 300.0, tag.getDouble("BorderSize"));
        check(out, "saved warning blocks", 9.0, tag.getDouble("BorderWarningBlocks"));
        var back = WorldBorder.Settings.read(new com.mojang.serialization.Dynamic<>(net.minecraft.nbt.NbtOps.INSTANCE, tag), WorldBorder.DEFAULT_SETTINGS);
        check(out, "read back", "10.0/300.0/9", back.getCenterX() + "/" + back.getSize() + "/" + back.getWarningBlocks());
        level.getWorldBorder().tick();
    }
}

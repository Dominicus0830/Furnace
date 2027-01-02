package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ca.spottedleaf.moonrise.patches.chunk_system.level.entity.EntityLookup;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.compat.thread.PrimaryThread;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.world.poi.PoiTypes;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/**
 * 레벨 shim 의 Paper 표지 칸과 moonrise 엔티티 찾기(설계 docs/compat/level-shim-roots-design-2026-12-16.md 2장·4.1). 칸만 있는 것이 아니라
 * 그 칸을 보는 동작이 서버에 걸리는지 본다: pvpMode 는 서버 월드 pvp, preventPoiUpdated 는 서버 POI 갱신, captureDrops 는 엔티티 넣기·서버 부수기.
 * 표지는 Paper 주 스레드 자리(전역 스레드)에서만 적용한다 — 쓰기 기록(captureTreeGeneration)과 같은 규칙.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class NmsLevelPaperFlagsTest {

    FurnaceTestServer server;
    ServerLevel level;
    org.domi.furnace.api.world.BlockPos origin;
    int next;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(CraftServer.INSTANCE);
        origin = new org.domi.furnace.api.world.BlockPos(4 * 16, -50, 4 * 16);   // 슈퍼플랫 땅(-61..-60) 위 공중
        for (int dx = -1; dx <= 2; dx++)
            for (int dz = -1; dz <= 2; dz++) server.loadChunk(origin.chunkX() + dx, origin.chunkZ() + dz);
        level = ((CraftWorld) Compat.world(server.overworld())).getHandle();
    }

    @AfterAll
    void stop() { server.close(); }

    <T> T owner(Supplier<T> task) { return server.onRegion(origin, task); }

    /** Bukkit 동기 작업 자리: 전역 스레드(region 빌림 구간). */
    <T> T sync(Supplier<T> task) {
        return server.onGlobal(() -> {
            try (var s = PrimaryThread.enter()) {
                return task.get();
            }
        });
    }

    BlockPos fresh() {
        int i = next++;
        return new BlockPos(origin.x() + 2 + (i % 4) * 3, origin.y(), origin.z() + 2 + (i / 4) * 3);
    }

    org.domi.furnace.server.world.poi.PoiType serverPoi(BlockPos at) {
        return owner(() -> server.internals().world().regionizer().ownerOf(at.getX() >> 4, at.getZ() >> 4).level().poiManager()
                .getType(new Pos(at.getX(), at.getY(), at.getZ())));
    }

    // ---- pvpMode

    @Test
    void pvpModeReadsAndWritesTheServerWorldValue() {
        var world = server.overworld();
        boolean before = world.isPvp();
        try {
            NmsLevelFields.pvpMode(level, net.kyori.adventure.util.TriState.FALSE);
            assertFalse(world.isPvp(), "칸 쓰기가 서버 월드 pvp 를 바꾼다");
            assertFalse(level.getWorld().getPVP());
            world.setPvp(true);
            assertEquals(net.kyori.adventure.util.TriState.TRUE, NmsLevelFields.pvpMode(level), "칸 읽기가 서버 값을 비춘다");
        } finally {
            world.setPvp(before);
        }
    }

    // ---- preventPoiUpdated

    @Test
    void preventPoiUpdatedSkipsTheServerPoiUpdateOnTheGlobalThread() {
        BlockPos kept = fresh(), skipped = fresh();
        sync(() -> level.setBlock(kept, Blocks.COMPOSTER.defaultBlockState(), 3));
        assertSame(PoiTypes.FARMER, serverPoi(kept), "표지가 꺼져 있으면 퇴비통이 농부 POI 가 된다");
        level.preventPoiUpdated = true;
        try {
            assertTrue(sync(() -> level.setBlock(skipped, Blocks.COMPOSTER.defaultBlockState(), 3)), "쓰기 자체는 된다");
        } finally {
            level.preventPoiUpdated = false;
        }
        assertSame(Blocks.COMPOSTER, owner(() -> level.getBlockState(skipped).getBlock()));
        assertNull(serverPoi(skipped), "Paper notifyAndUpdatePhysics: 표지가 켜져 있으면 onBlockStateChange 를 건너뛴다");
        // 표지는 쓰기 동안만 켜진다 — 다음 쓰기는 다시 POI 를 갱신한다
        sync(() -> level.setBlock(skipped, Blocks.AIR.defaultBlockState(), 3));
        sync(() -> level.setBlock(skipped, Blocks.COMPOSTER.defaultBlockState(), 3));
        assertSame(PoiTypes.FARMER, serverPoi(skipped));
    }

    @Test
    void preventPoiUpdatedDoesNotLeakIntoRegionThreadWrites() {
        BlockPos at = fresh();
        level.preventPoiUpdated = true;
        try {
            owner(() -> level.setBlock(at, Blocks.COMPOSTER.defaultBlockState(), 3));
        } finally {
            level.preventPoiUpdated = false;
        }
        assertSame(PoiTypes.FARMER, serverPoi(at), "전역 스레드가 켠 표지는 region 스레드의 쓰기에 섞이지 않는다");
    }

    // ---- captureDrops

    @Test
    void captureDropsRefusesAServerBreakThatWouldSpawnTheDrops() {
        BlockPos at = fresh();
        sync(() -> level.setBlock(at, Blocks.COMPOSTER.defaultBlockState(), 3));
        level.captureDrops = new ArrayList<>();
        try {
            var e = assertThrows(UnsupportedNmsCall.class, () -> sync(() -> level.destroyBlock(at, true)));
            assertTrue(e.getMessage().contains("captureDrops"), e.getMessage());
            assertSame(Blocks.COMPOSTER, owner(() -> level.getBlockState(at).getBlock()), "거절하면 아무것도 바꾸지 않는다");
            assertTrue(sync(() -> level.destroyBlock(at, false)), "떨굼 없는 부수기는 기록과 상관없다");
        } finally {
            level.captureDrops = null;
        }
    }

    @Test
    void captureDropsSeesTheItemEntityAddBeforeTheServer() {
        BlockPos at = fresh();
        var item = owner(() -> {
            var n = EntityType.byString("minecraft:item").orElseThrow().create(level, EntitySpawnReason.COMMAND);
            n.absSnapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0F, 0F);
            return n;
        });
        level.captureDrops = new ArrayList<>();
        try {
            // Paper ServerLevel#addEntity: 빈 아이템 엔티티는 captureDrops 보다 먼저 거짓(목록에도 세상에도 없다)
            assertFalse(sync(() -> level.addFreshEntity(item)));
            assertTrue(level.captureDrops.isEmpty());
        } finally {
            level.captureDrops = null;
        }
    }

    // ---- EntityLookup 상자 찾기

    @Test
    void entityLookupFindsTheSameEntitiesAsTheServerBox() {
        BlockPos at = fresh();
        List<Entity> spawned = owner(() -> {
            List<Entity> out = new ArrayList<>();
            for (int i = 0; i < 3; i++) {
                var n = EntityType.byString(i == 2 ? "minecraft:cow" : "minecraft:pig").orElseThrow().create(level, EntitySpawnReason.COMMAND);
                n.absSnapTo(at.getX() + 0.5 + i, at.getY(), at.getZ() + 0.5, 0F, 0F);
                n.setUUID(UUID.randomUUID());
                assertTrue(level.addFreshEntity(n));
                out.add(level.getEntity(n.getUUID()));
            }
            return out;
        });
        try {
            AABB box = new AABB(at.getX() - 1, at.getY() - 1, at.getZ() - 1, at.getX() + 4, at.getY() + 2, at.getZ() + 2);
            EntityLookup lookup = level.moonrise$getEntityLookup();
            owner(() -> {
                Set<UUID> server = new HashSet<>();
                for (var e : level.getWorld().furnaceHandle().entitiesInBoxNow(new org.domi.furnace.api.world.Aabb(box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ))) {
                    server.add(e.uniqueId());
                }
                List<Entity> all = new ArrayList<>();
                lookup.getEntities((Entity) null, box, all, null);
                assertEquals(server, uuids(all), "except 없음·술어 없음 = 서버 상자 찾기");
                assertEquals(3, all.size());

                List<Entity> but = new ArrayList<>();
                lookup.getEntities(spawned.get(0), box, but, null);
                assertEquals(2, but.size(), "except 는 빠진다");

                List<Entity> pigs = new ArrayList<>();
                lookup.getEntities(EntityType.byString("minecraft:pig").orElseThrow(), box, pigs, null);
                assertEquals(2, pigs.size(), "종류로 거른다");

                List<Entity> cows = new ArrayList<>();
                lookup.getEntities(net.minecraft.world.entity.LivingEntity.class, null, box, cows, (Entity e) -> e.getType() == EntityType.byString("minecraft:cow").orElseThrow());
                assertEquals(1, cows.size(), "클래스 + 술어");

                List<Entity> one = new ArrayList<>();
                lookup.getEntities((Entity) null, box, one, null, 1);
                assertEquals(1, one.size(), "개수 제한에 닿으면 멈춘다");
                return null;
            });
        } finally {
            owner(() -> {
                for (var e : spawned) e.getBukkitEntity().remove();
                return null;
            });
        }
    }

    static Set<UUID> uuids(List<Entity> list) {
        Set<UUID> out = new HashSet<>();
        for (var e : list) out.add(e.getUUID());
        return out;
    }
}

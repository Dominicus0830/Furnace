// 크리킹 심장(1.21.3): 원목 사이에서 깨어나 밤에 크리킹을 부르고, 보면 얼어붙고, 맞아도 버티고, 심장이 없어지면 사라진다.
package org.domi.furnace.server.entity;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.ItemContextExtension;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.entity.CreakingHeartBlockEntity;
import org.domi.furnace.server.block.types.CreakingHeartBlock;
import org.domi.furnace.server.data.DataPackManager;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.world.storage.LevelData;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;

@ExtendWith(ItemContextExtension.class)
class CreakingHeartTest {

    @TempDir Path tmp;
    DataPackManager packs;

    /** pale_oak_logs 태그만 둔 가짜 바닐라 루트를 올린다. */
    @BeforeEach
    void enable() throws Exception {
        Path tag = tmp.resolve("vanilla/data/minecraft/tags/block/pale_oak_logs.json");
        Files.createDirectories(tag.getParent());
        Files.writeString(tag, "{\"values\":[\"minecraft:pale_oak_log\",\"minecraft:pale_oak_wood\"]}");
        packs = DataPackManager.start(tmp.resolve("vanilla"), tmp, LevelData.create("world", 1L, true, false, org.domi.furnace.server.world.GameMode.SURVIVAL,
                false, org.domi.furnace.server.world.Difficulty.EASY, List.of("vanilla"), List.of()),
                RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt"), true, List.of("vanilla"), List.of());
    }

    @AfterEach
    void reset() {
        if (packs != null) packs.close();
    }

    static void look(Player p, double x, double y, double z, Entity target, boolean away) {
        double dx = target.x() - x, dz = target.z() - z, dy = target.eyeY() - (y + 1.62);
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz)) + (away ? 180 : 0);
        float pitch = away ? 0 : (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
        p.applyMove(x, y, z, yaw, pitch, true);
    }

    @Test
    void heartSummonsProtectorWhichFreezesWhenWatched() {
        var level = new DimensionTestLevel("minecraft:overworld") {
            @Override public int skyDarken() { return 11; }
            @Override public long dayTime() { return 18000L; }   // 밤
        };
        Player player = new Player(1, java.util.UUID.randomUUID(), "A", new org.domi.furnace.server.ConcurrentEmbeddedChannel());
        player.applyMove(8.5, -60, 8.5, 0, 0, true);
        level.player = player;

        Pos log = new Pos(0, -60, 0), heart = log.above();
        int logState = B.defaultState("minecraft:pale_oak_log");
        level.setBlock(log, logState, 3);
        level.setBlock(heart, B.defaultState("minecraft:creaking_heart"), 3);
        level.setBlock(heart.above(), logState, 3);
        int placed = level.getBlockState(heart);
        B.behavior(placed).tick(placed, level, heart, level.random());   // updateShape 가 예약한 1틱 뒤
        assertTrue(CreakingHeartBlock.isAwake(level.getBlockState(heart)), "원목 사이면 살아난다");

        var be = assertInstanceOf(CreakingHeartBlockEntity.class, level.getBlockEntity(heart));
        Creaking creaking = null;
        for (int t = 0; t < 80 && creaking == null; t++) {
            be.tick(level);
            level.tickEntities(1);
            for (Entity e : level.entities().tickSnapshot()) if (e instanceof Creaking c && !c.isRemoved()) creaking = c;
        }
        assertNotNull(creaking, "밤에 플레이어가 가까우면 크리킹을 부른다");
        assertEquals(heart, creaking.getHomePos());
        assertTrue(creaking.isHeartBound());

        double px = creaking.x() + 5, py = creaking.y(), pz = creaking.z();
        for (int t = 0; t < 60; t++) {
            look(player, px, py, pz, creaking, false);
            level.tickEntities(1);
        }
        assertTrue(creaking.isActive(), "12칸 안에서 마주 보면 깨어난다");
        assertFalse(creaking.canMove(), "보고 있으면 얼어붙는다");
        double frozenX = creaking.x(), frozenZ = creaking.z();
        for (int t = 0; t < 20; t++) {
            look(player, px, py, pz, creaking, false);
            level.tickEntities(1);
        }
        assertEquals(frozenX, creaking.x(), 0.01);
        assertEquals(frozenZ, creaking.z(), 0.01);

        double before = Math.hypot(creaking.x() - px, creaking.z() - pz);
        for (int t = 0; t < 20; t++) {
            look(player, px, py, pz, creaking, true);
            level.tickEntities(1);
        }
        assertTrue(creaking.canMove());
        assertTrue(Math.hypot(creaking.x() - px, creaking.z() - pz) < before, "안 보면 다가온다");

        creaking.hurtBy(Entity.Damage.playerAttack(player), 10.0F, player);
        assertFalse(creaking.isRemoved(), "심장이 불러낸 크리킹은 맞아도 죽지 않는다");
        assertEquals(1.0F, creaking.health());
        int resin = 0;
        for (Pos l : new Pos[] {log, heart.above()}) for (int d : org.domi.furnace.server.block.Dir.ALL) if (B.is(level.getBlockState(l.relative(d)), "minecraft:resin_clump")) resin++;
        assertTrue(resin > 0, "맞으면 이어진 원목에 송진이 맺힌다");

        level.setBlock(heart, B.defaultState("minecraft:air"), 3);
        assertTrue(creaking.isRemoved(), "심장이 없어지면 사라진다");
    }
}

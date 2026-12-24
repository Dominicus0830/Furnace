package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import org.bukkit.Bukkit;
import org.bukkit.Difficulty;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.domi.furnace.api.packet.PacketTypes;
import org.domi.furnace.server.world.storage.LevelData;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.*;

/**
 * Paper 처럼 난이도는 월드마다(level.dat): CraftWorld#setDifficulty·/difficulty 는 그 월드만, 새 추가 월드는 EASY, 그 월드의 접속자에게
 * ChangeDifficulty 를 보낸다(Paper PrimaryLevelData.setDifficulty). Furnace API 의 서버 전체 setDifficulty 는 모든 월드 + 알림.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BukkitWorldDifficultyTest {

    FurnaceTestServer server;
    World main;
    World extra;
    TestPlayer mira;
    Difficulty extraAtCreation;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).multiWorld(true).difficulty(org.domi.furnace.server.world.Difficulty.NORMAL).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
        mira = server.join("Mira");
        server.tick(3);
        main = Compat.world(server.overworld());
        extra = new WorldCreator("Calm").seed(7L).createWorld();
        extraAtCreation = extra.getDifficulty();
    }

    @AfterAll
    void stop() { server.close(); }

    @Test
    void eachWorldKeepsItsOwnDifficulty() {
        assertEquals(Difficulty.EASY, extraAtCreation, "Paper CraftServer.createWorld: 새 level.dat 은 EASY(주 월드는 NORMAL)");
        main.setDifficulty(Difficulty.NORMAL);
        extra.setDifficulty(Difficulty.EASY);

        int before = mira.received(PacketTypes.Clientbound.CHANGE_DIFFICULTY).size();
        main.setDifficulty(Difficulty.HARD);
        assertEquals(Difficulty.HARD, main.getDifficulty());
        assertEquals(Difficulty.EASY, extra.getDifficulty(), "다른 월드는 그대로");
        extra.setDifficulty(Difficulty.PEACEFUL);
        assertEquals(Difficulty.HARD, main.getDifficulty());
        assertEquals(Difficulty.PEACEFUL, extra.getDifficulty());
        server.tick(2);
        assertEquals(before + 1, mira.received(PacketTypes.Clientbound.CHANGE_DIFFICULTY).size(), "그 월드 접속자만 받는다(추가 월드 것은 안 받는다)");

        // 블록 레벨(몹 스폰·피해)이 보는 값도 그 월드 것
        var core = server.internals();
        assertEquals(3, core.world().levelServices().difficulty());
        var extraServer = ((org.bukkit.craftbukkit.CraftWorld) extra).furnaceHandle();
        assertEquals(org.domi.furnace.api.world.Difficulty.PEACEFUL, extraServer.difficulty());
        assertEquals(0, core.world(extraServer.dimension()).levelServices().difficulty());
        assertFalse(extraServer.difficultyLocked());
    }

    @Test
    void difficultyCommandChangesOnlyTheSendersWorld() {
        main.setDifficulty(Difficulty.NORMAL);
        extra.setDifficulty(Difficulty.EASY);
        var out = server.execute("difficulty hard");
        assertTrue(out.success(), out.text());
        assertEquals(Difficulty.HARD, main.getDifficulty(), "콘솔은 오버월드");
        assertEquals(Difficulty.EASY, extra.getDifficulty());
        assertFalse(server.execute("difficulty hard").success(), "이미 그 난이도");
        assertTrue(server.execute("difficulty").text().contains("options.difficulty.hard") || server.execute("difficulty").result() == 3);
    }

    @Test
    void furnaceServerWideSetterChangesEveryWorldAndNotifies() {
        int before = mira.received(PacketTypes.Clientbound.CHANGE_DIFFICULTY).size();
        server.api().difficulty().setDifficulty(org.domi.furnace.api.world.Difficulty.PEACEFUL);
        assertEquals(Difficulty.PEACEFUL, main.getDifficulty());
        assertEquals(Difficulty.PEACEFUL, extra.getDifficulty());
        assertEquals(before + 1, mira.received(PacketTypes.Clientbound.CHANGE_DIFFICULTY).size());
        server.api().difficulty().setDifficulty(org.domi.furnace.api.world.Difficulty.NORMAL);
    }

    @Test
    void otherDimensionsOfTheMainWorldAreSavedInTheMainLevelDat() {
        LevelData ld = LevelData.create("w", 1L, true, false, org.domi.furnace.server.world.GameMode.SURVIVAL, false,
                org.domi.furnace.server.world.Difficulty.NORMAL, java.util.List.of(), java.util.List.of());
        var nether = org.domi.furnace.server.world.WorldDifficulty.derived(ld, "minecraft:the_nether");
        assertEquals(org.domi.furnace.server.world.Difficulty.NORMAL, nether.get(), "처음은 주 월드 값");
        nether.set(org.domi.furnace.server.world.Difficulty.PEACEFUL);
        assertEquals(org.domi.furnace.server.world.Difficulty.NORMAL, ld.difficulty, "주 월드는 그대로");
        LevelData back = LevelData.fromNbt(ld.toNbt(0L));
        assertEquals(org.domi.furnace.server.world.Difficulty.PEACEFUL, back.dimensionDifficulty.get("minecraft:the_nether"));
        assertEquals(org.domi.furnace.server.world.Difficulty.PEACEFUL,
                org.domi.furnace.server.world.WorldDifficulty.derived(back, "minecraft:the_nether").get());
        assertFalse(nether.locked(), "다른 차원의 잠금은 늘 거짓");
    }
}

package org.domi.furnace.server.net;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.ServerCore;
import org.domi.furnace.server.TestServers;
import org.domi.furnace.server.data.DataPackManager;
import org.domi.furnace.server.data.TagRegistries;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;
import org.domi.furnace.server.world.Difficulty;
import org.domi.furnace.server.world.GameMode;
import org.domi.furnace.server.world.storage.LevelData;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** 접속 첫 틱의 발전 과제 보상: 아직 region 이 없는 플레이어에게도 바로 주어 경험치 패킷이 그 값으로 한 번만 간다. */
class FirstJoinRewardTest {

    @TempDir Path tmp;
    private FurnaceSchedulerImpl sched;
    private ServerCore core;

    @AfterEach
    void tearDown() throws Exception {
        if (core != null) core.plugins().close();
        if (sched != null) sched.close();
        TestServers.drainIoPools();
    }

    @Test
    void tickAdvancementExperienceIsGivenBeforeThePlayerHasAnOwner() throws Exception {
        RegistrySet regs = RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt");
        ItemContext.install(new TagRegistries(regs));
        Path pack = tmp.resolve("datapacks/t");
        Files.createDirectories(pack.resolve("data/t/advancements"));
        Files.writeString(pack.resolve("pack.mcmeta"), "{\"pack\":{\"description\":\"t\",\"pack_format\":15}}");
        Files.writeString(pack.resolve("data/t/advancements/hi.json"),
                "{\"criteria\":{\"in\":{\"trigger\":\"minecraft:tick\"}},\"rewards\":{\"experience\":5}}");
        sched = new FurnaceSchedulerImpl(50_000_000L, 1);
        core = TestServers.core(tmp, sched);
        var level = LevelData.create("world", 1L, true, false, GameMode.SURVIVAL, false, Difficulty.EASY, List.of("vanilla"), List.of());
        Path vanilla = tmp.resolve("vanilla");
        Files.createDirectories(vanilla.resolve("data/minecraft/tags/items"));
        Files.writeString(vanilla.resolve("data/minecraft/tags/items/x.json"), "{\"values\":[]}");
        core.dataPacks(DataPackManager.start(vanilla, tmp, level, regs, true, List.of("vanilla"), List.of()));

        Player p = new Player(1, new UUID(0, 1), "Tester", new io.netty.channel.embedded.EmbeddedChannel());
        var advancements = core.attachAdvancements(p);
        assertNotNull(advancements);
        advancements.trigger("minecraft:tick", null);
        assertEquals(5, p.vitals().xpTotal());
    }
}

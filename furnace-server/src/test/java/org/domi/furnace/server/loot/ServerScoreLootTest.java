// entity_scores 조건과 score 숫자가 서버 점수판을 읽는지(바닐라 1.20.1 ScoreboardValue·EntityHasScoreCondition).
package org.domi.furnace.server.loot;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonParser;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.server.ConcurrentEmbeddedChannel;
import org.domi.furnace.server.ServerCore;
import org.domi.furnace.server.TestServers;
import org.domi.furnace.server.world.Difficulty;
import org.domi.furnace.server.world.GameMode;
import org.domi.furnace.server.data.DataPackManager;
import org.domi.furnace.server.data.TagRegistries;
import org.domi.furnace.server.entity.LootEntities;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;
import org.domi.furnace.server.scores.ObjectiveCriteria;
import org.domi.furnace.server.scores.ScoreHolder;
import org.domi.furnace.server.world.storage.LevelData;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ServerScoreLootTest {

    @TempDir Path tmp;

    @Test
    void scoreConditionsReadTheServerScoreboard() throws Exception {
        ItemContext.install(new TagRegistries(RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
        var sched = new FurnaceSchedulerImpl(50_000_000L, 1);
        Path vanilla = Path.of("../tools/vanilla-data/server-" + GameVersion.RESOURCE_TAG);
        try (var packs = DataPackManager.start(vanilla, tmp, LevelData.create("world", 1L, true, false, GameMode.SURVIVAL, false, Difficulty.EASY, List.of("vanilla"), List.of()),
                RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt"), true, List.of("vanilla"), List.of())) {
            ServerCore core = TestServers.core(tmp, sched);
            core.dataPacks(packs);
            Player player = new Player(5, UUID.randomUUID(), "Steve", new ConcurrentEmbeddedChannel());
            var params = new LootParams().with(LootParams.THIS_ENTITY, LootEntities.of(player));
            var regs = packs.loot().registries();
            LootCondition holds = LootCondition.parse(JsonParser.parseString(
                    "{\"condition\":\"minecraft:entity_scores\",\"entity\":\"this\",\"scores\":{\"kills\":{\"min\":3}}}"), regs);
            LootCondition fixed = LootCondition.parse(JsonParser.parseString(
                    "{\"condition\":\"minecraft:value_check\",\"value\":{\"type\":\"minecraft:score\",\"target\":{\"type\":\"minecraft:fixed\",\"name\":\"#x\"},\"score\":\"kills\",\"scale\":2},\"range\":8}"), regs);
            assertFalse(core.commandCondition(core.world(), holds, params), "목표 없음");

            var kills = core.scoreboard().addObjective("kills", ObjectiveCriteria.DUMMY, Text.text("kills"), ObjectiveCriteria.RenderType.INTEGER);
            assertFalse(core.commandCondition(core.world(), holds, params), "점수 없음");
            core.scoreboard().getOrCreatePlayerScore(ScoreHolder.of(player), kills).set(5);
            assertTrue(core.commandCondition(core.world(), holds, params));
            core.scoreboard().getOrCreatePlayerScore(ScoreHolder.of(player), kills).set(2);
            assertFalse(core.commandCondition(core.world(), holds, params));

            core.scoreboard().getOrCreatePlayerScore(ScoreHolder.forNameOnly("#x"), kills).set(4);
            assertTrue(core.commandCondition(core.world(), fixed, params), "4 * 2 = 8");
        } finally {
            sched.close();
        }
    }
}

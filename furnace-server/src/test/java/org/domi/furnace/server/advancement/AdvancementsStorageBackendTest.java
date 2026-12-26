// 점검 묶음 마 2부: 발전 과제 진행이 플러그인 플레이어 백엔드로 가고(바닐라 파일과 같은 JSON), 읽기 실패 뒤에는 저장하지 않는다.
package org.domi.furnace.server.advancement;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.domi.furnace.api.storage.MemoryPlayerStorage;
import org.domi.furnace.api.storage.PlayerStorage;
import org.domi.furnace.server.entity.PlayerStorages;
import org.domi.furnace.server.loot.LootContext;
import org.domi.furnace.server.loot.LootRegistries;
import org.domi.furnace.server.net.protocol.Packet;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.server.data.ResourceId;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AdvancementsStorageBackendTest {

    @Test
    void progressGoesToTheBackend(@TempDir Path dir) throws Exception {
        LootRegistries[] regs = new LootRegistries[1];
        AdvancementManager m = VanillaAdvancementsTest.vanilla(regs, null);
        PlayerAdvancements.Host host = new PlayerAdvancements.Host() {
            public void send(Packet p) {}
            public void awardRecipes(List<ResourceId> r) {}
            public void giveExperience(int points) {}
            public void giveLoot(String table) {}
            public void broadcast(Text message) {}
            public boolean announceAdvancements() { return true; }
            public Text displayName() { return Text.text("Capture"); }
            public LootContext playerContext() { return null; }
            public LootRegistries registries() { return regs[0]; }
        };
        MemoryPlayerStorage mem = new MemoryPlayerStorage();
        boolean[] fail = {false};
        PlayerStorage db = new PlayerStorage() {
            public byte[] read(Kind k, java.util.UUID p) throws java.io.IOException {
                if (fail[0]) throw new java.io.IOException("down");
                return mem.read(k, p);
            }
            public void write(Kind k, java.util.UUID p, byte[] d) { mem.write(k, p, d); }
            public List<java.util.UUID> list(Kind k) { return mem.list(k); }
        };
        PlayerStorages.bind(dir, "test:players", db);
        try {
            java.util.UUID id = java.util.UUID.randomUUID();
            PlayerAdvancements a = new PlayerAdvancements(dir, id, m, host);
            Advancement story = m.get(ResourceId.parse("story/root"));
            assertTrue(a.award(story, "crafting_table"));
            a.save();
            String json = new String(mem.read(PlayerStorage.Kind.ADVANCEMENTS, id), StandardCharsets.UTF_8);
            assertTrue(json.contains("\"minecraft:story/root\": {\n    \"criteria\": {\n      \"crafting_table\": "), json);
            assertTrue(json.endsWith("\"DataVersion\": " + org.domi.furnace.api.GameVersion.DATA_VERSION + "\n}"), "바닐라 파일과 같은 JSON: " + json);
            assertFalse(Files.exists(dir.resolve("advancements")));
            assertTrue(new PlayerAdvancements(dir, id, m, host).getOrStartProgress(story).isDone());

            byte[] before = mem.read(PlayerStorage.Kind.ADVANCEMENTS, id);
            fail[0] = true;
            PlayerAdvancements broken = new PlayerAdvancements(dir, id, m, host);
            fail[0] = false;
            broken.save();
            assertSame(before, mem.read(PlayerStorage.Kind.ADVANCEMENTS, id), "읽지 못한 접속은 저장하지 않는다");
            assertTrue(new PlayerAdvancements(dir, id, m, host).getOrStartProgress(story).isDone(), "읽지 못한 접속은 덮지 않는다");
        } finally {
            PlayerStorages.closeAndUnbind();
        }
    }
}

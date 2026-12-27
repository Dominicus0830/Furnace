// furnace.yml 글자 다루기: 만들기·새 키 넣기·언어 바꾸기·한 값 고치기가 사람이 쓴 것을 건드리지 않는다.
package org.domi.furnace.server.config.game;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Properties;
import org.domi.furnace.api.config.ConfigFormat;
import org.domi.furnace.server.i18n.Lang;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class GameFileTest {

    private static final String MINE = """
            # my server
            version: 1

            items:
              enabled: true   # keep on
              # one minute
              despawn-ticks: 1200   # was 6000
              by-item:
                "*_shulker_box":
                  despawn-ticks: -1

            # nether is short
            worlds:
              world_nether:
                items:
                  despawn-ticks: 3000
            """;

    private static List<String> human(String text) {
        return text.lines().filter(l -> !l.stripLeading().startsWith("##") && !l.isBlank()).toList();
    }

    @Test
    void aNewFileChangesNothingAndDescribesEveryKey() {
        for (String lang : Lang.SUPPORTED) {
            String t = GameFile.create(lang);
            GameSettings s = GameSettings.ofText(t, new Properties());
            for (GameKey k : GameKeys.all()) {
                assertTrue(s.holder("world").get().same(k, GameValues.DEFAULT), k.path());
                assertTrue(t.contains(Lang.in(lang, k.helpKey()).split("\n")[0]), k.path());
            }
            assertEquals(t, GameFile.sync(t, lang), "a fresh file needs no change");
        }
    }

    @Test
    void changingTheLanguageRewritesOnlyFurnaceComments() {
        String en = GameFile.create("en");
        assertEquals(GameFile.create("ko"), GameFile.sync(en, "ko"));
        assertEquals(en, GameFile.sync(GameFile.sync(en, "ko"), "en"));
        String edited = en.replace("  despawn-ticks: default", "  # note to self\n  despawn-ticks: 100 # short");
        String ko = GameFile.sync(edited, "ko");
        assertEquals(human(edited), human(ko));
        assertNotEquals(edited, ko);
        assertEquals(edited, GameFile.sync(ko, "en"));
    }

    @Test
    void aHandWrittenFileKeepsEveryLine() {
        String synced = GameFile.sync(MINE, "ko");
        List<String> kept = human(synced);
        for (String l : human(MINE)) assertTrue(kept.contains(l), l);
        GameValues v = GameSettings.ofText(synced, new Properties()).holder("world_nether").get();
        assertEquals(3000, v.i(GameKeys.ITEM_DESPAWN));
        assertEquals(synced, GameFile.sync(synced, "ko"));
    }

    @Test
    void missingSectionsAndKeysAreAdded() {
        for (String t : new String[] {"", "version: 1\n", "items:\n", "items:\n  by-item:\n    dirt: {despawn-ticks: 5}\n", "worlds:\n  w:\n    items:\n      despawn-ticks: 7\n"}) {
            String s = GameFile.sync(t, "en");
            var root = ConfigFormat.YAML.parse(s);
            for (GameGroup g : GameKeys.groups()) assertNotNull(root.getAt(List.of(g.name())), g.name() + " in:\n" + s);
            assertEquals(s, GameFile.sync(s, "en"), t);
            assertEquals(t.contains("w:") ? 7 : 6000, GameSettings.ofText(s, new Properties()).holder("w").get().i(GameKeys.ITEM_DESPAWN));
        }
    }

    @Test
    void setChangesOneValueAndKeepsComments() {
        String t = GameFile.set(MINE, List.of("items", "despawn-ticks"), "40");
        assertEquals(MINE.replace("despawn-ticks: 1200 ", "despawn-ticks: 40 "), t);
        t = GameFile.set(MINE, List.of("worlds", "my world", "items", "by-item", "stone", "despawn-ticks"), "9");
        assertEquals(9, ConfigFormat.YAML.parse(t).getAt(List.of("worlds", "my world", "items", "by-item", "stone", "despawn-ticks")));
        assertTrue(human(t).containsAll(human(MINE)));
        t = GameFile.remove(t, List.of("worlds", "my world", "items", "by-item", "stone", "despawn-ticks"));
        assertEquals(6000, GameSettings.ofText(t.replace("1200", "6000"), new Properties()).holder("my world").get().i(GameKeys.ITEM_DESPAWN));
    }

    @Test
    void aOneLineSectionIsLeftToTheUser() {
        String t = "items: {despawn-ticks: 5}\n";
        assertThrows(IllegalStateException.class, () -> GameFile.set(t, List.of("items", "despawn-ticks"), "6"));
        assertTrue(GameFile.sync(t, "en").contains("items: {despawn-ticks: 5}"));
    }

    @Test
    void ensureKeepsWindowsLineEndsAndRefusesBrokenFiles(@TempDir Path dir) throws IOException {
        Path f = dir.resolve("furnace.yml");
        assertEquals(GameFile.Result.CREATED, GameFile.ensure(f, "en"));
        assertEquals(GameFile.Result.UNCHANGED, GameFile.ensure(f, "en"));
        Files.writeString(f, "items:\r\n  despawn-ticks: 5\r\n");
        assertEquals(GameFile.Result.UPDATED, GameFile.ensure(f, "ko"));
        String after = Files.readString(f);
        assertEquals(after.chars().filter(c -> c == '\n').count(), after.split("\r\n", -1).length - 1);
        Files.writeString(f, "items:\n  a: b: c\n");
        assertThrows(RuntimeException.class, () -> GameFile.ensure(f, "ko"));
        assertEquals("items:\n  a: b: c\n", Files.readString(f));
        Files.write(f, new byte[] {(byte) 0xb0, (byte) 0xa1});
        assertThrows(IOException.class, () -> GameFile.read(f));
    }
}

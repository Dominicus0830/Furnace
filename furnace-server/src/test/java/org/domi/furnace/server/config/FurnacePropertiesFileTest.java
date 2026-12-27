// furnace.properties 자동 생성: 없으면 모든 옵션, 있으면 빠진 옵션만 덧붙이고 적힌 값은 그대로, 만든 파일은 기본값과 같은 동작.
package org.domi.furnace.server.config;

import static org.junit.jupiter.api.Assertions.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.domi.furnace.server.net.ConnectionLimits;
import org.domi.furnace.server.net.protocol.ConnectionState;
import org.domi.furnace.server.plugin.PluginSettings;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FurnacePropertiesFileTest {

    @Test
    void createsFileWithAllOptions_thatLoadAsDefaults(@TempDir Path dir) throws Exception {
        Path f = dir.resolve("furnace.properties");
        assertEquals(FurnacePropertiesFile.Result.CREATED, FurnacePropertiesFile.ensure(f));
        String text = Files.readString(f, StandardCharsets.UTF_8);
        assertTrue(text.contains("\nchunks-per-tick=auto\n"), text);
        assertTrue(text.contains("\n#region-threads=\n"), "코어 수에 따라 달라지는 기본값은 주석으로");
        // 만든 파일을 읽으면 파일이 없을 때와 같은 설정이다(동작이 바뀌지 않는다)
        assertEquals(Config.DEFAULT, ConfigLoader.load(f, w -> fail("경고가 나오면 안 된다: " + w)));
        assertEquals(OperatorOptions.DEFAULT, OperatorOptions.load(f, w -> fail("경고: " + w)));
        assertEquals(PluginSettings.DEFAULT, PluginSettings.load(f));
        assertEquals(RegionPoolSettings.DEFAULT, RegionPoolSettings.load(f, w -> fail("경고 없어야: " + w)));
        assertEquals(org.domi.furnace.server.world.WorldSettings.DEFAULT, org.domi.furnace.server.world.WorldSettings.load(f));
        ConnectionLimits c = ConnectionLimits.load(f, w -> fail("경고: " + w));
        for (ConnectionState s : ConnectionState.values()) assertEquals(ConnectionLimits.DEFAULT.of(s), c.of(s), s.name());
        assertEquals(ConnectionLimits.DEFAULT.proxyProtocol(), c.proxyProtocol());
        assertTrue(c.proxyTrusted().isEmpty());
        assertTrue(ConfigLoader.ignoredVanillaKeys(f).isEmpty(), "server.properties 가 정하는 키는 쓰지 않는다");
        // 두 번째 기동: 바꿀 것이 없다
        assertEquals(FurnacePropertiesFile.Result.UNCHANGED, FurnacePropertiesFile.ensure(f));
        assertEquals(text, Files.readString(f, StandardCharsets.UTF_8));
    }

    @Test
    void listsEveryKeyInTheKeyTable_andOnlyKnownKeys() {
        Set<String> keys = FurnacePropertiesFile.keys();
        for (String k : OptionKeys.keys()) assertTrue(keys.contains(k), "키 표에 있는데 파일에 없음: " + k);
        for (String k : keys) {
            if (k.contains("<")) continue;   // 플러그인별 로그 수준 예시(주석)
            assertTrue(OptionKeys.isKnown(k), "키 표가 모르는 키를 쓴다(오타 경고가 난다): " + k);
        }
        assertTrue(keys.containsAll(ConnectionLimits.knownKeys()));
        assertTrue(keys.containsAll(org.domi.furnace.server.remote.RconLimits.knownKeys()));
        assertTrue(keys.containsAll(org.domi.furnace.server.plugin.library.LibrarySettings.KEYS));
        for (String vanilla : Config.VANILLA_KEYS) assertFalse(keys.contains(vanilla), vanilla);
    }

    @Test
    void createdFile_raisesNoStartupWarning_andOtherLoadersSeeDefaults(@TempDir Path dir) throws Exception {
        Path f = dir.resolve("furnace.properties");
        FurnacePropertiesFile.ensure(f);
        List<String> warns = new ArrayList<>();
        OptionKeys.audit(f, warns::add);
        assertEquals(List.of(), warns, "기본값 파일은 오타·위험 경고가 없어야 한다");
        assertEquals(org.domi.furnace.server.maintenance.MaintenanceOptions.DEFAULT,
                org.domi.furnace.server.maintenance.MaintenanceOptions.load(f, w -> fail("경고: " + w)));
        assertEquals(org.domi.furnace.server.metrics.MetricsOptions.DEFAULT,
                org.domi.furnace.server.metrics.MetricsOptions.load(f, w -> fail("경고: " + w)));
        assertEquals(org.domi.furnace.server.remote.RconLimits.DEFAULT, org.domi.furnace.server.remote.RconLimits.load(f));
        assertEquals(org.domi.furnace.server.net.TransportOptions.DEFAULT, org.domi.furnace.server.net.TransportOptions.load(f));
        java.util.Properties p = new java.util.Properties();
        try (var in = Files.newInputStream(f)) { p.load(in); }
        assertEquals(org.domi.furnace.server.plugin.library.LibrarySettings.DEFAULT,
                org.domi.furnace.server.plugin.library.LibrarySettings.from(p, org.slf4j.LoggerFactory.getLogger("test")));
        // 라이브러리 세부 키는 enabled=false 일 때 적혀 있으면 경고하므로 주석으로 둔다
        assertFalse(p.containsKey("plugins.libraries.offline"));
    }

    /** 설명 주석·구역 제목·머리말은 파일을 만드는 때의 서버 언어를 따른다 — 영어 파일에는 한글이 없고 한국어 파일에는 한국어 설명이 있다. */
    @Test
    void generatedCommentsFollowTheServerLanguage(@TempDir Path dir) throws Exception {
        String ko;
        String en;
        try {
            org.domi.furnace.server.i18n.Lang.forceForTest("ko");
            Path k = dir.resolve("ko.properties");
            FurnacePropertiesFile.ensure(k);
            ko = Files.readString(k, StandardCharsets.UTF_8);
            org.domi.furnace.server.i18n.Lang.forceForTest("en");
            Path e = dir.resolve("en.properties");
            FurnacePropertiesFile.ensure(e);
            en = Files.readString(e, StandardCharsets.UTF_8);
        } finally {
            org.domi.furnace.server.i18n.Lang.forceForTest("en");
        }
        assertFalse(en.codePoints().anyMatch(c -> Character.UnicodeScript.of(c) == Character.UnicodeScript.HANGUL), "English file has Korean text");
        assertTrue(en.contains("# ===== Chunk sending and worlds ====="), en);
        assertTrue(ko.contains("# ===== 청크 전송·월드 ====="), ko);
        assertTrue(ko.contains("# 자동 저장 간격(틱). 6000 = 5분(바닐라).\nautosave-ticks=6000\n"), ko);
        // 값 줄은 언어와 상관없이 같다
        assertEquals(FurnacePropertiesFile.writtenKeys(en), FurnacePropertiesFile.writtenKeys(ko));
        assertEquals(FurnacePropertiesFile.keys(), FurnacePropertiesFile.writtenKeys(en));
    }

    @Test
    void existingFile_keepsUserValues_andAppendsOnlyMissing(@TempDir Path dir) throws Exception {
        Path f = dir.resolve("furnace.properties");
        String user = "# 내 서버\nchunks-per-tick=24\n#region-threads=6\nplugins.dev-mode = true\nserver-brand:MyBrand";   // 마지막 줄 끝에 줄바꿈 없음
        Files.writeString(f, user, StandardCharsets.UTF_8);
        assertEquals(FurnacePropertiesFile.Result.APPENDED, FurnacePropertiesFile.ensure(f));
        String text = Files.readString(f, StandardCharsets.UTF_8);
        assertTrue(text.startsWith(user + System.lineSeparator()), "적어 둔 내용은 그대로 앞에 남는다");
        String added = text.substring(user.length());
        assertFalse(added.contains("chunks-per-tick="), "이미 있는 키는 다시 쓰지 않는다");
        assertFalse(added.contains("region-threads="), "주석으로 적힌 키도 있는 것으로 본다");
        assertFalse(added.contains("plugins.dev-mode="));
        assertFalse(added.contains("server-brand="));
        assertTrue(added.contains("\nio-threads=4\n"));
        assertTrue(added.contains("(auto-added)"));
        Config c = ConfigLoader.load(f);
        assertEquals(24, c.chunksPerTick());
        assertEquals("MyBrand", OperatorOptions.load(f, w -> {}).serverBrand());
        assertEquals(FurnacePropertiesFile.Result.UNCHANGED, FurnacePropertiesFile.ensure(f));
    }

    /** 언어를 바꾸면 Furnace 가 쓴 설명만 바뀐다. 값·값을 고친 줄·사람이 쓰거나 고친 주석·줄 끝 모양은 그대로다. */
    @Test
    void changingTheLanguageTranslatesOnlyFurnaceComments(@TempDir Path dir) throws Exception {
        Path ko = dir.resolve("ko.properties"), en = dir.resolve("en.properties"), mine = dir.resolve("mine.properties");
        try {
            org.domi.furnace.server.i18n.Lang.forceForTest("en");
            FurnacePropertiesFile.ensure(en);
            org.domi.furnace.server.i18n.Lang.forceForTest("ko");
            FurnacePropertiesFile.ensure(ko);
            String english = Files.readString(en), korean = Files.readString(ko);
            String help = "# 자동 저장 간격(틱). 6000 = 5분(바닐라).\n";
            assertEquals(FurnacePropertiesFile.Result.TRANSLATED, FurnacePropertiesFile.ensure(en));
            assertEquals(korean, Files.readString(en));
            assertEquals(FurnacePropertiesFile.Result.UNCHANGED, FurnacePropertiesFile.ensure(en));

            Files.writeString(mine, korean.replace(help + "autosave-ticks=6000", "# 내 메모\n# 자동 저장은 자주\n" + "autosave-ticks=1200").replace("\nio-threads=4", "\nio-threads = 7").replace("\n", "\r\n"));
            org.domi.furnace.server.i18n.Lang.forceForTest("en");
            assertEquals(FurnacePropertiesFile.Result.TRANSLATED, FurnacePropertiesFile.ensure(mine));
            String englishHelp = english.substring(english.lastIndexOf('\n', english.indexOf("\nautosave-ticks=") - 1) + 1, english.indexOf("\nautosave-ticks=") + 1);
            assertEquals(english.replace(englishHelp + "autosave-ticks=6000", "# 내 메모\n# 자동 저장은 자주\nautosave-ticks=1200").replace("\nio-threads=4", "\nio-threads = 7").replace("\n", "\r\n"),
                    Files.readString(mine));
        } finally {
            org.domi.furnace.server.i18n.Lang.forceForTest("en");
        }
    }

    /** UTF-8 이 아닌 파일은 바이트 하나 바꾸지 않는다(다른 글자가 깨진다). */
    @Test
    void doesNotRewriteFilesThatAreNotUtf8(@TempDir Path dir) throws Exception {
        Path f = dir.resolve("furnace.properties");
        FurnacePropertiesFile.ensure(f);
        byte[] bytes = (Files.readString(f) + "# \u00e9\n").getBytes(StandardCharsets.ISO_8859_1);
        Files.write(f, bytes);
        try {
            org.domi.furnace.server.i18n.Lang.forceForTest("ko");
            assertEquals(FurnacePropertiesFile.Result.UNCHANGED, FurnacePropertiesFile.ensure(f));
        } finally {
            org.domi.furnace.server.i18n.Lang.forceForTest("en");
        }
        assertArrayEquals(bytes, Files.readAllBytes(f));
    }

    /** 비밀 값이 있을 수 있는 파일이라 다시 쓸 때 권한과 바로 가기를 지키고 임시 파일을 남기지 않는다. 형식 버전 설명도 언어를 따른다. */
    @Test
    void rewritingKeepsPermissionsAndLinks(@TempDir Path dir) throws Exception {
        Path real = dir.resolve("real.properties"), link = dir.resolve("furnace.properties");
        Files.writeString(real, "language=ko\n");
        Files.setPosixFilePermissions(real, java.nio.file.attribute.PosixFilePermissions.fromString("rw-r-----"));
        Files.createSymbolicLink(link, real);
        ConfigMigration.run(link, w -> {});
        FurnacePropertiesFile.ensure(link);
        try {
            org.domi.furnace.server.i18n.Lang.forceForTest("ko");
            assertEquals(FurnacePropertiesFile.Result.TRANSLATED, FurnacePropertiesFile.ensure(link));
            assertTrue(Files.readString(link).startsWith("# " + org.domi.furnace.server.i18n.Lang.t(ConfigMigration.VERSION_COMMENT) + "\n"), Files.readString(link).substring(0, 80));
        } finally {
            org.domi.furnace.server.i18n.Lang.forceForTest("en");
        }
        assertTrue(Files.isSymbolicLink(link));
        assertEquals("rw-r-----", java.nio.file.attribute.PosixFilePermissions.toString(Files.getPosixFilePermissions(real)));
        try (var l = Files.list(dir)) {
            assertTrue(l.noneMatch(f -> f.toString().endsWith(".tmp")));
        }
    }
}

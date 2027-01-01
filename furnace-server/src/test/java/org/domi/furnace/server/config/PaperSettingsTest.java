package org.domi.furnace.server.config;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Properties;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.api.text.serializer.LegacyTextSerializer;
import org.domi.furnace.api.text.serializer.PlainTextSerializer;
import org.domi.furnace.server.attribute.Attribute;
import org.junit.jupiter.api.Test;

class PaperSettingsTest {

    private static Properties props(String... kv) {
        Properties p = new Properties();
        for (int i = 0; i < kv.length; i += 2) p.setProperty(kv[i], kv[i + 1]);
        return p;
    }

    @Test
    void emptyFileIsPaperDefault() {
        assertEquals(PaperSettings.DEFAULT, PaperSettings.from(new Properties()));
        assertEquals("You are not whitelisted on this server!", PlainTextSerializer.plain().serialize(PaperSettings.DEFAULT.whitelistText()));
        assertEquals("Outdated client! Please use 1.21.1",
                PlainTextSerializer.plain().serialize(PaperSettings.DEFAULT.outdatedText(47, 767, "1.21.1")));
        assertEquals("Outdated server! I'm still on 1.21.1",
                PlainTextSerializer.plain().serialize(PaperSettings.DEFAULT.outdatedText(800, 767, "1.21.1")));
    }

    @Test
    void colorCodesNewLineAndEmpty() {
        PaperSettings s = PaperSettings.from(props("messages.whitelist", "&cClosed\\nSee you", "messages.server-full", "", "shutdown-message", "a & b"));
        assertEquals("§cClosed\nSee you", LegacyTextSerializer.section().serialize(s.whitelistText()));
        assertEquals(Text.translatable("multiplayer.disconnect.server_full"), s.serverFullText(), "비우면 바닐라 번역 문구");
        assertEquals("a & b", PlainTextSerializer.plain().serialize(s.shutdownText()), "코드가 아닌 & 는 그대로");
    }

    @Test
    void saveConnectionAndLogKeys() {
        PaperSettings d = PaperSettings.DEFAULT;
        assertEquals(java.util.List.of("/skill"), d.spamExclusionList());
        assertEquals(5, d.maxJoinsPerTick());
        assertEquals(12, d.sampleCount());
        PaperSettings s = PaperSettings.from(props("commands.spam-exclusions", "/a, /b ,", "players.disable-saving", "true"));
        assertEquals(java.util.List.of("/a", "/b"), s.spamExclusionList());
        assertTrue(s.disablePlayerSaving());
        assertEquals(s, PaperSettings.from(props(s.values().entrySet().stream()
                .flatMap(e -> java.util.stream.Stream.of(e.getKey(), e.getValue())).toArray(String[]::new))));
    }

    @Test
    void badValuesAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> PaperSettings.from(props("allow-end", "yes")));
        assertThrows(IllegalArgumentException.class, () -> PaperSettings.from(props("attribute.max-health.max", "much")));
        assertThrows(IllegalArgumentException.class, () -> PaperSettings.from(props("attribute.max-health.max", "0")));
        assertThrows(IllegalArgumentException.class, () -> PaperSettings.from(props("moved-wrongly-threshold", "-1")));
        assertEquals(0.0, PaperSettings.from(props("moved-too-quickly-multiplier", "0")).movedTooQuicklyMultiplier());
        assertEquals(100.0, PaperSettings.from(props("moved-too-quickly-multiplier", "0")).movedTooQuicklyLimit(100, 4, 1), "0 이면 바닐라 바닥값만");
    }

    @Test
    void readsKoreanWrittenAsUtf8(@org.junit.jupiter.api.io.TempDir java.nio.file.Path dir) throws Exception {
        java.nio.file.Path f = dir.resolve("furnace.properties");
        java.nio.file.Files.writeString(f, "messages.server-full=꽉 찼습니다\n");
        assertEquals("꽉 찼습니다", PaperSettings.load(f).serverFullMessage());
    }

    @Test
    void installSetsAttributeLimits() {
        try {
            PaperSettings.install(PaperSettings.from(props("attribute.max-health.max", "5000")));
            assertEquals(5000, Attribute.MAX_HEALTH.max());
            assertEquals(2048, Attribute.MOVEMENT_SPEED.max());
            Attribute.MAX_HEALTH.raiseMax(100);
            assertEquals(5000, Attribute.MAX_HEALTH.max(), "플러그인이 낮게 올려도 설정 상한은 남는다");
        } finally {
            PaperSettings.install(null);
            assertEquals(1024, Attribute.MAX_HEALTH.max(), "설치 전 값으로");
        }
    }
}

package org.domi.furnace.server.config;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import org.junit.jupiter.api.Test;

class LightSettingsTest {
    private static List<String> warnings(String async, String threads) {
        var p = new Properties();
        p.setProperty("light.async", async);
        p.setProperty("light.async-threads", threads);
        var out = new ArrayList<String>();
        LightSettings.fromProperties(p, out::add);
        return out;
    }

    /** 서버가 만든 기본 파일에는 두 키가 모두 적혀 있다 — 손대지 않은 값으로는 경고하지 않는다. */
    @Test
    void generatedDefaultsDoNotWarn() {
        assertEquals(List.of(), warnings("false", "1"));
    }

    @Test
    void changedThreadCountWithoutAsyncWarns() {
        assertEquals(1, warnings("false", "2").size());
        assertEquals(List.of(), warnings("true", "2"));
    }
}

// 키 표 점검: 키·묶음·종류별 칸마다 서버가 아는 모든 언어의 설명이 있고, 기본값이 자기 범위 안이다.
package org.domi.furnace.server.config.game;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import org.domi.furnace.server.i18n.Lang;
import org.junit.jupiter.api.Test;

public class GameKeysTest {

    /** 표에서 이름을 만들어 쓰는 문구 키(코드에 글자 그대로 없다 — LangBundlesTest 가 함께 쓴다). */
    public static Set<String> langKeys() {
        Set<String> out = new TreeSet<>();
        for (GameGroup g : GameKeys.groups()) out.add(g.helpKey());
        for (GameKey k : GameKeys.all()) out.add(k.helpKey());
        for (TypeScope s : TypeScope.values()) out.add("game.scope." + s.section());
        return out;
    }

    @Test
    void everyKeyIsDescribedInEveryLanguage() {
        List<String> missing = new ArrayList<>();
        for (String lang : Lang.SUPPORTED) {
            for (String key : langKeys()) if (Lang.pattern(lang, key) == null || Lang.pattern(lang, key).isBlank()) missing.add(lang + ":" + key);
        }
        assertTrue(missing.isEmpty(), "add the description to furnace-lang/{en,ko}.properties: " + missing);
    }

    @Test
    void noDescriptionIsLeftForARemovedKey() {
        Set<String> known = langKeys();
        for (String key : Lang.keys("en")) {
            if (key.startsWith("game.help.") || key.startsWith("game.group.") || key.startsWith("game.scope.")) assertTrue(known.contains(key), key + " describes nothing in GameKeys");
        }
    }

    @Test
    void defaultsAreValidValues() {
        for (GameKey k : GameKeys.all()) {
            assertEquals(k.def, k.parse(k.kind == GameKey.Kind.LIST ? k.def : GameKey.show(k.def)), k.path());
            assertTrue(k.name.matches("[a-z][a-z0-9-]*"), k.path());
            assertEquals(GameGroup.SWITCH.equals(k.name), k.group.feature() && GameGroup.SWITCH.equals(k.name), k.path() + ": the switch is added by itself");
            if (k.typeDefault == null) continue;
            for (int i = 0; i < k.scope.names().size(); i++) assertEquals(k.defaultFor(i), k.parse(GameKey.show(k.defaultFor(i))), k.path());
        }
        for (GameGroup g : GameKeys.groups()) if (g.feature()) assertNotNull(GameKeys.byPath(g.name() + ".enabled"), g.name());
    }
}

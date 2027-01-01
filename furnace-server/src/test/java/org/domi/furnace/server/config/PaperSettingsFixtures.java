// 시험에서 Paper 설정 값 하나(또는 몇 개)를 바꿔 끼운다. 끝나면 PaperSettings.install(null) 로 되돌린다.
package org.domi.furnace.server.config;

import java.util.Properties;

public final class PaperSettingsFixtures {

    private PaperSettingsFixtures() {}

    public static void install(String... keyValues) {
        Properties p = new Properties();
        for (int i = 0; i < keyValues.length; i += 2) p.setProperty(keyValues[i], keyValues[i + 1]);
        PaperSettings.install(PaperSettings.from(p));
    }
}

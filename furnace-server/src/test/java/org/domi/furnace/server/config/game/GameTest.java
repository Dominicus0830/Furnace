// 시험용: furnace.yml 글자에서 월드 하나의 값 한 벌을 만든다.
package org.domi.furnace.server.config.game;

import java.util.Properties;

public final class GameTest {

    private GameTest() {}

    /** 기본 파일을 만들어 읽은 서비스(파일을 고치며 도는 시험용). */
    public static GameSettings settings(java.nio.file.Path file, Properties props, java.util.function.Consumer<String> warn) { return GameSettings.load(file, props, i -> {}, warn); }

    public static GameValues values(String yaml) { return GameSettings.ofText(yaml, new Properties()).holder("world").get(); }

    public static GameValues values(String yaml, Properties props) { return GameSettings.ofText(yaml, props).holder("world").get(); }

    /** 파일이 있는 설정을 서버 설정으로 건다. 끝나면 {@code GameSettings.install(null)}. */
    public static void install(java.nio.file.Path file) { GameSettings.install(GameSettings.load(file, new Properties(), x -> {}, x -> {})); }
}

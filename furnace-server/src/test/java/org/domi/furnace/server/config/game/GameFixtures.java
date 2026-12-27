package org.domi.furnace.server.config.game;

import java.util.Properties;

/** 다른 패키지의 시험이 furnace.yml 글로 값 한 벌을 만든다. */
public final class GameFixtures {
    private GameFixtures() {}

    public static GameSettings.Holder holder(String yaml) { return GameSettings.ofText(yaml, new Properties()).holder("world"); }

    public static GameValues values(String yaml) { return GameSettings.ofText(yaml, new Properties()).holder("world").get(); }
}

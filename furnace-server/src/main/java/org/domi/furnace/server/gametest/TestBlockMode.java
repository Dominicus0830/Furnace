package org.domi.furnace.server.gametest;

import org.domi.furnace.api.text.Text;
import org.domi.furnace.server.VanillaPort;

/** 시험 블록의 모드. 선언 순서가 네트워크 번호이고 name 은 블록 상태 값이다. */
@VanillaPort("net.minecraft.world.level.block.state.properties.TestBlockMode")
public enum TestBlockMode {
    START("start"), LOG("log"), FAIL("fail"), ACCEPT("accept");

    public final String stateName;

    TestBlockMode(String stateName) { this.stateName = stateName; }

    public Text displayName() { return Text.translatable("test_block.mode." + stateName); }

    public static TestBlockMode byStateName(String name, TestBlockMode fallback) {
        for (TestBlockMode m : values()) if (m.stateName.equals(name)) return m;
        return fallback;
    }

    public static TestBlockMode byId(int id) { return id >= 0 && id < values().length ? values()[id] : START; }
}

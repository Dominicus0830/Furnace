package org.domi.furnace.compat.shimgen.o3;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.loot.LootParams;
import org.domi.furnace.server.loot.LootRegistries;
import org.domi.furnace.server.loot.LootStack;
import org.domi.furnace.server.loot.LootTable;
import org.domi.furnace.server.loot.LootWorld;
import org.domi.furnace.server.net.registry.RegistrySet;

/** 같은 전리품 표 JSON 을 서버 전리품 엔진으로 굴린 답 — 엔진은 바닐라에서 뽑은 상자 결과와 견줘 확인된 것이다(서버 VanillaChestLootTest). */
final class ServerLootRolls {
    private ServerLootRolls() {}

    private static LootTable parse(String json) throws Exception {
        var regs = new org.domi.furnace.server.data.TagRegistries(RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt"));
        Method parse = LootTable.class.getDeclaredMethod("parse", JsonObject.class, LootRegistries.class);
        parse.setAccessible(true);
        return (LootTable) parse.invoke(null, JsonParser.parseString(json).getAsJsonObject(), new LootRegistries(regs, Map.of()));
    }

    /** 이 표는 월드를 묻지 않는다 — 물으면 이름을 대고 던진다. */
    private static final LootWorld NO_WORLD = (LootWorld) Proxy.newProxyInstance(LootWorld.class.getClassLoader(), new Class<?>[] {LootWorld.class}, (p, m, a) -> {
        throw new IllegalStateException("the probe table asked the world: " + m.getName());
    });

    private static LootParams params() { return new LootParams().with(LootParams.ORIGIN, new double[] {8, 80, 8}); }

    static List<String> roll(String json, long seed) throws Exception {
        LootTable table = parse(json);
        List<String> out = new ArrayList<>();
        for (LootStack s : table.getRandomItems(table.context(null, NO_WORLD, params(), seed))) out.add(text(s));
        return out;
    }

    static List<String> fill(String json, long seed) throws Exception {
        LootStack[] cells = new LootStack[27];
        parse(json).fill(cells, null, NO_WORLD, params(), seed);
        List<String> out = new ArrayList<>();
        for (LootStack s : cells) out.add(s == null || s.isEmpty() ? "-" : text(s));
        return out;
    }

    private static String text(LootStack s) { return s.count() + " " + s.item(); }
}

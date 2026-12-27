package org.domi.furnace.server.loot;

import java.util.ArrayList;
import java.util.List;

/** 플러그인이 넣은 마법 부여 목록(등록 순서 = 바닐라 뒤에 붙는 레지스트리 번호). 비어 있으면 바닐라 길 그대로다. */
public final class PluginEnchantments {

    private static volatile List<PluginEnchantment> all = List.of();

    private PluginEnchantments() {}

    public static synchronized void add(PluginEnchantment e) {
        List<PluginEnchantment> next = new ArrayList<>(all);
        next.removeIf(o -> o.id().equals(e.id()));
        next.add(e);
        all = List.copyOf(next);
    }

    /** 지금 목록(바뀌지 않는 사본). */
    public static List<PluginEnchantment> all() { return all; }

    /** 그 이름의 것, 없으면(바닐라·모르는 것·null) null. */
    public static PluginEnchantment get(String id) {
        for (PluginEnchantment e : all) if (e.id().equals(id)) return e;
        return null;
    }

    /** 시험용: 모두 뺀다. */
    public static synchronized void clear() { all = List.of(); }
}

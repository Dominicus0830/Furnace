package org.domi.furnace.api.internal;

import java.util.ArrayList;
import java.util.List;

/** 플러그인이 넣은 마법 부여 목록(등록 순서 = 바닐라 뒤에 붙는 레지스트리 번호). 바닐라처럼 서버를 끌 때까지 남는다. */
public final class CustomEnchantments {

    private static volatile List<CustomEnchantment> all = List.of();

    private CustomEnchantments() {}

    public static synchronized void add(CustomEnchantment e) {
        List<CustomEnchantment> next = new ArrayList<>(all);
        next.removeIf(o -> o.id().equals(e.id()));
        next.add(e);
        all = List.copyOf(next);
    }

    /** 지금 목록(바뀌지 않는 사본). */
    public static List<CustomEnchantment> all() { return all; }

    /** 시험용: 모두 뺀다. */
    public static synchronized void clear() { all = List.of(); }
}

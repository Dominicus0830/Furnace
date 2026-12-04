package org.domi.furnace.compat.nms;

import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.LongAdder;

/**
 * 필드 리다이렉트로 이어진 자리 수(설계 shell-refs-and-field-redirect-2026-11-27 4.3): (플러그인, 필드)별로 연결기가 클래스를 바꿀 때만 센다 —
 * 실행 비용은 없다. 처음 이은 (플러그인, 필드)는 DEBUG 한 줄.
 */
public final class NmsFieldLinks {

    /** 표 크기 상한(NmsGaps 와 같은 까닭 — 넘으면 새 항목은 버린다). */
    static final int MAX_ENTRIES = 50_000;

    private static final ConcurrentHashMap<String, LongAdder> TABLE = new ConcurrentHashMap<>();

    private NmsFieldLinks() {}

    static void linked(String plugin, String field) {
        String k = plugin + '\t' + field;
        LongAdder a = TABLE.get(k);
        if (a == null) {
            if (TABLE.size() >= MAX_ENTRIES) return;
            LongAdder fresh = new LongAdder();
            a = TABLE.putIfAbsent(k, fresh);
            if (a == null) {
                a = fresh;
                org.slf4j.LoggerFactory.getLogger("Furnace").debug("Plugin {}: field {} is linked to its accessor", plugin, field);
            }
        }
        a.increment();
    }

    /** "플러그인\t필드" → 이은 자리 수(이름 순). */
    public static Map<String, Long> snapshot() {
        Map<String, Long> out = new TreeMap<>();
        TABLE.forEach((k, v) -> out.put(k, v.sum()));
        return out;
    }

    /** 시험용. */
    static void reset() { TABLE.clear(); }
}

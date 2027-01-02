package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

/** 플러그인이 만든 플레이어의 메서드 표(docs/compat/plugin-made-player-2026-12-23.md 4장)가 빠짐없이 적히고 {@code todo} 가 늘지 않는가. */
class DrivenPlayerMethodTableTest {

    static final String TABLE = "/furnace-compat-nms/driven-player-1.21.10.tsv";

    /** 아직 잇지 않은 바깥 입구 수(1.21.3 에서 새로 생기거나 서명이 바뀐 메서드를 넣고 다시 센 값). 이으면 이 수도 줄인다. */
    private static final int TODO = 455;

    private static final Set<String> STATUSES = Set.of("inner", "todo", "linked", "unused", "uncalled");
    private static final List<String> OWNERS = List.of("ServerPlayer", "Player", "LivingEntity", "Entity");

    record Row(String owner, String method, String status, String note) {}

    static List<Row> rows() throws IOException {
        try (var in = DrivenPlayerMethodTableTest.class.getResourceAsStream(TABLE)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).lines().filter(l -> !l.startsWith("#") && !l.isBlank()).map(l -> {
                String[] f = l.split("\t", -1);
                return new Row(f[0], f[1], f[2], f.length > 3 ? f[3] : "");
            }).toList();
        }
    }

    @Test
    void everyOverridableMethodHasOneRow() throws IOException {
        List<Row> rows = rows();
        assertEquals(891, rows.size());
        var seen = new HashSet<String>();
        for (Row r : rows) {
            assertTrue(OWNERS.contains(r.owner()), r.toString());
            assertTrue(STATUSES.contains(r.status()), r.toString());
            assertTrue(seen.add(r.method()), "twice: " + r);
            if (r.status().equals("linked") || r.status().equals("unused")) assertTrue(!r.note().isBlank(), "needs a note: " + r);
        }
        Map<String, Long> count = rows.stream().collect(Collectors.groupingBy(Row::status, Collectors.counting()));
        assertEquals(315, count.get("inner"));
        assertEquals(113, count.get("uncalled"));
        assertEquals(TODO, count.getOrDefault("todo", 0L).intValue(), "todo rows only shrink; lower TODO with the table");
    }
}

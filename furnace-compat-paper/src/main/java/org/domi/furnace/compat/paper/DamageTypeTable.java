package org.domi.furnace.compat.paper;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** 바닐라 damage_type 표(서버 자원 registries/damage_types-1.21.10.txt 와 같은 파일을 읽는다 — 키 순서 = 레지스트리 순서). */
public final class DamageTypeTable {

    /** 한 줄: 키(minecraft: 없이)·번역 키(msgId)·크기 조절·탈진·효과·사망 메시지. */
    public record Row(String key, String msgId, String scaling, float exhaustion, String effects, String deathMessageType) {}

    private static final List<Row> ROWS = load();

    private DamageTypeTable() {}

    public static List<Row> rows() { return ROWS; }

    public static List<String> keys() { return ROWS.stream().map(Row::key).toList(); }

    public static Row row(String key) {
        for (Row r : ROWS) if (r.key().equals(key)) return r;
        throw new IllegalArgumentException("no such damage_type: " + key);
    }

    private static List<Row> load() {
        String name = "registries/damage_types-" + org.domi.furnace.api.GameVersion.RESOURCE_TAG + ".txt";
        try (var in = org.domi.furnace.api.internal.BuiltinTables.stream(name)) {   // 배포 jar 는 표가 cache/ 에 있다
            if (in == null) return List.of(); // 껍데기만 올린 환경(자원 없음)에서도 Registry 초기화가 깨지지 않게
            var r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            List<Row> out = new ArrayList<>();
            for (String line; (line = r.readLine()) != null; ) {
                line = line.strip();
                if (line.isEmpty() || line.startsWith("#")) continue;
                String[] f = line.split(" ");
                out.add(new Row(f[0].substring(f[0].indexOf(':') + 1), f[1], f[2].toUpperCase(Locale.ROOT), Float.parseFloat(f[3]), f[4].toUpperCase(Locale.ROOT), f[5].toUpperCase(Locale.ROOT)));
            }
            return List.copyOf(out);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}

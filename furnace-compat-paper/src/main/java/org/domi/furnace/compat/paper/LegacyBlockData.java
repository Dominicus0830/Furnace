// Paper 1.20.1 CraftLegacy 의 옛 데이터 표 — 블록 상태 → 옛 데이터 값(0..15)과 그 거꾸로.
// legacy-data.tsv(블록, 속성 문자열, 값): Paper 1.20.1 의 CraftLegacy.toLegacyData 를 상태마다 부른 것 중 0 이 아닌 줄. 표에 없는 상태는 0(Paper 도 같다).
// legacy-from.tsv(옛 상수, 값, 상태): CraftLegacy.fromLegacyData(상수, 0..15) 중 공기가 아닌 줄. 표에 없으면 공기(Paper 도 같다).
package org.domi.furnace.compat.paper;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;

public final class LegacyBlockData {

    private static final String RESOURCE = "/furnace-compat-legacy/legacy-data.tsv";
    private static volatile Map<String, Byte> table;

    private LegacyBlockData() {}

    /** BlockData#getAsString 꼴("minecraft:oak_stairs[facing=north,half=top,...]")의 옛 데이터 값. 속성 순서는 따지지 않는다. */
    public static byte of(String blockDataString) {
        int i = blockDataString.indexOf('[');
        String block = i < 0 ? blockDataString : blockDataString.substring(0, i);
        String props = i < 0 ? "" : blockDataString.substring(i);
        Byte b = table().get(block + "\t" + normalize(props));
        return b == null ? 0 : b;
    }

    /** "[b=2,a=1]" → "[a=1,b=2]". */
    static String normalize(String props) {
        if (props.length() <= 2) return "";
        TreeMap<String, String> m = new TreeMap<>();
        for (String kv : props.substring(1, props.length() - 1).split(",")) {
            int e = kv.indexOf('=');
            m.put(kv.substring(0, e), kv.substring(e + 1));
        }
        StringBuilder sb = new StringBuilder("[");
        for (var en : m.entrySet()) {
            if (sb.length() > 1) sb.append(',');
            sb.append(en.getKey()).append('=').append(en.getValue());
        }
        return sb.append(']').toString();
    }

    private static Map<String, Byte> table() {
        Map<String, Byte> t = table;
        if (t != null) return t;
        synchronized (LegacyBlockData.class) {
            if (table != null) return table;
            Map<String, Byte> m = new HashMap<>();
            try (InputStream in = LegacyBlockData.class.getResourceAsStream(RESOURCE);
                 BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
                for (String line; (line = r.readLine()) != null; ) {
                    String[] f = line.split("\t", -1);
                    m.put(f[0] + "\t" + normalize(f[1]), Byte.parseByte(f[2]));
                }
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
            return table = m;
        }
    }

    private static volatile Map<String, String> states;

    /** Paper CraftLegacy.fromLegacyData(옛 상수 이름, 값) 의 블록 상태 문자열. */
    public static String state(String legacyName, byte data) {
        Map<String, String> t = states;
        if (t == null) {
            synchronized (LegacyBlockData.class) {
                if (states == null) {
                    Map<String, String> m = new HashMap<>();
                    try (InputStream in = LegacyBlockData.class.getResourceAsStream("/furnace-compat-legacy/legacy-from.tsv");
                         BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
                        for (String line; (line = r.readLine()) != null; ) {
                            String[] f = line.split("\t", -1);
                            m.put(f[0] + "\t" + f[1], f[2]);
                        }
                    } catch (IOException e) {
                        throw new UncheckedIOException(e);
                    }
                    states = m;
                }
                t = states;
            }
        }
        return t.getOrDefault(legacyName + "\t" + data, "minecraft:air");
    }
}

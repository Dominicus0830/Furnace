package org.domi.furnace.compat.nms;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.zip.GZIPInputStream;

/**
 * 리플렉션 문자열의 Spigot NMS 클래스 이름 → Mojang 이름. Paper 는 Mojang 이름 플러그인의 {@code Class.forName} 에 든 Spigot 클래스 이름도 풀어 준다
 * (1.21.1-133 에서 확인). 서버 jar 에 실린 이름표의 클래스 줄만 읽는다 — 처음 쓸 때 한 번. 이미 있는 Mojang 이름은 바꾸지 않는다.
 */
final class SpigotClassAliases {

    private static final String RESOURCE = "/furnace-mappings/spigot-names-" + org.domi.furnace.api.GameVersion.RESOURCE_TAG + ".tiny.gz";

    private SpigotClassAliases() {}

    /** 점 구분 이름. 별칭이 아니면 그대로. */
    static String mojang(String name) {
        String m = Table.ALIASES.get(name);
        return m == null ? name : m;
    }

    private static final class Table {
        static final Map<String, String> ALIASES = load();

        private static Map<String, String> load() {
            Map<String, String> out = new HashMap<>();
            Set<String> mojang = new HashSet<>();
            try (InputStream raw = SpigotClassAliases.class.getResourceAsStream(RESOURCE)) {
                if (raw == null) return Map.of();   // 서버 jar 밖(시험)
                BufferedReader in = new BufferedReader(new InputStreamReader(new GZIPInputStream(raw), StandardCharsets.UTF_8));
                for (String line; (line = in.readLine()) != null; ) {
                    if (!line.startsWith("c\t")) continue;
                    String[] t = line.split("\t");
                    if (t.length < 3) continue;
                    String moj = t[1].replace('/', '.'), spigot = t[2].replace('/', '.');
                    mojang.add(moj);
                    if (!moj.equals(spigot)) out.put(spigot, moj);
                }
            } catch (IOException e) {
                return Map.of();   // 별칭 없이 — 이름은 그대로 못 찾는다
            }
            out.keySet().removeAll(mojang);
            return Map.copyOf(out);
        }
    }
}

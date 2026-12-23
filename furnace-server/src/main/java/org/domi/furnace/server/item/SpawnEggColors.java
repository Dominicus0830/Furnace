// 바닐라 SpawnEggItem.getColor(layer): 0 층은 배경색, 그 밖은 점색. 표는 아이템 등록 때 쓴 생성자 인자(리소스).
package org.domi.furnace.server.item;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import org.domi.furnace.api.GameVersion;

public final class SpawnEggColors {

    private SpawnEggColors() { }

    private static volatile Map<String, int[]> table;

    private static Map<String, int[]> table() {
        Map<String, int[]> t = table;
        if (t != null) return t;
        t = new HashMap<>();
        String path = "/items/spawn_egg_colors_" + GameVersion.RESOURCE_TAG + ".txt";
        try (InputStream in = org.domi.furnace.server.data.BuiltinResources.stream(path.substring(1))) {
            if (in == null) throw new IllegalStateException(path + " is missing");
            BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            for (String line; (line = r.readLine()) != null; ) {
                if (line.isEmpty() || line.charAt(0) == '#') continue;
                String[] p = line.split(" ");
                t.put(p[0], new int[] {Integer.parseInt(p[1]), Integer.parseInt(p[2])});
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        table = t;
        return t;
    }

    /** 그 엔티티 종류의 스폰 알 색 RGB(layer 0 = 배경, 그 밖 = 점). 스폰 알이 없는 종류면 -1. */
    public static int color(String entityType, int layer) {
        int[] c = table().get(entityType);
        return c == null ? -1 : layer == 0 ? c[0] : c[1];
    }
}

// 바닐라 MapColor 의 색 번호(0..63)와 밝기(Brightness). 지도 색 바이트 = 번호 << 2 | 밝기 번호.
// 블록 상태별 색은 blocks/stateflags 표(BlockInfo.mapColor)에 RGB 로 있다 — 번호 표(blocks/mapcolors, tools/vanilla-data/ExportMapColors)로 번호를 되찾는다.
package org.domi.furnace.server.map;

import org.domi.furnace.api.GameVersion;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.world.BlockAttrs;
import org.domi.furnace.server.VanillaPort;

@VanillaPort("net.minecraft.world.level.material.MapColor")
public final class MapColor {
    private MapColor() { }

    public static final int NONE = 0, DIRT = 10, STONE = 11, WATER = 12, COLOR_ORANGE = 15, COLOR_BROWN = 26;

    /** MapColor.Brightness: LOW(180) NORMAL(220) HIGH(255) LOWEST(135) — 번호는 선언 순서(0..3). */
    public static final int LOW = 0, NORMAL = 1, HIGH = 2, LOWEST = 3;

    private static volatile byte[] stateIds;

    /** BlockState.getMapColor(level, pos) 의 번호(0..63) — 상태 id 하나로 정해진다. */
    public static int ofState(int state) {
        byte[] t = stateIds;
        if (t == null) stateIds = t = buildStateIds();
        return state >= 0 && state < t.length ? t[state] : NONE;
    }

    private static volatile int[] rgbById;

    private static int[] loadRgbById() {
        int[] out = new int[64];
        forEachTableLine((id, rgb) -> out[id] = rgb);
        return out;
    }

    /** 번호 표(blocks/mapcolors) 한 줄씩: 번호, RGB. */
    private static void forEachTableLine(java.util.function.BiConsumer<Integer, Integer> sink) {
        try (InputStream in = org.domi.furnace.server.data.BuiltinResources.stream("blocks/mapcolors_" + GameVersion.RESOURCE_TAG + ".txt")) {
            if (in == null) throw new IllegalStateException("map color table resource is missing");
            BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            String line;
            while ((line = r.readLine()) != null) {
                if (line.startsWith("#") || line.isBlank()) continue;
                String[] p = line.split(" ");
                sink.accept(Integer.parseInt(p[0]), Integer.parseInt(p[1]));
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** MapColor.Brightness 의 modifier(LOW 180, NORMAL 220, HIGH 255, LOWEST 135) — 번호는 선언 순서(0..3). */
    private static final int[] MODIFIER = {180, 220, 255, 135};

    /**
     * MapColor.getColorFromPackedId(colorByte): 번호 = 바이트>>2, 밝기 = 바이트&3. 번호가 NONE(0)이거나 표에 없으면 0, 아니면
     * 0xFF000000 | (파랑 &lt;&lt; 16) | (초록 &lt;&lt; 8) | 빨강 — 각 성분은 rgb 성분 × modifier / 255(정수 나눗셈).
     */
    public static int colorFromPackedId(int colorByte) {
        int[] t = rgbById;
        if (t == null) rgbById = t = loadRgbById();
        int i = colorByte & 0xFF;
        int id = i >> 2;
        if (id == NONE) return 0;
        int col = t[id];
        if (col == 0 && id != 0) return 0;   // 표에 없는 번호는 바닐라 byIdUnsafe 가 NONE(0)으로
        int m = MODIFIER[i & 3];
        int j = (col >> 16 & 0xFF) * m / 255;
        int k = (col >> 8 & 0xFF) * m / 255;
        int l = (col & 0xFF) * m / 255;
        return 0xFF000000 | l << 16 | k << 8 | j;
    }

    private static byte[] buildStateIds() {
        Map<Integer, Integer> idByRgb = new HashMap<>();
        forEachTableLine((id, rgb) -> idByRgb.put(rgb, id));
        byte[] t = new byte[BlockAttrs.get().stateCount()];
        for (int s = 0; s < t.length; s++) {
            Integer id = idByRgb.get(B.INFO.mapColor(s));
            if (id == null) throw new IllegalStateException("unknown map color RGB: state " + s);
            t[s] = (byte) (int) id;
        }
        return t;
    }

    /** MapColor.getPackedId(brightness) — NONE(0)도 그대로 번호 << 2 | 밝기다. */
    public static byte packed(int color, int brightness) { return (byte) (color << 2 | brightness & 3); }
}

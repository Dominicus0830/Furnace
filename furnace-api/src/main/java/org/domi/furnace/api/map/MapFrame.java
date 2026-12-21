// 한 사람에게 보낼 지도 그림 한 장: 색 128×128(x + y*128, 바닐라 지도 색 번호 = 기본색*4 + 밝기)과 표식.
package org.domi.furnace.api.map;

import java.util.List;

public record MapFrame(byte[] colors, List<MapMarker> markers) {
    public static final int SIZE = 128;

    public MapFrame {
        if (colors == null || colors.length != SIZE * SIZE) throw new IllegalArgumentException("colors must be 128*128 bytes");
        markers = List.copyOf(markers);
    }

    /** 바닐라 지도 색 번호: 기본색(0~61, 바닐라 MapColor id)과 밝기(0~3). */
    public static byte color(int baseColor, int shade) {
        if (baseColor < 0 || baseColor > 63 || shade < 0 || shade > 3) throw new IllegalArgumentException("bad map color " + baseColor + "/" + shade);
        return (byte) (baseColor * 4 + shade);
    }
}

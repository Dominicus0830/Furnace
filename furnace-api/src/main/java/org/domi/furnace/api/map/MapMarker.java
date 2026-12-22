// 지도 위 표식 하나(바닐라 MapDecoration): 종류(minecraft:player·minecraft:red_x …), 칸 위치(-128..127, 반 칸 단위), 방향(0..15), 설명(없으면 null).
package org.domi.furnace.api.map;

import java.util.Objects;
import org.domi.furnace.api.text.Text;

public record MapMarker(String type, int x, int y, int direction, Text caption) {
    public MapMarker {
        Objects.requireNonNull(type, "type");
        if (x < -128 || x > 127 || y < -128 || y > 127) throw new IllegalArgumentException("marker outside the map: " + x + ", " + y);
        if (direction < 0 || direction > 15) throw new IllegalArgumentException("direction must be 0..15: " + direction);
    }
}

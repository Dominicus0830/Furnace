package org.bukkit.craftbukkit.map;

import java.util.ArrayList;
import org.bukkit.map.MapCursor;

/** Paper RenderData: 보는 사람에게 보낼 한 장 — 색 128*128 과 표식. */
public class RenderData {

    public byte[] buffer;
    public final java.util.List<MapCursor> cursors;

    public RenderData() {
        this.buffer = new byte[128 * 128];
        this.cursors = new ArrayList<>();
    }
}

// 지도 내용 갱신: 지도 번호·배율·잠금, 표시(깃발·플레이어 점 등, 없으면 안 바꿈), 색 조각(없으면 안 바꿈).
// 조각의 map_colors 길이는 width×height 여야 하고 128×128 안에 들어와야 한다(받는 클라이언트가 넘겨 접근하므로 보낼 때 코덱이 거절한다).
package org.domi.furnace.api.packet.clientbound;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;
import org.domi.furnace.api.text.Text;

public record ClientboundMapItemDataPacket(int mapId, byte scale, boolean locked, Optional<List<Decoration>> decorations, Optional<ColorPatch> colorPatch)
        implements ClientboundPacket, FieldBacked {

    /** 지도 위 표시 하나. type 은 지도 장식 종류 이름(minecraft:player 등), rot 은 0~15. */
    public record Decoration(String type, byte x, byte y, byte rot, Optional<Text> name) {
        public Decoration {
            Objects.requireNonNull(type, "type");
            Objects.requireNonNull(name, "name");
        }
    }

    /** 색 조각: (startX, startY) 에서 width×height 칸. mapColors 는 안쪽 복사본을 쓴다. */
    public record ColorPatch(int width, int height, int startX, int startY, byte[] mapColors) {
        public ColorPatch { mapColors = Objects.requireNonNull(mapColors, "mapColors").clone(); }

        @Override
        public byte[] mapColors() { return mapColors.clone(); }

        @Override
        public boolean equals(Object o) {
            return o instanceof ColorPatch c && width == c.width && height == c.height && startX == c.startX && startY == c.startY
                    && Arrays.equals(mapColors, c.mapColors);
        }

        @Override
        public int hashCode() { return Objects.hash(width, height, startX, startY) * 31 + Arrays.hashCode(mapColors); }
    }

    public ClientboundMapItemDataPacket {
        decorations = Objects.requireNonNull(decorations, "decorations").map(List::copyOf);
        Objects.requireNonNull(colorPatch, "colorPatch");
    }

    @Override
    public PacketType<ClientboundMapItemDataPacket> type() { return PacketTypes.Clientbound.MAP_ITEM_DATA; }

    @Override
    public PacketStruct fields() {
        Optional<List<PacketStruct>> decos = decorations.map(l -> {
            List<PacketStruct> out = new ArrayList<>();
            for (Decoration d : l) {
                var m = new LinkedHashMap<String, Object>();
                m.put("type", d.type());
                m.put("x", d.x());
                m.put("y", d.y());
                m.put("rot", d.rot());
                m.put("name", d.name());
                out.add(PacketStruct.of(m));
            }
            return out;
        });
        Optional<PacketStruct> patch = colorPatch.map(c -> PacketStruct.of().with("width", c.width()).with("height", c.height())
                .with("start_x", c.startX()).with("start_y", c.startY()).with("map_colors", c.mapColors()));
        return PacketStruct.of().with("map_id", mapId).with("scale", scale).with("locked", locked).with("decorations", decos).with("color_patch", patch);
    }

    @SuppressWarnings("unchecked")
    public static ClientboundMapItemDataPacket of(PacketStruct f) {
        Optional<List<Decoration>> decos = ((Optional<List<PacketStruct>>) (Optional<?>) f.get("decorations")).map(l -> {
            List<Decoration> out = new ArrayList<>();
            for (PacketStruct s : l) {
                out.add(new Decoration((String) s.get("type"), (Byte) s.get("x"), (Byte) s.get("y"), (Byte) s.get("rot"), (Optional<Text>) s.get("name")));
            }
            return out;
        });
        Optional<ColorPatch> patch = ((Optional<PacketStruct>) (Optional<?>) f.get("color_patch")).map(s -> new ColorPatch((Integer) s.get("width"),
                (Integer) s.get("height"), (Integer) s.get("start_x"), (Integer) s.get("start_y"), (byte[]) s.get("map_colors")));
        return new ClientboundMapItemDataPacket((Integer) f.get("map_id"), (Byte) f.get("scale"), (Boolean) f.get("locked"), decos, patch);
    }
}

// Bukkit MapMeta(Paper CraftMetaMap) — 번호·색·배율은 minecraft:map_id·map_color·map_post_processing 컴포넌트에서 읽고 쓴다.
// 배율은 Paper 처럼 정하지 않음(0) / 확대(scale) / 잠금(lock) 셋이고, isScaling 은 확대일 때만 참이다.
package org.bukkit.craftbukkit.inventory;

import com.google.common.base.Preconditions;
import java.util.EnumSet;
import java.util.Map;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.configuration.serialization.DelegateDeserialization;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.meta.MapMeta;
import org.bukkit.map.MapView;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.nbt.Snbt;
import org.domi.furnace.compat.paper.ItemPdc;
import org.domi.furnace.compat.paper.MetaKind;

@DelegateDeserialization(SerializableMeta.class)
class CraftMetaMap extends CraftMetaItem implements MapMeta {

    static final String MAP_ID = "minecraft:map_id";
    static final String POST_PROCESSING = "minecraft:map_post_processing";
    static final String MAP_COLOR = "minecraft:map_color";

    CraftMetaMap(ItemStack work, EnumSet<ItemFlag> flags, ItemPdc pdc) { super(work, flags, pdc); }

    @Override
    MetaKind kind() { return MetaKind.MAP; }

    // ------------------------------------------------------------------ 번호

    @Override
    public boolean hasMapId() { return work.components().containsKey(MAP_ID); }

    @Override
    public int getMapId() {
        Preconditions.checkState(hasMapId(), "Item does not have map associated - check hasMapId() first!");
        return Integer.parseInt(work.components().get(MAP_ID));
    }

    @Override
    public void setMapId(int id) { setComponent(MAP_ID, Integer.toString(id)); }

    @Override
    public boolean hasMapView() { return hasMapId(); }

    @Override
    public MapView getMapView() {
        Preconditions.checkState(hasMapView(), "Item does not have map associated - check hasMapView() first!");
        return Bukkit.getMap(getMapId());
    }

    @Override
    public void setMapView(MapView map) {
        if (map == null) clearComponent(MAP_ID);
        else setMapId(map.getId());
    }

    // ------------------------------------------------------------------ 배율

    /** 정하지 않았으면 null, 확대면 true, 잠금(그 밖의 값)이면 false. */
    private Boolean scalingValue() {
        String raw = work.components().get(POST_PROCESSING);
        if (raw == null) return null;
        return Snbt.parse(raw) instanceof String s && s.equals("scale");
    }

    boolean hasScaling() { return scalingValue() != null; }

    @Override
    public boolean isScaling() { return Boolean.TRUE.equals(scalingValue()); }

    @Override
    public void setScaling(boolean value) { setComponent(POST_PROCESSING, Snbt.write(value ? "scale" : "lock")); }

    // ------------------------------------------------------------------ 옛 지역 이름(Paper 1.21.1: 칸이 없어 표시 이름 규칙을 그대로 쓴다)

    @Override
    public boolean hasLocationName() { return hasLocalizedName(); }

    @Override
    public String getLocationName() { return getLocalizedName(); }

    @Override
    public void setLocationName(String name) { setLocalizedName(name); }

    // ------------------------------------------------------------------ 색

    // 색은 아이템 종류의 기본값(filled_map 의 기본 색)이 아니라 정해 둔 값(컴포넌트 패치)만 본다 — Paper 도 패치만 읽는다.
    // 기본값과 같은 색을 직접 정해도 정한 값으로 남도록 SNBT 로 둔다.

    private Integer patchColor() {
        String raw = work.components().get(MAP_COLOR);
        return raw != null && Snbt.parse(raw) instanceof Number n ? n.intValue() : null;
    }

    @Override
    public boolean hasColor() { return patchColor() != null; }

    @Override
    public Color getColor() {
        Integer c = patchColor();
        return c == null ? null : Color.fromRGB(c & 0xFFFFFF);
    }

    @Override
    public void setColor(Color color) {
        if (color == null) clearComponent(MAP_COLOR);
        else setComponent(MAP_COLOR, Integer.toString(color.asRGB()));
    }

    @Override
    public CraftMetaMap clone() { return (CraftMetaMap) super.clone(); }

    // ------------------------------------------------------------------ 직렬화(Paper 키: map-id, scaling, display-map-color)

    @Override
    void serializeKind(Map<String, Object> out) {
        if (hasMapId()) out.put("map-id", getMapId());
        if (hasScaling()) out.put("scaling", isScaling());
        if (hasColor()) out.put("display-map-color", getColor());
    }

    @Override
    void deserializeKind(Map<String, Object> map) {
        if (!work.components().containsKey(MAP_ID)) {
            Object id = map.get("map-id");
            if (id != null) {
                if (!(id instanceof Integer i)) throw new IllegalArgumentException("map-id(" + id + ") is not a valid " + Integer.class);
                setMapId(i);
            }
        }
        if (!work.components().containsKey(POST_PROCESSING)) {
            Object scaling = map.get("scaling");
            if (scaling != null) {
                if (!(scaling instanceof Boolean b)) throw new IllegalArgumentException("scaling(" + scaling + ") is not a valid " + Boolean.class);
                setScaling(b);
            }
        }
        Object name = map.get("display-loc-name");
        if (name != null) {
            if (!(name instanceof String s)) throw new IllegalArgumentException("display-loc-name(" + name + ") is not a valid " + String.class);
            setLocationName(s);
        }
        if (!work.components().containsKey(MAP_COLOR)) {
            Object color = map.get("display-map-color");
            if (color != null) {
                if (!(color instanceof Color c)) throw new IllegalArgumentException("display-map-color(" + color + ") is not a valid " + Color.class);
                setColor(c);
            }
        }
    }
}

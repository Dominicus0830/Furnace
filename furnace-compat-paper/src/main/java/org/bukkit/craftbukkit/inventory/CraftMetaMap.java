package org.bukkit.craftbukkit.inventory;

import com.google.common.base.Preconditions;
import com.google.common.collect.ImmutableMap;
import java.util.Map;
import java.util.Objects;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.configuration.serialization.DelegateDeserialization;
import org.bukkit.inventory.meta.MapMeta;
import org.bukkit.map.MapView;

/** 채워진 지도: 지도 번호(map), 확대 표시(map_is_scaling), 색(display.MapColor). 위치 이름은 공통의 display.LocName 이다. */
@DelegateDeserialization(CraftMetaItem.SerializableMeta.class)
class CraftMetaMap extends CraftMetaItem implements MapMeta {

    static final ItemMetaKey MAP_SCALING = new ItemMetaKey("map_is_scaling", "scaling");
    @Deprecated
    static final ItemMetaKey MAP_LOC_NAME = new ItemMetaKey("LocName", "display-loc-name");
    static final ItemMetaKey MAP_COLOR = new ItemMetaKey("MapColor", "display-map-color");
    static final ItemMetaKey MAP_ID = new ItemMetaKey("map", "map-id");
    static final byte SCALING_EMPTY = 0;
    static final byte SCALING_TRUE = 1;
    static final byte SCALING_FALSE = 2;

    private Integer mapId;
    private byte scaling = SCALING_EMPTY;
    private Color color;

    CraftMetaMap(CraftMetaItem meta) {
        super(meta);
        if (!(meta instanceof CraftMetaMap other)) return;
        mapId = other.mapId;
        scaling = other.scaling;
        color = other.color;
    }

    CraftMetaMap(CompoundTag tag) {
        super(tag);
        if (tag.contains(MAP_ID.NBT, Tag.TAG_ANY_NUMERIC)) mapId = tag.getInt(MAP_ID.NBT);
        if (tag.contains(MAP_SCALING.NBT)) scaling = tag.getBoolean(MAP_SCALING.NBT) ? SCALING_TRUE : SCALING_FALSE;
        CompoundTag display = tag.getCompound(DISPLAY.NBT);
        if (!display.contains(MAP_COLOR.NBT)) return;
        try {
            color = Color.fromRGB(display.getInt(MAP_COLOR.NBT));
        } catch (IllegalArgumentException outOfRange) {
            // 색 범위를 넘는 값은 없는 것으로 본다
        }
    }

    CraftMetaMap(Map<String, Object> map) {
        super(map);
        mapId = SerializableMeta.getObject(Integer.class, map, MAP_ID.BUKKIT, true);
        Boolean scales = SerializableMeta.getObject(Boolean.class, map, MAP_SCALING.BUKKIT, true);
        if (scales != null) setScaling(scales);
        String locName = SerializableMeta.getString(map, MAP_LOC_NAME.BUKKIT, true);
        if (locName != null) setLocationName(locName);
        color = SerializableMeta.getObject(Color.class, map, MAP_COLOR.BUKKIT, true);
    }

    @Override
    void applyToItem(CompoundTag tag) {
        super.applyToItem(tag);
        if (hasMapId()) tag.putInt(MAP_ID.NBT, mapId);
        if (hasScaling()) tag.putBoolean(MAP_SCALING.NBT, isScaling());
        // Paper: 공통 쪽이 JSON 으로 쓴 display.LocName 을 옛 글(§) 그대로 덮어쓴다
        if (hasLocationName()) setDisplayTag(tag, MAP_LOC_NAME.NBT, StringTag.valueOf(getLocationName()));
        if (hasColor()) setDisplayTag(tag, MAP_COLOR.NBT, IntTag.valueOf(color.asRGB()));
    }

    @Override
    boolean applicableTo(Material type) { return type == Material.FILLED_MAP; }

    @Override
    boolean isEmpty() { return super.isEmpty() && isMapEmpty(); }

    boolean isMapEmpty() { return !hasMapId() && !hasScaling() && !hasLocationName() && !hasColor(); }

    @Override
    public boolean hasMapId() { return mapId != null; }

    @Override
    public int getMapId() {
        Preconditions.checkState(hasMapView(), "Item does not have map associated - check hasMapView() first!");
        return mapId;
    }

    @Override
    public void setMapId(int id) { mapId = id; }

    @Override
    public boolean hasMapView() { return mapId != null; }

    @Override
    @SuppressWarnings("deprecation")
    public MapView getMapView() {
        Preconditions.checkState(hasMapView(), "Item does not have map associated - check hasMapView() first!");
        return Bukkit.getMap(mapId);
    }

    @Override
    public void setMapView(MapView map) { mapId = map != null ? map.getId() : null; }

    boolean hasScaling() { return scaling != SCALING_EMPTY; }

    @Override
    public boolean isScaling() { return scaling == SCALING_TRUE; }

    @Override
    public void setScaling(boolean scaling) { this.scaling = scaling ? SCALING_TRUE : SCALING_FALSE; }

    @Override
    public boolean hasLocationName() { return hasLocalizedName(); }

    @Override
    public String getLocationName() { return getLocalizedName(); }

    @Override
    public void setLocationName(String name) { setLocalizedName(name); }

    @Override
    public boolean hasColor() { return color != null; }

    @Override
    public Color getColor() { return color; }

    @Override
    public void setColor(Color color) { this.color = color; }

    @Override
    boolean equalsCommon(CraftMetaItem meta) {
        if (!super.equalsCommon(meta)) return false;
        return !(meta instanceof CraftMetaMap that) || scaling == that.scaling && Objects.equals(mapId, that.mapId) && Objects.equals(color, that.color);
    }

    @Override
    boolean notUncommon(CraftMetaItem meta) { return super.notUncommon(meta) && (meta instanceof CraftMetaMap || isMapEmpty()); }

    @Override
    int applyHash() {
        int original = super.applyHash();
        int hash = original;
        if (hasMapId()) hash = 61 * hash + mapId.hashCode();
        if (hasScaling()) hash ^= 0x22222222 << (isScaling() ? 1 : -1);
        if (hasColor()) hash = 61 * hash + color.hashCode();
        return original != hash ? CraftMetaMap.class.hashCode() ^ hash : hash;
    }

    @Override
    public CraftMetaMap clone() { return (CraftMetaMap) super.clone(); }

    @Override
    ImmutableMap.Builder<String, Object> serialize(ImmutableMap.Builder<String, Object> builder) {
        super.serialize(builder);
        if (hasMapId()) builder.put(MAP_ID.BUKKIT, mapId);
        if (hasScaling()) builder.put(MAP_SCALING.BUKKIT, isScaling());
        if (hasColor()) builder.put(MAP_COLOR.BUKKIT, color);
        return builder;
    }
}

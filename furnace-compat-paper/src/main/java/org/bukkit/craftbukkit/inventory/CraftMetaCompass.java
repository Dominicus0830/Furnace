package org.bukkit.craftbukkit.inventory;

import com.google.common.base.Preconditions;
import com.google.common.collect.ImmutableMap;
import java.util.Map;
import java.util.Objects;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.StringTag;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.configuration.serialization.DelegateDeserialization;
import org.bukkit.inventory.meta.CompassMeta;

/** 나침반: 자석석 위치(LodestoneDimension·LodestonePos)와 추적 여부(LodestoneTracked). */
@DelegateDeserialization(CraftMetaItem.SerializableMeta.class)
public class CraftMetaCompass extends CraftMetaItem implements CompassMeta {

    static final ItemMetaKey LODESTONE_DIMENSION = new ItemMetaKey("LodestoneDimension");
    static final ItemMetaKey LODESTONE_POS = new ItemMetaKey("LodestonePos", "lodestone");
    static final ItemMetaKey LODESTONE_POS_WORLD = new ItemMetaKey("LodestonePosWorld");
    static final ItemMetaKey LODESTONE_POS_X = new ItemMetaKey("LodestonePosX");
    static final ItemMetaKey LODESTONE_POS_Y = new ItemMetaKey("LodestonePosY");
    static final ItemMetaKey LODESTONE_POS_Z = new ItemMetaKey("LodestonePosZ");
    static final ItemMetaKey LODESTONE_TRACKED = new ItemMetaKey("LodestoneTracked");

    private StringTag lodestoneWorld;
    private int lodestoneX;
    private int lodestoneY;
    private int lodestoneZ;
    private Boolean tracked;

    CraftMetaCompass(CraftMetaItem meta) {
        super(meta);
        if (!(meta instanceof CraftMetaCompass other)) return;
        lodestoneWorld = other.lodestoneWorld;
        lodestoneX = other.lodestoneX;
        lodestoneY = other.lodestoneY;
        lodestoneZ = other.lodestoneZ;
        tracked = other.tracked;
    }

    CraftMetaCompass(CompoundTag tag) {
        super(tag);
        if (tag.contains(LODESTONE_POS.NBT) && tag.get(LODESTONE_DIMENSION.NBT) instanceof StringTag world) {
            lodestoneWorld = world;
            CompoundTag pos = tag.getCompound(LODESTONE_POS.NBT);
            lodestoneX = pos.getInt("X");
            lodestoneY = pos.getInt("Y");
            lodestoneZ = pos.getInt("Z");
        }
        if (tag.contains(LODESTONE_TRACKED.NBT)) tracked = tag.getBoolean(LODESTONE_TRACKED.NBT);
    }

    CraftMetaCompass(Map<String, Object> map) {
        super(map);
        String world = SerializableMeta.getString(map, LODESTONE_POS_WORLD.BUKKIT, true);
        if (world != null) {
            lodestoneWorld = StringTag.valueOf(world);
            lodestoneX = (Integer) map.get(LODESTONE_POS_X.BUKKIT);
            lodestoneY = (Integer) map.get(LODESTONE_POS_Y.BUKKIT);
            lodestoneZ = (Integer) map.get(LODESTONE_POS_Z.BUKKIT);
        } else {   // 1.19 이전 저장물은 Location 하나로 적혀 있다
            Location old = SerializableMeta.getObject(Location.class, map, LODESTONE_POS.BUKKIT, true);
            if (old != null && old.getWorld() != null) setLodestone(old);
        }
        tracked = SerializableMeta.getBoolean(map, LODESTONE_TRACKED.BUKKIT);
    }

    @Override
    void applyToItem(CompoundTag tag) {
        super.applyToItem(tag);
        if (lodestoneWorld != null) {
            CompoundTag pos = new CompoundTag();
            pos.putInt("X", lodestoneX);
            pos.putInt("Y", lodestoneY);
            pos.putInt("Z", lodestoneZ);
            tag.put(LODESTONE_POS.NBT, pos);
            tag.put(LODESTONE_DIMENSION.NBT, lodestoneWorld);
        }
        if (tracked != null) tag.putBoolean(LODESTONE_TRACKED.NBT, tracked);
    }

    @Override
    boolean isEmpty() { return super.isEmpty() && isCompassEmpty(); }

    boolean isCompassEmpty() { return !hasLodestone() && !hasLodestoneTracked(); }

    @Override
    boolean applicableTo(Material type) { return type == Material.COMPASS; }

    @Override
    public CraftMetaCompass clone() { return (CraftMetaCompass) super.clone(); }

    @Override
    public boolean hasLodestone() { return lodestoneWorld != null; }

    /** 없는 월드면 월드가 null 인 위치다. */
    @Override
    public Location getLodestone() {
        if (lodestoneWorld == null) return null;
        NamespacedKey key = NamespacedKey.fromString(lodestoneWorld.getAsString());
        return new Location(key == null ? null : Bukkit.getWorld(key), lodestoneX, lodestoneY, lodestoneZ);
    }

    @Override
    public void setLodestone(Location lodestone) {
        Preconditions.checkArgument(lodestone == null || lodestone.getWorld() != null, "world is null");
        if (lodestone == null) {
            lodestoneWorld = null;
            return;
        }
        World world = lodestone.getWorld();
        lodestoneWorld = StringTag.valueOf(world.getKey().toString());
        lodestoneX = lodestone.getBlockX();
        lodestoneY = lodestone.getBlockY();
        lodestoneZ = lodestone.getBlockZ();
    }

    boolean hasLodestoneTracked() { return tracked != null; }

    @Override
    public boolean isLodestoneTracked() { return hasLodestoneTracked() && tracked; }

    @Override
    public void setLodestoneTracked(boolean tracked) { this.tracked = tracked; }

    @Override
    int applyHash() {
        int original = super.applyHash();
        int hash = original;
        if (hasLodestone()) {
            hash = 73 * hash + lodestoneWorld.hashCode();
            hash = 73 * hash + lodestoneX;
            hash = 73 * hash + lodestoneY;
            hash = 73 * hash + lodestoneZ;
        }
        if (hasLodestoneTracked()) hash = 73 * hash + (isLodestoneTracked() ? 1231 : 1237);
        return original != hash ? CraftMetaCompass.class.hashCode() ^ hash : hash;
    }

    @Override
    boolean equalsCommon(CraftMetaItem meta) {
        if (!super.equalsCommon(meta)) return false;
        if (!(meta instanceof CraftMetaCompass that)) return true;
        boolean samePlace = hasLodestone()
                ? that.hasLodestone() && lodestoneWorld.getAsString().equals(that.lodestoneWorld.getAsString())
                        && lodestoneX == that.lodestoneX && lodestoneY == that.lodestoneY && lodestoneZ == that.lodestoneZ
                : !that.hasLodestone();
        return samePlace && Objects.equals(tracked, that.tracked);
    }

    @Override
    boolean notUncommon(CraftMetaItem meta) { return super.notUncommon(meta) && (meta instanceof CraftMetaCompass || isCompassEmpty()); }

    @Override
    ImmutableMap.Builder<String, Object> serialize(ImmutableMap.Builder<String, Object> builder) {
        super.serialize(builder);
        if (hasLodestone()) {
            builder.put(LODESTONE_POS_WORLD.BUKKIT, lodestoneWorld.getAsString());
            builder.put(LODESTONE_POS_X.BUKKIT, lodestoneX);
            builder.put(LODESTONE_POS_Y.BUKKIT, lodestoneY);
            builder.put(LODESTONE_POS_Z.BUKKIT, lodestoneZ);
        }
        if (hasLodestoneTracked()) builder.put(LODESTONE_TRACKED.BUKKIT, tracked);
        return builder;
    }
}

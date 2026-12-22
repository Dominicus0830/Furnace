// Paper 1.21.1 CraftMetaCompass — minecraft:lodestone_tracker {target:{dimension,pos},tracked}.
package org.bukkit.craftbukkit.inventory;

import com.google.common.base.Preconditions;
import java.util.EnumSet;
import java.util.Map;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.serialization.DelegateDeserialization;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.meta.CompassMeta;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.nbt.NbtCompound;
import org.domi.furnace.api.nbt.Snbt;
import org.domi.furnace.compat.paper.ItemPdc;
import org.domi.furnace.compat.paper.MetaKind;

@DelegateDeserialization(SerializableMeta.class)
public class CraftMetaCompass extends CraftMetaItem implements CompassMeta {

    CraftMetaCompass(ItemStack work, EnumSet<ItemFlag> flags, ItemPdc pdc) { super(work, flags, pdc); }

    @Override
    MetaKind kind() { return MetaKind.COMPASS; }

    static final String COMPONENT = "minecraft:lodestone_tracker";

    private NbtCompound tracker() {
        String raw = work.components().get(COMPONENT);
        return raw != null && Snbt.parse(raw) instanceof NbtCompound c ? c : null;
    }

    private static boolean tracked(NbtCompound t) { return !t.contains("tracked") || t.getBoolean("tracked"); }

    private void store(NbtCompound target, boolean tracked) {
        NbtCompound c = new NbtCompound();
        if (target != null) c.putCompound("target", target);
        c.putBoolean("tracked", tracked);
        setComponent(COMPONENT, Snbt.write(c));
    }

    private static NbtCompound target(NbtCompound t) { return t != null && t.contains("target") ? t.getCompound("target") : null; }

    private static NbtCompound globalPos(String dimension, int x, int y, int z) {
        return new NbtCompound().putString("dimension", dimension).putIntArray("pos", new int[] {x, y, z});
    }

    @Override
    public boolean hasLodestone() { return target(tracker()) != null; }

    @Override
    public Location getLodestone() {
        NbtCompound target = target(tracker());
        if (target == null) return null;
        String dimension = target.getString("dimension");
        World world = null;
        for (World w : Bukkit.getWorlds()) if (w.getKey().toString().equals(dimension)) world = w;
        int[] p = target.getIntArray("pos");
        return new Location(world, p[0], p[1], p[2]);
    }

    @Override
    public void setLodestone(Location lodestone) {
        Preconditions.checkArgument(lodestone == null || lodestone.getWorld() != null, "world is null");
        NbtCompound cur = tracker();
        if (lodestone == null) {
            if (cur != null) store(null, tracked(cur));
            return;
        }
        store(globalPos(lodestone.getWorld().getKey().toString(), lodestone.getBlockX(), lodestone.getBlockY(), lodestone.getBlockZ()), cur == null || tracked(cur));
    }

    @Override
    public boolean isLodestoneTracked() {
        NbtCompound t = tracker();
        return t != null && tracked(t);
    }

    @Override
    public void setLodestoneTracked(boolean tracked) { store(target(tracker()), tracked); }

    @Override
    public boolean isLodestoneCompass() { return tracker() != null; }

    @Override
    public void clearLodestone() { clearComponent(COMPONENT); }

    @Override
    public CraftMetaCompass clone() { return (CraftMetaCompass) super.clone(); }

    @Override
    void serializeKind(Map<String, Object> out) {
        NbtCompound t = tracker();
        NbtCompound target = target(t);
        if (target == null) return;
        int[] p = target.getIntArray("pos");
        out.put("LodestonePosWorld", target.getString("dimension"));
        out.put("LodestonePosX", p[0]);
        out.put("LodestonePosY", p[1]);
        out.put("LodestonePosZ", p[2]);
        out.put("LodestoneTracked", tracked(t));
    }

    @Override
    void deserializeKind(Map<String, Object> map) {
        if (map.get("LodestonePosWorld") instanceof String dimension) {
            store(globalPos(dimension, (Integer) map.get("LodestonePosX"), (Integer) map.get("LodestonePosY"), (Integer) map.get("LodestonePosZ")), true);
        } else if (map.get("lodestone") instanceof Location l && l.getWorld() != null) {
            setLodestone(l);
        }
        if (map.get("LodestoneTracked") instanceof Boolean tracked && tracker() != null) setLodestoneTracked(tracked);
    }
}

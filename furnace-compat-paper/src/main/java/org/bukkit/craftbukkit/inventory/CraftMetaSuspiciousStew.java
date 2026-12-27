package org.bukkit.craftbukkit.inventory;

import com.google.common.base.Preconditions;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import org.bukkit.Material;
import org.bukkit.configuration.serialization.DelegateDeserialization;
import org.bukkit.inventory.meta.SuspiciousStewMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

/** 수상한 스튜: 효과 번호와 시간(Effects:[{EffectId,EffectDuration}]). */
@DelegateDeserialization(CraftMetaItem.SerializableMeta.class)
public class CraftMetaSuspiciousStew extends CraftMetaItem implements SuspiciousStewMeta {

    static final ItemMetaKey DURATION = new ItemMetaKey("EffectDuration", "duration");
    static final ItemMetaKey EFFECTS = new ItemMetaKey("Effects", "effects");
    static final ItemMetaKey ID = new ItemMetaKey("EffectId", "id");

    private List<PotionEffect> customEffects;

    CraftMetaSuspiciousStew(CraftMetaItem meta) {
        super(meta);
        if (meta instanceof CraftMetaSuspiciousStew other && other.hasCustomEffects()) customEffects = new ArrayList<>(other.customEffects);
    }

    @SuppressWarnings("deprecation")
    CraftMetaSuspiciousStew(CompoundTag tag) {
        super(tag);
        if (!tag.contains(EFFECTS.NBT)) return;
        ListTag list = tag.getList(EFFECTS.NBT, Tag.TAG_COMPOUND);
        customEffects = new ArrayList<>(list.size());
        for (int i = 0; i < list.size(); i++) {
            CompoundTag effect = list.getCompound(i);
            PotionEffectType type = PotionEffectType.getById(effect.getByte(ID.NBT));
            if (type != null) customEffects.add(new PotionEffect(type, effect.getInt(DURATION.NBT), 0));
        }
    }

    CraftMetaSuspiciousStew(Map<String, Object> map) {
        super(map);
        Iterable<?> from = SerializableMeta.getObject(Iterable.class, map, EFFECTS.BUKKIT, true);
        if (from == null) return;
        for (Object o : from) {
            Preconditions.checkArgument(o instanceof PotionEffect, "Object (%s) in effect list is not valid", o.getClass());
            addCustomEffect((PotionEffect) o, true);
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    void applyToItem(CompoundTag tag) {
        super.applyToItem(tag);
        if (customEffects == null) return;
        ListTag list = new ListTag();
        for (PotionEffect effect : customEffects) {
            CompoundTag out = new CompoundTag();
            out.putByte(ID.NBT, (byte) effect.getType().getId());
            out.putInt(DURATION.NBT, effect.getDuration());
            list.add(out);
        }
        tag.put(EFFECTS.NBT, list);
    }

    @Override
    boolean isEmpty() { return super.isEmpty() && isStewEmpty(); }

    boolean isStewEmpty() { return !hasCustomEffects(); }

    @Override
    boolean applicableTo(Material type) { return type == Material.SUSPICIOUS_STEW; }

    @Override
    public CraftMetaSuspiciousStew clone() {
        CraftMetaSuspiciousStew c = (CraftMetaSuspiciousStew) super.clone();
        if (customEffects != null) c.customEffects = new ArrayList<>(customEffects);
        return c;
    }

    @Override
    public boolean hasCustomEffects() { return customEffects != null; }

    @Override
    public List<PotionEffect> getCustomEffects() { return hasCustomEffects() ? ImmutableList.copyOf(customEffects) : ImmutableList.of(); }

    @Override
    public boolean addCustomEffect(PotionEffect effect, boolean overwrite) {
        Preconditions.checkArgument(effect != null, "Potion effect cannot be null");
        int index = indexOfEffect(effect.getType());
        if (index == -1) {
            if (customEffects == null) customEffects = new ArrayList<>();
            customEffects.add(effect);
            return true;
        }
        if (!overwrite) return false;
        PotionEffect old = customEffects.get(index);
        if (old.getDuration() == effect.getDuration()) return false;
        customEffects.set(index, effect);
        return true;
    }

    @Override
    public boolean removeCustomEffect(PotionEffectType type) {
        Preconditions.checkArgument(type != null, "Potion effect type cannot be null");
        if (!hasCustomEffects()) return false;
        boolean changed = customEffects.removeIf(e -> type.equals(e.getType()));
        if (customEffects.isEmpty()) customEffects = null;
        return changed;
    }

    @Override
    public boolean hasCustomEffect(PotionEffectType type) {
        Preconditions.checkArgument(type != null, "Potion effect type cannot be null");
        return indexOfEffect(type) != -1;
    }

    private int indexOfEffect(PotionEffectType type) {
        if (!hasCustomEffects()) return -1;
        for (int i = 0; i < customEffects.size(); i++) if (customEffects.get(i).getType().equals(type)) return i;
        return -1;
    }

    @Override
    public boolean clearCustomEffects() {
        boolean changed = hasCustomEffects();
        customEffects = null;
        return changed;
    }

    @Override
    int applyHash() {
        int hash = super.applyHash();
        return hasCustomEffects() ? CraftMetaSuspiciousStew.class.hashCode() ^ (73 * hash + customEffects.hashCode()) : hash;
    }

    @Override
    boolean equalsCommon(CraftMetaItem meta) {
        return super.equalsCommon(meta) && (!(meta instanceof CraftMetaSuspiciousStew that) || Objects.equals(customEffects, that.customEffects));
    }

    @Override
    boolean notUncommon(CraftMetaItem meta) { return super.notUncommon(meta) && (meta instanceof CraftMetaSuspiciousStew || isStewEmpty()); }

    @Override
    ImmutableMap.Builder<String, Object> serialize(ImmutableMap.Builder<String, Object> builder) {
        super.serialize(builder);
        if (hasCustomEffects()) builder.put(EFFECTS.BUKKIT, ImmutableList.copyOf(customEffects));
        return builder;
    }
}

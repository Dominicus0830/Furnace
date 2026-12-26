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
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.configuration.serialization.DelegateDeserialization;
import org.bukkit.craftbukkit.potion.CraftPotionUtil;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.potion.PotionData;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.potion.PotionType;
import org.domi.furnace.compat.paper.MetaKind;

/** 물약·물약 화살: 종류(Potion — 메타를 쓰면 늘 적힌다), 더한 효과(CustomPotionEffects), 색(CustomPotionColor). */
@DelegateDeserialization(CraftMetaItem.SerializableMeta.class)
class CraftMetaPotion extends CraftMetaItem implements PotionMeta {

    static final ItemMetaKey AMPLIFIER = new ItemMetaKey("Amplifier", "amplifier");
    static final ItemMetaKey AMBIENT = new ItemMetaKey("Ambient", "ambient");
    static final ItemMetaKey DURATION = new ItemMetaKey("Duration", "duration");
    static final ItemMetaKey SHOW_PARTICLES = new ItemMetaKey("ShowParticles", "has-particles");
    static final ItemMetaKey SHOW_ICON = new ItemMetaKey("ShowIcon", "has-icon");
    static final ItemMetaKey POTION_EFFECTS = new ItemMetaKey("CustomPotionEffects", "custom-effects");
    static final ItemMetaKey POTION_COLOR = new ItemMetaKey("CustomPotionColor", "custom-color");
    static final ItemMetaKey ID = new ItemMetaKey("Id", "potion-id");
    static final ItemMetaKey DEFAULT_POTION = new ItemMetaKey("Potion", "potion-type");

    private PotionData type = new PotionData(PotionType.UNCRAFTABLE, false, false);
    private List<PotionEffect> customEffects;
    private Color color;

    CraftMetaPotion(CraftMetaItem meta) {
        super(meta);
        if (!(meta instanceof CraftMetaPotion other)) return;
        type = other.type;
        color = other.color;
        if (other.hasCustomEffects()) customEffects = new ArrayList<>(other.customEffects);
    }

    @SuppressWarnings("deprecation")
    CraftMetaPotion(CompoundTag tag) {
        super(tag);
        if (tag.contains(DEFAULT_POTION.NBT)) type = CraftPotionUtil.toBukkit(tag.getString(DEFAULT_POTION.NBT));
        if (tag.contains(POTION_COLOR.NBT)) {
            try {
                color = Color.fromRGB(tag.getInt(POTION_COLOR.NBT));
            } catch (IllegalArgumentException outOfRange) {
                // 색 범위를 넘는 값은 없는 것으로 본다
            }
        }
        if (!tag.contains(POTION_EFFECTS.NBT)) return;
        ListTag list = tag.getList(POTION_EFFECTS.NBT, Tag.TAG_COMPOUND);
        customEffects = new ArrayList<>(list.size());
        for (int i = 0; i < list.size(); i++) {
            CompoundTag effect = list.getCompound(i);
            PotionEffectType effectType = PotionEffectType.getById(effect.getByte(ID.NBT));
            if (effectType == null) continue;
            boolean particles = !effect.contains(SHOW_PARTICLES.NBT, Tag.TAG_BYTE) || effect.getBoolean(SHOW_PARTICLES.NBT);
            boolean icon = effect.contains(SHOW_ICON.NBT, Tag.TAG_BYTE) ? effect.getBoolean(SHOW_ICON.NBT) : particles;
            customEffects.add(new PotionEffect(effectType, effect.getInt(DURATION.NBT), effect.getByte(AMPLIFIER.NBT), effect.getBoolean(AMBIENT.NBT), particles, icon));
        }
    }

    CraftMetaPotion(Map<String, Object> map) {
        super(map);
        type = CraftPotionUtil.toBukkit(SerializableMeta.getString(map, DEFAULT_POTION.BUKKIT, true));
        color = SerializableMeta.getObject(Color.class, map, POTION_COLOR.BUKKIT, true);
        Iterable<?> from = SerializableMeta.getObject(Iterable.class, map, POTION_EFFECTS.BUKKIT, true);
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
        tag.putString(DEFAULT_POTION.NBT, CraftPotionUtil.fromBukkit(type));
        if (hasColor()) tag.putInt(POTION_COLOR.NBT, color.asRGB());
        if (customEffects == null) return;
        ListTag list = new ListTag();
        for (PotionEffect effect : customEffects) {
            CompoundTag out = new CompoundTag();
            out.putByte(ID.NBT, (byte) effect.getType().getId());
            out.putByte(AMPLIFIER.NBT, (byte) effect.getAmplifier());
            out.putInt(DURATION.NBT, effect.getDuration());
            out.putBoolean(AMBIENT.NBT, effect.isAmbient());
            out.putBoolean(SHOW_PARTICLES.NBT, effect.hasParticles());
            out.putBoolean(SHOW_ICON.NBT, effect.hasIcon());
            list.add(out);
        }
        tag.put(POTION_EFFECTS.NBT, list);
    }

    @Override
    boolean isEmpty() { return super.isEmpty() && isPotionEmpty(); }

    boolean isPotionEmpty() { return type.getType() == PotionType.UNCRAFTABLE && !hasCustomEffects() && !hasColor(); }

    @Override
    boolean applicableTo(Material type) { return MetaKind.of(type) == MetaKind.POTION; }

    @Override
    public CraftMetaPotion clone() {
        CraftMetaPotion c = (CraftMetaPotion) super.clone();
        if (customEffects != null) c.customEffects = new ArrayList<>(customEffects);
        return c;
    }

    @Override
    public void setBasePotionData(PotionData data) {
        Preconditions.checkArgument(data != null, "PotionData cannot be null");
        type = data;
    }

    @Override
    public PotionData getBasePotionData() { return type; }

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
        if (old.getAmplifier() == effect.getAmplifier() && old.getDuration() == effect.getDuration() && old.isAmbient() == effect.isAmbient()) return false;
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
    @SuppressWarnings("deprecation")
    public boolean setMainEffect(PotionEffectType type) {
        Preconditions.checkArgument(type != null, "Potion effect type cannot be null");
        int index = indexOfEffect(type);
        if (index == -1 || index == 0) return false;
        PotionEffect first = customEffects.get(0);
        customEffects.set(0, customEffects.get(index));
        customEffects.set(index, first);
        return true;
    }

    @Override
    public boolean hasColor() { return color != null; }

    @Override
    public Color getColor() { return color; }

    @Override
    public void setColor(Color color) { this.color = color; }

    @Override
    int applyHash() {
        int original = super.applyHash();
        int hash = original;
        if (type.getType() != PotionType.UNCRAFTABLE) hash = 73 * hash + type.hashCode();
        if (hasColor()) hash = 73 * hash + color.hashCode();
        if (hasCustomEffects()) hash = 73 * hash + customEffects.hashCode();
        return original != hash ? CraftMetaPotion.class.hashCode() ^ hash : hash;
    }

    @Override
    public boolean equalsCommon(CraftMetaItem meta) {
        if (!super.equalsCommon(meta)) return false;
        return !(meta instanceof CraftMetaPotion that)
                || type.equals(that.type) && Objects.equals(customEffects, that.customEffects) && Objects.equals(color, that.color);
    }

    @Override
    boolean notUncommon(CraftMetaItem meta) { return super.notUncommon(meta) && (meta instanceof CraftMetaPotion || isPotionEmpty()); }

    @Override
    ImmutableMap.Builder<String, Object> serialize(ImmutableMap.Builder<String, Object> builder) {
        super.serialize(builder);
        if (type.getType() != PotionType.UNCRAFTABLE) builder.put(DEFAULT_POTION.BUKKIT, CraftPotionUtil.fromBukkit(type));
        if (hasColor()) builder.put(POTION_COLOR.BUKKIT, color);
        if (hasCustomEffects()) builder.put(POTION_EFFECTS.BUKKIT, ImmutableList.copyOf(customEffects));
        return builder;
    }
}

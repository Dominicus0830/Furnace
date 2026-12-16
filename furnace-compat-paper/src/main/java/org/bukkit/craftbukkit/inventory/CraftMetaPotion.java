// Bukkit PotionMeta(Paper POTION) — 값은 minecraft:potion_contents 컴포넌트({potion, custom_color, custom_effects, custom_name})에서 읽고 쓴다.
package org.bukkit.craftbukkit.inventory;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import org.bukkit.Color;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.serialization.DelegateDeserialization;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.potion.PotionData;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.potion.PotionType;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.nbt.NbtCompound;
import org.domi.furnace.api.nbt.NbtList;
import org.domi.furnace.api.nbt.Snbt;
import org.domi.furnace.compat.paper.ItemPdc;
import org.domi.furnace.compat.paper.MetaKind;

@DelegateDeserialization(SerializableMeta.class)
class CraftMetaPotion extends CraftMetaItem implements PotionMeta {

    private static final String ID = "minecraft:potion_contents";

    CraftMetaPotion(ItemStack work, EnumSet<ItemFlag> flags, ItemPdc pdc) {
        super(work, flags, pdc);
    }

    @Override
    MetaKind kind() { return MetaKind.POTION; }

    // ---- 컴포넌트 읽고 쓰기

    private NbtCompound contents() {
        String snbt = work.components().get(ID);
        return snbt == null ? new NbtCompound() : NbtCompound.parse(snbt);
    }

    /** 칸이 모두 비면 컴포넌트를 떼고(Paper 는 정하지 않은 칸을 적용하지 않는다), 아니면 쓴다. */
    private void store(NbtCompound c) {
        if (c.isEmpty()) clearComponent(ID);
        else setComponent(ID, Snbt.write(c));
    }

    private static PotionEffect effectOf(NbtCompound e) {
        PotionEffectType type = PotionEffectType.getByKey(NamespacedKey.fromString(e.getString("id")));
        if (type == null) return null;
        boolean particles = !e.contains("show_particles") || e.getBoolean("show_particles");
        boolean icon = e.contains("show_icon") ? e.getBoolean("show_icon") : particles;
        return new PotionEffect(type, e.contains("duration") ? e.getInt("duration") : 0, e.getByte("amplifier"), e.getBoolean("ambient"), particles, icon);
    }

    private static NbtCompound compoundOf(PotionEffect p) {
        NbtCompound e = new NbtCompound();
        e.putString("id", p.getType().getKey().toString());
        e.putByte("amplifier", (byte) p.getAmplifier());
        e.putInt("duration", p.getDuration());
        e.putBoolean("ambient", p.isAmbient());
        e.putBoolean("show_particles", p.hasParticles());
        e.putBoolean("show_icon", p.hasIcon());
        return e;
    }

    private List<PotionEffect> effects() {
        List<PotionEffect> out = new ArrayList<>();
        for (Object o : contents().getList("custom_effects").values()) {
            if (o instanceof NbtCompound e) {
                PotionEffect p = effectOf(e);
                if (p != null) out.add(p);
            }
        }
        return out;
    }

    private void storeEffects(List<PotionEffect> list) {
        NbtCompound c = contents();
        if (list.isEmpty()) c.remove("custom_effects");
        else {
            NbtList l = new NbtList();
            for (PotionEffect p : list) l.add(compoundOf(p));
            c.putList("custom_effects", l);
        }
        store(c);
    }

    private static int indexOf(List<PotionEffect> list, PotionEffectType type) {
        for (int i = 0; i < list.size(); i++) if (list.get(i).getType().equals(type)) return i;
        return -1;
    }

    // ---- 물약 종류

    @Override
    public void setBasePotionType(PotionType type) {
        NbtCompound c = contents();
        if (type == null) c.remove("potion");
        else c.putString("potion", type.getKey().toString());
        store(c);
    }

    @Override
    public PotionType getBasePotionType() {
        NbtCompound c = contents();
        return c.contains("potion") ? PotionType.byKey(NamespacedKey.fromString(c.getString("potion"))) : null;
    }

    @Override
    public boolean hasBasePotionType() { return contents().contains("potion"); }

    /** Paper 옛 표현: 연장은 LONG_, 강화는 STRONG_ 종류로 옮긴다. 종류가 없으면 WATER. */
    @Override
    @SuppressWarnings("deprecation")
    public void setBasePotionData(PotionData data) {
        if (data == null) { setBasePotionType(null); return; }
        PotionType t = data.getType();
        String name = t.getKey().getKey();
        PotionType resolved = data.isExtended() ? PotionType.byKey(NamespacedKey.minecraft("long_" + name))
                : data.isUpgraded() ? PotionType.byKey(NamespacedKey.minecraft("strong_" + name)) : t;
        setBasePotionType(resolved == null ? t : resolved);
    }

    @Override
    @SuppressWarnings("deprecation")
    public PotionData getBasePotionData() {
        PotionType t = getBasePotionType();
        if (t == null) return new PotionData(PotionType.WATER);
        String name = t.getKey().getKey();
        if (name.startsWith("long_")) {
            PotionType base = PotionType.byKey(NamespacedKey.minecraft(name.substring(5)));
            if (base != null) return new PotionData(base, true, false);
        } else if (name.startsWith("strong_")) {
            PotionType base = PotionType.byKey(NamespacedKey.minecraft(name.substring(7)));
            if (base != null) return new PotionData(base, false, true);
        }
        return new PotionData(t);
    }

    // ---- 사용자 효과

    @Override
    public boolean hasCustomEffects() { return contents().getList("custom_effects").size() > 0; }

    @Override
    public List<PotionEffect> getCustomEffects() { return List.copyOf(effects()); }

    @Override
    public boolean addCustomEffect(PotionEffect effect, boolean overwrite) {
        java.util.Objects.requireNonNull(effect, "PotionEffect cannot be null");
        List<PotionEffect> list = effects();
        int index = indexOf(list, effect.getType());
        if (index != -1) {
            if (!overwrite) return false;
            if (list.get(index).equals(effect)) return false;
            list.set(index, effect);
        } else {
            list.add(effect);
        }
        storeEffects(list);
        return true;
    }

    @Override
    public boolean removeCustomEffect(PotionEffectType type) {
        java.util.Objects.requireNonNull(type, "PotionEffectType cannot be null");
        List<PotionEffect> list = effects();
        boolean removed = list.removeIf(p -> p.getType().equals(type));
        if (removed) storeEffects(list);
        return removed;
    }

    @Override
    public boolean hasCustomEffect(PotionEffectType type) {
        java.util.Objects.requireNonNull(type, "PotionEffectType cannot be null");
        return indexOf(effects(), type) != -1;
    }

    @Override
    public boolean setMainEffect(PotionEffectType type) {
        java.util.Objects.requireNonNull(type, "PotionEffectType cannot be null");
        List<PotionEffect> list = effects();
        int index = indexOf(list, type);
        if (index == -1 || index == 0) return false;
        PotionEffect old = list.get(0);
        list.set(0, list.get(index));
        list.set(index, old);
        storeEffects(list);
        return true;
    }

    @Override
    public boolean clearCustomEffects() {
        boolean had = hasCustomEffects();
        storeEffects(List.of());
        return had;
    }

    // ---- 색·이름

    @Override
    public boolean hasColor() { return contents().contains("custom_color"); }

    @Override
    public Color getColor() { return hasColor() ? Color.fromRGB(contents().getInt("custom_color") & 0xFFFFFF) : null; }

    @Override
    public void setColor(Color color) {
        NbtCompound c = contents();
        if (color == null) c.remove("custom_color");
        else c.putInt("custom_color", color.asRGB());
        store(c);
    }

    @Override
    public boolean hasCustomName() { return contents().contains("custom_name"); }

    @Override
    public String getCustomName() { return hasCustomName() ? contents().getString("custom_name") : null; }

    @Override
    public void setCustomName(String customName) {
        NbtCompound c = contents();
        if (customName == null) c.remove("custom_name");
        else c.putString("custom_name", customName);
        store(c);
    }

    @Override
    public CraftMetaPotion clone() { return (CraftMetaPotion) super.clone(); }

    // ---- 직렬화(Paper 1.21.1 키 — 가정: potion-type·custom-effects·custom-color·custom-name)

    @Override
    void serializeKind(Map<String, Object> out) {
        if (hasBasePotionType()) out.put("potion-type", getBasePotionType().getKey().toString());
        if (hasCustomEffects()) out.put("custom-effects", new ArrayList<>(effects()));
        if (hasColor()) out.put("custom-color", getColor());
        if (hasCustomName()) out.put("custom-name", getCustomName());
    }

    @Override
    void deserializeKind(Map<String, Object> map) {
        Object type = map.get("potion-type");
        if (type instanceof String s) {
            PotionType t = PotionType.byKey(NamespacedKey.fromString(s));
            if (t != null) setBasePotionType(t);
        } else if (type instanceof PotionType t) {
            setBasePotionType(t);
        }
        if (map.get("custom-effects") instanceof List<?> l) {
            List<PotionEffect> list = new ArrayList<>();
            for (Object o : l) if (o instanceof PotionEffect p) list.add(p);
            if (!list.isEmpty()) storeEffects(list);
        }
        if (map.get("custom-color") instanceof Color c) setColor(c);
        if (map.get("custom-name") instanceof String n) setCustomName(n);
    }
}

// CraftMetaSuspiciousStew — minecraft:suspicious_stew_effects [{id,duration}].
package org.bukkit.craftbukkit.inventory;

import com.google.common.base.Preconditions;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.serialization.DelegateDeserialization;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.meta.SuspiciousStewMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.nbt.NbtCompound;
import org.domi.furnace.api.nbt.NbtList;
import org.domi.furnace.api.nbt.Snbt;
import org.domi.furnace.compat.paper.ItemPdc;
import org.domi.furnace.compat.paper.MetaKind;

@DelegateDeserialization(SerializableMeta.class)
public class CraftMetaSuspiciousStew extends CraftMetaItem implements SuspiciousStewMeta {

    CraftMetaSuspiciousStew(ItemStack work, EnumSet<ItemFlag> flags, ItemPdc pdc) { super(work, flags, pdc); }

    @Override
    MetaKind kind() { return MetaKind.SUSPICIOUS_STEW; }

    static final String COMPONENT = "minecraft:suspicious_stew_effects";

    /** 저장 값 한 칸(효과 종류·지속 틱). */
    private record SuspiciousEffectEntry(PotionEffectType effect, int duration) {
        static SuspiciousEffectEntry create(PotionEffectType effect, int duration) { return new SuspiciousEffectEntry(effect, duration); }
    }

    private List<SuspiciousEffectEntry> entries() {
        List<SuspiciousEffectEntry> out = new ArrayList<>();
        String raw = work.components().get(COMPONENT);
        if (raw != null && Snbt.parse(raw) instanceof NbtList l) {
            for (Object o : l.values()) {
                if (!(o instanceof NbtCompound c)) continue;
                PotionEffectType type = PotionEffectType.getByKey(NamespacedKey.fromString(c.getString("id")));
                if (type != null) out.add(SuspiciousEffectEntry.create(type, c.contains("duration") ? c.getInt("duration") : 160));
            }
        }
        return out;
    }

    private void store(List<SuspiciousEffectEntry> list) {
        NbtList l = new NbtList();
        for (SuspiciousEffectEntry e : list) l.add(new NbtCompound().putString("id", e.effect().getKey().toString()).putInt("duration", e.duration()));
        setComponent(COMPONENT, Snbt.write(l));
    }

    @Override
    public boolean hasCustomEffects() { return work.components().containsKey(COMPONENT); }

    @Override
    public List<PotionEffect> getCustomEffects() {
        return entries().stream().map(e -> e.effect().createEffect(e.duration(), 0)).toList();
    }

    @Override
    public boolean addCustomEffect(PotionEffect effect, boolean overwrite) {
        Preconditions.checkArgument(effect != null, "Potion effect cannot be null");
        return addCustomEffect(SuspiciousEffectEntry.create(effect.getType(), effect.getDuration()), overwrite);
    }

    private boolean addCustomEffect(SuspiciousEffectEntry entry, boolean overwrite) {
        Preconditions.checkArgument(entry != null, "Suspicious effect entry cannot be null");
        List<SuspiciousEffectEntry> list = entries();
        List<SuspiciousEffectEntry> same = list.stream().filter(e -> e.effect() == entry.effect()).toList();
        if (!same.isEmpty()) {
            if (!overwrite) return false;
            // Paper 그대로: 시간이 다른 것이 있으면 넘겨받은 항목과 같은 것만 지운다(옛 항목은 남고 새 항목이 더해진다)
            boolean foundSame = false;
            boolean changed = false;
            for (SuspiciousEffectEntry e : same) {
                if (e.duration() != entry.duration()) {
                    list.remove(entry);
                    changed = true;
                } else {
                    foundSame = true;
                }
            }
            if (foundSame && !changed) return false;
            if (!foundSame) list.add(entry);
            store(list);
            return true;
        }
        list.add(entry);
        store(list);
        return true;
    }

    @Override
    public boolean removeCustomEffect(PotionEffectType type) {
        Preconditions.checkArgument(type != null, "Potion effect type cannot be null");
        List<SuspiciousEffectEntry> list = entries();
        if (!list.removeIf(e -> e.effect().equals(type))) return false;
        if (list.isEmpty()) clearComponent(COMPONENT);
        else store(list);
        return true;
    }

    @Override
    public boolean hasCustomEffect(PotionEffectType type) {
        Preconditions.checkArgument(type != null, "Potion effect type cannot be null");
        return entries().stream().anyMatch(e -> e.effect().equals(type));
    }

    @Override
    public boolean clearCustomEffects() {
        boolean had = hasCustomEffects();
        clearComponent(COMPONENT);
        return had;
    }

    @Override
    public CraftMetaSuspiciousStew clone() { return (CraftMetaSuspiciousStew) super.clone(); }

    @Override
    void serializeKind(Map<String, Object> out) {
        if (!hasCustomEffects()) return;
        List<PotionEffect> list = new ArrayList<>();
        for (SuspiciousEffectEntry e : entries()) list.add(new PotionEffect(e.effect(), e.duration(), 0));
        out.put("effects", com.google.common.collect.ImmutableList.copyOf(list));
    }

    @Override
    void deserializeKind(Map<String, Object> map) {
        if (!(map.get("effects") instanceof Iterable<?> it)) return;
        for (Object o : it) {
            Preconditions.checkArgument(o instanceof PotionEffect, "Object (%s) in effect list is not valid", o == null ? null : o.getClass());
            addCustomEffect((PotionEffect) o, true);
        }
    }
}

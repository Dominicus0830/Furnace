// Bukkit FireworkMeta(폭죽 로켓, Paper FIREWORK) — 비행 시간(power)과 효과 목록은 minecraft:fireworks 컴포넌트에서 읽고 쓴다.
package org.bukkit.craftbukkit.inventory;

import com.google.common.base.Preconditions;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import org.bukkit.FireworkEffect;
import org.bukkit.configuration.serialization.DelegateDeserialization;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.meta.FireworkMeta;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.nbt.NbtCompound;
import org.domi.furnace.api.nbt.NbtList;
import org.domi.furnace.api.nbt.Snbt;
import org.domi.furnace.compat.paper.FireworkExplosions;
import org.domi.furnace.compat.paper.ItemPdc;
import org.domi.furnace.compat.paper.MetaKind;

@DelegateDeserialization(SerializableMeta.class)
public class CraftMetaFirework extends CraftMetaItem implements FireworkMeta {

    static final String FIREWORKS = "minecraft:fireworks";
    static final int MAX_EFFECTS = 256;

    CraftMetaFirework(ItemStack work, EnumSet<ItemFlag> flags, ItemPdc pdc) {
        super(work, flags, pdc);
    }

    @Override
    MetaKind kind() { return MetaKind.FIREWORK; }

    private NbtCompound component() {
        String raw = work.components().get(FIREWORKS);
        return raw != null && Snbt.parse(raw) instanceof NbtCompound c ? c : null;
    }

    private List<FireworkEffect> load() {
        List<FireworkEffect> out = new ArrayList<>();
        NbtCompound c = component();
        if (c == null) return out;
        for (Object o : c.getList("explosions").values()) if (o instanceof NbtCompound e) out.add(FireworkExplosions.read(e));
        return out;
    }

    /** 비행 시간과 효과를 다시 쓴다 — 둘 다 정하지 않았으면 컴포넌트를 쓰지 않는다(Paper isFireworkEmpty). */
    private void store(Integer power, List<FireworkEffect> effects) {
        if (power == null && effects.isEmpty()) {
            clearComponent(FIREWORKS);
            return;
        }
        NbtCompound c = new NbtCompound();
        c.putByte("flight_duration", (byte) (power == null ? 0 : power));
        NbtList list = new NbtList();
        for (FireworkEffect e : effects) list.add(FireworkExplosions.write(e));
        c.putList("explosions", list);
        setComponent(FIREWORKS, Snbt.write(c));
    }

    private Integer power() {
        NbtCompound c = component();
        return c == null ? null : c.getByte("flight_duration") & 0xFF;
    }

    @Override
    public void addEffect(FireworkEffect effect) {
        Preconditions.checkArgument(effect != null, "FireworkEffect cannot be null");
        List<FireworkEffect> l = load();
        Preconditions.checkArgument(l.size() < MAX_EFFECTS, "Cannot have more than %s firework effects", MAX_EFFECTS);
        l.add(effect);
        store(power(), l);
    }

    @Override
    public void addEffects(FireworkEffect... effects) {
        Preconditions.checkArgument(effects != null, "effects cannot be null");
        if (effects.length == 0) return;
        safelyAdd(java.util.Arrays.asList(effects));
    }

    @Override
    public void addEffects(Iterable<FireworkEffect> effects) {
        Preconditions.checkArgument(effects != null, "effects cannot be null");
        safelyAdd(effects);
    }

    private void safelyAdd(Iterable<?> iterable) {
        List<FireworkEffect> l = load();
        for (Object o : iterable) {
            Preconditions.checkArgument(o instanceof FireworkEffect, "%s in %s is not a FireworkEffect", o, iterable);
            l.add((FireworkEffect) o);
        }
        Preconditions.checkArgument(l.size() <= MAX_EFFECTS, "Cannot have more than %s firework effects", MAX_EFFECTS);
        store(power(), l);
    }

    @Override
    public List<FireworkEffect> getEffects() { return List.copyOf(load()); }

    @Override
    public int getEffectsSize() { return load().size(); }

    @Override
    public void removeEffect(int index) {
        List<FireworkEffect> l = load();
        l.remove(index);
        store(power(), l);
    }

    @Override
    public void clearEffects() { store(power(), List.of()); }

    @Override
    public boolean hasEffects() { return !load().isEmpty(); }

    @Override
    public boolean hasPower() { return power() != null; }

    @Override
    public int getPower() { Integer p = power(); return p == null ? 0 : p; }

    @Override
    public void setPower(int power) {
        Preconditions.checkArgument(power >= 0, "power cannot be less than zero: %s", power);
        Preconditions.checkArgument(power <= 0xFF, "power cannot be more than 255: %s", power);
        store(power, load());
    }

    @Override
    public CraftMetaFirework clone() { return (CraftMetaFirework) super.clone(); }

    @Override
    void serializeKind(Map<String, Object> out) {
        if (hasPower()) out.put("power", getPower());
        List<FireworkEffect> l = load();
        if (!l.isEmpty()) out.put("firework-effects", List.copyOf(l));
    }

    @Override
    void deserializeKind(Map<String, Object> map) {
        Object power = map.get("power");
        if (power != null) {
            if (!(power instanceof Integer p)) throw new IllegalArgumentException("power(" + power + ") is not a valid " + Integer.class);
            setPower(p);
        }
        Object raw = map.get("firework-effects");
        if (raw == null) return;
        if (!(raw instanceof Iterable<?> it)) throw new IllegalArgumentException("firework-effects(" + raw + ") is not a valid " + Iterable.class);
        safelyAdd(it);
    }
}

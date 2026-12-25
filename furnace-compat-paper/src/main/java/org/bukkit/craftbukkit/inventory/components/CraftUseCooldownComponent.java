// Paper CraftUseCooldownComponent — minecraft:use_cooldown 컴포넌트 값({seconds, cooldown_group?}).
package org.bukkit.craftbukkit.inventory.components;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.serialization.SerializableAs;
import org.bukkit.inventory.meta.components.UseCooldownComponent;
import org.domi.furnace.api.nbt.NbtCompound;

@SerializableAs("UseCooldown")
public final class CraftUseCooldownComponent implements UseCooldownComponent {

    private float seconds;
    private NamespacedKey group;

    public CraftUseCooldownComponent(CraftUseCooldownComponent other) {
        this.seconds = other.seconds;
        this.group = other.group;
    }

    public CraftUseCooldownComponent(Map<String, Object> map) {
        Object s = map.get("seconds");
        if (!(s instanceof Number n)) throw new IllegalArgumentException("seconds(" + s + ") is not a valid " + Float.class);
        this.seconds = n.floatValue();
        Object g = map.get("cooldown-group");
        this.group = g == null ? null : NamespacedKey.fromString((String) g);
    }

    private CraftUseCooldownComponent(float seconds, NamespacedKey group) {
        this.seconds = seconds;
        this.group = group;
    }

    /** 컴포넌트가 없을 때의 기본값(Paper: 1초, 묶음 없음). */
    public static CraftUseCooldownComponent defaults() { return new CraftUseCooldownComponent(1.0F, null); }

    /** 컴포넌트 값(SNBT 를 읽은 것)에서. */
    public static CraftUseCooldownComponent fromNbt(NbtCompound c) {
        return new CraftUseCooldownComponent(c.getFloat("seconds"), c.contains("cooldown_group") ? NamespacedKey.fromString(c.getString("cooldown_group")) : null);
    }

    public NbtCompound toNbt() {
        NbtCompound c = new NbtCompound();
        c.putFloat("seconds", seconds);
        if (group != null) c.putString("cooldown_group", group.toString());
        return c;
    }

    @Override
    public Map<String, Object> serialize() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("seconds", getCooldownSeconds());
        if (getCooldownGroup() != null) result.put("cooldown-group", getCooldownGroup().toString());
        return result;
    }

    @Override
    public float getCooldownSeconds() { return seconds; }

    @Override
    public void setCooldownSeconds(float cooldown) {
        if (!(cooldown > 0)) throw new IllegalArgumentException("cooldown must be greater than 0");
        this.seconds = cooldown;
    }

    @Override
    public NamespacedKey getCooldownGroup() { return group; }

    @Override
    public void setCooldownGroup(NamespacedKey group) { this.group = group; }

    @Override
    public int hashCode() { return Objects.hash(7, seconds, group); }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (obj == null || getClass() != obj.getClass()) return false;
        CraftUseCooldownComponent o = (CraftUseCooldownComponent) obj;
        return Float.compare(seconds, o.seconds) == 0 && Objects.equals(group, o.group);
    }

    @Override
    public String toString() { return "CraftUseCooldownComponent{seconds=" + seconds + ", cooldownGroup=" + group + "}"; }
}

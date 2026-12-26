// Paper CraftEquippableComponent — minecraft:equippable 컴포넌트 값. 컴포넌트의 NBT 모양을 그대로 들고 있다.
package org.bukkit.craftbukkit.inventory.components;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.Sound;
import org.bukkit.Tag;
import org.bukkit.configuration.serialization.SerializableAs;
import org.bukkit.entity.EntityType;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.meta.components.EquippableComponent;
import org.domi.furnace.api.nbt.NbtCompound;
import org.domi.furnace.api.nbt.NbtList;

@SerializableAs("Equippable")
public final class CraftEquippableComponent implements EquippableComponent {

    private static final String GENERIC_SOUND = "minecraft:item.armor.equip_generic";

    private final NbtCompound handle;

    public CraftEquippableComponent(CraftEquippableComponent other) { this.handle = other.handle.copy(); }

    public CraftEquippableComponent(Map<String, Object> map) {
        this.handle = new NbtCompound();
        Object slot = map.get("slot");
        if (slot == null) throw new NullPointerException("slot");
        setSlot(EquipmentSlot.valueOf((String) slot));
        Object sound = map.get("equip-sound");
        setEquipSound(sound == null ? null : Registry.SOUNDS.get(NamespacedKey.fromString((String) sound)));
        if (map.get("model") != null) handle.putString("asset_id", (String) map.get("model"));
        if (map.get("camera-overlay") != null) handle.putString("camera_overlay", (String) map.get("camera-overlay"));
        Object allowed = map.get("allowed-entities");
        if (allowed instanceof String s) handle.putString("allowed_entities", s);
        else if (allowed instanceof Collection<?> c) {
            NbtList list = new NbtList();
            for (Object o : c) list.add((String) o);
            handle.put("allowed_entities", list);
        }
        setDispensable(!(map.get("dispensable") instanceof Boolean b) || b);
        setSwappable(!(map.get("swappable") instanceof Boolean b) || b);
        setDamageOnHurt(!(map.get("damage-on-hurt") instanceof Boolean b) || b);
    }

    private CraftEquippableComponent(NbtCompound handle) { this.handle = handle; }

    /** 컴포넌트가 없을 때의 기본값(Paper: 머리 칸). */
    public static CraftEquippableComponent defaults() {
        NbtCompound c = new NbtCompound();
        c.putString("slot", "head");
        return new CraftEquippableComponent(c);
    }

    /** 컴포넌트 값(SNBT 를 읽은 것)에서. */
    public static CraftEquippableComponent fromNbt(NbtCompound c) { return new CraftEquippableComponent(c); }

    public NbtCompound toNbt() { return handle.copy(); }

    @Override
    public Map<String, Object> serialize() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("slot", getSlot().name());
        result.put("equip-sound", getEquipSound().getKey().toString());
        if (getModel() != null) result.put("model", getModel().toString());
        if (getCameraOverlay() != null) result.put("camera-overlay", getCameraOverlay().toString());
        Object allowed = handle.get("allowed_entities");
        if (allowed instanceof String s) result.put("allowed-entities", s);
        else if (allowed instanceof NbtList l) {
            List<String> ids = new ArrayList<>();
            for (Object o : l.values()) ids.add((String) o);
            result.put("allowed-entities", ids);
        }
        result.put("dispensable", isDispensable());
        result.put("swappable", isSwappable());
        result.put("damage-on-hurt", isDamageOnHurt());
        return result;
    }

    @Override
    public EquipmentSlot getSlot() {
        String slot = handle.getString("slot");
        if (slot.equals("mainhand")) return EquipmentSlot.HAND;
        if (slot.equals("offhand")) return EquipmentSlot.OFF_HAND;
        return EquipmentSlot.valueOf(slot.toUpperCase(java.util.Locale.ROOT));
    }

    @Override
    public void setSlot(EquipmentSlot slot) {
        handle.putString("slot", slot == EquipmentSlot.HAND ? "mainhand" : slot == EquipmentSlot.OFF_HAND ? "offhand" : slot.name().toLowerCase(java.util.Locale.ROOT));
    }

    @Override
    public Sound getEquipSound() {
        Object sound = handle.get("equip_sound");
        if (sound instanceof NbtCompound direct) sound = direct.getString("sound_id");
        return Registry.SOUNDS.get(NamespacedKey.fromString(sound == null ? GENERIC_SOUND : (String) sound));
    }

    @Override
    public void setEquipSound(Sound sound) { handle.putString("equip_sound", sound == null ? GENERIC_SOUND : sound.getKey().toString()); }

    @Override
    public NamespacedKey getModel() { return key("asset_id"); }

    @Override
    public void setModel(NamespacedKey model) { put("asset_id", model); }

    @Override
    public NamespacedKey getCameraOverlay() { return key("camera_overlay"); }

    @Override
    public void setCameraOverlay(NamespacedKey overlay) { put("camera_overlay", overlay); }

    private NamespacedKey key(String name) { return handle.contains(name) ? NamespacedKey.fromString(handle.getString(name)) : null; }

    private void put(String name, NamespacedKey value) {
        if (value == null) handle.remove(name);
        else handle.putString(name, value.toString());
    }

    @Override
    public Collection<EntityType> getAllowedEntities() {
        Object allowed = handle.get("allowed_entities");
        if (allowed == null) return null;
        List<EntityType> out = new ArrayList<>();
        if (allowed instanceof String s && s.startsWith("#")) {
            Tag<EntityType> tag = Bukkit.getTag(Tag.REGISTRY_ENTITY_TYPES, NamespacedKey.fromString(s.substring(1)), EntityType.class);
            if (tag != null) out.addAll(tag.getValues());
            return out;
        }
        Iterable<?> ids = allowed instanceof NbtList l ? l.values() : List.of(allowed);
        for (Object id : ids) {
            EntityType type = Registry.ENTITY_TYPE.get(NamespacedKey.fromString((String) id));
            if (type != null) out.add(type);
        }
        return out;
    }

    @Override
    public void setAllowedEntities(EntityType entity) {
        if (entity == null) handle.remove("allowed_entities");
        else setAllowedEntities(List.of(entity));
    }

    @Override
    public void setAllowedEntities(Collection<EntityType> entities) {
        if (entities == null) {
            handle.remove("allowed_entities");
            return;
        }
        NbtList list = new NbtList();
        for (EntityType type : entities) list.add(type.getKey().toString());
        handle.put("allowed_entities", list);
    }

    @Override
    public void setAllowedEntities(Tag<EntityType> tag) {
        if (tag == null) handle.remove("allowed_entities");
        else {
            com.google.common.base.Preconditions.checkArgument(tag instanceof org.bukkit.craftbukkit.tag.CraftEntityTag, "tag must be an entity tag");
            handle.putString("allowed_entities", "#" + tag.getKey());
        }
    }

    @Override
    public boolean isDispensable() { return flag("dispensable"); }

    @Override
    public void setDispensable(boolean dispensable) { handle.putBoolean("dispensable", dispensable); }

    @Override
    public boolean isSwappable() { return flag("swappable"); }

    @Override
    public void setSwappable(boolean swappable) { handle.putBoolean("swappable", swappable); }

    @Override
    public boolean isDamageOnHurt() { return flag("damage_on_hurt"); }

    @Override
    public void setDamageOnHurt(boolean damage) { handle.putBoolean("damage_on_hurt", damage); }

    private boolean flag(String name) { return !(handle.get(name) instanceof Number n) || n.intValue() != 0; }

    @Override
    public int hashCode() { return serialize().hashCode(); }

    @Override
    public boolean equals(Object obj) {
        return this == obj || obj instanceof CraftEquippableComponent o && o.serialize().equals(serialize());
    }

    @Override
    public String toString() { return "CraftEquippableComponent{" + serialize() + "}"; }
}

package org.bukkit.craftbukkit.entity;

/** ARROW 의 감싸개(Paper CraftArrow 이름·상위). */
public class CraftArrow extends org.bukkit.craftbukkit.entity.CraftAbstractArrow implements org.bukkit.entity.Arrow {

    public CraftArrow(org.domi.furnace.api.entity.Entity handle) { super(handle); }

    /** Paper {@code CraftArrow(server, entity)}. */
    public CraftArrow(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.projectile.AbstractArrow entity) { super(server, entity); }

    private static final Class<org.domi.furnace.api.entity.ProjectileState> P = org.domi.furnace.api.entity.ProjectileState.class;

    private java.util.List<org.domi.furnace.api.entity.MobEffect> customEffects() {
        return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), P, org.domi.furnace.api.entity.ProjectileState::arrowCustomEffects, java.util.List.<org.domi.furnace.api.entity.MobEffect>of(), "Arrow#getCustomEffects");
    }

    private static int indexOf(java.util.List<org.domi.furnace.api.entity.MobEffect> list, org.bukkit.potion.PotionEffectType type) {
        String key = type.getKey().toString();
        for (int i = 0; i < list.size(); i++) if (list.get(i).type().equals(key)) return i;
        return -1;
    }

    @Override
    public boolean addCustomEffect(org.bukkit.potion.PotionEffect effect, boolean override) {
        if (hasCustomEffect(effect.getType())) {
            if (!override) return false;
            removeCustomEffect(effect.getType());
        }
        java.util.List<org.domi.furnace.api.entity.MobEffect> list = new java.util.ArrayList<>(customEffects());
        list.add(CraftLivingEntity.toFurnace(effect));
        org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), P, s -> s.setArrowCustomEffects(list), "Arrow#addCustomEffect");
        return true;
    }

    @Override public void clearCustomEffects() { org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), P, s -> s.setArrowCustomEffects(java.util.List.of()), "Arrow#clearCustomEffects"); }

    @Override
    public org.bukkit.potion.PotionData getBasePotionData() {
        org.bukkit.potion.PotionType t = getBasePotionType();
        if (t == null) return new org.bukkit.potion.PotionData(org.bukkit.potion.PotionType.WATER);
        String name = t.name();
        if (name.startsWith("LONG_")) return new org.bukkit.potion.PotionData(org.bukkit.potion.PotionType.valueOf(name.substring(5)), true, false);
        if (name.startsWith("STRONG_")) return new org.bukkit.potion.PotionData(org.bukkit.potion.PotionType.valueOf(name.substring(7)), false, true);
        return new org.bukkit.potion.PotionData(t);
    }

    @Override
    public org.bukkit.potion.PotionType getBasePotionType() {
        String key = org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), P, org.domi.furnace.api.entity.ProjectileState::arrowBasePotion, null, "Arrow#getBasePotionType");
        return key == null ? null : org.bukkit.potion.PotionType.byKey(org.bukkit.NamespacedKey.fromString(key));
    }

    @Override
    public org.bukkit.Color getColor() {
        int c = org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), P, org.domi.furnace.api.entity.ProjectileState::arrowColor, -1, "Arrow#getColor");
        return c == -1 ? null : org.bukkit.Color.fromARGB(c);
    }

    @Override
    public java.util.List<org.bukkit.potion.PotionEffect> getCustomEffects() {
        java.util.List<org.bukkit.potion.PotionEffect> out = new java.util.ArrayList<>();
        for (var m : customEffects()) out.add(CraftLivingEntity.toBukkit(m));
        return java.util.List.copyOf(out);
    }

    @Override public boolean hasCustomEffect(org.bukkit.potion.PotionEffectType type) { return indexOf(customEffects(), type) != -1; }

    @Override public boolean hasCustomEffects() { return !customEffects().isEmpty(); }

    @Override
    public boolean removeCustomEffect(org.bukkit.potion.PotionEffectType type) {
        java.util.List<org.domi.furnace.api.entity.MobEffect> list = new java.util.ArrayList<>(customEffects());
        int i = indexOf(list, type);
        if (i == -1) return false;
        list.remove(i);
        org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), P, s -> s.setArrowCustomEffects(list), "Arrow#removeCustomEffect");
        return true;
    }

    @Override
    public void setBasePotionData(org.bukkit.potion.PotionData data) {
        if (data == null) throw new IllegalArgumentException("PotionData cannot be null");
        String name = data.getType().name();
        if (data.isUpgraded()) name = "STRONG_" + name;
        else if (data.isExtended()) name = "LONG_" + name;
        setBasePotionType(org.bukkit.potion.PotionType.valueOf(name));
    }

    @Override
    public void setBasePotionType(org.bukkit.potion.PotionType type) {
        String key = type == null ? null : type.getKey().toString();
        org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), P, s -> s.setArrowBasePotion(key), "Arrow#setBasePotionType");
    }

    @Override
    public void setColor(org.bukkit.Color color) {
        int argb = color == null ? -1 : color.asARGB();
        org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), P, s -> s.setArrowCustomColor(argb), "Arrow#setColor");
    }
}

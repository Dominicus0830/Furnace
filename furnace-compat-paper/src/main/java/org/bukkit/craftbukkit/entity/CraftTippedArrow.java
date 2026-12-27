package org.bukkit.craftbukkit.entity;

/** ARROW 의 감싸개(Paper CraftTippedArrow 이름·상위). */
public class CraftTippedArrow extends org.bukkit.craftbukkit.entity.CraftArrow implements org.bukkit.entity.Arrow {

    public CraftTippedArrow(org.domi.furnace.api.entity.Entity handle) { super(handle); }

    /** Paper {@code CraftTippedArrow(server, entity)}. */
    public CraftTippedArrow(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.projectile.Arrow entity) { super(server, entity); }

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
        String key = org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), P, org.domi.furnace.api.entity.ProjectileState::arrowBasePotion, null, "Arrow#getBasePotionData");
        return key == null ? new org.bukkit.potion.PotionData(org.bukkit.potion.PotionType.WATER) : org.bukkit.craftbukkit.potion.CraftPotionUtil.toBukkit(key);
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
        String key = org.bukkit.craftbukkit.potion.CraftPotionUtil.fromBukkit(data);
        org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), P, s -> s.setArrowBasePotion(key), "Arrow#setBasePotionData");
    }

    @Override
    public void setColor(org.bukkit.Color color) {
        int argb = color == null ? -1 : color.asARGB();
        org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), P, s -> s.setArrowCustomColor(argb), "Arrow#setColor");
    }
}

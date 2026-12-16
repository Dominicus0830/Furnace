package org.bukkit.craftbukkit.entity;

/** POTION 의 감싸개(Paper CraftThrownPotion 이름·상위). */
public class CraftThrownPotion extends org.bukkit.craftbukkit.entity.CraftThrowableProjectile implements org.bukkit.entity.ThrownPotion {

    public CraftThrownPotion(org.domi.furnace.api.entity.Entity handle) { super(handle); }

    private static final Class<org.domi.furnace.api.entity.ProjectileState> P = org.domi.furnace.api.entity.ProjectileState.class;

    @Override
    public java.util.Collection<org.bukkit.potion.PotionEffect> getEffects() {
        java.util.List<org.domi.furnace.api.entity.MobEffect> list = org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), P, org.domi.furnace.api.entity.ProjectileState::thrownPotionEffects, java.util.List.<org.domi.furnace.api.entity.MobEffect>of(), "ThrownPotion#getEffects");
        java.util.List<org.bukkit.potion.PotionEffect> out = new java.util.ArrayList<>();
        for (var m : list) out.add(CraftLivingEntity.toBukkit(m));
        return java.util.List.copyOf(out);
    }

    @Override
    public void setItem(org.bukkit.inventory.ItemStack item) {
        if (item == null) throw new IllegalArgumentException("ItemStack cannot be null");
        super.setItem(item);   // PotionMeta 형이 아직 없어 Paper 의 "물약이 아니면 옛 물약 메타 유지" 는 PotionMeta 와 함께 한다
    }

    @Override public void splash() { org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), P, org.domi.furnace.api.entity.ProjectileState::thrownPotionSplash, "ThrownPotion#splash"); }
}

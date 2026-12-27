package org.bukkit.craftbukkit.entity;

/** POTION 의 감싸개(Paper CraftThrownPotion 이름·상위). */
public class CraftThrownPotion extends org.bukkit.craftbukkit.entity.CraftThrowableProjectile implements org.bukkit.entity.ThrownPotion, org.bukkit.entity.SplashPotion, org.bukkit.entity.LingeringPotion {

    public CraftThrownPotion(org.domi.furnace.api.entity.Entity handle) { super(handle); }

    /** Paper {@code CraftThrownPotion(server, entity)}. */
    public CraftThrownPotion(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.projectile.ThrownPotion entity) { super(server, entity); }

    private static final Class<org.domi.furnace.api.entity.ProjectileState> P = org.domi.furnace.api.entity.ProjectileState.class;

    @Override
    public java.util.Collection<org.bukkit.potion.PotionEffect> getEffects() {
        java.util.List<org.domi.furnace.api.entity.MobEffect> list = org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), P, org.domi.furnace.api.entity.ProjectileState::thrownPotionEffects, java.util.List.<org.domi.furnace.api.entity.MobEffect>of(), "ThrownPotion#getEffects");
        java.util.List<org.bukkit.potion.PotionEffect> out = new java.util.ArrayList<>();
        for (var m : list) out.add(CraftLivingEntity.toBukkit(m));
        return java.util.List.copyOf(out);
    }

    @Override
    public org.bukkit.inventory.meta.PotionMeta getPotionMeta() {
        org.bukkit.inventory.ItemStack item = getItem();
        org.bukkit.inventory.meta.ItemMeta meta = item.getType().isAir() ? new org.bukkit.inventory.ItemStack(org.bukkit.Material.SPLASH_POTION).getItemMeta() : item.getItemMeta();
        return (org.bukkit.inventory.meta.PotionMeta) meta;
    }

    @Override
    public void setPotionMeta(org.bukkit.inventory.meta.PotionMeta meta) {
        org.bukkit.inventory.ItemStack item = getItem();
        item.setItemMeta(meta);
        super.setItem(item);
    }

    @Override
    public void setItem(org.bukkit.inventory.ItemStack item) {
        if (item == null) throw new IllegalArgumentException("ItemStack cannot be null");
        // Paper: 던진 물약 자신이 아닌 아이템(물약 아님)으로 바꾸면 옛 물약 메타를 새 아이템에 이어 붙인다.
        org.bukkit.inventory.meta.PotionMeta old = item.getType() == org.bukkit.Material.LINGERING_POTION || item.getType() == org.bukkit.Material.SPLASH_POTION ? null : getPotionMeta();
        super.setItem(item);
        if (old != null) setPotionMeta(old);
    }

    @Override public void splash() { org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), P, org.domi.furnace.api.entity.ProjectileState::thrownPotionSplash, "ThrownPotion#splash"); }
}

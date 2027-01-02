package org.bukkit.craftbukkit.entity;

/** 던진 물약의 공통 몫(Paper CraftThrownPotion). 1.21.5 부터 종류가 투척용·잔류형으로 갈린다. */
public abstract class CraftThrownPotion extends org.bukkit.craftbukkit.entity.CraftThrowableProjectile implements org.bukkit.entity.ThrownPotion {

    protected CraftThrownPotion(org.domi.furnace.api.entity.Entity handle) { super(handle); }

    /** Paper {@code CraftThrownPotion(server, entity)}. */
    protected CraftThrownPotion(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.projectile.AbstractThrownPotion entity) { super(server, entity); }

    /** 이 종류의 물약 아이템. */
    abstract org.bukkit.Material potionItem();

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
        org.bukkit.inventory.meta.ItemMeta meta = item.getType().isAir() ? new org.bukkit.inventory.ItemStack(potionItem()).getItemMeta() : item.getItemMeta();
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
        // Paper: 제 물약 아이템이 아닌 것으로 바꾸면 옛 물약 메타를 새 아이템에 이어 붙인다.
        org.bukkit.inventory.meta.PotionMeta old = item.getType() == potionItem() ? null : getPotionMeta();
        super.setItem(item);
        if (old != null) setPotionMeta(old);
    }

    @Override public void splash() { org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), P, org.domi.furnace.api.entity.ProjectileState::thrownPotionSplash, "ThrownPotion#splash"); }
}

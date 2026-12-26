package net.minecraft.world.entity.npc;

class AbstractVillager {

    // CraftBukkit: 이 상인의 Bukkit 쪽(처음 물을 때 하나 만든다)
    private org.bukkit.craftbukkit.inventory.CraftMerchant craftMerchant;

    public org.bukkit.craftbukkit.inventory.CraftMerchant getCraftMerchant() {
        return craftMerchant == null ? craftMerchant = new org.bukkit.craftbukkit.inventory.CraftMerchant(this) : craftMerchant;
    }
}

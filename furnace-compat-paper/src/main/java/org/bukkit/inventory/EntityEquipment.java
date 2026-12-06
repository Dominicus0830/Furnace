package org.bukkit.inventory;

/** Paper 1.21.1 EntityEquipment: 살아 있는 엔티티의 장비 칸과 죽을 때 떨어뜨릴 확률. */
public interface EntityEquipment {

    void setItem(EquipmentSlot slot, ItemStack item);

    void setItem(EquipmentSlot slot, ItemStack item, boolean silent);

    ItemStack getItem(EquipmentSlot slot);

    ItemStack getItemInMainHand();

    void setItemInMainHand(ItemStack item);

    void setItemInMainHand(ItemStack item, boolean silent);

    ItemStack getItemInOffHand();

    void setItemInOffHand(ItemStack item);

    void setItemInOffHand(ItemStack item, boolean silent);

    ItemStack getItemInHand();

    void setItemInHand(ItemStack item);

    ItemStack getHelmet();

    void setHelmet(ItemStack item);

    void setHelmet(ItemStack item, boolean silent);

    ItemStack getChestplate();

    void setChestplate(ItemStack item);

    void setChestplate(ItemStack item, boolean silent);

    ItemStack getLeggings();

    void setLeggings(ItemStack item);

    void setLeggings(ItemStack item, boolean silent);

    ItemStack getBoots();

    void setBoots(ItemStack item);

    void setBoots(ItemStack item, boolean silent);

    ItemStack[] getArmorContents();

    void setArmorContents(ItemStack[] items);

    void clear();

    float getItemInHandDropChance();

    void setItemInHandDropChance(float chance);

    float getItemInMainHandDropChance();

    void setItemInMainHandDropChance(float chance);

    float getItemInOffHandDropChance();

    void setItemInOffHandDropChance(float chance);

    float getHelmetDropChance();

    void setHelmetDropChance(float chance);

    float getChestplateDropChance();

    void setChestplateDropChance(float chance);

    float getLeggingsDropChance();

    void setLeggingsDropChance(float chance);

    float getBootsDropChance();

    void setBootsDropChance(float chance);

    org.bukkit.entity.Entity getHolder();

    float getDropChance(EquipmentSlot slot);

    void setDropChance(EquipmentSlot slot, float chance);
}

package org.bukkit.craftbukkit.inventory;

import org.bukkit.craftbukkit.entity.CraftLivingEntity;
import org.bukkit.entity.Entity;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.domi.furnace.api.entity.LivingEntityState;
import org.domi.furnace.compat.paper.CompatItems;
import org.domi.furnace.compat.paper.EntityStates;

/** Paper CraftEntityEquipment: 몹·갑옷 거치대 장비를 엔티티 상태 손잡이로 지금 값으로 읽고 쓴다(몹이 아니면 떨굼 확률 1, 정하면 IAE). */
public class CraftEntityEquipment implements EntityEquipment {

    private final CraftLivingEntity entity;

    public CraftEntityEquipment(CraftLivingEntity entity) { this.entity = entity; }

    /** Bukkit 칸 → 바닐라 칸 이름. */
    private static String name(EquipmentSlot slot) {
        return switch (slot) {
            case HAND -> "mainhand";
            case OFF_HAND -> "offhand";
            case FEET -> "feet";
            case LEGS -> "legs";
            case CHEST -> "chest";
            case HEAD -> "head";
            case BODY -> "body";
            case SADDLE -> "saddle";
        };
    }

    /** Paper: 장비 칸의 거울(돌려받은 스택을 고치면 장비가 바뀐다). 빈 칸은 떨어진 공기 스택. */
    private ItemStack getEquipment(String slot) {
        var now = readEquipment(slot);
        if (now.isEmpty()) return CompatItems.copyOf(now);
        return CraftItemStack.furnaceMirror(new org.domi.furnace.compat.paper.ItemSlot() {
            private org.domi.furnace.api.item.ItemStack last = now;

            /** 소유 스레드가 아니면 마지막으로 읽은 값(들고 다니는 스택을 어느 스레드에서 읽어도 되게 — Paper 는 메모리를 읽는다). */
            @Override
            public org.domi.furnace.api.item.ItemStack get() {
                try {
                    return last = readEquipment(slot);
                } catch (org.domi.furnace.api.concurrent.ThreadOwnershipException e) {
                    return last;
                }
            }

            @Override
            public void set(org.domi.furnace.api.item.ItemStack stack) {
                last = stack;
                EntityStates.write(entity.furnaceHandle(), LivingEntityState.class, s -> s.setEquipment(slot, stack, true), "writing ItemStack(EntityEquipment " + slot + ")");
            }

            @Override
            public int amount() { return get().amount(); }

            @Override
            public void setAmount(int n) { set(n <= 0 ? org.domi.furnace.api.item.ItemStack.EMPTY : get().withAmount(n)); }
        });
    }

    private org.domi.furnace.api.item.ItemStack readEquipment(String slot) {
        return EntityStates.read(entity.furnaceHandle(), LivingEntityState.class, s -> s.equipment(slot),
                org.domi.furnace.api.item.ItemStack.EMPTY, "EntityEquipment#getItem");
    }

    private void setEquipment(String slot, ItemStack item, boolean silent) {
        var stack = CompatItems.toFurnace(item);
        EntityStates.write(entity.furnaceHandle(), LivingEntityState.class, s -> s.setEquipment(slot, stack, silent), "EntityEquipment#setItem");
    }

    private float getDropChance(String slot) {
        return EntityStates.read(entity.furnaceHandle(), LivingEntityState.class, s -> s.equipmentDropChance(slot), 1.0F, "EntityEquipment#getDropChance");
    }

    private void setDropChance(String slot, float chance) {
        if (!(entity instanceof org.bukkit.entity.Mob)) throw new IllegalArgumentException("Cannot set drop chance for non-Mob entity");
        EntityStates.write(entity.furnaceHandle(), LivingEntityState.class, s -> s.setEquipmentDropChance(slot, chance), "EntityEquipment#setDropChance");
    }

    @Override public void setItem(EquipmentSlot slot, ItemStack item) { setItem(slot, item, false); }

    @Override
    public void setItem(EquipmentSlot slot, ItemStack item, boolean silent) {
        if (slot == null) throw new IllegalArgumentException("slot must not be null");
        setEquipment(name(slot), item, silent);
    }

    @Override
    public ItemStack getItem(EquipmentSlot slot) {
        if (slot == null) throw new IllegalArgumentException("slot must not be null");
        return getEquipment(name(slot));
    }

    @Override public ItemStack getItemInMainHand() { return getEquipment("mainhand"); }

    @Override public void setItemInMainHand(ItemStack item) { setItemInMainHand(item, false); }

    @Override public void setItemInMainHand(ItemStack item, boolean silent) { setEquipment("mainhand", item, silent); }

    @Override public ItemStack getItemInOffHand() { return getEquipment("offhand"); }

    @Override public void setItemInOffHand(ItemStack item) { setItemInOffHand(item, false); }

    @Override public void setItemInOffHand(ItemStack item, boolean silent) { setEquipment("offhand", item, silent); }

    @Override public ItemStack getItemInHand() { return getItemInMainHand(); }

    @Override public void setItemInHand(ItemStack stack) { setItemInMainHand(stack); }

    @Override public ItemStack getHelmet() { return getEquipment("head"); }

    @Override public void setHelmet(ItemStack helmet) { setHelmet(helmet, false); }

    @Override public void setHelmet(ItemStack helmet, boolean silent) { setEquipment("head", helmet, silent); }

    @Override public ItemStack getChestplate() { return getEquipment("chest"); }

    @Override public void setChestplate(ItemStack chestplate) { setChestplate(chestplate, false); }

    @Override public void setChestplate(ItemStack chestplate, boolean silent) { setEquipment("chest", chestplate, silent); }

    @Override public ItemStack getLeggings() { return getEquipment("legs"); }

    @Override public void setLeggings(ItemStack leggings) { setLeggings(leggings, false); }

    @Override public void setLeggings(ItemStack leggings, boolean silent) { setEquipment("legs", leggings, silent); }

    @Override public ItemStack getBoots() { return getEquipment("feet"); }

    @Override public void setBoots(ItemStack boots) { setBoots(boots, false); }

    @Override public void setBoots(ItemStack boots, boolean silent) { setEquipment("feet", boots, silent); }

    @Override
    public ItemStack[] getArmorContents() {
        return new ItemStack[] {getEquipment("feet"), getEquipment("legs"), getEquipment("chest"), getEquipment("head")};
    }

    @Override
    public void setArmorContents(ItemStack[] items) {
        setEquipment("feet", items.length >= 1 ? items[0] : null, false);
        setEquipment("legs", items.length >= 2 ? items[1] : null, false);
        setEquipment("chest", items.length >= 3 ? items[2] : null, false);
        setEquipment("head", items.length >= 4 ? items[3] : null, false);
    }

    @Override
    public void clear() {
        for (String s : new String[] {"mainhand", "offhand", "feet", "legs", "chest", "head", "body"}) setEquipment(s, null, false);
    }

    @Override public Entity getHolder() { return entity; }

    @Override public float getItemInHandDropChance() { return getItemInMainHandDropChance(); }

    @Override public void setItemInHandDropChance(float chance) { setItemInMainHandDropChance(chance); }

    @Override public float getItemInMainHandDropChance() { return getDropChance("mainhand"); }

    @Override public void setItemInMainHandDropChance(float chance) { setDropChance("mainhand", chance); }

    @Override public float getItemInOffHandDropChance() { return getDropChance("offhand"); }

    @Override public void setItemInOffHandDropChance(float chance) { setDropChance("offhand", chance); }

    @Override public float getHelmetDropChance() { return getDropChance("head"); }

    @Override public void setHelmetDropChance(float chance) { setDropChance("head", chance); }

    @Override public float getChestplateDropChance() { return getDropChance("chest"); }

    @Override public void setChestplateDropChance(float chance) { setDropChance("chest", chance); }

    @Override public float getLeggingsDropChance() { return getDropChance("legs"); }

    @Override public void setLeggingsDropChance(float chance) { setDropChance("legs", chance); }

    @Override public float getBootsDropChance() { return getDropChance("feet"); }

    @Override public void setBootsDropChance(float chance) { setDropChance("feet", chance); }

    @Override public float getDropChance(EquipmentSlot slot) { return getDropChance(name(slot)); }

    @Override public void setDropChance(EquipmentSlot slot, float chance) { setDropChance(name(slot), chance); }
}

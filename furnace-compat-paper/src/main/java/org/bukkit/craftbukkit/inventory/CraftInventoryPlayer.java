// Furnace 플레이어 인벤토리 위의 Bukkit PlayerInventory: 0~8 단축 칸, 9~35 가방, 36 신발·37 바지·38 갑옷·39 투구, 40 왼손.
package org.bukkit.craftbukkit.inventory;

import java.util.Objects;
import org.bukkit.entity.HumanEntity;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.domi.furnace.compat.paper.CompatItems;
import org.domi.furnace.compat.paper.Owned;

public class CraftInventoryPlayer extends CraftInventory implements PlayerInventory, org.bukkit.inventory.EntityEquipment {

    private static final int BOOTS = 36, LEGGINGS = 37, CHESTPLATE = 38, HELMET = 39, OFF_HAND = 40, STORAGE = 36;

    private final org.bukkit.craftbukkit.entity.CraftHumanEntity player;
    /** 월드 밖 플레이어 객체의 칸(서버 플레이어의 것이면 null — 고른 칸도 서버가 가진다). */
    private final net.minecraft.world.entity.player.Inventory outside;

    public CraftInventoryPlayer(org.bukkit.craftbukkit.entity.CraftPlayer player) {
        super(player.furnaceHandle().inventory(), InventoryType.PLAYER, () -> player);
        this.player = player;
        this.outside = null;
    }

    /** Paper {@code CraftInventoryPlayer(Inventory)}: NMS 플레이어 인벤토리를 감싼다. 접속한 플레이어의 것이면 그 플레이어의 서버 인벤토리다. */
    public CraftInventoryPlayer(net.minecraft.world.entity.player.Inventory inventory) {
        super(serverSide(inventory) ? human(inventory).furnaceInventory() : new org.domi.furnace.compat.nms.NmsContainerInventory(inventory), InventoryType.PLAYER,
                () -> human(inventory));
        this.player = human(inventory);
        this.outside = serverSide(inventory) ? null : inventory;
    }

    private static org.bukkit.craftbukkit.entity.CraftHumanEntity human(net.minecraft.world.entity.player.Inventory inventory) { return inventory.player.getBukkitEntity(); }

    /** 접속한 플레이어의 {@code getInventory()} 인가(플러그인이 new 로 만든 인벤토리·월드 밖 플레이어의 것이 아니라). */
    private static boolean serverSide(net.minecraft.world.entity.player.Inventory inventory) {
        return !inventory.player.furnaceOutsideWorld() && inventory.player.getInventory() == inventory;
    }

    /** Paper 는 칸 수 밖을 읽으면 빈 칸으로 본다(NMS {@code Inventory#getItem}). GravesX 가 41번을 읽는다. */
    @Override
    public ItemStack getItem(int index) { return index >= getSize() ? null : super.getItem(index); }

    /** Paper {@code getInventory()}: 감싼 NMS 인벤토리. */
    @Override
    public net.minecraft.world.entity.player.Inventory getInventory() { return outside != null ? outside : player.getHandle().getInventory(); }

    @Override
    public int storageSize() { return STORAGE; }

    /** Paper: 그 플레이어의 위치. */
    @Override
    public org.bukkit.Location getLocation() { return player.getLocation(); }

    /** 예약돼 아직 적용되지 않은 단축 칸 선택(없으면 -1). */
    private volatile int pendingHeld = -1;

    private int held() {
        if (outside != null) return outside.getSelectedSlot();
        int p = pendingHeld;
        return p >= 0 ? p : ((org.domi.furnace.api.entity.Player) player.furnaceHandle()).heldSlot();
    }

    @Override
    public ItemStack[] getArmorContents() {
        return new ItemStack[] {getItem(BOOTS), getItem(LEGGINGS), getItem(CHESTPLATE), getItem(HELMET)};
    }

    @Override
    public void setArmorContents(ItemStack[] items) {
        if (items == null) items = new ItemStack[4];   // Paper: null 이면 그 칸들을 비운다(setExtraContents·setStorageContents 도)
        if (items.length > 4) throw new IllegalArgumentException("Invalid inventory size (" + items.length + "); expected 4 or less");
        for (int i = 0; i < 4; i++) setItem(BOOTS + i, i < items.length ? items[i] : null);
    }

    @Override
    public void setStorageContents(ItemStack[] items) { super.setStorageContents(items == null ? new ItemStack[36] : items); }

    @Override
    public ItemStack[] getExtraContents() { return new ItemStack[] {getItem(OFF_HAND)}; }

    @Override
    public void setExtraContents(ItemStack[] items) {
        if (items == null) items = new ItemStack[1];
        if (items.length > 1) throw new IllegalArgumentException("Invalid inventory size (" + items.length + "); expected 1 or less");
        setItem(OFF_HAND, items.length == 0 ? null : items[0]);
    }

    @Override
    public ItemStack getHelmet() { return getItem(HELMET); }

    @Override
    public void setHelmet(ItemStack helmet) { setItem(HELMET, helmet); }

    @Override
    public ItemStack getChestplate() { return getItem(CHESTPLATE); }

    @Override
    public void setChestplate(ItemStack chestplate) { setItem(CHESTPLATE, chestplate); }

    @Override
    public ItemStack getLeggings() { return getItem(LEGGINGS); }

    @Override
    public void setLeggings(ItemStack leggings) { setItem(LEGGINGS, leggings); }

    @Override
    public ItemStack getBoots() { return getItem(BOOTS); }

    @Override
    public void setBoots(ItemStack boots) { setItem(BOOTS, boots); }

    /** 손 아이템은 비어 있어도 null 이 아니라 공기 스택이다(Bukkit 과 같다). */
    @Override
    public ItemStack getItemInMainHand() { return hand(held()); }

    /** 손 칸: 차 있으면 칸 거울, 비었으면 칸에 묶이지 않은 평범한 공기 스택(CraftBukkit 의 빈 손과 같다 — setType 해도 칸이 바뀌지 않고 setItemInMainHand 로 넣어야 한다). */
    private ItemStack hand(int slot) {
        var now = readSlot(slot);
        return now.isEmpty() ? CompatItems.copyOf(org.domi.furnace.api.item.ItemStack.EMPTY) : CraftItemStack.furnaceMirror(mirror(slot), now);
    }

    @Override
    public void setItemInMainHand(ItemStack item) { setItem(held(), item); }

    @Override
    public ItemStack getItemInOffHand() { return hand(OFF_HAND); }

    @Override
    public void setItemInOffHand(ItemStack item) { setItem(OFF_HAND, item); }

    @Override
    public ItemStack getItemInHand() { return getItemInMainHand(); }

    @Override
    public void setItemInHand(ItemStack stack) { setItemInMainHand(stack); }

    private int slotOf(EquipmentSlot slot) {
        return switch (Objects.requireNonNull(slot, "slot")) {
            case HAND -> held();
            case OFF_HAND -> OFF_HAND;
            case FEET -> BOOTS;
            case LEGS -> LEGGINGS;
            case CHEST -> CHESTPLATE;
            case HEAD -> HELMET;
            case BODY -> throw new IllegalArgumentException("BODY is not valid for players!");
            case SADDLE -> throw new IllegalArgumentException("SADDLE is not valid for players!");
        };
    }

    @Override
    public ItemStack getItem(EquipmentSlot slot) {
        int i = slotOf(slot);
        return slot == EquipmentSlot.HAND || slot == EquipmentSlot.OFF_HAND ? hand(i) : getItem(i);
    }

    @Override
    public void setItem(EquipmentSlot slot, ItemStack item) { setItem(slotOf(slot), item); }

    @Override
    public int getHeldItemSlot() { return held(); }

    @Override
    public void setHeldItemSlot(int slot) {
        if (slot < 0 || slot > 8) throw new IllegalArgumentException("Slot is not between 0 and 8 inclusive");
        if (outside != null) {
            outside.setSelectedSlot(slot);
            return;
        }
        var f = ((org.domi.furnace.api.entity.Player) player.furnaceHandle()).setHeldSlot(slot);
        if (!f.isDone()) {
            pendingHeld = slot;
            f.whenComplete((v, e) -> {
                if (pendingHeld == slot) pendingHeld = -1;
            });
        }
        Owned.write(f, "PlayerInventory#setHeldItemSlot");
    }

    @Override
    public HumanEntity getHolder() { return player; }

    // ---- Paper EntityEquipment(플레이어: silent 는 무시, 떨굼 확률은 1 이고 정할 수 없다)

    @Override public void setItem(EquipmentSlot slot, ItemStack item, boolean silent) { setItem(slot, item); }

    @Override public void setItemInMainHand(ItemStack item, boolean silent) { setItemInMainHand(item); }

    @Override public void setItemInOffHand(ItemStack item, boolean silent) { setItemInOffHand(item); }

    @Override public void setHelmet(ItemStack helmet, boolean silent) { setHelmet(helmet); }

    @Override public void setChestplate(ItemStack chestplate, boolean silent) { setChestplate(chestplate); }

    @Override public void setLeggings(ItemStack leggings, boolean silent) { setLeggings(leggings); }

    @Override public void setBoots(ItemStack boots, boolean silent) { setBoots(boots); }

    @Override public float getItemInHandDropChance() { return getItemInMainHandDropChance(); }

    @Override public void setItemInHandDropChance(float chance) { setItemInMainHandDropChance(chance); }

    @Override public float getItemInMainHandDropChance() { return 1.0F; }

    @Override public void setItemInMainHandDropChance(float chance) { throw new UnsupportedOperationException("Cannot set drop chance for PlayerInventory"); }

    @Override public float getItemInOffHandDropChance() { return 1.0F; }

    @Override public void setItemInOffHandDropChance(float chance) { throw new UnsupportedOperationException("Cannot set drop chance for PlayerInventory"); }

    @Override public float getHelmetDropChance() { return 1.0F; }

    @Override public void setHelmetDropChance(float chance) { throw new UnsupportedOperationException("Cannot set drop chance for PlayerInventory"); }

    @Override public float getChestplateDropChance() { return 1.0F; }

    @Override public void setChestplateDropChance(float chance) { throw new UnsupportedOperationException("Cannot set drop chance for PlayerInventory"); }

    @Override public float getLeggingsDropChance() { return 1.0F; }

    @Override public void setLeggingsDropChance(float chance) { throw new UnsupportedOperationException("Cannot set drop chance for PlayerInventory"); }

    @Override public float getBootsDropChance() { return 1.0F; }

    @Override public void setBootsDropChance(float chance) { throw new UnsupportedOperationException("Cannot set drop chance for PlayerInventory"); }

    @Override public float getDropChance(EquipmentSlot slot) { return 1.0F; }

    @Override public void setDropChance(EquipmentSlot slot, float chance) { throw new UnsupportedOperationException("Cannot set drop chance for PlayerInventory"); }
}

package org.bukkit.craftbukkit.inventory.view;

import org.bukkit.craftbukkit.inventory.CraftInventoryView;
import org.bukkit.entity.HumanEntity;
import org.domi.furnace.compat.nms.NmsMenuCalls;
import org.bukkit.craftbukkit.potion.CraftPotionEffectType;
import org.bukkit.potion.PotionEffectType;

/** BeaconMenu 의 창(Paper 와 같은 이름): 값은 창의 Paper 몸통이 읽고 쓴다. 플러그인이 만든 창의 {@code getBukkitView()} 가 만든다. */
public class CraftBeaconView extends CraftInventoryView implements org.bukkit.inventory.view.BeaconView {

    public CraftBeaconView(HumanEntity player, org.bukkit.inventory.BeaconInventory viewing, net.minecraft.world.inventory.BeaconMenu container) {
        super(player, viewing, container);
    }

    /** 서버가 연 창(그리고 창 이벤트)의 보기: 값은 그 플레이어의 열린 창에 묻는다. */
    public CraftBeaconView(org.bukkit.craftbukkit.entity.CraftPlayer player, org.bukkit.inventory.BeaconInventory top, String title, org.domi.furnace.api.item.ItemStack cursor) {
        super(player, top, org.bukkit.event.inventory.InventoryType.BEACON, title, cursor);
    }

    @Override
    public org.bukkit.inventory.BeaconInventory getTopInventory() { return (org.bukkit.inventory.BeaconInventory) super.getTopInventory(); }

    @Override
    public int getTier() { return NmsMenuCalls.data(getHandle(), 0, "getLevels"); }

    @Override
    public PotionEffectType getPrimaryEffect() { return effect(1, "getPrimaryEffect"); }

    @Override
    public PotionEffectType getSecondaryEffect() { return effect(2, "getSecondaryEffect"); }

    @SuppressWarnings("unchecked")
    private PotionEffectType effect(int slot, String getter) {
        Object holder = getHandle().furnaceServerView() ? NmsMenuCalls.call(getHandle(), getter)
                : NmsMenuCalls.callStatic(getHandle(), "decodeEffect", int.class, getHandle().furnaceDataSlots().get(slot).get());
        return holder == null ? null : CraftPotionEffectType.minecraftHolderToBukkit((net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect>) holder);
    }

    @Override
    public void setPrimaryEffect(PotionEffectType effect) { setEffect(1, effect); }

    @Override
    public void setSecondaryEffect(PotionEffectType effect) { setEffect(2, effect); }

    private void setEffect(int slot, PotionEffectType effect) {
        Object id = NmsMenuCalls.callStatic(getHandle(), "encodeEffect", net.minecraft.core.Holder.class, CraftPotionEffectType.bukkitToMinecraftHolder(effect));
        NmsMenuCalls.setData(getHandle(), slot, (int) id);
    }
}

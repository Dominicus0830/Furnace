package org.domi.furnace.compat.paper;

import net.kyori.adventure.text.Component;
import org.bukkit.craftbukkit.inventory.CraftInventoryCustom;
import org.bukkit.craftbukkit.inventory.CraftInventoryView;
import org.bukkit.entity.HumanEntity;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryView;

/** CraftBukkit {@code CraftContainer(Inventory, Player, int)} 가 스스로 만드는 보기: 위는 그 인벤토리, 아래는 그 플레이어의 인벤토리. */
public final class CraftContainerView extends InventoryView {

    private final Inventory top;
    private final net.minecraft.world.entity.player.Player player;
    private final String originalTitle;
    private String title;

    public CraftContainerView(Inventory top, net.minecraft.world.entity.player.Player player) {
        this.top = top;
        this.player = player;
        this.originalTitle = top instanceof CraftInventoryCustom c ? c.titleText() : top.getType().getDefaultTitle();
        this.title = originalTitle;
    }

    @Override
    public Inventory getTopInventory() { return top; }

    @Override
    public Inventory getBottomInventory() { return getPlayer().getInventory(); }

    @Override
    public HumanEntity getPlayer() { return player.getBukkitEntity(); }

    @Override
    public InventoryType getType() { return top.getType(); }

    @Override
    public Component title() {
        return top instanceof CraftInventoryCustom
                ? net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacySection().deserialize(originalTitle)
                : top.getType().defaultTitle();
    }

    @Override
    public String getTitle() { return title; }

    @Override
    public String getOriginalTitle() { return originalTitle; }

    @Override
    public void setTitle(String title) {
        CraftInventoryView.sendInventoryTitleChange(this, title);
        this.title = title;
    }
}

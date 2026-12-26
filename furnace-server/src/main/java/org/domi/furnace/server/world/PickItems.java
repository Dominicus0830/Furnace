// 가운데 클릭(바닐라 ServerGamePacketListenerImpl.handlePickItemFromBlock·handlePickItemFromEntity·tryPickItem). 1.21.4 부터 고른 것을 서버가 정한다.
// 플레이어의 인벤토리 줄(소유 region 스레드)에서 부른다.
package org.domi.furnace.server.world;

import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.BlockItems;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.data.FeatureFlags;
import org.domi.furnace.server.entity.Entity;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.entity.PlayerInventory;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.net.protocol.play.SetHeldSlot;

@VanillaPort("net.minecraft.server.network.ServerGamePacketListenerImpl")
public final class PickItems {

    private PickItems() {}

    public static void fromBlock(Region region, Player p, int x, int y, int z, boolean includeData) {
        RegionLevel level = region.level();
        Pos pos = new Pos(x, y, z);
        if (level == null || !p.canInteractWithBlock(x, y, z, 1.0) || !level.hasChunkAt(pos)) return;
        ItemStack stack = cloneOf(level.getBlockState(pos));
        if (!stack.isEmpty()) tryPick(region, p, stack);
    }

    public static void fromEntity(Region region, Player p, int entityId) {
        Entity e = region.level() == null ? null : region.level().entities().get(entityId);
        if (e == null || e.isRemoved() || !p.canInteractWithEntity(e.boundingBox(), 3.0)) return;
        ItemStack stack = item(e.type().name() + "_spawn_egg");   // Mob.getPickResult
        if (!stack.isEmpty()) tryPick(region, p, stack);
    }

    /** BlockBehaviour.getCloneItemStack: 블록의 아이템 하나. */
    private static ItemStack cloneOf(int state) { return item(BlockItems.asItem(org.domi.furnace.server.block.B.block(state))); }

    private static ItemStack item(String name) {
        Integer id = name.equals("minecraft:air") || !ItemContext.installed() ? null : ItemContext.id("minecraft:item", name);
        return id == null ? ItemStack.EMPTY : new ItemStack(id, 1);
    }

    private static void tryPick(Region region, Player p, ItemStack stack) {
        if (!FeatureFlags.stackEnabled(stack)) return;
        PlayerInventory inv = p.inventory();
        int found = inv.findSlotMatchingItem(stack);
        // Paper PlayerPickItemEvent: 올 핫바 칸(이미 핫바에 있으면 그 칸)과 지금 있는 칸(-1 = 없음)
        int[] picked = region.level().gameEvents().playerPickItem(p, found >= 0 && found < 9 ? found : inv.suitableHotbarSlot(), found);
        if (picked == null) return;
        int target = picked[0], source = picked[1];
        if (source != -1) {
            if (source >= 0 && source < 9 && target >= 0 && target < 9) inv.setSelected(target);
            else inv.pickSlot(source, target);
        } else if (p.hasInfiniteMaterials()) {
            inv.addAndPickItem(stack, target);
        }
        p.send(new SetHeldSlot(inv.selected()));
        try (var held = p.menuLock().hold()) { p.inventoryMenu().broadcastChanges(); }
    }
}

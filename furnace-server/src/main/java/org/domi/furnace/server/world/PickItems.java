// 가운데 클릭(바닐라 ServerGamePacketListenerImpl.handlePickItemFromBlock·handlePickItemFromEntity·tryPickItem). 1.21.4 부터 고른 것을 서버가 정한다.
// 플레이어의 인벤토리 줄(소유 region 스레드)에서 부른다.
package org.domi.furnace.server.world;

import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.BlockBehaviors;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.entity.BlockEntity;
import org.domi.furnace.server.data.FeatureFlags;
import org.domi.furnace.server.entity.Entity;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.entity.PlayerInventory;
import org.domi.furnace.server.item.ComponentPatch;
import org.domi.furnace.server.item.ItemTools;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.protocol.play.SetHeldSlot;

@VanillaPort("net.minecraft.server.network.ServerGamePacketListenerImpl")
public final class PickItems {

    private PickItems() {}

    public static void fromBlock(Region region, Player p, int x, int y, int z, boolean includeData) {
        RegionLevel level = region.level();
        Pos pos = new Pos(x, y, z);
        if (level == null || !p.canInteractWithBlock(x, y, z, 1.0) || !level.hasChunkAt(pos)) return;
        int state = level.getBlockState(pos);
        boolean data = includeData && p.hasInfiniteMaterials();
        ItemStack stack = BlockBehaviors.of(state).cloneItem(state, level, pos, data);
        if (stack.isEmpty()) return;
        // Paper 는 여기서 minecraft.nbt.copy 권한을 더 본다. 기본값이 모두에게 허락이라 늘 싣는다.
        if (data) stack = withBlockData(level, pos, stack);
        tryPick(region, p, stack, pos, null, data);
    }

    /** addBlockDataToItem: 블록 엔티티의 저장 내용(컴포넌트로 실리는 것은 빼고)과 컴포넌트. */
    private static ItemStack withBlockData(RegionLevel level, Pos pos, ItemStack stack) {
        if (!(level.getBlockEntity(pos) instanceof BlockEntity be)) return stack;
        NbtCompound tag = be.saveCustomOnly();
        be.removeComponentsFromTag(tag);
        // BlockItem.setBlockEntityData: 남은 것이 없으면 싣지 않는다
        tag.tags().remove("id");
        if (!tag.tags().isEmpty()) tag.putString("id", be.type());
        ItemStack out = ItemTools.with(stack, "minecraft:block_entity_data", tag.tags().isEmpty() ? null : tag);
        return ItemTools.applyComponents(out, ComponentPatch.ofNormalized(be.collectComponents()));
    }

    public static void fromEntity(Region region, Player p, int entityId, boolean includeData) {
        Entity e = region.level() == null ? null : region.level().entities().get(entityId);
        if (e == null || e.isRemoved() || !p.canInteractWithEntity(e.boundingBox(), 3.0)) return;
        ItemStack stack = e.pickResult();
        if (!stack.isEmpty()) tryPick(region, p, stack, null, e, includeData && p.hasInfiniteMaterials());
    }

    private static void tryPick(Region region, Player p, ItemStack stack, Pos block, Entity entity, boolean includeData) {
        if (!FeatureFlags.stackEnabled(stack)) return;
        PlayerInventory inv = p.inventory();
        int found = inv.findSlotMatchingItem(stack);
        // Paper PlayerPickItemEvent: 올 핫바 칸(이미 핫바에 있으면 그 칸)과 지금 있는 칸(-1 = 없음)
        int[] picked = region.level().gameEvents().playerPickItem(p, found >= 0 && found < 9 ? found : inv.suitableHotbarSlot(), found,
                block, entity, includeData);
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

// 바닐라 ShelfBlockEntity: 3칸. 바뀔 때마다 게임 이벤트를 내고 클라이언트에 블록 엔티티 데이터를 다시 보낸다(선반 위 아이템 그리기).
package org.domi.furnace.server.block.entity;

import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockLevel;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.item.ItemStackCodecs;
import org.domi.furnace.server.net.io.nbt.NbtCompound;

@VanillaPort("net.minecraft.world.level.block.entity.ShelfBlockEntity")
public class ShelfBlockEntity extends ContainerBlockEntity {

    public static final int SLOTS = 3;

    private boolean alignItemsToBottom;

    public ShelfBlockEntity(Pos pos, int state) { super("minecraft:shelf", pos, state, SLOTS); }

    @Override public boolean isValid(int state) { return B.isTag(state, "minecraft:wooden_shelves"); }

    @Override public String defaultTitleKey() { return "block.minecraft.shelf"; }

    @Override
    protected void applyImplicitComponents(ComponentInput in) { copyContainerInto(in.get("minecraft:container"), items); }

    @Override
    protected void collectImplicitComponents(java.util.Map<String, Object> out) { out.put("minecraft:container", containerOf(items)); }

    /** swapItemNoUpdate: 칸의 것을 꺼내고 넣는다(최대 묶음으로 자른다). */
    public ItemStack swapItemNoUpdate(int slot, ItemStack stack) {
        ItemStack old = items[slot] == null ? ItemStack.EMPTY : items[slot];
        int max = Math.min(99, ItemStackCodecs.maxStackSize(stack));
        items[slot] = stack.isEmpty() ? ItemStack.EMPTY : stack.count() > max ? stack.withCount(max) : stack;
        return old;
    }

    /** setChanged(Holder<GameEvent>): 저장·비교기, 게임 이벤트, 블록 갱신 방송. */
    public void setChanged(BlockLevel level, String gameEvent) {
        super.setChanged(level);
        level.gameEvent(gameEvent, pos, null, level.getBlockState(pos));
        level.sendBlockUpdated(pos);
    }

    @Override
    public void setChanged(BlockLevel level) { setChanged(level, "minecraft:block_activate"); }

    @Override
    public void load(NbtCompound tag) {
        NbtCompound t = tag.copy();
        t.tags().remove("CustomName");
        t.tags().remove("lock");
        t.tags().remove("LootTable");
        super.load(t);
        alignItemsToBottom = tag.getBoolean("align_items_to_bottom");
    }

    @Override
    protected void saveAdditional(NbtCompound tag) {
        String ln = lootTable, cn = customName;
        var lk = lock;
        lootTable = null;
        customName = null;
        lock = null;
        super.saveAdditional(tag);
        lootTable = ln;
        customName = cn;
        lock = lk;
        tag.putBoolean("align_items_to_bottom", alignItemsToBottom);
    }

    @Override public boolean hasUpdatePacket() { return true; }

    @Override
    public NbtCompound updateTag() {
        NbtCompound t = new NbtCompound();
        saveAdditional(t);
        return t;
    }

    @Override
    public void removeComponentsFromTag(NbtCompound tag) {
        tag.tags().remove("Items");
    }
}

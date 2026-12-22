// 아이템 칸을 가진 사용자 블록의 블록 엔티티. 깔때기·비교기·창·/data·World.inventoryAt 은 바닐라 용기와 같은 길로 다루고,
// 칸마다 넣고 빼도 되는지와 틱만 플러그인 동작(CustomBlockLogic)에 묻는다.
package org.domi.furnace.server.block.entity;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.domi.furnace.server.block.BlockLevel;
import org.domi.furnace.server.block.CustomBlockLogic;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtIo;
import org.domi.furnace.server.net.io.nbt.NbtList;

public final class CustomContainerBlockEntity extends ContainerBlockEntity implements CustomBlockEntity {

    /** 창 모양 가운데 가장 큰 칸 수(6줄 상자). */
    private static final int MAX_SIZE = 54;

    private final CustomBlockLogic logic;
    /** 지금 칸 수보다 뒤에 저장돼 있던 줄 — 플러그인이 새 판에서 칸을 줄여도 아이템을 잃지 않게 그대로 다시 쓴다. */
    private List<NbtCompound> beyond = List.of();
    private boolean notifying;

    public CustomContainerBlockEntity(Pos pos, int state, int size, CustomBlockLogic logic) {
        super(TYPE, pos, state, size);
        this.logic = logic;
    }

    /** 저장 NBT 의 모든 아이템(칸 수를 모를 때 — 등록이 없는 칸이 빠지며 쏟을 것). */
    public static ItemStack[] storedItems(Pos pos, int state, NbtCompound stored) {
        var all = new CustomContainerBlockEntity(pos, state, MAX_SIZE, null);
        all.load(stored);
        return all.items;
    }

    @Override public CustomBlockLogic logic() { return logic; }

    @Override public boolean isValid(int state) { return state == blockState; }

    @Override public boolean ticking() { return logic.ticking(); }

    @Override public void tick(BlockLevel level) { logic.blockTick(level, pos); }

    @Override public String defaultTitleKey() { return "container.chest"; }

    @Override
    public org.domi.furnace.api.text.Text displayName() { return customName != null ? super.displayName() : logic.title(); }

    @Override protected boolean alwaysWriteItems() { return false; }

    @Override
    public void load(NbtCompound tag) {
        super.load(tag);
        beyond = List.of();
        if (!(tag.tags().get("Items") instanceof NbtList list)) return;
        for (Object o : list.items()) {
            if (!(o instanceof NbtCompound e) || (e.getByte("Slot") & 0xFF) < items.length) continue;
            if (beyond.isEmpty()) beyond = new ArrayList<>();
            beyond.add(e.copy());
        }
    }

    @Override
    protected void saveAdditional(NbtCompound tag) {
        super.saveAdditional(tag);
        if (beyond.isEmpty()) return;
        NbtList list = tag.tags().get("Items") instanceof NbtList l ? l : new NbtList(NbtIo.TAG_COMPOUND);
        for (NbtCompound e : beyond) list.add(e.copy());
        tag.putList("Items", list);
    }

    /** 칸 수 밖에 보관하던 아이템까지 모두 꺼낸다(블록이 빠질 때 쏟을 것) — 이 용기는 빈다. */
    public ItemStack[] takeAll() {
        ItemStack[] out = items.clone();
        Arrays.fill(items, ItemStack.EMPTY);
        if (beyond.isEmpty()) return out;
        NbtList list = new NbtList(NbtIo.TAG_COMPOUND);
        for (NbtCompound e : beyond) list.add(e);
        beyond = List.of();
        NbtCompound tag = new NbtCompound();
        tag.putList("Items", list);
        ItemStack[] rest = storedItems(pos, blockState, tag);
        ItemStack[] all = Arrays.copyOf(out, out.length + rest.length);
        System.arraycopy(rest, 0, all, out.length, rest.length);
        return all;
    }

    /** 바뀜 알림: 저장 표시·비교기(바닐라) 다음 플러그인 걸개. 걸개 안에서 바꾼 것으로는 다시 부르지 않는다. */
    @Override
    public void setChanged(BlockLevel level) {
        super.setChanged(level);
        if (notifying || isRemoved()) return;
        notifying = true;
        try {
            logic.inventoryChanged(level, pos);
        } finally {
            notifying = false;
        }
    }
}

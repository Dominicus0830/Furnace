package org.domi.furnace.compat.nms;

import java.util.AbstractList;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiPredicate;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.domi.furnace.api.nbt.NbtCompound;
import org.domi.furnace.compat.paper.ItemNbtCodec;

/**
 * 필드 리다이렉트 대상(block-entity.spec, 2026-12-22): 블록 엔티티가 직접 든 아이템 — 솔질 블록 {@code item}, 장식 단지 {@code item}, 주크박스 {@code item}, 모닥불
 * {@code items}, 그리고 용기 {@code items} 의 통째 대입. 메서드(setItem 등)와 달리 필드는 값만 다룬다: 전리품 표를 풀지 않고 재생·상태·저장 표시도 바꾸지 않는다.
 * 읽은 스택은 칸에 묶여 있어 고치면 서버 값이 바뀌고(그새 칸이 다른 값이 됐으면 떨어진다), 넣은 스택도 바닐라처럼 그 객체가 묶인다.
 */
public final class NmsBlockEntityItems {

    private NmsBlockEntityItems() {}

    private static final String ITEMS = "ContainerBlockEntity#items";

    /** 아이템 한 칸이 있는 자리. */
    private interface Cell {
        org.domi.furnace.api.item.ItemStack get();

        void set(org.domi.furnace.api.item.ItemStack v);

        /** 아직 expect 면 next 로. */
        boolean swap(org.domi.furnace.api.item.ItemStack expect, org.domi.furnace.api.item.ItemStack next);
    }

    private static ItemStack read(Cell c) { return ItemStack.liveContainerSlot(writer(c), c.get()); }

    private static void write(Cell c, ItemStack v) {
        c.set(v.furnaceValue());
        v.furnaceBindLive(writer(c));
    }

    private static BiPredicate<org.domi.furnace.api.item.ItemStack, org.domi.furnace.api.item.ItemStack> writer(Cell c) { return c::swap; }

    // ------------------------------------------------------------------ 한 필드짜리

    /** 서버 필드 key 하나(월드 밖은 저장 꼴 tag 하나, tag 가 없으면 {@link NmsDetachedFields} 의 칸). */
    private record Field(BlockEntity be, String key, String tag) implements Cell {
        @Override
        public org.domi.furnace.api.item.ItemStack get() {
            if (tag == null) return (org.domi.furnace.api.item.ItemStack) NmsBlockEntityFields.named(be, key);
            return (org.domi.furnace.api.item.ItemStack) NmsBlockEntityState.read(be, key, n -> ItemNbtCodec.readOne(n, tag));
        }

        @Override
        public void set(org.domi.furnace.api.item.ItemStack v) {
            if (tag == null) NmsBlockEntityFields.setNamed(be, key, v);
            else NmsBlockEntityState.write(be, key, v, n -> ItemNbtCodec.writeOne(n, tag, v));
        }

        @Override
        public boolean swap(org.domi.furnace.api.item.ItemStack expect, org.domi.furnace.api.item.ItemStack next) {
            if (!NmsBlockEntityState.inWorld(be)) {
                if (!get().equals(expect)) return false;
                set(next);
                return true;
            }
            boolean[] done = new boolean[1];
            NmsBlockEntityFields.setNamed(be, key, new Object[] {expect, next, done});
            return done[0];
        }
    }

    private static Cell brushableCell(BlockEntity be) { return new Field(be, "BrushableBlockEntity#item", "item"); }

    public static ItemStack brushable(BlockEntity be) { return read(brushableCell(be)); }

    public static void brushable(BlockEntity be, ItemStack v) { write(brushableCell(be), v); }

    private static Cell jukeboxCell(BlockEntity be) { return new Field(be, "JukeboxBlockEntity#item", "RecordItem"); }

    /** 주크박스의 {@code items}: 음반 한 칸짜리 목록(칸의 보기 — 객체마다 한 번 만든다). */
    @SuppressWarnings("unchecked")
    public static net.minecraft.core.NonNullList<ItemStack> jukebox(BlockEntity be) {
        return (net.minecraft.core.NonNullList<ItemStack>) be.furnaceOwn("view:jukebox", () -> new One(jukeboxCell(be)));
    }

    private static final class One extends net.minecraft.core.NonNullList<ItemStack> {
        One(Cell cell) {
            super(new java.util.AbstractList<>() {
                @Override public ItemStack get(int index) { return read(cell(index)); }

                @Override
                public ItemStack set(int index, ItemStack v) {
                    ItemStack old = get(index);
                    write(cell(index), v);
                    return old;
                }

                @Override public int size() { return 1; }

                private Cell cell(int index) {
                    java.util.Objects.checkIndex(index, 1);
                    return cell;
                }
            }, ItemStack.EMPTY);
        }
    }

    private static Cell lecternCell(BlockEntity be) { return new Field(be, "LecternBlockEntity#book", "Book"); }

    /** 독서대의 책(값만 — 쪽·블록 상태는 Paper setBook·onBookItemRemove 몸통이 바꾼다). */
    public static ItemStack lectern(BlockEntity be) { return read(lecternCell(be)); }

    public static void lectern(BlockEntity be, ItemStack v) { write(lecternCell(be), v); }

    private static Cell displayCell(BlockEntity be) { return new Field(be, "VaultSharedData#displayItem", null); }

    /** 금고가 보여 주는 아이템. */
    static ItemStack displayItem(BlockEntity be) { return read(displayCell(be)); }

    static void displayItem(BlockEntity be, ItemStack v) { write(displayCell(be), v); }

    // ------------------------------------------------------------------ 칸 목록의 한 칸(전리품 표를 풀지 않는 날것)

    /** 서버 칸 목록의 slot 번(월드 밖은 저장 꼴 Items — 장식 단지는 item 하나). */
    private record Slot(BlockEntity be, int slot, int size) implements Cell {
        private boolean pot() { return be instanceof net.minecraft.world.level.block.entity.DecoratedPotBlockEntity; }

        @Override
        @SuppressWarnings("unchecked")
        public org.domi.furnace.api.item.ItemStack get() {
            if (NmsBlockEntityState.inWorld(be)) return ((List<org.domi.furnace.api.item.ItemStack>) NmsBlockEntityFields.named(be, ITEMS)).get(slot);
            NbtCompound n = be.furnaceDetachedSave();
            return pot() ? ItemNbtCodec.readOne(n, "item") : ItemNbtCodec.readItems(n, size).get(slot);
        }

        @Override
        public void set(org.domi.furnace.api.item.ItemStack v) {
            NmsBlockEntityState.write(be, ITEMS, new Object[] {slot, v}, n -> {
                if (pot()) {
                    ItemNbtCodec.writeOne(n, "item", v);
                    return;
                }
                List<org.domi.furnace.api.item.ItemStack> all = new ArrayList<>(ItemNbtCodec.readItems(n, size));
                all.set(slot, v);
                n.putList("Items", ItemNbtCodec.writeItems(all));
            });
        }

        @Override
        public boolean swap(org.domi.furnace.api.item.ItemStack expect, org.domi.furnace.api.item.ItemStack next) {
            if (!NmsBlockEntityState.inWorld(be)) {
                if (!get().equals(expect)) return false;
                set(next);
                return true;
            }
            boolean[] done = new boolean[1];
            NmsBlockEntityFields.setNamed(be, ITEMS, new Object[] {slot, expect, next, done});
            return done[0];
        }
    }

    public static ItemStack pot(BlockEntity be) { return read(new Slot(be, 0, 1)); }

    public static void pot(BlockEntity be, ItemStack v) { write(new Slot(be, 0, 1), v); }

    /** 모닥불 음식 네 칸(바닐라 final NonNullList) — 늘 같은 목록 보기. */
    @SuppressWarnings("unchecked")
    public static NonNullList<ItemStack> campfire(BlockEntity be) {
        return (NonNullList<ItemStack>) be.furnaceOwn("CampfireBlockEntity#items", () -> new View(new RawSlots(be, 4)));
    }

    private static final class RawSlots extends AbstractList<ItemStack> {
        private final BlockEntity be;
        private final int size;

        RawSlots(BlockEntity be, int size) {
            this.be = be;
            this.size = size;
        }

        @Override
        public ItemStack get(int i) { return read(new Slot(be, java.util.Objects.checkIndex(i, size), size)); }

        @Override
        public ItemStack set(int i, ItemStack v) {
            Slot s = new Slot(be, java.util.Objects.checkIndex(i, size), size);
            ItemStack old = read(s);
            write(s, v);
            return old;
        }

        @Override
        public int size() { return size; }
    }

    private static final class View extends NonNullList<ItemStack> {
        View(List<ItemStack> body) { super(body, ItemStack.EMPTY); }
    }

    // ------------------------------------------------------------------ 용기 칸 목록 통째 대입

    /**
     * {@code this.items = list}(Paper setItems·loadAdditional): 넣은 목록의 스택들을 서버 칸에 그대로 옮겨 담고 스택마다 그 칸에 묶는다. 필드가 주는 목록은 그대로 칸 목록 보기다 —
     * 넣은 목록 객체 자체에 나중에 {@code set} 하는 것은 서버로 이어지지 않는다(스택을 고치는 것은 이어진다). 서버 칸 수는 고정이라 크기가 다르면 거절한다.
     */
    public static void assign(BlockEntity be, NonNullList<ItemStack> list) {
        int size = NmsBlockContainer.size(be);
        if (list.size() != size) {
            throw new UnsupportedNmsCall("BaseContainerBlockEntity#items", "a list of " + list.size() + " stacks does not fit the " + size + " slots of this container");
        }
        List<org.domi.furnace.api.item.ItemStack> values = new ArrayList<>(size);
        for (ItemStack s : list) values.add(s.furnaceValue());
        NmsBlockEntityState.write(be, ITEMS, values, n -> n.putList("Items", ItemNbtCodec.writeItems(values)));
        for (int i = 0; i < size; i++) list.get(i).furnaceBindLive(writer(new Slot(be, i, size)));
    }
}

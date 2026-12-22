package org.domi.furnace.compat.nms;

import java.util.function.IntFunction;
import net.minecraft.core.NonNullList;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;

/**
 * 컨테이너의 칸 목록({@code Container#getContents} — Paper 는 컨테이너가 든 {@code NonNullList} 를 그대로 준다): 읽고 쓰면 그 칸이 바뀐다. 사본을 주면
 * 목록으로 칸을 다루는 플러그인(InvSee++ 의 제작 칸)에서 꺼낸 아이템이 칸에 남거나 넣은 아이템이 사라진다.
 */
final class NmsContainerList extends NonNullList<ItemStack> {

    /** 칸 쓰기(목록 번호, 스택). */
    interface Setter {
        void set(int index, ItemStack stack);
    }

    private final int size;
    private final IntFunction<ItemStack> get;
    private final Setter set;

    NmsContainerList(int size, IntFunction<ItemStack> get, Setter set) {
        super(java.util.Collections.emptyList(), ItemStack.EMPTY);
        this.size = size;
        this.get = get;
        this.set = set;
    }

    static NmsContainerList of(Container c) { return new NmsContainerList(c.getContainerSize(), c::getItem, c::setItem); }

    @Override
    public ItemStack get(int index) { return get.apply(java.util.Objects.checkIndex(index, size)); }

    @Override
    public ItemStack set(int index, ItemStack value) {
        java.util.Objects.requireNonNull(value, "value");
        ItemStack old = get(index);
        set.set(index, value);
        return old;
    }

    @Override
    public int size() { return size; }
}

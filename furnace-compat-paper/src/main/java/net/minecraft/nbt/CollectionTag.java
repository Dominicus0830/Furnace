package net.minecraft.nbt;

import java.util.AbstractList;

/** 리스트·배열 태그의 공통 모양(바닐라처럼 java.util.List). 종류가 맞지 않는 원소는 setTag/addTag 가 false 를 돌려준다. */
public abstract class CollectionTag<T extends Tag> extends AbstractList<T> implements Tag {

    /** 호환 모듈 전용: 안의 값이 바뀔 때 부를 것({@link NbtBridge#watch}). */
    private Runnable watcher;

    protected CollectionTag() {}

    void furnaceWatch(Runnable w) { watcher = w; }

    /** 값을 고친 자리마다 부른다. added 는 새로 들어온 태그(없으면 null). */
    final void touched(Tag added) {
        Runnable w = watcher;
        if (w == null) return;
        if (added != null) NbtBridge.watch(added, w);
        w.run();
    }

    @Override
    public abstract T set(int i, T tag);

    @Override
    public abstract void add(int i, T tag);

    @Override
    public abstract T remove(int i);

    public abstract boolean setTag(int i, Tag tag);

    public abstract boolean addTag(int i, Tag tag);

    public abstract byte getElementType();

    @Override
    public String toString() { return org.domi.furnace.api.nbt.Snbt.write(NbtBridge.toFurnace(this)); }
}

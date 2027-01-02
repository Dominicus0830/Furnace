// NBT 리스트(바닐라 1.21.8 ListTag). 원소 종류가 섞일 수 있다 — 바이트로 적을 때만 compound 목록으로 감싸고({"": 값}), 읽으면 푼다.
package org.domi.furnace.server.net.io.nbt;

import java.util.ArrayList;
import java.util.List;
import org.domi.furnace.server.VanillaPort;

@VanillaPort("net.minecraft.nbt.ListTag")
public final class NbtList {

    private byte elementType;
    private boolean mixed;
    private final List<Object> items = new ArrayList<>();

    public NbtList(byte elementType) {
        this.elementType = elementType;
    }

    public void add(Object v) { addTag(items.size(), v, NbtTags.typeOf(v)); }
    public Object get(int i) { return items.get(i); }
    public int size() { return items.size(); }
    /** 모든 원소의 종류. 비었거나 섞여 있으면 TAG_END — 섞인 목록을 한 종류로 읽지 않게. */
    public byte elementType() { return mixed ? NbtIo.TAG_END : elementType; }
    public List<Object> items() { return items; }

    /** 바닐라 identifyRawElementType: 바이트로 적을 때의 원소 종류(비면 END, 섞이면 compound). */
    public byte rawType() {
        if (items.isEmpty()) return NbtIo.TAG_END;
        return mixed ? NbtIo.TAG_COMPOUND : elementType;
    }

    /** 바이트로 적을 원소: compound 목록이면 compound 가 아닌 것(과 감싼 꼴처럼 생긴 것)을 {"": 값} 으로 감싼다. */
    public static Object wrap(byte rawType, Object v) {
        if (rawType != NbtIo.TAG_COMPOUND || v instanceof NbtCompound c && !isWrapper(c)) return v;
        NbtCompound w = new NbtCompound();
        w.tags().put("", v);
        return w;
    }

    private static boolean isWrapper(NbtCompound c) { return c.tags().size() == 1 && c.tags().containsKey(""); }

    /** 바이트에서 읽은 원소 하나를 붙인다(바닐라 addAndUnwrap). */
    public void addAndUnwrap(Object v) { add(v instanceof NbtCompound c && isWrapper(c) ? c.tags().get("") : v); }

    private void track(byte type) {
        if (items.isEmpty()) {
            elementType = type;
            mixed = false;
        } else if (type != elementType) {
            mixed = true;
        }
    }

    /** ListTag.addTag(i, tag). */
    public boolean addTag(int i, Object v, byte type) {
        track(type);
        items.add(i, NbtCompound.canonicalZero(v));
        return true;
    }

    /** ListTag.setTag(i, tag). */
    public boolean setTag(int i, Object v, byte type) {
        items.set(i, NbtCompound.canonicalZero(v));
        retype();
        return true;
    }

    /** ListTag.remove(i). */
    public Object remove(int i) {
        Object o = items.remove(i);
        retype();
        return o;
    }

    /** ListTag.clear. */
    public void clear() {
        items.clear();
        retype();
    }

    private void retype() {
        mixed = false;
        elementType = items.isEmpty() ? NbtIo.TAG_END : NbtTags.typeOf(items.get(0));
        for (int k = 1; k < items.size() && !mixed; k++) mixed = NbtTags.typeOf(items.get(k)) != elementType;
    }

    public static Object copyValue(Object v) {
        if (v instanceof NbtCompound c) return c.copy();
        if (v instanceof NbtList l) return l.copy();
        if (v instanceof byte[] a) return a.clone();
        if (v instanceof int[] a) return a.clone();
        if (v instanceof long[] a) return a.clone();
        return v;
    }

    public NbtList copy() {
        NbtList l = new NbtList(elementType);
        for (Object o : items) l.add(copyValue(o));
        return l;
    }
}

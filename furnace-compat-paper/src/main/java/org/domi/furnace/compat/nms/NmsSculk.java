package org.domi.furnace.compat.nms;

import java.lang.reflect.Field;
import java.util.AbstractList;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * 스컬크 촉매의 듣는 객체와 퍼지는 덩어리(docs/compat/sculk-catalyst-2026-12-23.md). Paper {@code CatalystListener} 안의 {@code SculkSpreader} 를 블록 엔티티에
 * 묶는다: {@code cursors} 는 서버 덩어리 목록의 살아 있는 보기(원소는 서버 덩어리 하나에 묶인 Paper {@code ChargeCursor}), {@code level} 은 그 촉매의 월드.
 * 월드 밖 촉매의 목록은 이 손잡이가 든다. 읽고 쓰기의 스레드 규칙은 {@link NmsBlockEntityFields} 의 것.
 */
final class NmsSculk {

    private NmsSculk() {}

    private static final String CURSORS = "SculkSpreader#cursors";

    /** 서버 덩어리 → 묶인 Paper ChargeCursor(값은 약하게 — 손잡이가 열쇠를 붙든다). */
    private static final Map<Object, java.lang.ref.WeakReference<Object>> VIEWS = Collections.synchronizedMap(new WeakHashMap<>());

    static Object listener(BlockEntity be) {
        try {
            Class<?> source = Class.forName("net.minecraft.world.level.gameevent.BlockPositionSource", true, NmsSculk.class.getClassLoader());
            Object listener = NmsBlockEntityParts.paper("SculkCatalystBlockEntity$CatalystListener", be.getBlockState(),
                    source.getConstructor(BlockPos.class).newInstance(be.getBlockPos()));
            Field spreader = listener.getClass().getDeclaredField("sculkSpreader");
            spreader.setAccessible(true);
            NmsBoundCalls.bind(spreader.get(listener), new Spreader(be));
            return listener;
        } catch (ReflectiveOperationException e) {
            throw new UnsupportedNmsCall("SculkCatalystBlockEntity#getListener", "the Paper shell of this class is not on the class path");
        }
    }

    private static Class<?> cursorClass() {
        try {
            return Class.forName("net.minecraft.world.level.block.SculkSpreader$ChargeCursor", true, NmsSculk.class.getClassLoader());
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException(e);
        }
    }

    /** 묶이지 않은 덩어리(new 로 만든 것)의 자기 필드. */
    private static Object own(Object cursor, String name) {
        try {
            Field f = cursorClass().getDeclaredField(name);
            f.setAccessible(true);
            return f.get(cursor);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Object pos(BlockPos p) { return new int[] {p.getX(), p.getY(), p.getZ()}; }

    private static List<Integer> numbers(Object facings) {
        if (facings == null) return null;
        List<Integer> out = new ArrayList<>();
        for (Object d : (Set<?>) facings) out.add(((Direction) d).get3DDataValue());
        return out;
    }

    private static Object view(BlockEntity be, Object token) {
        synchronized (VIEWS) {
            var held = VIEWS.get(token);
            Object v = held == null ? null : held.get();
            if (v == null) {
                v = NmsBoundBehaviors.allocate(cursorClass());
                NmsBoundCalls.bind(v, new Cursor(be, token));
                VIEWS.put(token, new java.lang.ref.WeakReference<>(v));
            }
            return v;
        }
    }

    private static final class Spreader implements NmsBoundView {
        private final BlockEntity be;
        /** 월드 밖일 때의 목록. */
        private List<Object> own = new ArrayList<>();
        private final List<Object> server;

        Spreader(BlockEntity be) {
            this.be = be;
            this.server = new Cursors(be);
        }

        @Override
        public boolean furnaceBound() { return true; }

        @Override
        public Object furnaceBoundField(String key) {
            if (key.equals("SculkSpreader#level")) return be.getLevel();
            if (!key.equals(CURSORS)) throw new IllegalArgumentException(key);
            return NmsBlockEntityState.inWorld(be) ? server : own;
        }

        @Override
        @SuppressWarnings("unchecked")
        public void furnaceSetBoundField(String key, Object value) {
            if (key.equals("SculkSpreader#level")) {
                if (value != be.getLevel()) throw new UnsupportedNmsCall("SculkSpreader#level", "the spreader of a catalyst stays in the catalyst's world");
                return;
            }
            if (!key.equals(CURSORS)) throw new IllegalArgumentException(key);
            if (!NmsBlockEntityState.inWorld(be)) own = (List<Object>) value;
            else if (value != server) {
                List<Object> copy = new ArrayList<>((List<Object>) value);
                server.clear();
                server.addAll(copy);
            }
        }
    }

    /** 서버 덩어리 목록 보기. */
    private static final class Cursors extends AbstractList<Object> {
        private final BlockEntity be;

        Cursors(BlockEntity be) { this.be = be; }

        @SuppressWarnings("unchecked")
        private List<Object> tokens() { return (List<Object>) NmsBlockEntityFields.named(be, CURSORS); }

        @Override
        public Object get(int index) { return view(be, tokens().get(index)); }

        @Override
        public int size() { return tokens().size(); }

        @Override
        public void add(int index, Object cursor) {
            List<Object> l = tokens();
            if (index < 0 || index > l.size()) throw new IndexOutOfBoundsException("Index: " + index + ", Size: " + l.size());
            l.add(index, entry(cursor));
            put(l, index, cursor);
            modCount++;
        }

        @Override
        public Object set(int index, Object cursor) {
            List<Object> l = tokens();
            Object old = view(be, l.get(index));
            l.set(index, entry(cursor));
            put(l, index, cursor);
            return old;
        }

        @Override
        public Object remove(int index) {
            List<Object> l = tokens();
            Object old = view(be, l.remove(index));
            NmsBlockEntityFields.setNamed(be, CURSORS, l);
            modCount++;
            return old;
        }

        @Override
        public void clear() {
            NmsBlockEntityFields.setNamed(be, CURSORS, new ArrayList<>());
            modCount++;
        }

        private Object entry(Object cursor) {
            if (!cursorClass().isInstance(cursor)) throw new ClassCastException(String.valueOf(cursor));
            if (NmsBoundCalls.view(cursor) instanceof Cursor c) return c.token;
            return new Object[] {pos((BlockPos) own(cursor, "pos")), own(cursor, "charge"), own(cursor, "updateDelay"), own(cursor, "decayDelay"),
                    numbers(own(cursor, "facings"))};
        }

        /** 새 내용을 넣고, 새로 넣은 객체를 그 자리의 새 서버 덩어리에 묶는다. */
        private void put(List<Object> l, int index, Object cursor) {
            NmsBlockEntityFields.setNamed(be, CURSORS, l);
            if (!(NmsBoundCalls.view(cursor) instanceof Cursor)) {
                Object token = tokens().get(index);
                NmsBoundCalls.bind(cursor, new Cursor(be, token));
                VIEWS.put(token, new java.lang.ref.WeakReference<>(cursor));
            }
        }
    }

    /** 서버 덩어리 하나로 가는 손잡이. */
    private static final class Cursor implements NmsBoundView {
        private final BlockEntity be;
        final Object token;

        Cursor(BlockEntity be, Object token) {
            this.be = be;
            this.token = token;
        }

        @Override
        public boolean furnaceBound() { return true; }

        private Object[] read() {
            Object[] out = new Object[1];
            NmsBlockEntityFields.setNamed(be, "ChargeCursor#read", new Object[] {token, out});
            return (Object[]) out[0];
        }

        @Override
        public Object furnaceBoundField(String key) {
            switch (key) {
                case "ChargeCursor#pos": {
                    int[] p = (int[]) read()[0];
                    return new BlockPos(p[0], p[1], p[2]);
                }
                case "ChargeCursor#charge": return read()[1];
                case "ChargeCursor#updateDelay": return read()[2];
                case "ChargeCursor#decayDelay": return read()[3];
                case "ChargeCursor#facings": {
                    List<?> numbers = (List<?>) read()[4];
                    if (numbers == null) return null;
                    Set<Direction> out = EnumSet.noneOf(Direction.class);
                    for (Object n : numbers) out.add(Direction.from3DDataValue((Integer) n));
                    return out;
                }
                default: throw new IllegalArgumentException(key);
            }
        }

        @Override
        public void furnaceSetBoundField(String key, Object value) {
            Object v = key.equals("ChargeCursor#pos") ? NmsSculk.pos((BlockPos) value) : key.equals("ChargeCursor#facings") ? numbers(value) : value;
            NmsBlockEntityFields.setNamed(be, key, new Object[] {token, v});
        }
    }
}

package org.domi.furnace.compat.nms;

import java.util.AbstractSet;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.UUID;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * 서버 블록 엔티티 안 UUID 집합의 살아 있는 보기(2026-12-20, 시련 스포너 데이터의 detectedPlayers·currentMobs — 바닐라 final HashSet).
 * 읽기는 그때그때 서버 집합의 사본(순서는 서버 HashSet 그대로 — UUID 해시가 같아 바닐라와 같은 순서), 바꾸기는 새 내용을 서버에 넣는다
 * ({@link NmsBlockEntityFields} — 스레드 규칙도 그쪽). 반복자의 remove 는 방금 준 원소를 서버에서 뺀다.
 */
final class NmsUuidSetView extends AbstractSet<UUID> {
    private final BlockEntity be;
    private final String key;

    NmsUuidSetView(BlockEntity be, String key) {
        this.be = be;
        this.key = key;
    }

    @SuppressWarnings("unchecked")
    private List<UUID> snapshot() { return (List<UUID>) NmsBlockEntityFields.named(be, key); }

    private void put(List<UUID> ids) { NmsBlockEntityFields.setNamed(be, key, ids); }

    @Override
    public int size() { return snapshot().size(); }

    @Override
    public boolean contains(Object o) { return snapshot().contains(o); }

    @Override
    public boolean add(UUID id) {
        List<UUID> l = new ArrayList<>(snapshot());
        if (l.contains(id)) return false;
        l.add(id);
        put(l);
        return true;
    }

    @Override
    public boolean remove(Object o) {
        List<UUID> l = new ArrayList<>(snapshot());
        if (!l.remove(o)) return false;
        put(l);
        return true;
    }

    @Override
    public void clear() { put(List.of()); }

    @Override
    public Iterator<UUID> iterator() {
        List<UUID> snap = snapshot();
        return new Iterator<>() {
            private int next;
            private boolean removable;

            @Override
            public boolean hasNext() { return next < snap.size(); }

            @Override
            public UUID next() {
                if (!hasNext()) throw new NoSuchElementException();
                removable = true;
                return snap.get(next++);
            }

            @Override
            public void remove() {
                if (!removable) throw new IllegalStateException();
                removable = false;
                NmsUuidSetView.this.remove(snap.get(next - 1));
            }
        };
    }
}

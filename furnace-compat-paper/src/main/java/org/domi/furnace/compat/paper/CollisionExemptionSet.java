// Bukkit LivingEntity#getCollidableExemptions 의 살아 있는 보기: 읽을 때마다 서버의 목록을 보고, 넣고 빼면 서버의 목록이 곧바로 바뀐다.
// 결과가 필요한 호출이라 몹은 소유 스레드에서만 쓴다(그 밖은 ThreadOwnershipException).
package org.domi.furnace.compat.paper;

import java.util.AbstractSet;
import java.util.Iterator;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.entity.LivingEntityState;
import org.domi.furnace.api.entity.LivingValues;
import org.domi.furnace.api.entity.Player;

public final class CollisionExemptionSet extends AbstractSet<UUID> {

    private final Entity handle;

    public CollisionExemptionSet(Entity handle) { this.handle = handle; }

    private <T> T values(Function<LivingValues, T> f, T gone) {
        if (handle instanceof Player p) return f.apply(p);
        return EntityStates.read(handle, LivingEntityState.class, f, gone, "LivingEntity#getCollidableExemptions");
    }

    private Set<UUID> now() { return values(LivingValues::collisionExemptions, Set.of()); }

    private boolean set(UUID id, boolean exempt) {
        if (handle instanceof Player p) return p.setCollisionExempt(id, exempt);
        return EntityStates.change(handle, LivingEntityState.class, s -> s.setCollisionExempt(id, exempt), false, "LivingEntity#getCollidableExemptions");
    }

    @Override
    public int size() { return now().size(); }

    @Override
    public boolean contains(Object o) { return o instanceof UUID && now().contains(o); }

    @Override
    public boolean add(UUID id) { return set(Objects.requireNonNull(id), true); }

    @Override
    public boolean remove(Object o) { return o instanceof UUID id && set(id, false); }

    @Override
    public Iterator<UUID> iterator() {
        Iterator<UUID> it = now().iterator();
        return new Iterator<>() {
            private UUID last;

            @Override
            public boolean hasNext() { return it.hasNext(); }

            @Override
            public UUID next() { return last = it.next(); }

            @Override
            public void remove() {
                if (last == null) throw new IllegalStateException();
                set(last, false);
                last = null;
            }
        };
    }
}

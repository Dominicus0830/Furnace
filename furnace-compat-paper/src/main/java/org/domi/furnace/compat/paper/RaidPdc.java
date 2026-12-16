// 습격(CraftRaid)의 살아 있는 Bukkit PersistentDataContainer — 호출마다 그 습격을 든 region 스레드에서 BukkitValues 를 읽고 쓴다.
package org.domi.furnace.compat.paper;

import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.Function;

public final class RaidPdc extends LivePdc {

    private final RaidRef ref;
    /** 습격이 내려간 뒤의 값(Paper: 메모리에 남은 습격의 PDC). */
    private ItemPdc detached;

    public RaidPdc(RaidRef ref) { this.ref = ref; }

    @Override
    protected boolean editNow(Consumer<org.domi.furnace.api.persistence.PersistentDataContainer> edit) {
        return ref.editNow(a -> edit.accept(a.persistentData()));
    }

    @Override
    protected CompletableFuture<Boolean> editLater(Consumer<org.domi.furnace.api.persistence.PersistentDataContainer> edit) {
        return ref.editLater(a -> edit.accept(a.persistentData()));
    }

    @Override
    protected <T> T whenGone(Function<ItemPdc, T> op, boolean write) {
        if (detached == null) {
            detached = new ItemPdc(null);
            detached.useContext(getAdapterContext());
        }
        return op.apply(detached);
    }
}

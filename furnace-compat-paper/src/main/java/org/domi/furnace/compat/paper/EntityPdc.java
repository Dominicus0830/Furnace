// 엔티티의 Bukkit PersistentDataContainer — 호출마다 그 엔티티를 가진 region 스레드에서 지금 값을 읽고 쓴다(editPersistentDataNow).
// 소유 스레드가 아니면 읽기는 플러그인 스레드만 소유 스레드에 부탁해 기다리고(틱 스레드는 ThreadOwnershipException), 쓰기(set·remove)는 소유 스레드로 예약된다.
package org.domi.furnace.compat.paper;

import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.Function;

public final class EntityPdc extends LivePdc {

    private final java.util.function.Supplier<org.domi.furnace.api.entity.Entity> entity;

    public EntityPdc(org.domi.furnace.api.entity.Entity entity) { this(() -> entity); }

    /** 래퍼가 핸들을 새 스냅샷으로 바꿔도 따라가도록 지금 핸들을 그때그때 묻는다(CraftEntity 가 엔티티당 하나 캐시). */
    public EntityPdc(java.util.function.Supplier<org.domi.furnace.api.entity.Entity> entity) { this.entity = entity; }

    @Override
    protected boolean editNow(Consumer<org.domi.furnace.api.persistence.PersistentDataContainer> edit) { return entity.get().editPersistentDataNow(edit); }

    /** 플러그인이 따로 돌리는 스레드의 읽기는 소유 스레드에 부탁한다({@link OwnerReads}). */
    @Override
    protected boolean readNow(Consumer<org.domi.furnace.api.persistence.PersistentDataContainer> edit) {
        var h = entity.get();
        return OwnerReads.needed(h) ? OwnerReads.call(h, "Entity#getPersistentDataContainer", () -> h.editPersistentDataNow(edit)) : editNow(edit);
    }

    @Override
    protected CompletableFuture<Boolean> editLater(Consumer<org.domi.furnace.api.persistence.PersistentDataContainer> edit) {
        var h = entity.get();
        var write = h.editPersistentData(edit);
        OwnerReads.written(h, write);
        return write;
    }

    /** 사라진 엔티티: Paper 처럼 예외 없이 마지막 값을 읽고, 쓰기는 저장되지 않으니 버려지는 사본에 한다. */
    @Override
    protected <T> T whenGone(Function<ItemPdc, T> op, boolean write) { return op.apply(new ItemPdc(entity.get().persistentData())); }
}

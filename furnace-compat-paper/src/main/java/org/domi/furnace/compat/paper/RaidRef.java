// 서버 습격 한 건을 가리키는 끈(CraftRaid·보스바·PDC 가 같이 쓴다). 읽기는 그 습격을 든 region 스레드에서만(아니면 ThreadOwnershipException),
// 쓰기는 소유 스레드가 아니면 소유 스레드로 예약한다(Paper 는 한 스레드라 곧바로 읽고 쓴다).
package org.domi.furnace.compat.paper;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.function.Function;
import org.domi.furnace.api.concurrent.ThreadOwnershipException;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.api.world.RaidAccess;
import org.domi.furnace.api.world.RaidInfo;

public final class RaidRef {

    private final String dimension;
    private final int id;
    /** 마지막으로 본 중심 — 그 칸의 region 이 습격을 든다. */
    private volatile BlockPos center;
    /** 습격이 사라진(내려간) 뒤에 돌려줄 마지막 모습. */
    private volatile RaidInfo last;

    public RaidRef(RaidInfo info) {
        this.dimension = info.dimension();
        this.id = info.id();
        this.center = info.center();
        this.last = info;
    }

    public int id() { return id; }

    public String dimension() { return dimension; }

    private org.domi.furnace.api.world.World world() { return Compat.furnace().world(dimension); }

    /** 소유 스레드에서 지금 값 위에 op 를 돌린다. 습격이 없으면(내려감) fallback. */
    public <T> T read(Function<RaidAccess, T> op, Function<RaidInfo, T> fallback) {
        AtomicReference<T> out = new AtomicReference<>();
        boolean found = editNow(a -> out.set(op.apply(a)));
        return found ? out.get() : fallback.apply(last);
    }

    public RaidInfo info() { return read(RaidAccess::info, i -> i); }

    /** 소유 스레드에서 곧바로 edit 를 돌린다(습격이 없으면 false, 소유 스레드가 아니면 ThreadOwnershipException). */
    public boolean editNow(Consumer<RaidAccess> edit) {
        return world().editRaidNow(center, id, a -> {
            last = a.info();
            center = last.center();
            edit.accept(a);
        });
    }

    /** edit 를 소유 스레드로 예약한다. */
    public CompletableFuture<Boolean> editLater(Consumer<RaidAccess> edit) { return world().editRaid(center, id, edit); }

    /** 결과가 필요 없는 쓰기: 소유 스레드가 아니면 소유 스레드로 예약한다. */
    public void write(Consumer<RaidAccess> op, String what) {
        try {
            editNow(op);
        } catch (ThreadOwnershipException notOwner) {
            Owned.write(editLater(op), what);
        }
    }
}

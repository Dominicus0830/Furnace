// 엔티티 상태(이름·플래그·탑승·효과)의 Bukkit 동기 호출을 Furnace EntityState 위에 올린다.
// 소유 스레드(이벤트 처리기·entityScheduler 작업·옛 동기 작업의 빌림 구간)면 stateNow 로 곧바로 읽고 쓴다(Bukkit 처럼 쓴 값이 곧바로 읽힌다).
// 아니면 읽기는 플러그인 스레드만 소유 스레드에 부탁해 기다리고(OwnerReads), 결과가 필요한 바꾸기는 ThreadOwnershipException, 결과가 필요 없는 쓰기는 editState 로 예약한다(순서 유지).
package org.domi.furnace.compat.paper;

import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;
import org.domi.furnace.api.concurrent.ThreadOwnershipException;
import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.entity.EntityState;

public final class EntityStates {

    private static final System.Logger LOG = System.getLogger("FurnaceCompat");

    private EntityStates() {}

    /**
     * 이 스레드에서 상태 손잡이로 지금 값을 읽을 수 있는가 — 플레이어(손잡이 없음, 핸들이 곧 지금 값)와 소유 스레드가 아닌 곳은 false.
     * 예외 없이 가려서, 이동·표시 플러그인이 틱마다 부르는 getLocation 류가 예외 비용을 물지 않게 한다.
     */
    public static boolean live(Entity handle) {
        return !(handle instanceof org.domi.furnace.api.entity.Player) && handle.isOwnedByCurrentThread();
    }

    /**
     * 그 생물이 이 속성을 갖고 있나. 손잡이는 만든 순간의 속성 목록을 드니, 그 뒤 registerAttribute 로 생긴 속성은 몹의 소유 스레드에서 지금
     * 상태로 다시 본다.
     */
    public static boolean hasAttribute(org.domi.furnace.api.entity.LivingEntity handle, org.domi.furnace.api.entity.attribute.Attribute attribute) {
        if (handle.attribute(attribute).isPresent()) return true;
        return live(handle) && read(handle, org.domi.furnace.api.entity.LivingEntityState.class, s -> s.attribute(attribute).isPresent(), false, "LivingEntity#getAttribute");
    }

    /** 그 생물의 속성 목록 — {@link #hasAttribute} 처럼 몹의 소유 스레드에서는 지금 목록. */
    public static java.util.List<org.domi.furnace.api.entity.attribute.Attribute> attributeKeys(org.domi.furnace.api.entity.LivingEntity handle) {
        return live(handle) ? read(handle, org.domi.furnace.api.entity.LivingEntityState.class, org.domi.furnace.api.entity.LivingEntityState::attributes, handle.attributes(), "AttributeMap")
                : handle.attributes();
    }

    /** 소유 스레드의 지금 상태(사라졌으면 empty). 상태 손잡이가 없는 엔티티(플레이어)는 UnsupportedFeature. */
    private static Optional<EntityState> now(Entity handle, String what) {
        try {
            return handle.stateNow();
        } catch (ThreadOwnershipException e) {
            throw e;
        } catch (UnsupportedOperationException e) {
            throw new UnsupportedFeature(what, "there is no state write API for " + handle.type() + " yet");
        }
    }

    /**
     * 읽기: 소유 스레드에서 op. 엔티티가 사라졌거나 상태가 그 종류(kind)가 아니면 gone.
     * 플러그인이 따로 돌리는 스레드는 소유 스레드에 부탁해 잠깐 기다리고({@link OwnerReads}), 다른 region·전역 틱 스레드는 ThreadOwnershipException.
     * op 는 아무것도 바꾸지 않아야 한다 — 바꾸면서 결과를 돌려주는 호출은 {@link #change}.
     */
    public static <S extends EntityState, T> T read(Entity handle, Class<S> kind, Function<? super S, ? extends T> op, T gone, String what) {
        if (OwnerReads.needed(handle)) {
            return OwnerReads.call(handle, what, () -> change(handle, kind, op, gone, what));
        }
        return change(handle, kind, op, gone, what);
    }

    /** 결과가 필요한 바꾸기: 소유 스레드에서만. 아니면 ThreadOwnershipException. 사라졌거나 다른 종류면 gone. */
    public static <S extends EntityState, T> T change(Entity handle, Class<S> kind, Function<? super S, ? extends T> op, T gone, String what) {
        Optional<EntityState> s = now(handle, what);
        if (s.isEmpty() || !kind.isInstance(s.get())) return gone;
        return op.apply(kind.cast(s.get()));
    }

    /** 결과가 필요 없는 쓰기: 소유 스레드면 곧바로, 아니면 소유 스레드로 예약한다. 사라진 엔티티·다른 종류에는 아무 일도 하지 않는다(Paper 와 같이 조용히). */
    public static <S extends EntityState> void write(Entity handle, Class<S> kind, Consumer<? super S> op, String what) {
        if (!(handle instanceof org.domi.furnace.api.entity.Player) && !handle.isOwnedByCurrentThread()) {
            schedule(handle, kind, op, what);   // 예외를 만들지 않고 곧바로 예약
            return;
        }
        Optional<EntityState> s;
        try {
            s = now(handle, what);
        } catch (ThreadOwnershipException notOwner) {   // 소유 여부를 확인한 뒤 region 이 바뀐 드문 경주
            schedule(handle, kind, op, what);
            return;
        }
        if (s.isPresent() && kind.isInstance(s.get())) op.accept(kind.cast(s.get()));
    }

    private static <S extends EntityState> void schedule(Entity handle, Class<S> kind, Consumer<? super S> op, String what) {
        var write = handle.editState(st -> {
            if (kind.isInstance(st)) op.accept(kind.cast(st));
            return null;
        });
        OwnerReads.written(handle, write);
        write.whenComplete((v, e) -> {
            // 그 사이 사라진 엔티티(IllegalStateException)는 Paper 처럼 조용히 넘긴다
            if (e != null && !(unwrap(e) instanceof IllegalStateException)) LOG.log(System.Logger.Level.WARNING, org.domi.furnace.compat.i18n.CompatLang.t("compat.scheduled-task-failed", what), e);
        });
    }

    private static Throwable unwrap(Throwable e) { return e instanceof java.util.concurrent.CompletionException c && c.getCause() != null ? c.getCause() : e; }
}

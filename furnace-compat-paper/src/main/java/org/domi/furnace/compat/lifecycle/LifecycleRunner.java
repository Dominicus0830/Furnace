// Paper LifecycleEventRunner 자리: 사건 종류 목록, 사건 부르기(주인 형으로 거름·등록기 문맥 걸기), 끈 플러그인의 처리기 지우기.
// 다른 점 하나: Paper 는 처리기가 던지면 그 예외를 감싸 다시 던져 서버 시작이 멈춘다. Furnace 는 같은 문구로 그 플러그인 로그에 남기고
// 다음 처리기를 돈다(플러그인 하나 때문에 서버를 멈추지 않는다 — docs/user-todo/entries/2026-12-06-paper-lifecycle-handler-errors.md).
package org.domi.furnace.compat.lifecycle;

import io.papermc.paper.plugin.lifecycle.event.LifecycleEvent;
import io.papermc.paper.plugin.lifecycle.event.LifecycleEventOwner;
import io.papermc.paper.plugin.lifecycle.event.registrar.ReloadableRegistrarEvent;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEventType;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Predicate;
import java.util.logging.Level;
import org.bukkit.plugin.Plugin;
import org.domi.furnace.compat.i18n.CompatLang;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class LifecycleRunner {

    private static final Logger LOG = LoggerFactory.getLogger("Furnace");
    private static final List<LifecycleTypes.Type<?, ?, ?>> TYPES = new CopyOnWriteArrayList<>();

    private LifecycleRunner() {}

    static void addEventType(LifecycleTypes.Type<?, ?, ?> type) { TYPES.add(type); }

    /** 주인 형이 맞는 처리기만 부른다. 등록 사건이면 처리기마다 등록기 문맥을 그 주인으로 걸고, 끝나면 사건(등록기)을 무효로 한다. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static <O extends LifecycleEventOwner, E extends LifecycleEvent> void callEvent(LifecycleEventType<O, ? super E, ?> eventType, E event,
                                                                                         Predicate<? super O> ownerPredicate) {
        LifecycleTypes.Type type = (LifecycleTypes.Type) eventType;
        try {
            type.forEachHandler(h -> run(type, (LifecycleTypes.Registered) h, event), h -> ownerPredicate.test((O) ((LifecycleTypes.Registered) h).owner()));
        } finally {
            if (event instanceof RegistrarEvents.Base<?, ?> r) r.invalidate();
        }
    }

    /** 처리기 설정까지 보고 거른다(레지스트리 항목 추가 사건의 키 거르개). 주인 형 검사는 처리기를 걸 때 이미 했다. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    static void callEventWhere(LifecycleEventType<?, ?, ?> eventType, LifecycleEvent event, Predicate<LifecycleTypes.Registered<?, ?>> test) {
        LifecycleTypes.Type type = (LifecycleTypes.Type) eventType;
        type.forEachHandler(h -> run(type, (LifecycleTypes.Registered) h, event), h -> test.test((LifecycleTypes.Registered<?, ?>) h));
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void run(LifecycleTypes.Type<?, ?, ?> type, LifecycleTypes.Registered h, LifecycleEvent event) {
        RegistrarEvents.Base<?, ?> owned = event instanceof RegistrarEvents.Base<?, ?> b ? b : null;
        try {
            if (owned != null) owned.enter(h.owner());
            ((io.papermc.paper.plugin.lifecycle.event.handler.LifecycleEventHandler) h.handler()).run(event);
        } catch (Throwable t) {
            String who = h.owner().getPluginMeta().getDisplayName();
            String msg = CompatLang.t("compat.lifecycle-handler-failed", type.name(), who);
            if (h.owner() instanceof Plugin p) p.getLogger().log(Level.SEVERE, msg, t);
            else LOG.error(msg, t);
        } finally {
            if (owned != null) owned.enter(null);
        }
    }

    /** 다시 불러올 수 있는 등록 사건을 부른다(Paper callReloadableRegistrarEvent). */
    public static <O extends LifecycleEventOwner, R extends CompatRegistrar<? super O>> void callReloadableRegistrarEvent(
            LifecycleEventType<O, ? extends ReloadableRegistrarEvent<? super R>, ?> eventType, R registrar, Class<? extends O> ownerClass,
            ReloadableRegistrarEvent.Cause cause) {
        @SuppressWarnings("unchecked")
        LifecycleEventType<O, ReloadableRegistrarEvent<? super R>, ?> t = (LifecycleEventType<O, ReloadableRegistrarEvent<? super R>, ?>) eventType;
        callEvent(t, new RegistrarEvents.Reloadable<>(registrar, ownerClass, cause), ownerClass::isInstance);
    }

    /** 그 종류에 처리기가 하나라도 걸려 있는가. */
    public static boolean hasHandlers(LifecycleEventType<?, ?, ?> eventType) { return ((LifecycleTypes.Type<?, ?, ?>) eventType).hasHandlers(); }

    /** 그 종류에 처리기를 건 주인 이름들(쉼표로). */
    public static String ownerNames(LifecycleEventType<?, ?, ?> eventType) {
        java.util.Set<String> names = new java.util.LinkedHashSet<>();
        ((LifecycleTypes.Type<?, ?, ?>) eventType).forEachHandler(h -> names.add(h.owner().getPluginMeta().getName()), h -> true);
        return String.join(", ", names);
    }

    /** 끈 플러그인의 처리기를 모든 종류에서 지운다(Paper 처럼 플러그인 이름으로 — 다시 켠 새 인스턴스와 겹치지 않게). */
    public static void unregisterAllEventHandlersFor(Plugin plugin) { unregisterAllEventHandlersFor(plugin.getPluginMeta().getName()); }

    /** 이름으로 지운다(부트스트랩 문맥처럼 플러그인 인스턴스가 없는 주인도 포함). */
    public static void unregisterAllEventHandlersFor(String name) {
        for (LifecycleTypes.Type<?, ?, ?> t : TYPES) t.removeMatching(h -> h.owner().getPluginMeta().getName().equals(name));
    }
}

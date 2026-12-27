package org.bukkit.event;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.RegisteredListener;

/** 이벤트 종류 하나의 처리기 목록. 우선순위 순(같으면 등록 순)으로 돌려준다. */
public class HandlerList {

    private static final List<HandlerList> ALL = new CopyOnWriteArrayList<>();

    /** Paper: 처리기 목록을 만든 이벤트 클래스 이름들(/paper dumplisteners 가 이름으로 읽는다). */
    private static final java.util.Set<String> EVENT_TYPES = java.util.concurrent.ConcurrentHashMap.newKeySet();

    private final EnumMap<EventPriority, ArrayList<RegisteredListener>> handlerslots = new EnumMap<>(EventPriority.class);
    private volatile RegisteredListener[] handlers;
    /** 지금 등록돼 있는 처리기(객체 동일성) — 이벤트 다리가 "그 사이 해제됐는가"를 목록 훑기 없이 본다. */
    private final java.util.Set<RegisteredListener> live = java.util.concurrent.ConcurrentHashMap.newKeySet();

    /** 처리기에 이어 둔 Furnace 버스 구독(객체 동일성) — 처리기가 해제되면 끊는다. */
    private final java.util.Map<RegisteredListener, List<org.domi.furnace.api.event.EventSubscription>> subs = new java.util.IdentityHashMap<>();

    public HandlerList() {
        for (EventPriority p : EventPriority.values()) handlerslots.put(p, new ArrayList<>());
        // Paper 와 같다: 목록은 이벤트 클래스의 정적 초기화에서 만들어지니, 부른 쪽에서 가장 가까운 이벤트 클래스가 이 목록의 주인이다
        StackWalker.getInstance(java.util.EnumSet.of(StackWalker.Option.RETAIN_CLASS_REFERENCE), 4)
                .walk(s -> s.map(StackWalker.StackFrame::getDeclaringClass).filter(Event.class::isAssignableFrom).findFirst())
                .ifPresent(c -> EVENT_TYPES.add(c.getName()));
        ALL.add(this);
    }

    public static void bakeAll() {
        for (HandlerList h : ALL) h.bake();
    }

    public static void unregisterAll() {
        for (HandlerList h : ALL) {
            synchronized (h) {
                for (List<RegisteredListener> l : h.handlerslots.values()) {
                    for (RegisteredListener r : l) h.dropSubscriptions(r);
                    l.clear();
                }
                h.live.clear();
                h.handlers = null;
            }
        }
    }

    public static void unregisterAll(Plugin plugin) {
        for (HandlerList h : ALL) h.unregister(plugin);
    }

    public static void unregisterAll(Listener listener) {
        for (HandlerList h : ALL) h.unregister(listener);
    }

    public synchronized void register(RegisteredListener listener) {
        ArrayList<RegisteredListener> slot = handlerslots.get(listener.getPriority());
        if (slot.contains(listener)) throw new IllegalStateException("This listener is already registered to priority " + listener.getPriority());
        handlers = null;
        slot.add(listener);
        live.add(listener);
        // 등록하는 이 자리에서 구독해야 버스의 (우선순위, 구독 순서)가 Bukkit 등록 순서와 같다. 직접 register 한 처리기도 불린다
        var attached = org.domi.furnace.compat.paper.EventBridge.attach(this, listener);
        if (!attached.isEmpty()) subs.put(listener, attached);
    }

    private void dropSubscriptions(RegisteredListener listener) {
        var attached = subs.remove(listener);
        if (attached != null) for (var s : attached) s.unsubscribe();
    }

    public void registerAll(java.util.Collection<RegisteredListener> listeners) {
        for (RegisteredListener l : listeners) register(l);
    }

    public synchronized void unregister(RegisteredListener listener) {
        if (handlerslots.get(listener.getPriority()).remove(listener)) {
            live.remove(listener);
            dropSubscriptions(listener);
            handlers = null;
        }
    }

    /** 이 처리기가 아직 등록돼 있는가(호환 계층 내부용 — Paper 에는 없다). */
    public boolean isRegistered(RegisteredListener listener) { return live.contains(listener); }

    public synchronized void unregister(Plugin plugin) {
        boolean changed = false;
        for (List<RegisteredListener> l : handlerslots.values()) changed |= l.removeIf(r -> {
            boolean match = r.getPlugin().equals(plugin);
            if (match) {
                live.remove(r);
                dropSubscriptions(r);
            }
            return match;
        });
        if (changed) handlers = null;
    }

    public synchronized void unregister(Listener listener) {
        boolean changed = false;
        for (List<RegisteredListener> l : handlerslots.values()) changed |= l.removeIf(r -> {
            boolean match = r.getListener().equals(listener);
            if (match) {
                live.remove(r);
                dropSubscriptions(r);
            }
            return match;
        });
        if (changed) handlers = null;
    }

    public synchronized void bake() {
        if (handlers != null) return;
        List<RegisteredListener> out = new ArrayList<>();
        for (EventPriority p : EventPriority.values()) out.addAll(handlerslots.get(p));
        handlers = out.toArray(new RegisteredListener[0]);
    }

    /** 우선순위 순으로 정렬된 처리기. */
    public RegisteredListener[] getRegisteredListeners() {
        RegisteredListener[] b = handlers;
        if (b == null) {
            bake();
            b = handlers;
        }
        return b;
    }

    public static ArrayList<RegisteredListener> getRegisteredListeners(Plugin plugin) {
        ArrayList<RegisteredListener> out = new ArrayList<>();
        for (HandlerList h : ALL) {
            synchronized (h) {
                for (List<RegisteredListener> l : h.handlerslots.values()) for (RegisteredListener r : l) if (r.getPlugin().equals(plugin)) out.add(r);
            }
        }
        return out;
    }

    public static ArrayList<HandlerList> getHandlerLists() { return new ArrayList<>(ALL); }
}

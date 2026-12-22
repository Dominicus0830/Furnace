// 접속하지 않은 플레이어의 저장 파일을 플러그인이 고치는 동안 그 플레이어의 접속을 기다리게 하는 문(docs/compat/offline-players-2026-12-22.md 3장).
// Paper 는 접속 처리와 플러그인이 한 스레드라 저절로 지켜지는 것 — 여기서 어긋나면 파일의 아이템과 접속한 플레이어의 아이템이 둘 다 남는다(복사).
package org.domi.furnace.server.entity;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * 세 가지 자리가 있다. <b>보는 자리</b>(watch): "접속하지 않았다"를 본 플러그인 구간 — 여럿이 함께 잡고 접속만 막는다. <b>고치는 자리</b>(edit): 파일을
 * 읽고 쓰는 구간 — 한 번에 하나이고 접속도 막는다. <b>들어오는 중</b>(entering): 접속 처리가 읽은 파일로 플레이어를 만들어 접속자 목록에 올리기까지 —
 * 그동안 두 자리를 새로 잡지 못한다. 접속 쪽은 스레드를 세우지 않고(자리가 다 풀리면 불러 준다) 플러그인 쪽만 짧게 기다린다.
 * 잠금 하나(MON)로 지키고, 쥔 채로 남의 코드를 부르지 않는다.
 */
public final class PlayerFileGate {

    /** 플러그인 구간이 들어오는 중인 플레이어·다른 구간의 자리를 기다리는 한도. */
    public static final long WAIT_MS = 5_000L;

    private PlayerFileGate() {}

    private static final Object MON = new Object();

    private static final class Entry {
        int watchers;
        Object editor;
        int edits;
        /** 이 플레이어를 들이는 중인 연결 스레드들. */
        final List<Thread> entering = new ArrayList<>(1);
        final List<Runnable> waiters = new ArrayList<>(1);

        boolean held() { return watchers > 0 || edits > 0; }

        boolean idle() { return !held() && entering.isEmpty() && waiters.isEmpty(); }

        boolean enteringElsewhere() { return !entering.isEmpty() && !entering.contains(Thread.currentThread()); }
    }

    /** UUID 또는 소문자 이름 → 자리. 비면 지운다. */
    private static final Map<Object, Entry> ENTRIES = new HashMap<>();
    /** 플러그인이 마지막으로 쓴 때의 번호(접속이 읽은 뒤 바뀌었는지). 플러그인이 쓴 플레이어만 든다. */
    private static final Map<UUID, Long> WRITES = new HashMap<>();
    private static long writes;

    private static Object nameKey(String name) { return name.toLowerCase(Locale.ROOT); }

    private static Entry entry(Object key) { return ENTRIES.computeIfAbsent(key, k -> new Entry()); }

    /** 잡은 자리 하나. 여러 번 놓아도 된다. */
    public static final class Hold {
        private final Object key;
        private final boolean edit;
        private boolean released;

        private Hold(Object key, boolean edit) {
            this.key = key;
            this.edit = edit;
        }

        public void release() {
            List<Runnable> wake = List.of();
            synchronized (MON) {
                if (released) return;
                released = true;
                Entry e = ENTRIES.get(key);
                if (edit) {
                    if (--e.edits == 0) e.editor = null;
                } else {
                    e.watchers--;
                }
                if (!e.held() && !e.waiters.isEmpty()) {
                    wake = List.copyOf(e.waiters);
                    e.waiters.clear();
                }
                if (e.idle()) ENTRIES.remove(key);
                MON.notifyAll();
            }
            for (Runnable r : wake) r.run();
        }
    }

    // ------------------------------------------------------------------ 플러그인 쪽

    public static Hold watch(UUID id) { return watchKey(id); }

    public static Hold watchName(String name) { return watchKey(nameKey(name)); }

    /** 보는 자리. 들어오는 중이면 끝날 때까지(한도 {@link #WAIT_MS}) 기다렸다가 null — 부른 쪽이 접속자 목록을 다시 본다. 들이는 스레드 자신도 null. */
    private static Hold watchKey(Object key) {
        long deadline = System.nanoTime() + WAIT_MS * 1_000_000L;
        synchronized (MON) {
            Entry e = ENTRIES.get(key);
            if (e != null && !e.entering.isEmpty()) {
                while (e != null && e.enteringElsewhere() && waitUntil(deadline)) e = ENTRIES.get(key);
                return null;
            }
            entry(key).watchers++;
            return new Hold(key, false);
        }
    }

    /**
     * 고치는 자리. 다른 구간이 쥐었거나 그 플레이어가 들어오는 중이면 기다린다. 같은 editor 는 겹쳐 잡는다.
     * @return 한도 안에 못 잡으면 null
     */
    public static Hold edit(UUID id, Object editor) {
        long deadline = System.nanoTime() + WAIT_MS * 1_000_000L;
        synchronized (MON) {
            while (true) {
                Entry e = entry(id);
                if ((e.edits == 0 || e.editor == editor) && !e.enteringElsewhere()) {
                    e.editor = editor;
                    e.edits++;
                    return new Hold(id, true);
                }
                if (!waitUntil(deadline)) return null;
            }
        }
    }

    /** MON 을 쥔 채. 한도가 지났거나 끼어들기가 왔으면 거짓. */
    private static boolean waitUntil(long deadline) {
        long left = (deadline - System.nanoTime()) / 1_000_000L;
        if (left <= 0) return false;
        try {
            MON.wait(left);
            return true;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    /** 플러그인이 그 플레이어의 파일을 썼다({@link PlayerData#writePluginRoot} 가 파일 잠금 안에서 부른다). */
    static void written(UUID id) {
        synchronized (MON) { WRITES.put(id, ++writes); }
    }

    // ------------------------------------------------------------------ 접속 쪽

    /** 파일을 읽기 전에 받아 {@link #enter} 에 준다. */
    public static long writeStamp(UUID id) {
        synchronized (MON) { return WRITES.getOrDefault(id, 0L); }
    }

    public enum Enter {
        /** 들어오는 중으로 표시했다 — 접속자 목록에 올린 뒤(또는 실패하면) {@link #entered} 를 부른다. */
        GO,
        /** 플러그인이 그 플레이어를 보거나 고치는 중이다 — 끝나면 again 을 한 번 부른다(그 스레드에서). */
        WAIT,
        /** 읽은 뒤에 플러그인이 파일을 썼다 — 다시 읽는다. */
        REREAD
    }

    /** 연결 스레드에서. stamp 는 읽기 전의 {@link #writeStamp}. */
    public static Enter enter(UUID id, String name, long stamp, Runnable again) {
        synchronized (MON) {
            Entry a = ENTRIES.get(id), b = ENTRIES.get(nameKey(name));
            Entry busy = a != null && a.held() ? a : b != null && b.held() ? b : null;
            if (busy != null) {
                busy.waiters.add(again);
                return Enter.WAIT;
            }
            if (WRITES.getOrDefault(id, 0L) != stamp) return Enter.REREAD;
            entry(id).entering.add(Thread.currentThread());
            entry(nameKey(name)).entering.add(Thread.currentThread());
            return Enter.GO;
        }
    }

    /** 들어오기가 끝났다(접속자 목록에 올랐거나 실패). {@link #enter} 가 GO 를 준 스레드에서 한 번. */
    public static void entered(UUID id, String name) {
        synchronized (MON) {
            for (Object key : new Object[] {id, nameKey(name)}) {
                Entry e = ENTRIES.get(key);
                if (e == null) continue;
                e.entering.remove(Thread.currentThread());
                if (e.idle()) ENTRIES.remove(key);
            }
            MON.notifyAll();
        }
    }

    /** 기다리던 접속이 포기했다(끊김·한도) — 남은 again 을 뺀다. */
    public static void giveUp(UUID id, String name, Runnable again) {
        synchronized (MON) {
            for (Object key : new Object[] {id, nameKey(name)}) {
                Entry e = ENTRIES.get(key);
                if (e == null) continue;
                e.waiters.remove(again);
                if (e.idle()) ENTRIES.remove(key);
            }
        }
    }

    /** 시험용: 남은 자리 수(0 이어야 새지 않은 것). */
    public static int liveEntries() {
        synchronized (MON) { return ENTRIES.size(); }
    }
}

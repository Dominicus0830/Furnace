// 한 연결의 keep-alive 상태 — Paper ServerCommonPacketListenerImpl 의 keepAliveTime·keepAlivePending·keepAliveChallenge 와 같은 값·단위(밀리초, Util.getMillis).
// 연결(ConnectionHandler)이 이 값으로 보내기·끊기를 판정하고, 플러그인이 바꾼 값도 그대로 판정에 든다(바꾸면 판정 시각을 다시 잡는다).
package org.domi.furnace.server.net;

import org.domi.furnace.api.net.PlayerConnection;

public final class KeepAliveState {

    /** 마지막으로 보낸 뒤 이만큼 지나면 다음 것을 보낸다(바닐라·Paper 15초). */
    static final long INTERVAL_MS = 15_000L;
    /** 답이 없을 때 끊기까지(Paper KEEPALIVE_LIMIT: 시스템 속성 paper.playerconnection.keepalive 초, 기본 30). */
    static final long LIMIT_MS = Long.getLong("paper.playerconnection.keepalive", 30) * 1000L;

    private volatile long time = millis();
    private volatile boolean pending;
    private volatile long challenge;
    private volatile Runnable onChange;
    /** Paper closed·closedListenerTime: 닫는 중(새 keep-alive 를 보내지 않고 15초 뒤 시간 초과). */
    private volatile boolean closed;
    private volatile long closedTime;

    /** 바닐라 Util.getMillis 와 같은 시계(단조 시계의 밀리초). */
    public static long millis() { return System.nanoTime() / 1_000_000L; }

    /** 그 연결의 keep-alive 상태. 서버 연결이 아니면 null. */
    public static KeepAliveState of(PlayerConnection connection) {
        return connection instanceof ConnectionInfo ci ? ci.keepAlive() : null;
    }

    /** 그 연결의 사용 요청 제한({@code checkLimit}). 서버 연결이 아니면 참. */
    public static boolean allowUse(PlayerConnection connection, long now) { return !(connection instanceof ConnectionInfo ci) || ci.allowUse(now); }

    /** 그 연결이 순간이동 확인을 기다리는 중인가. 서버 연결이 아니면 거짓. */
    public static boolean awaitingTeleport(PlayerConnection connection) { return connection instanceof ConnectionInfo ci && ci.awaitingTeleport(); }

    /** 마지막으로 보낸 시각(밀리초). */
    public long time() { return time; }

    /** 답을 기다리는 중인가. */
    public boolean pending() { return pending; }

    /** 기다리는 답의 값(보낸 시각과 같은 수). */
    public long challenge() { return challenge; }

    public void time(long millis) { time = millis; changed(); }

    public void pending(boolean value) { pending = value; changed(); }

    public void challenge(long value) { challenge = value; changed(); }

    public boolean closed() { return closed; }

    public long closedTime() { return closedTime; }

    public void closed(boolean value) { closed = value; changed(); }

    public void closedTime(long millis) { closedTime = millis; changed(); }

    /** 새 것을 보낸다고 적는다(Paper keepConnectionAlive 와 같은 세 줄) — 판정 쪽이 부르므로 다시 잡지 않는다. */
    void sent(long now) {
        pending = true;
        time = now;
        challenge = now;
    }

    void onChange(Runnable r) { onChange = r; }

    private void changed() {
        Runnable r = onChange;
        if (r != null) r.run();
    }

    /**
     * {@code now} 에서 다음 판정까지(밀리초): 보낼 때(15초)나 끊을 때(한도)가 오면 0. Paper 는 틱마다 같은 식을 본다 —
     * 여기서는 그 식이 처음 참이 되는 시각에 한 번 본다(값이 바뀌면 다시 잡으므로 결과가 같다).
     */
    long delayToNextCheck(long now) {
        long elapsed = now - time;
        if (pending) return elapsed < INTERVAL_MS ? INTERVAL_MS - elapsed : Math.max(0, LIMIT_MS - elapsed);
        // 닫는 중에는 보낼 것이 없다 — 보내기 시각이 지났어도 닫은 지 15초가 될 때까지 기다린다(0 을 주면 쉬지 않고 다시 돈다)
        if (closed) return Math.max(0, Math.max(INTERVAL_MS - elapsed, INTERVAL_MS - (now - closedTime)));
        return Math.max(0, INTERVAL_MS - elapsed);
    }
}

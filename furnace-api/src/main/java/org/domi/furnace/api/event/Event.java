// 이벤트 바탕 클래스. 어느 스레드에서 불리는지는 각 이벤트 문서에 적는다. Furnace 는 region 스레딩이라 "메인 스레드"가 없다.
//
// 발화 스레드 계약:
//   동기 이벤트(isAsync()==false, 기본): 이벤트가 일어난 칸이나 엔티티를 가진 region 스레드(또는 전역 스레드)에서 불린다.
//     처리기는 그 스레드가 소유한 것만 바로 만질 수 있다. 다른 region 의 것은 스케줄러로 넘겨야 한다(어기면 ThreadOwnershipException).
//   비동기 이벤트(isAsync()==true): 어느 스레드에서든 불릴 수 있다. 처리기는 월드·엔티티 상태를 바로 만지지 말고 스케줄러로 넘긴다.
//     이름이 Async 로 시작하는 이벤트(AsyncPlayerPreLoginEvent, AsyncPlayerConfigureEvent, AsyncChatEvent)가 여기에 해당한다. Paper 와 같다.
//   연결 스레드 이벤트(isAsync()==false 지만 region/전역 스레드가 아니다): 그 플레이어 연결의 네트워크 스레드에서 불린다.
//     PlayerHandshakeEvent, PlayerLoginEvent, ServerListPingEvent 가 이에 해당한다.
//     Paper 에서 동기인 이벤트이므로 옮겨 온 코드가 놀라지 않게 isAsync() 는 false 로 둔다.
//     그래도 월드·엔티티 상태는 비동기 이벤트처럼 스케줄러(player.scheduler() 등)로 넘긴다.
//     접속·퇴장(PlayerAdmitEvent, PlayerCreateEvent, PlayerSpawnLocationEvent, PlayerJoinEvent, PlayerQuitEvent)과 PlayerLinksSendEvent, PlayerChannelEvent, PluginMessageEvent, 명령 이벤트는 전역 스레드다 — openRegionAccess 로 월드를 바로 만질 수 있다.
//     게임 중 이벤트(리스폰, 창 열기·닫기, 언어 변경, 리소스 팩 응답, 도전 과제)는 그 플레이어가 선 region 의 틱 스레드다.
//     각 이벤트 문서가 발화 스레드를 적는다.
package org.domi.furnace.api.event;

import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;

public abstract class Event {

    private final boolean async;

    /**
     * 붙임 칸({@link EventSlot}): (열쇠, 값, 열쇠, 값, …) 배열. 처리기들이 나눠 쓰는 파생 값을 전역 맵이나 잠금 없이 이벤트 객체에 직접 붙인다.
     * 바꿀 때는 배열을 새로 만들어 CAS 로 끼운다. 읽기는 volatile 읽기 하나와 짧은 훑기로 끝난다.
     */
    @SuppressWarnings("unused")   // SLOTS 로만 만진다
    private volatile Object[] slots;

    static final VarHandle SLOTS;

    private volatile String cancelledBy;
    private boolean simulated;

    static {
        try {
            SLOTS = MethodHandles.lookup().findVarHandle(Event.class, "slots", Object[].class);
        } catch (ReflectiveOperationException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    /** 동기 이벤트. */
    protected Event() { this(false); }

    /** @param async 서버의 region/전역 스레드가 아닌 곳에서도 불릴 수 있으면 true */
    protected Event(boolean async) { this.async = async; }

    /** 이벤트 이름(기본: 클래스 단순 이름). */
    public String eventName() { return getClass().getSimpleName(); }

    /**
     * 이 이벤트를 취소 상태로 만든 플러그인 이름. 취소되지 않았거나, 다시 풀렸거나, 처리기가 아니라 서버가 취소한 채로 낸 이벤트면 null.
     * 여러 플러그인이 취소하면 처음 취소한 쪽이다(뒤의 처리기는 상태를 바꾸지 않는다). "왜 안 부서지지?"를 MONITOR 처리기에서 찾을 때 쓴다.
     */
    public final String cancelledBy() { return cancelledBy; }

    /** 서버(이벤트 버스) 전용: 처리기가 취소 상태를 바꿨다. 풀었으면 null. */
    public final void recordCanceller(String plugin) { this.cancelledBy = plugin; }

    /**
     * 실제 동작 없이 "해도 되는가"만 묻는 이벤트인가({@link org.domi.furnace.api.protection.Protection}). 서버는 결과를 읽기만 하고 아무것도 바꾸지 않는다.
     * MONITOR 처리기는 불리지 않는다(기록 플러그인에 없던 일이 남지 않게). 취소 여부를 정하는 것 말고 다른 일을 하는 처리기는 이 값을 보고 건너뛴다.
     */
    public final boolean isSimulated() { return simulated; }

    /** 서버 전용: {@link #isSimulated()} 로 표시한다. 발행하기 전에 부른다. */
    public final void markSimulated() { this.simulated = true; }

    /** 비동기 이벤트인가. true 면 처리기가 어느 스레드에서든 불릴 수 있다(위 발화 스레드 계약 참고). */
    public final boolean isAsync() { return async; }
}

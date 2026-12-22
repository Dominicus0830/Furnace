// 서버 로그 다리(불안정). 호환 계층이 log4j-core 를 올리면 Paper 서버처럼 모든 서버 로그가 log4j 루트 로거의 필터·어펜더를 지나게 한다
// (플러그인이 루트 로거에 단 필터 — AuthMe 비밀번호 숨기기·콘솔 스팸 거르기 — 와 어펜더 — DiscordSRV 콘솔 채널). 서버의 로그 허브가 {@link #bind} 한다.
package org.domi.furnace.api.internal;

public final class ServerLog {
    private ServerLog() {}

    /**
     * 서버 로그 한 줄을 받아 걸러 보낸다. 통과시킬 줄은 {@link Hub#output(Object)} 로 콘솔·파일에 낸다.
     * event 는 그 줄의 서버 쪽 객체(그대로 output 에 돌려준다), level 은 TRACE·DEBUG·INFO·WARN·ERROR.
     */
    public interface Router {
        void route(Object event, String loggerName, String level, String message, Throwable thrown);
    }

    /** 서버의 로그 허브: 라우터를 걸고, 거른 줄을 콘솔·파일(latest.log)로 낸다. */
    public interface Hub {
        /** 라우터를 건다(null 이면 뗀다). */
        void install(Router router);

        /** 라우터가 통과시킨 서버 줄을 낸다. */
        void output(Object event);

        /** 서버 로그를 거치지 않은 줄(플러그인의 log4j 로거)을 낸다. */
        void outputForeign(String loggerName, String level, String message, Throwable thrown, String threadName, long millis);
    }

    private static volatile Hub hub;

    /** 서버 전용: 로그 허브를 건다(설정에 허브가 없으면 — 시험 등 — 걸지 않는다). */
    public static void bind(Hub h) { hub = h; }

    /** 걸린 로그 허브, 없으면 null(그때는 로그를 slf4j 로 바로 낸다). */
    public static Hub hub() { return hub; }
}

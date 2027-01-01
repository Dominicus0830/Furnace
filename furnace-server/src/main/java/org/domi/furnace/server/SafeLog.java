// 던지지 않는 오류 기록 — 메모리가 모자라 난 오류는 기록하다가 또 난다. 틱·저장 스레드의 catch 안에서 그것이 새어 나가면 스레드가 죽거나
// region 이 "도는 중"인 채 남아 다시는 돌지 않는다.
package org.domi.furnace.server;

import org.domi.furnace.server.i18n.Lang;
import org.slf4j.Logger;

public final class SafeLog {

    private SafeLog() {}

    static {
        try {
            throw new OutOfMemoryError("probe");
        } catch (Throwable ignored) {
            // 아래 probe() 설명과 같다
        }
    }

    /**
     * 메모리 부족을 잡아야 하는 클래스가 정적 초기화에서 부른다: {@code try { throw SafeLog.probe(); } catch (Throwable t) {}}. JVM 은 catch 의 예외
     * 종류를 그 클래스에서 처음 잡을 때 찾는데, 그때 메모리가 없으면 찾다가 또 던져 catch 를 지나친다(구역 워커가 이렇게 죽었다). 한 번 잡아 두면
     * 다시 찾지 않는다. catch 에 적은 종류마다 한 번씩 한다.
     */
    public static OutOfMemoryError probe() { return new OutOfMemoryError("probe"); }

    /** log.error(Lang.t(key, arg), t). */
    public static void error(Logger log, String key, int arg, Throwable t) {
        try {
            log.error(Lang.t(key, arg), t);
        } catch (Throwable ignored) {
            // 적을 메모리도 없다
        }
    }

    /** log.error(Lang.t(key), t). */
    public static void error(Logger log, String key, Throwable t) {
        try {
            log.error(Lang.t(key), t);
        } catch (Throwable ignored) {
            // 적을 메모리도 없다
        }
    }
}

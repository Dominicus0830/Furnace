package org.domi.furnace.server.plugin;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 끌 때 플러그인 코드를 돌고 있는 스레드를 기다린다. {@code onDisable} 이 자기 실행기에 넣은 저장은 대개 데몬 스레드에서 돌아,
 * /stop 의 {@code System.exit} 가 끝나기를 기다리지 않는다(FancyHolograms 의 파일 쓰기). 쉬는 스레드는 기다리지 않는다.
 */
public final class PluginThreads {

    private static final long STEP_MILLIS = 10;
    /** 이만큼 잇달아 일하는 스레드가 없으면 끝(방금 깨운 스레드가 돌기 시작할 틈). */
    private static final int QUIET_CHECKS = 3;

    private PluginThreads() {}

    /** 일이 끝나거나 {@code maxMillis} 가 지날 때까지 기다린다. 시간이 지나도 일하던 스레드 이름을 돌려준다(다 끝났으면 빈 목록). */
    public static List<String> awaitBusy(long maxMillis) {
        long end = System.nanoTime() + maxMillis * 1_000_000L;
        int quiet = 0;
        List<String> busy = List.of();
        try {
            while (quiet < QUIET_CHECKS) {
                if (System.nanoTime() >= end) return busy;
                Thread.sleep(STEP_MILLIS);
                List<String> now = busyThreads();
                if (now.isEmpty()) {
                    quiet++;
                } else {
                    quiet = 0;
                    busy = now;
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        return List.of();
    }

    private static List<String> busyThreads() {
        List<String> out = new ArrayList<>();
        for (Map.Entry<Thread, StackTraceElement[]> e : Thread.getAllStackTraces().entrySet()) {
            Thread t = e.getKey();
            if (t != Thread.currentThread() && busy(t.getState(), e.getValue())) out.add(t.getName());
        }
        return out;
    }

    static boolean busy(Thread.State state, StackTraceElement[] stack) {
        if (state != Thread.State.RUNNABLE && state != Thread.State.BLOCKED || stack.length == 0) return false;
        // 연결을 기다리는 네이티브 호출(accept, selector)은 RUNNABLE 로 보여도 쉬는 것이다
        String top = stack[0].getClassName();
        if (stack[0].isNativeMethod() && (top.startsWith("sun.nio.ch.") || top.contains("Socket") || top.contains("epoll"))
                && !top.contains("File")) return false;
        // 플러그인 클래스는 이름 없는 로더의 이름 없는 모듈에 있다(서버·JDK 클래스는 둘 중 하나가 있다)
        for (StackTraceElement f : stack) {
            if (f.getClassLoaderName() == null && f.getModuleName() == null) return true;
        }
        return false;
    }
}

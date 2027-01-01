// 리눅스에서 뒤에서 도는 일(땅 만들기·빛 미리 계산)의 스레드만 나이스 값을 낮춰(10) 게임 틱이 코어를 먼저 받게 한다.
// 자바의 Thread.setPriority 는 리눅스에서 -XX:ThreadPriorityPolicy=1 을 줘야 먹는데, 서버를 java -jar 로 바로 켜면 그 옵션이 없다.
// 그러면 생성 스레드(코어 수만큼)와 region 틱 스레드 하나가 코어를 똑같이 나눠 가져, 틱이 계산보다 코어 기다리기에 시간을 더 쓴다.
// 청크 읽기·저장·보낼 본문 만들기 스레드는 덜(5) 낮춘다. 코어보다 일이 많을 때(흩어진 사람이 많은 서버) 이들이 틱과 똑같이 나눠 가지면
// 틱이 제 몫의 절반 넘게 기다린다. 더 낮추면(10) 틱은 조금 더 빨라지지만 청크가 늦게 와서 시야가 비었다(측정: context-notes/2026-12-28-1201-spread-pregen.md).
// 자바 컴파일 스레드(C1·C2)는 낮추지 않는다 — 느린 코드로 도는 시간이 길어져 틱이 오히려 느려졌다(같은 기록).
// 낮추는 쪽은 권한이 필요 없고, 코어가 비어 있으면 속도는 그대로다. 나이스 값은 결과(블록·난수)와 상관없다.
package org.domi.furnace.server.sched;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.ForkJoinWorkerThread;
import java.util.concurrent.TimeUnit;
import org.domi.furnace.server.i18n.Lang;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class BackgroundPriority {

    private static final Logger log = LoggerFactory.getLogger(BackgroundPriority.class);

    /** 뒤에서 도는 스레드의 나이스 값(0 이 보통, 19 가 가장 낮음). 코어를 다투면 보통 스레드의 약 1/9 몫을 받는다 — 굶지는 않는다. */
    static final int NICE = 10;
    /** 플레이어가 곧 받을 것을 만드는 뒤쪽 일(청크 읽기·저장·본문 만들기). 코어를 다투면 보통 스레드의 약 1/3 몫. */
    static final int SUPPORT_NICE = 5;
    /** 스레드가 한꺼번에 뜨므로 이만큼 모았다가 명령 하나로 낮춘다. */
    private static final long GATHER_MILLIS = 20;
    private static final Path TASKS = Path.of("/proc/self/task");

    private static volatile boolean enabled;
    /** 낮출 스레드 번호와 나이스 값. 잠금은 이 목록. */
    private static final Map<Long, Integer> waiting = new LinkedHashMap<>();
    private static boolean helperRunning;

    private BackgroundPriority() {}

    /**
     * 서버를 켤 때 한 번(생성 스레드가 뜨기 전). 부르지 않으면 아무 일도 하지 않는다(시험·도구).
     * 끄기: -Dfurnace.threadPriority=false 또는 환경 변수 FURNACE_THREAD_PRIORITY=0(start.sh 와 같은 이름).
     */
    public static void enable() {
        if (!"false".equals(System.getProperty("furnace.threadPriority")) && !"0".equals(System.getenv("FURNACE_THREAD_PRIORITY"))
                && Files.isDirectory(TASKS)) enabled = true;
    }

    /** 뒤에서 도는 스레드가 일을 시작할 때 스스로 부른다. 곧바로 돌아온다(낮추는 일은 도우미 스레드가 한다). */
    public static void lowerCurrentThread() { lowerCurrentThread(NICE); }

    private static void lowerCurrentThread(int nice) {
        if (!enabled) return;
        long tid = currentThreadId();
        if (tid < 0) return;
        synchronized (waiting) {
            waiting.put(tid, nice);
            if (helperRunning) return;
            helperRunning = true;
        }
        Thread t = new Thread(BackgroundPriority::help, "furnace-nice");
        t.setDaemon(true);
        t.start();
    }

    /** 시작할 때 스스로 낮추는 일. */
    public static Runnable lowered(Runnable r) {
        return () -> {
            lowerCurrentThread();
            r.run();
        };
    }

    /** 시작할 때 스스로 조금만({@link #SUPPORT_NICE}) 낮추는 일. */
    public static Runnable support(Runnable r) {
        return () -> {
            lowerCurrentThread(SUPPORT_NICE);
            r.run();
        };
    }

    /** ForkJoinPool 의 기본 일꾼과 같고(시스템 클래스 로더) 우선순위만 낮은 일꾼. */
    public static ForkJoinPool.ForkJoinWorkerThreadFactory forkJoinFactory() {
        return pool -> {
            Worker t = new Worker(pool);
            t.setContextClassLoader(ClassLoader.getSystemClassLoader());
            t.setPriority(Thread.MIN_PRIORITY);
            return t;
        };
    }

    private static final class Worker extends ForkJoinWorkerThread {
        Worker(ForkJoinPool pool) { super(pool); }

        @Override
        protected void onStart() {
            super.onStart();
            lowerCurrentThread();
        }
    }

    private static void help() {
        while (true) {
            try {
                Thread.sleep(GATHER_MILLIS);
            } catch (InterruptedException e) {
                // 모으기만 덜 된다
            }
            Map<Integer, List<Long>> byNice = new LinkedHashMap<>();
            synchronized (waiting) {
                if (waiting.isEmpty()) {
                    helperRunning = false;
                    return;
                }
                waiting.forEach((tid, nice) -> byNice.computeIfAbsent(nice, k -> new ArrayList<>()).add(tid));
                waiting.clear();
            }
            for (var e : byNice.entrySet()) {
                if (enabled && !lower(e.getValue(), e.getKey())) {
                    enabled = false;
                    log.info(Lang.t("sched.background-priority-unavailable"));
                }
            }
        }
    }

    /** 이 프로세스의 스레드들을 나이스 값 target 으로 낮춘다. 이미 그만큼 낮거나 끝난 스레드는 건드리지 않는다. 못 낮춘 것이 있으면 거짓. */
    static boolean lower(List<Long> tids, int target) {
        List<String> cmd = new ArrayList<>(List.of("renice", Integer.toString(target), "-p"));
        for (long tid : tids) if (nice(tid) < target) cmd.add(Long.toString(tid));
        if (cmd.size() == 3) return true;
        try {
            Process p = new ProcessBuilder(cmd).redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
            if (!p.waitFor(10, TimeUnit.SECONDS)) p.destroyForcibly();
        } catch (IOException e) {
            log.debug("renice failed", e);
            return false;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        for (long tid : tids) if (nice(tid) < target) return false;   // 종료 코드는 그 사이 끝난 스레드가 있어도 1 이라 값을 다시 읽는다
        return true;
    }

    /** 지금 스레드의 운영체제 번호(모르면 -1). /proc/thread-self 는 "프로세스/task/스레드" 를 가리킨다. */
    static long currentThreadId() {
        try {
            return Long.parseLong(Files.readSymbolicLink(Path.of("/proc/thread-self")).getFileName().toString());
        } catch (IOException | RuntimeException e) {
            return -1;
        }
    }

    /** 이 프로세스의 그 스레드의 나이스 값. 끝났거나 읽지 못하면 {@link #NICE}(건드리지 않는다). */
    static int nice(long tid) {
        try {
            String stat = Files.readString(TASKS.resolve(tid + "/stat"));
            // 두 번째 값(이름)은 괄호 안이고 빈칸·괄호를 품을 수 있다 — 마지막 괄호 뒤가 세 번째 값이고 나이스는 19 번째
            return Integer.parseInt(stat.substring(stat.lastIndexOf(')') + 2).split(" ")[16]);
        } catch (IOException | RuntimeException e) {
            return NICE;
        }
    }
}

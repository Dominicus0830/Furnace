package org.domi.furnace.server.sched;

import java.nio.file.Path;
import java.util.Properties;
import org.domi.furnace.server.config.FurnaceProps;
import org.domi.furnace.server.config.PaperSettings;
import org.domi.furnace.server.i18n.Lang;

/**
 * 서버가 띄우는 스레드 수를 한곳에서 정한다. 예전에는 쓰는 곳마다 코어 수로 따로 셈해서, 코어가 많은 기계에서 어떤 일은 할 일보다 스레드가 훨씬 많았다.
 *
 * <p>자동값의 기준:
 * <ul>
 *   <li>계산이 일인 것(region 틱, 땅 만들기, 청크 보낼 본문 만들기)은 코어 수를 따른다. 땅 만들기와 본문 만들기는 틱보다 낮은 순위로 돌아서
 *       ({@link BackgroundPriority}) 겹치면 틱이 코어를 먼저 받는다.</li>
 *   <li>기다리는 것이 일인 것(네트워크, 디스크)은 코어가 늘어도 일이 늘지 않으므로 상한을 둔다. 네트워크 스레드는 할 일보다 많으면 늘 자고 있어서
 *       깨우는 값이 틱에 얹힌다.</li>
 * </ul>
 * furnace.properties 에 적은 값은 언제나 그대로 쓴다.
 *
 * @param region        region 틱 일꾼(공유 풀이면 서버 전체)
 * @param network       네트워크 루프
 * @param generate      땅 만들기 계산(모든 차원이 나눠 쓴다)
 * @param generateAhead 동시에 만드는 청크 수(만들기를 부르고 기다리는 스레드)
 * @param chunkPrepare  청크 보낼 본문 만들기·압축
 * @param disk          청크 디스크 읽기·쓰기
 * @param lightAhead    새 청크 빛 미리 계산
 * @param relight       플러그인이 부른 빛 다시 계산
 */
public record ThreadPlan(int cores, int region, int network, int generate, int generateAhead, int chunkPrepare, int disk, int lightAhead, int relight) {

    public static final String GENERATE = "gen-threads", CHUNK_PREPARE = "chunk-threads";
    /**
     * 네트워크 자동값의 상한. 650명이 흩어져 있어도 네트워크가 쓴 시간은 모두 합쳐 코어 두 개쯤이라(32코어에서 잼) 더 늘려도 할 일이 없고,
     * 많을수록 자주 자고 있어 region 스레드가 깨우는 값만 는다({@link org.domi.furnace.server.net.LoopWakes}).
     */
    static final int NETWORK_MAX = 8;

    private static volatile ThreadPlan current;

    /** 서버가 쓰는 배분. 서버를 켜기 전(시험·도구)에는 이 기계의 자동값이다. */
    public static ThreadPlan current() {
        ThreadPlan p = current;
        if (p == null) current = p = auto(Runtime.getRuntime().availableProcessors());
        return p;
    }

    public static void install(ThreadPlan plan) { current = plan; }

    public static ThreadPlan auto(int cores) {
        int c = Math.max(1, cores);
        return new ThreadPlan(c, c, Math.min(c * 2, NETWORK_MAX), c > 2 ? c - 1 : c, Math.max(2, c), c, 4, Math.max(1, c / 2), Math.clamp(c / 4, 1, 4));
    }

    /** 자동값에 설정을 덮는다. region·디스크는 Config 가 이미 읽고 걸렀다. */
    public static ThreadPlan load(Path file, int cores, int region, int disk) {
        Properties p = FurnaceProps.read(file);
        return resolve(cores, region, disk, PaperSettings.current().nettyThreads(), count(p, GENERATE), count(p, CHUNK_PREPARE));
    }

    /** 0 은 자동. */
    static ThreadPlan resolve(int cores, int region, int disk, int network, int generate, int chunkPrepare) {
        ThreadPlan a = auto(cores);
        return new ThreadPlan(a.cores, region, network > 0 ? network : a.network, generate > 0 ? generate : a.generate,
                generate > 0 ? generate + 1 : a.generateAhead, chunkPrepare > 0 ? chunkPrepare : a.chunkPrepare, disk, a.lightAhead, a.relight);
    }

    private static int count(Properties p, String key) {
        String v = p.getProperty(key);
        if (v == null || v.isBlank()) return 0;
        int n;
        try {
            n = Integer.parseInt(v.strip());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(Lang.t("cfg.not-number", key, v), e);
        }
        if (n < 0) throw new IllegalArgumentException(Lang.t("cfg.invalid-value", key, n, Lang.t("cfg.expect-at-least", 0)));
        return n;
    }

    /** 땅 만들기 계산 풀. 차원마다 따로 두면 여러 차원을 함께 탐험할 때 코어 수의 몇 배가 한꺼번에 돈다. */
    public static java.util.concurrent.ForkJoinPool generatePool() { return Generate.POOL; }

    private static final class Generate {
        static final java.util.concurrent.ForkJoinPool POOL =
                new java.util.concurrent.ForkJoinPool(current().generate(), BackgroundPriority.forkJoinFactory(), null, false);
    }
}

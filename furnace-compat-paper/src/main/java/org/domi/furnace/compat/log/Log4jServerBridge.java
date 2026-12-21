// Paper 서버는 log4j-core 위에서 돈다: 플러그인이 LogManager.getRootLogger() 를 core Logger 로 바꿔 필터를 달고(AuthMe·ClearLag·LagFixer·Chunksmith),
// 루트에 어펜더를 단다(DiscordSRV 콘솔 채널). Furnace 는 플러그인이 log4j 를 쓸 때만 log4j-core 를 공유 로더에 올리고(ServerLibraries "log4j"),
// 이 다리가 그 log4j-core 를 서버 로그 허브에 잇는다 — 서버 로그(slf4j·logback)가 log4j 루트의 필터·어펜더를 지나고, 플러그인의 log4j 로그는 서버 콘솔·파일로 간다.
// 이 클래스는 log4j 형을 쓰지 않는다(log4j-core 가 없을 때도 불린다). 실제 연결은 {@link Log4jCoreSetup}.
package org.domi.furnace.compat.log;

public final class Log4jServerBridge {
    private Log4jServerBridge() {}

    static final String FACTORY = "org.domi.furnace.compat.log.FurnaceLog4jConfigurationFactory";

    /**
     * log4j 가 처음 켜질 때 쓸 설정·문맥 선택기를 정한다(글자만 — log4j 를 올리지 않는다). 호환 형식 어댑터를 만들 때 부른다.
     * 문맥은 하나만 쓴다: Paper 처럼 모든 플러그인이 같은 루트 로거를 본다(기본 선택기는 처음 부른 클래스 로더마다 문맥을 따로 만든다).
     */
    public static void prepare() {
        if (System.getProperty("log4j.configurationFactory") == null && System.getProperty("log4j2.configurationFactory") == null) {
            System.setProperty("log4j2.configurationFactory", FACTORY);
        }
        if (System.getProperty("Log4jContextSelector") == null && System.getProperty("log4j2.contextSelector") == null) {
            System.setProperty("log4j2.contextSelector", "org.apache.logging.log4j.core.selector.BasicContextSelector");
        }
    }

    /** log4j-core 가 공유 로더에 있으면 서버 로그 허브에 잇는다(여러 번 불러도 된다). 플러그인 onLoad·onEnable 앞에서 부른다. */
    public static void ensure() {
        if (!present()) return;
        Log4jCoreSetup.ensure();
    }

    private static volatile Boolean present;

    private static boolean present() {
        Boolean p = present;
        if (p == Boolean.TRUE) return true;
        try {
            Class.forName("org.apache.logging.log4j.core.LoggerContext", false, Log4jServerBridge.class.getClassLoader());
            present = Boolean.TRUE;
            return true;
        } catch (ClassNotFoundException | LinkageError absent) {
            return false;   // 아직 없다 — 나중에 플러그인이 log4j 묶음을 올리면 다시 본다
        }
    }
}

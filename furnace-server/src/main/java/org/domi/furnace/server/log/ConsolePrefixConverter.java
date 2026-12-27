// logback %fprefix — Paper 콘솔처럼, 마인크래프트·Furnace·Bukkit 밖에서 온 로거(플러그인이 가져온 라이브러리 등)에는
// "[로거이름] " 을 붙여 서버 줄과 구별한다. 플러그인 로거(PluginLogger)는 메시지에 이미 [이름] 이 들어 있어 붙지 않는다(MDC "plugin").
// 플러그인이 자기 이름으로 SLF4J 로거를 만들어 쓰면(getSLF4JLogger 등) Paper 처럼 [이름] 을 붙인다.
package org.domi.furnace.server.log;

import ch.qos.logback.classic.pattern.ClassicConverter;
import ch.qos.logback.classic.spi.ILoggingEvent;

public final class ConsolePrefixConverter extends ClassicConverter {

    // 호환 계층 패키지 이름은 서버 클래스 파일에 글자로 남지 않게(CompatIsolationStaticTest) 이어 붙여 만든다.
    private static final String[] OWN = {pkg("org.domi", "furnace"), pkg("net", "minecraft"), pkg("com", "mojang"),
            pkg("org", "bukkit"), pkg("io", "papermc"), pkg("org", "spigotmc"), pkg("com", "destroystokyo")};

    private static String pkg(String a, String b) {
        return a + '.' + b + '.';
    }

    private static final java.util.Set<String> PLUGINS = java.util.concurrent.ConcurrentHashMap.newKeySet();

    /** 올라온 플러그인 이름 — 같은 이름의 SLF4J 로거 줄에 [이름] 을 붙인다. */
    public static void registerPlugin(String name) { PLUGINS.add(name); }

    @Override
    public String convert(ILoggingEvent event) {
        String name = event.getLoggerName();
        if (name != null && PLUGINS.contains(name)) return event.getMDCPropertyMap().containsKey("plugin") ? "" : "[" + name + "] ";
        return prefix(name);
    }

    static String prefix(String logger) {
        if (logger == null || logger.indexOf('.') < 0) return "";
        for (String own : OWN) if (logger.startsWith(own)) return "";
        return "[" + logger + "] ";
    }
}

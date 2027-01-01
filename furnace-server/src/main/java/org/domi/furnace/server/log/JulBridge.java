// java.util.logging → SLF4J(logback). Bukkit.getLogger()("Minecraft")·플러그인이 만든 JUL 로거의 줄은 루트 로거의 ConsoleHandler 로만 나가
// logs/latest.log 에 안 남았다. Paper(ForwardLogHandler)처럼 루트의 콘솔 처리기를 빼고 서버 로그로 넘긴다.
package org.domi.furnace.server.log;

import java.util.logging.ConsoleHandler;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogManager;
import java.util.logging.LogRecord;
import java.util.logging.SimpleFormatter;
import org.slf4j.LoggerFactory;

public final class JulBridge extends Handler {

    private static final SimpleFormatter FORMAT = new SimpleFormatter();

    private JulBridge() {}

    /** 루트 JUL 로거를 서버 로그에 잇는다. 여러 번 불러도 처리기는 하나다. */
    public static void install() {
        java.util.logging.Logger root = LogManager.getLogManager().getLogger("");
        for (Handler h : root.getHandlers()) {
            if (h instanceof JulBridge) return;
            if (h instanceof ConsoleHandler) root.removeHandler(h);
        }
        root.addHandler(new JulBridge());
    }

    @Override
    public void publish(LogRecord r) {
        if (r == null || !isLoggable(r)) return;
        String name = r.getLoggerName() == null || r.getLoggerName().isEmpty() ? "Minecraft" : r.getLoggerName();
        String message = FORMAT.formatMessage(r);
        // Paper 의 콘솔은 "Minecraft" 가 아닌 로거에 [이름] 을 붙인다. 이름에 '.' 이 있으면 로그 패턴(%fprefix)이 붙이므로 여기서는 없는 것만.
        if (name.indexOf('.') < 0 && !name.equals("Minecraft")) message = "[" + name + "] " + message;
        org.slf4j.Logger out = LoggerFactory.getLogger(name);
        int level = r.getLevel().intValue();
        // 인자 자리("{}")로 풀리지 않게 메시지를 통째로 넘긴다
        if (level >= Level.SEVERE.intValue()) out.error("{}", message, r.getThrown());
        else if (level >= Level.WARNING.intValue()) out.warn("{}", message, r.getThrown());
        else if (level >= Level.INFO.intValue()) out.info("{}", message, r.getThrown());
        else out.debug("{}", message, r.getThrown());
    }

    @Override
    public void flush() {}

    @Override
    public void close() {}
}

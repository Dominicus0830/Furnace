package org.domi.furnace.server.log;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import java.util.logging.Handler;
import java.util.logging.LogManager;
import java.util.logging.Logger;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

class JulBridgeTest {

    @Test
    void javaLoggerLinesReachTheServerLog() {
        var rootJul = LogManager.getLogManager().getLogger("");
        Handler[] before = rootJul.getHandlers();
        var out = new ListAppender<ILoggingEvent>();
        out.start();
        var rootBack = (ch.qos.logback.classic.Logger) LoggerFactory.getLogger(org.slf4j.Logger.ROOT_LOGGER_NAME);
        rootBack.addAppender(out);
        try {
            JulBridge.install();
            JulBridge.install();   // 두 번 불러도 한 줄
            Logger.getLogger("Minecraft").warning("braces {} stay");
            Logger.getLogger("JulBridgeProbe").log(java.util.logging.Level.SEVERE, "broke {0}", new Object[] {"here"});
            Logger.getLogger("Minecraft").log(java.util.logging.Level.SEVERE, "with cause", new IllegalStateException("boom"));
            var mine = out.list.stream().filter(e -> e.getFormattedMessage().matches(".*(braces|broke|with cause).*")).toList();
            assertEquals(3, mine.size(), out.list.toString());
            assertEquals("braces {} stay", mine.get(0).getFormattedMessage());
            assertEquals(Level.WARN, mine.get(0).getLevel());
            assertEquals("[JulBridgeProbe] broke here", mine.get(1).getFormattedMessage());
            assertEquals(Level.ERROR, mine.get(1).getLevel());
            assertNotNull(mine.get(2).getThrowableProxy());
        } finally {
            rootBack.detachAppender(out);
            for (Handler h : rootJul.getHandlers()) rootJul.removeHandler(h);
            for (Handler h : before) rootJul.addHandler(h);
        }
    }
}

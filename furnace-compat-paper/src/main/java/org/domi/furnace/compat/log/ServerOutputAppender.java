package org.domi.furnace.compat.log;

import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.appender.AbstractAppender;
import org.apache.logging.log4j.core.config.Property;
import org.domi.furnace.api.internal.ServerLog;

/** log4j 루트의 서버 출력: 필터를 지난 줄을 서버 콘솔·latest.log 로 낸다(Paper 의 TerminalConsole·File 어펜더 자리). */
final class ServerOutputAppender extends AbstractAppender {

    ServerOutputAppender() { super("FurnaceServer", null, null, true, Property.EMPTY_ARRAY); }

    @Override
    public void append(LogEvent e) {
        ServerLog.Hub hub = ServerLog.hub();
        if (e.getMessage() instanceof HubMessage h) {
            if (hub != null) hub.output(h.event);
            return;
        }
        String message = e.getMessage() == null ? "" : e.getMessage().getFormattedMessage();
        String level = e.getLevel() == null ? "INFO" : e.getLevel().name();
        if (hub != null) {
            hub.outputForeign(e.getLoggerName(), level, message, e.getThrown(), e.getThreadName(), e.getTimeMillis());
            return;
        }
        // 허브 없음(서버 설정에 허브가 없는 시험): slf4j 로 바로
        var log = org.slf4j.LoggerFactory.getLogger(e.getLoggerName() == null || e.getLoggerName().isEmpty() ? org.slf4j.Logger.ROOT_LOGGER_NAME : e.getLoggerName());
        switch (level) {
            case "FATAL", "ERROR" -> log.error(message, e.getThrown());
            case "WARN" -> log.warn(message, e.getThrown());
            case "DEBUG" -> log.debug(message, e.getThrown());
            case "TRACE" -> log.trace(message, e.getThrown());
            default -> log.info(message, e.getThrown());
        }
    }
}

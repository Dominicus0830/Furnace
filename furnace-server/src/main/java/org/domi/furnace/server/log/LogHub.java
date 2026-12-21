// logback 루트의 유일한 어펜더. 콘솔·latest.log 어펜더를 안에 달고(appender-ref) 모든 서버 로그를 거기로 보낸다.
// 호환 계층이 log4j-core 를 올리면(Paper 서버처럼 플러그인이 log4j 루트 로거에 필터·어펜더를 단다 — AuthMe 비밀번호 숨기기, DiscordSRV 콘솔 채널)
// 라우터를 걸어 모든 로그가 log4j-core 루트를 지나게 한다: log4j 필터가 거른 줄은 콘솔·파일에도 안 나가고, 플러그인 어펜더도 서버 로그를 받는다.
package org.domi.furnace.server.log;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.classic.spi.LoggingEvent;
import ch.qos.logback.classic.spi.ThrowableProxy;
import ch.qos.logback.core.Appender;
import ch.qos.logback.core.UnsynchronizedAppenderBase;
import ch.qos.logback.core.spi.AppenderAttachable;
import ch.qos.logback.core.spi.AppenderAttachableImpl;
import java.util.Iterator;
import org.domi.furnace.api.internal.ServerLog;

public final class LogHub extends UnsynchronizedAppenderBase<ILoggingEvent> implements AppenderAttachable<ILoggingEvent> {

    private static volatile LogHub active;
    private static volatile ServerLog.Router router;

    /** 호환 계층이 보는 다리({@link ServerLog#hub()}). */
    private static final ServerLog.Hub BRIDGE = new ServerLog.Hub() {
        @Override public void install(ServerLog.Router r) { router = r; }
        @Override public void output(Object event) { LogHub.output(event); }
        @Override public void outputForeign(String loggerName, String level, String message, Throwable thrown, String threadName, long millis) {
            LogHub.outputForeign(loggerName, level, message, thrown, threadName, millis);
        }
    };

    private final AppenderAttachableImpl<ILoggingEvent> out = new AppenderAttachableImpl<>();

    @Override
    public void start() {
        super.start();
        active = this;
        ServerLog.bind(BRIDGE);
    }

    @Override
    public void stop() {
        if (active == this) {
            active = null;
            router = null;
            ServerLog.bind(null);
        }
        super.stop();
        out.detachAndStopAllAppenders();
    }

    @Override
    protected void append(ILoggingEvent e) {
        ServerLog.Router r = router;
        if (r == null) {
            out.appendLoopOnAppenders(e);
            return;
        }
        Throwable t = e.getThrowableProxy() instanceof ThrowableProxy p ? p.getThrowable() : null;
        try {
            r.route(e, e.getLoggerName(), e.getLevel().toString(), e.getFormattedMessage(), t);
        } catch (Throwable failure) {
            out.appendLoopOnAppenders(e);   // 라우터가 고장 나도 서버 로그는 잃지 않는다
        }
    }

    /** 라우터가 통과시킨 logback 이벤트를 콘솔·파일로. */
    static void output(Object event) {
        LogHub h = active;
        if (h != null && event instanceof ILoggingEvent e) h.out.appendLoopOnAppenders(e);
    }

    /** log4j 로만 들어온 줄(플러그인의 log4j 로거)을 콘솔·파일로. */
    static void outputForeign(String loggerName, String level, String message, Throwable thrown, String threadName, long millis) {
        LogHub h = active;
        if (h == null || !(h.getContext() instanceof LoggerContext lc)) {
            var log = org.slf4j.LoggerFactory.getLogger(loggerName == null || loggerName.isEmpty() ? "ROOT" : loggerName);
            switch (Level.toLevel(level, Level.INFO).toInt()) {
                case Level.ERROR_INT -> log.error(message, thrown);
                case Level.WARN_INT -> log.warn(message, thrown);
                case Level.DEBUG_INT -> log.debug(message, thrown);
                case Level.TRACE_INT -> log.trace(message, thrown);
                default -> log.info(message, thrown);
            }
            return;
        }
        var logger = lc.getLogger(loggerName == null || loggerName.isEmpty() ? org.slf4j.Logger.ROOT_LOGGER_NAME : loggerName);
        LoggingEvent e = new LoggingEvent(LogHub.class.getName(), logger, Level.toLevel(level, Level.INFO), message, thrown, null);
        if (threadName != null) e.setThreadName(threadName);
        e.setTimeStamp(millis);
        h.out.appendLoopOnAppenders(e);
    }

    // ---- AppenderAttachable: logback.xml 의 <appender-ref> 가 콘솔·파일 어펜더를 여기 단다

    @Override
    public void addAppender(Appender<ILoggingEvent> a) { out.addAppender(a); }

    @Override
    public Iterator<Appender<ILoggingEvent>> iteratorForAppenders() { return out.iteratorForAppenders(); }

    @Override
    public Appender<ILoggingEvent> getAppender(String name) { return out.getAppender(name); }

    @Override
    public boolean isAttached(Appender<ILoggingEvent> a) { return out.isAttached(a); }

    @Override
    public void detachAndStopAllAppenders() { out.detachAndStopAllAppenders(); }

    @Override
    public boolean detachAppender(Appender<ILoggingEvent> a) { return out.detachAppender(a); }

    @Override
    public boolean detachAppender(String name) { return out.detachAppender(name); }
}

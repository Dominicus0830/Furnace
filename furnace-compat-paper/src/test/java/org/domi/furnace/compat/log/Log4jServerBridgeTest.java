package org.domi.furnace.compat.log;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.Filter;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.appender.AbstractAppender;
import org.apache.logging.log4j.core.config.Property;
import org.apache.logging.log4j.core.filter.AbstractFilter;
import org.domi.furnace.server.log.LogHub;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

/**
 * Paper 처럼 서버 로그가 log4j-core 루트를 지난다: 플러그인이 루트 로거에 단 필터(AuthMe 의 /login 숨기기 식)는 서버 콘솔·파일에도 듣고,
 * 루트에 단 어펜더(DiscordSRV 콘솔 채널 식)는 서버 로그를 받으며, 플러그인의 log4j 로그는 서버 출력으로 간다.
 */
class Log4jServerBridgeTest {

    private LogHub hub;
    private ListAppender<ILoggingEvent> out;
    private ch.qos.logback.classic.Logger probe;

    @BeforeEach
    void wire() {
        LoggerContext lc = (LoggerContext) LoggerFactory.getILoggerFactory();
        out = new ListAppender<>();
        out.setContext(lc);
        out.start();
        hub = new LogHub();
        hub.setContext(lc);
        hub.addAppender(out);
        hub.start();
        probe = lc.getLogger("hub.probe");
        probe.setAdditive(false);
        probe.addAppender(hub);
        Log4jServerBridge.prepare();
        Log4jServerBridge.ensure();
    }

    @AfterEach
    void unwire() {
        probe.detachAppender(hub);
        hub.stop();
        ((org.apache.logging.log4j.core.LoggerContext) LogManager.getContext(false)).reconfigure();   // 시험이 단 필터·어펜더를 걷는다
    }

    private List<String> printed() { return out.list.stream().map(ILoggingEvent::getFormattedMessage).toList(); }

    @Test
    void rootFilterAddedByAPluginHidesServerLines() {
        probe.info("Dana issued server command: /login hunter2");
        assertTrue(printed().contains("Dana issued server command: /login hunter2"), "필터 없으면 그대로: " + printed());
        out.list.clear();

        var root = assertInstanceOf(org.apache.logging.log4j.core.Logger.class, LogManager.getRootLogger(), "Paper 처럼 core Logger 로 바꿀 수 있다");
        root.addFilter(new AbstractFilter() {
            @Override
            public Filter.Result filter(LogEvent event) {
                return event.getMessage().getFormattedMessage().contains("/login") ? Filter.Result.DENY : Filter.Result.NEUTRAL;
            }
        });
        probe.info("Dana issued server command: /login hunter2");
        probe.info("Dana joined the game");
        assertEquals(List.of("Dana joined the game"), printed(), "거른 줄은 콘솔·파일에도 안 나간다");
    }

    @Test
    void rootAppenderAddedByAPluginSeesServerLinesAndPluginLog4jLinesReachTheServer() {
        List<String> seen = new CopyOnWriteArrayList<>();
        var appender = new AbstractAppender("Console channel", null, null, true, Property.EMPTY_ARRAY) {
            @Override
            public void append(LogEvent event) { seen.add(event.getLevel() + " " + event.getLoggerName() + ": " + event.getMessage().getFormattedMessage()); }
        };
        appender.start();
        ((org.apache.logging.log4j.core.Logger) LogManager.getRootLogger()).addAppender(appender);

        probe.warn("Can't keep up!");
        LogManager.getLogger("SomePlugin").info("plugin line {}", 7);
        LogManager.getLogger("SomePlugin").debug("not at INFO");

        assertTrue(seen.contains("WARN hub.probe: Can't keep up!"), seen.toString());
        assertTrue(seen.contains("INFO SomePlugin: plugin line 7"), seen.toString());
        assertTrue(printed().contains("Can't keep up!") && printed().contains("plugin line 7"), "서버 출력: " + printed());
        assertFalse(printed().contains("not at INFO"), "Paper 루트 수준 INFO");
        var pluginLine = out.list.stream().filter(e -> e.getFormattedMessage().equals("plugin line 7")).findFirst().orElseThrow();
        assertEquals("SomePlugin", pluginLine.getLoggerName(), "로거 이름(콘솔 [이름] 접두)이 그대로");
    }
}

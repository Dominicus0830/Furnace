// log4j-core 를 서버 로그 허브에 잇는다(Log4jServerBridge 가 log4j-core 가 있을 때만 부른다).
package org.domi.furnace.compat.log;

import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.Logger;
import org.apache.logging.log4j.core.LoggerContext;
import org.apache.logging.log4j.core.config.ConfigurationFactory;
import org.domi.furnace.api.internal.ServerLog;

final class Log4jCoreSetup {
    private Log4jCoreSetup() {}

    private static final String FQCN = Log4jCoreSetup.class.getName();

    static synchronized void ensure() {
        LoggerContext ctx = context();
        if (ctx == null) return;
        ServerLog.Hub hub = ServerLog.hub();
        // 허브는 서버가 멈출 때 라우터를 떼므로(시험이 서버를 다시 띄운다) 부를 때마다 다시 건다
        if (hub != null) hub.install((event, loggerName, level, message, thrown) -> route(ctx, event, loggerName, level, message, thrown));
    }

    /** 하나뿐인 log4j 문맥. 다른 설정으로 이미 켜졌으면(설정 공장 속성보다 먼저 켜진 시험 등) Furnace 설정으로 다시 짠다. */
    private static LoggerContext context() {
        if (!(LogManager.getContext(false) instanceof LoggerContext ctx)) return null;   // log4j-api 가 다른 공급자를 골랐다
        if (!(ctx.getConfiguration() instanceof FurnaceLog4jConfiguration)) {
            ConfigurationFactory.setConfigurationFactory(new FurnaceLog4jConfigurationFactory());
            ctx.setConfiguration(new FurnaceLog4jConfiguration(ctx));
        }
        return ctx;
    }

    /**
     * 서버 로그 한 줄을 log4j 루트로: Paper 처럼 문맥 필터·로거 수준(isEnabled)을 보고, 로거 설정의 필터·어펜더(서버 출력 + 플러그인 어펜더)를 지난다.
     * 서버 출력 어펜더({@link ServerOutputAppender})가 통과한 줄을 허브로 돌려 콘솔·파일에 낸다.
     */
    private static void route(LoggerContext ctx, Object event, String loggerName, String level, String message, Throwable thrown) {
        Logger l = ctx.getLogger(loggerName == null || "ROOT".equals(loggerName) ? LogManager.ROOT_LOGGER_NAME : loggerName);
        Level lv = Level.toLevel(level, Level.INFO);
        HubMessage m = new HubMessage(message, event);
        if (l.isEnabled(lv, null, m, thrown)) l.logMessage(FQCN, lv, null, m, thrown);
    }
}

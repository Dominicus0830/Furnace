package org.domi.furnace.compat.log;

import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.core.LoggerContext;
import org.apache.logging.log4j.core.config.AbstractConfiguration;
import org.apache.logging.log4j.core.config.ConfigurationSource;
import org.apache.logging.log4j.core.config.LoggerConfig;

/** Furnace 의 log4j 설정: 루트 수준 INFO(Paper log4j2.xml 과 같다), 어펜더는 서버 출력 하나. 플러그인이 루트에 필터·어펜더를 더한다. */
public final class FurnaceLog4jConfiguration extends AbstractConfiguration {

    public FurnaceLog4jConfiguration(LoggerContext ctx) {
        super(ctx, ConfigurationSource.NULL_SOURCE);
        setName("Furnace");
    }

    @Override
    protected void doConfigure() {
        ServerOutputAppender out = new ServerOutputAppender();
        out.start();
        addAppender(out);
        LoggerConfig root = getRootLogger();
        root.setLevel(Level.INFO);
        root.addAppender(out, null, null);
    }
}

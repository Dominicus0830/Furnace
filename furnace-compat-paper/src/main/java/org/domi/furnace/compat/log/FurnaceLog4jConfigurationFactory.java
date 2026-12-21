package org.domi.furnace.compat.log;

import java.net.URI;
import org.apache.logging.log4j.core.LoggerContext;
import org.apache.logging.log4j.core.config.Configuration;
import org.apache.logging.log4j.core.config.ConfigurationFactory;
import org.apache.logging.log4j.core.config.ConfigurationSource;

/** log4j 가 켜질 때(·다시 짤 때) {@link FurnaceLog4jConfiguration} 을 준다. 속성 log4j2.configurationFactory 로 고른다({@link Log4jServerBridge#prepare}). */
public final class FurnaceLog4jConfigurationFactory extends ConfigurationFactory {

    @Override
    protected String[] getSupportedTypes() { return new String[] {"*"}; }

    @Override
    public Configuration getConfiguration(LoggerContext ctx, ConfigurationSource source) { return new FurnaceLog4jConfiguration(ctx); }

    @Override
    public Configuration getConfiguration(LoggerContext ctx, String name, URI configLocation) { return new FurnaceLog4jConfiguration(ctx); }
}

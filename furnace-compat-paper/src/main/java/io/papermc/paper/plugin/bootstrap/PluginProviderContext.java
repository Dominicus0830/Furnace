package io.papermc.paper.plugin.bootstrap;

import io.papermc.paper.plugin.configuration.PluginMeta;
import java.nio.file.Path;
import net.kyori.adventure.text.logger.slf4j.ComponentLogger;

/** Paper API: 플러그인 제공자(부트스트래퍼·로더·createPlugin)에게 건네는 문맥. */
public interface PluginProviderContext {

    /** @deprecated Paper 와 같다 — {@link BootstrapContext#getPluginMeta()} 를 쓴다. */
    @Deprecated
    PluginMeta getConfiguration();

    Path getDataDirectory();

    ComponentLogger getLogger();

    /** 플러그인 jar 경로. */
    Path getPluginSource();
}

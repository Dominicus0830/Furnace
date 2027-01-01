package io.papermc.paper.plugin.provider.type;

import io.papermc.paper.plugin.configuration.PluginMeta;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import org.domi.furnace.compat.paper.CompatFormat;

/**
 * Paper {@code PluginFileType}: jar 가 어느 플러그인 형식인지 고르고 설명 파일을 읽는다. 읽는 규칙은 서버가 플러그인을 불러올 때와 같다
 * ({@link CompatFormat}). Furnace 는 paper-plugin.yml 플러그인의 설명도 {@code PluginDescriptionFile} 로 들고 있어 그것을 돌려준다.
 */
public abstract class PluginFileType<T, C extends PluginMeta> {

    private static final List<String> CONFIG_TYPES = List.of("paper-plugin.yml", "plugin.yml");

    public static final PluginFileType<?, PluginMeta> PAPER = new PluginFileType<Object, PluginMeta>("paper-plugin.yml") {};
    public static final PluginFileType<?, PluginMeta> SPIGOT = new PluginFileType<Object, PluginMeta>("plugin.yml") {};

    private final String config;

    PluginFileType(String config) { this.config = config; }

    public static List<String> getConfigTypes() { return CONFIG_TYPES; }

    /** paper-plugin.yml 을 먼저 본다. 둘 다 없으면 null. */
    public static PluginFileType<?, ?> guessType(JarFile file) {
        for (PluginFileType<?, ?> type : List.of(PAPER, SPIGOT)) {
            if (file.getJarEntry(type.config) != null) return type;
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    public C getConfig(JarFile file) throws Exception {
        JarEntry entry = file.getJarEntry(config);
        try (InputStream in = file.getInputStream(entry)) {
            return (C) CompatFormat.describe(config, new String(in.readAllBytes(), StandardCharsets.UTF_8));
        }
    }
}

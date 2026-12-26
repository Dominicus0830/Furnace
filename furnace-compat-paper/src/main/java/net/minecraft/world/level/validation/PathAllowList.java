package net.minecraft.world.level.validation;

import java.io.BufferedReader;
import java.nio.file.FileSystem;
import java.nio.file.Path;
import java.nio.file.PathMatcher;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/** 심볼릭 링크가 가리켜도 되는 자리 목록({@code allowed_symlinks.txt}, Mojang 이름). 파일 시스템마다 한 번만 짠다. */
public class PathAllowList implements PathMatcher {

    private static final org.slf4j.Logger LOGGER = org.slf4j.LoggerFactory.getLogger(PathAllowList.class);
    private static final String COMMENT_PREFIX = "#";
    private final List<ConfigEntry> entries;
    private final Map<String, PathMatcher> compiledPaths = new ConcurrentHashMap<>();

    public PathAllowList(List<ConfigEntry> allowedEntries) { this.entries = allowedEntries; }

    public PathMatcher getForFileSystem(FileSystem fileSystem) {
        return compiledPaths.computeIfAbsent(fileSystem.provider().getScheme(), scheme -> compile(fileSystem));
    }

    /** 하나라도 못 짜면 아무 자리도 허락하지 않는다(바닐라). */
    private PathMatcher compile(FileSystem fileSystem) {
        List<PathMatcher> all;
        try {
            all = entries.stream().map(e -> e.compile(fileSystem)).toList();
        } catch (Exception e) {
            LOGGER.error("Failed to compile file pattern list", e);
            return path -> false;
        }
        return path -> {
            for (PathMatcher m : all) if (m.matches(path)) return true;
            return false;
        };
    }

    @Override
    public boolean matches(Path path) { return getForFileSystem(path.getFileSystem()).matches(path); }

    public static PathAllowList readPlain(BufferedReader reader) {
        return new PathAllowList(reader.lines().flatMap(line -> ConfigEntry.parse(line).stream()).toList());
    }

    /** 한 줄: {@code [glob]무늬}·{@code [regex]무늬}·{@code [prefix]앞머리}, 앞에 아무것도 없으면 앞머리. */
    public record ConfigEntry(EntryType type, String pattern) {

        public PathMatcher compile(FileSystem fileSystem) { return type().compile(fileSystem, pattern); }

        static Optional<ConfigEntry> parse(String line) {
            if (line.isBlank() || line.startsWith(COMMENT_PREFIX)) return Optional.empty();
            if (!line.startsWith("[")) return Optional.of(prefix(line));
            int end = line.indexOf(']', 1);
            if (end == -1) throw new IllegalArgumentException("Unterminated type in line '" + line + "'");
            String kind = line.substring(1, end), contents = line.substring(end + 1);
            return Optional.of(switch (kind) {
                case "glob" -> glob(contents);
                case "regex" -> regex(contents);
                case "prefix" -> prefix(contents);
                default -> throw new IllegalArgumentException("Unsupported definition type in line '" + line + "'");
            });
        }

        static ConfigEntry glob(String pattern) { return new ConfigEntry(EntryType.FILESYSTEM, "glob:" + pattern); }

        static ConfigEntry regex(String pattern) { return new ConfigEntry(EntryType.FILESYSTEM, "regex:" + pattern); }

        static ConfigEntry prefix(String prefix) { return new ConfigEntry(EntryType.PREFIX, prefix); }
    }

    @FunctionalInterface
    public interface EntryType {
        EntryType FILESYSTEM = FileSystem::getPathMatcher;
        EntryType PREFIX = (fileSystem, prefix) -> path -> path.toString().startsWith(prefix);

        PathMatcher compile(FileSystem fileSystem, String pattern);
    }
}

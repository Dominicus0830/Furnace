// 바닐라 DirectoryValidator·PathAllowList: 월드 폴더 안의 심볼릭 링크는 allowed_symlinks.txt 가 허락한 곳만 가리킬 수 있다.
// 허락하지 않은 링크가 하나라도 있으면 그 월드를 열지 않는다. 월드 폴더 자체가 링크인 것은 괜찮다.
package org.domi.furnace.server.world.storage;

import java.io.IOException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.PathMatcher;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@org.domi.furnace.server.VanillaPort({"net.minecraft.world.level.validation.DirectoryValidator", "net.minecraft.world.level.validation.PathAllowList",
        "net.minecraft.world.level.validation.ContentValidationException"})
public final class SymlinkCheck {

    private static final Logger log = LoggerFactory.getLogger(SymlinkCheck.class);
    /** 허락 목록 파일(월드 폴더들이 있는 곳). 줄마다 앞부분이 같은 경로, 또는 [prefix]·[glob]·[regex]. # 은 주석. */
    public static final String ALLOW_FILE = "allowed_symlinks.txt";

    /** 바닐라 ForbiddenSymlinkInfo. */
    public record Forbidden(Path link, Path target) {}

    /** 바닐라 ContentValidationException. */
    public static final class ForbiddenSymlinksException extends IOException {
        private ForbiddenSymlinksException(Path dir, List<Forbidden> found) {
            super("Failed to validate '" + dir + "'. Found forbidden symlinks: "
                    + found.stream().map(f -> f.link() + "->" + f.target()).collect(Collectors.joining(", ")));
        }
    }

    private final List<PathMatcher> allowed;

    private SymlinkCheck(List<PathMatcher> allowed) { this.allowed = allowed; }

    /** LevelStorageSource.parseValidator: 파일이 없거나 못 읽으면 모든 링크를 막는다. */
    public static SymlinkCheck read(Path file) {
        if (Files.exists(file)) {
            try {
                List<PathMatcher> list = new ArrayList<>();
                for (String line : Files.readAllLines(file)) {
                    PathMatcher m = parse(file, line);
                    if (m != null) list.add(m);
                }
                return new SymlinkCheck(list);
            } catch (Exception e) {
                log.error("Failed to parse {}, disallowing all symbolic links", ALLOW_FILE, e);
            }
        }
        return new SymlinkCheck(List.of());
    }

    private static PathMatcher parse(Path file, String line) {
        if (line.isBlank() || line.startsWith("#")) return null;
        if (!line.startsWith("[")) return prefix(line);
        int end = line.indexOf(']', 1);
        if (end == -1) throw new IllegalArgumentException("Unterminated type in line '" + line + "'");
        String type = line.substring(1, end), pattern = line.substring(end + 1);
        return switch (type) {
            case "glob", "regex" -> file.getFileSystem().getPathMatcher(type + ":" + pattern);
            case "prefix" -> prefix(pattern);
            default -> throw new IllegalArgumentException("Unsupported definition type in line '" + line + "'");
        };
    }

    private static PathMatcher prefix(String p) { return path -> path.toString().startsWith(p); }

    /** LevelStorageSource.validateAndCreateAccess 의 검사: 월드 폴더를 열기 전에. 아직 없는 폴더는 통과. */
    public static void requireValid(Path worldDir) throws IOException {
        Path parent = worldDir.toAbsolutePath().getParent();
        List<Forbidden> found = (parent == null ? new SymlinkCheck(List.of()) : read(parent.resolve(ALLOW_FILE))).validateSave(worldDir);
        if (!found.isEmpty()) throw new ForbiddenSymlinksException(worldDir, found);
    }

    /** DirectoryValidator.validateSave(dir, true): 폴더 안의 막힌 링크들. */
    public List<Forbidden> validateSave(Path dir) throws IOException {
        List<Forbidden> found = new ArrayList<>();
        BasicFileAttributes attrs;
        try {
            attrs = Files.readAttributes(dir, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
        } catch (NoSuchFileException e) {
            return found;
        }
        if (attrs.isRegularFile() || attrs.isOther()) throw new IOException("Path " + dir + " is not a directory");
        Path root = attrs.isSymbolicLink() ? dir.resolveSibling(Files.readSymbolicLink(dir)) : dir;
        Files.walkFileTree(root, new SimpleFileVisitor<>() {
            private void check(Path p, BasicFileAttributes a) throws IOException {
                if (!a.isSymbolicLink()) return;
                Path target = Files.readSymbolicLink(p);
                for (PathMatcher m : allowed) if (m.matches(target)) return;
                found.add(new Forbidden(p, target));
            }

            @Override
            public FileVisitResult preVisitDirectory(Path p, BasicFileAttributes a) throws IOException {
                check(p, a);
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFile(Path p, BasicFileAttributes a) throws IOException {
                check(p, a);
                return FileVisitResult.CONTINUE;
            }
        });
        return found;
    }
}

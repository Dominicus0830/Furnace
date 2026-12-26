package org.domi.furnace.server.data;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.MalformedURLException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import org.domi.furnace.api.GameVersion;

/**
 * 내장 자원 읽기. Mojang 원본과 같은 파일(구조물·월드젠 데이터 팩·영어 언어 파일)은 배포 jar 에 싣지 않고,
 * 첫 기동 때 받은 바닐라 서버 jar 에서 푼 폴더({@link VanillaData})에서 읽는다.
 * 클래스패스에 있으면(개발 실행·시험) 그것이 먼저다.
 */
public final class BuiltinResources {

    private static final String WORLDGEN = "worldgen/" + GameVersion.RESOURCE_TAG + "/";
    private static volatile Path vanillaRoot;
    private static volatile Path tablesRoot;

    private BuiltinResources() {}

    static void install(Path root) {
        vanillaRoot = root;
    }

    static void installTables(Path root) {
        tablesRoot = root;
    }

    /** 첫 기동에 만든 표 폴더. 표를 실은 빌드면 null. */
    public static Path tablesRoot() {
        return tablesRoot;
    }

    /** 배포 jar 가 아니라서 바닐라 파일이 클래스패스에 들어 있는가. */
    public static boolean bundled() {
        return BuiltinResources.class.getClassLoader().getResource("lang/en_us.json") != null;
    }

    /** 자원이 없으면 null. */
    public static InputStream stream(String resource) {
        InputStream in = BuiltinResources.class.getClassLoader().getResourceAsStream(resource);
        if (in != null) return in;
        Path file = extracted(resource);
        if (file == null || !Files.isRegularFile(file)) return null;
        try {
            return Files.newInputStream(file);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** 파일이나 폴더의 URL, 없으면 null. */
    public static URL url(String resource) {
        URL url = BuiltinResources.class.getClassLoader().getResource(resource);
        if (url != null) return url;
        Path file = extracted(resource);
        if (file == null || !Files.exists(file)) return null;
        try {
            return file.toUri().toURL();
        } catch (MalformedURLException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** 내장 자원 이름에 맞는 바닐라 서버 jar 안 경로. 바닐라 파일이 아닌 자원은 null. */
    static String vanillaPath(String resource) {
        if (resource.equals("lang/en_us.json")) return "assets/minecraft/lang/en_us.json";
        if (!resource.startsWith(WORLDGEN)) return null;
        String rest = resource.substring(WORLDGEN.length());
        if (rest.startsWith("structure_set_") && rest.endsWith(".json"))
            return "data/minecraft/worldgen/structure_set/" + rest.substring("structure_set_".length());
        int slash = rest.indexOf('/');
        String head = slash < 0 ? rest : rest.substring(0, slash);
        return switch (head) {
            case "structure" -> "data/minecraft/structures" + rest.substring("structure".length());   // 1.20.1 은 폴더 이름이 복수형
            case "tags" -> "data/minecraft/" + rest;
            case "noise", "density_function", "noise_settings", "configured_carver" -> "data/minecraft/worldgen/" + rest;
            case "worldgen" -> "data/minecraft/" + rest;
            default -> null;
        };
    }

    /** 첫 기동에 만든 표가 먼저, 그다음 바닐라 jar 에서 푼 파일. */
    private static Path extracted(String resource) {
        Path tables = tablesRoot;
        if (tables != null && Files.isRegularFile(tables.resolve(resource))) return tables.resolve(resource);
        Path root = vanillaRoot;
        String path = vanillaPath(resource);
        return root == null || path == null ? null : root.resolve(path);
    }
}

// 월드젠 레지스트리(설정된 지형지물·배치된 지형지물·구조물·설정된 카버·바이옴) 항목 목록·JSON 글 — 클래스패스 worldgen JSON 에서 처음 물을 때 한 번 만든다(NMS 호환 shim 용).
package org.domi.furnace.server.world.gen;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;
import org.domi.furnace.server.data.ResourceId;

public final class WorldgenIndex {

    private static final String BASE = "worldgen/1.21.1/worldgen/";
    // 설정된 카버는 노이즈·밀도 함수처럼 worldgen/ 밖(서버 카버 OverworldCarvers 가 읽는 자리)
    private static final Map<String, String> DIRS = Map.of(
            "minecraft:worldgen/configured_feature", BASE + "configured_feature",
            "minecraft:worldgen/placed_feature", BASE + "placed_feature",
            "minecraft:worldgen/structure", BASE + "structure",
            "minecraft:worldgen/configured_carver", "worldgen/1.21.1/configured_carver",
            "minecraft:worldgen/biome", BASE + "biome",
            "minecraft:worldgen/processor_list", BASE + "processor_list");
    private static final Map<String, Map<String, String>> CACHE = new ConcurrentHashMap<>();

    private WorldgenIndex() {}

    /** 데이터 팩이 바꾸는 종류. 지형지물은 내장 것이 이긴다(생성기가 바닐라 지형지물 덮어쓰기를 읽지 않는다 — WorldgenData). */
    private static WorldgenPacks.Kind packKind(String registry) {
        return switch (registry) {
            case "minecraft:worldgen/structure" -> WorldgenPacks.Kind.STRUCTURE;
            case "minecraft:worldgen/processor_list" -> WorldgenPacks.Kind.PROCESSOR_LIST;
            case "minecraft:worldgen/placed_feature" -> WorldgenPacks.Kind.PLACED_FEATURE;
            case "minecraft:worldgen/configured_feature" -> WorldgenPacks.Kind.CONFIGURED_FEATURE;
            default -> null;
        };
    }

    private static boolean builtinWins(WorldgenPacks.Kind k) {
        return k == WorldgenPacks.Kind.PLACED_FEATURE || k == WorldgenPacks.Kind.CONFIGURED_FEATURE;
    }

    /**
     * 항목 id("minecraft:oak") → configured_feature·structure 는 "type", placed_feature 는 가리키는 configured_feature id(직접 적었으면 빈 문자열). id 순.
     * 모르는 레지스트리면 빈 맵.
     */
    public static Map<String, String> entries(String registry) {
        String dir = DIRS.get(registry);
        if (dir == null) return Map.of();
        Map<String, String> builtin = CACHE.computeIfAbsent(dir, WorldgenIndex::load);
        WorldgenPacks packs = WorldgenPacks.current();
        WorldgenPacks.Kind kind = packKind(registry);
        if (kind == null || !packs.active()) return builtin;
        Map<ResourceId, String> all = new java.util.TreeMap<>(WorldgenPacks.FILE_ORDER);
        builtin.forEach((id, v) -> {
            ResourceId rid = ResourceId.parse(id);
            if (builtinWins(kind) || !packs.hidesBuiltin(kind, rid)) all.put(rid, v);
        });
        for (WorldgenPacks.Item it : packs.items(kind).values()) {
            if (builtinWins(kind) && all.containsKey(it.id())) continue;
            all.put(it.id(), field(it.json(), kind == WorldgenPacks.Kind.PLACED_FEATURE ? "feature" : "type"));
        }
        Map<String, String> out = new LinkedHashMap<>();
        all.forEach((id, v) -> out.put(id.toString(), v));
        return Collections.unmodifiableMap(out);
    }

    /**
     * 항목 하나의 JSON 글(서버 생성기가 읽는 내장 1.21.1 데이터 그대로, 데이터 팩 항목이면 그것). 레지스트리는 DIRS 의 것(설정된·배치된 지형지물·구조물·카버·바이옴·처리 목록).
     * 모르는 레지스트리·없는 항목이면 null.
     */
    public static String json(String registry, String id) {
        String dir = DIRS.get(registry);
        if (dir == null || id == null) return null;
        WorldgenPacks packs = WorldgenPacks.current();
        WorldgenPacks.Kind kind = packKind(registry);
        if (kind != null && packs.active()) {
            ResourceId rid = ResourceId.tryParse(id);
            WorldgenPacks.Item it = rid == null ? null : packs.item(kind, rid);
            if (it != null && !(builtinWins(kind) && CACHE.computeIfAbsent(dir, WorldgenIndex::load).containsKey(rid.toString()))) return it.json().toString();
            if (rid != null && !builtinWins(kind) && packs.hidesBuiltin(kind, rid)) return null;
        }
        int colon = id.indexOf(':');
        if (colon >= 0 && !id.startsWith("minecraft:")) return null;   // 내장 데이터는 minecraft 이름뿐
        String path = colon >= 0 ? id.substring(colon + 1) : id;
        try (var in = WorldgenIndex.class.getClassLoader().getResourceAsStream(dir + "/" + path + ".json")) {
            return in == null ? null : new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException ex) {
            throw new java.io.UncheckedIOException(ex);
        }
    }

    private static Map<String, String> load(String dir) {
        ClassLoader cl = WorldgenIndex.class.getClassLoader();
        List<String> ids = listIds(cl, dir);
        Collections.sort(ids);
        Map<String, String> out = new LinkedHashMap<>();
        for (String id : ids) {
            try (var in = cl.getResourceAsStream(dir + "/" + id + ".json")) {
                if (in == null) continue;
                try (Reader r = new InputStreamReader(in, StandardCharsets.UTF_8)) {
                    JsonElement e = JsonParser.parseReader(r);
                    out.put("minecraft:" + id, dir.endsWith("/biome") ? "" : field(e, dir.endsWith("/placed_feature") ? "feature" : "type"));
                }
            } catch (IOException ex) {
                throw new java.io.UncheckedIOException(ex);
            }
        }
        return Collections.unmodifiableMap(out);
    }

    private static String field(JsonElement e, String name) {
        if (!e.isJsonObject()) return "";
        JsonObject o = e.getAsJsonObject();
        JsonElement v = o.get(name);
        return v != null && v.isJsonPrimitive() ? v.getAsString() : "";
    }

    /** 폴더 아래 모든 .json 의 폴더 기준 경로(확장자 없이, 예 "oak", "ore/x"). 폴더 파일이든 jar 안이든 읽는다. */
    static List<String> listIds(ClassLoader cl, String resourceDir) {
        URL url = cl.getResource(resourceDir);
        if (url == null) return new ArrayList<>();
        try {
            URI uri = url.toURI();
            if ("jar".equals(uri.getScheme())) {
                FileSystem fs;
                try {
                    fs = FileSystems.newFileSystem(uri, Map.of());
                } catch (java.nio.file.FileSystemAlreadyExistsException ex) {
                    fs = FileSystems.getFileSystem(uri);
                }
                return walk(fs.getPath(resourceDir.startsWith("/") ? resourceDir : "/" + resourceDir));
            }
            return walk(Path.of(uri));
        } catch (URISyntaxException | IOException ex) {
            throw new IllegalStateException("could not read the worldgen list: " + resourceDir, ex);
        }
    }

    private static List<String> walk(Path root) throws IOException {
        List<String> out = new ArrayList<>();
        try (Stream<Path> s = Files.walk(root)) {
            s.filter(Files::isRegularFile).filter(p -> p.toString().endsWith(".json")).forEach(p -> {
                String rel = root.relativize(p).toString().replace('\\', '/');
                out.add(rel.substring(0, rel.length() - 5));
            });
        }
        return out;
    }
}

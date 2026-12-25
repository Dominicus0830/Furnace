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

    private static final String BASE = "worldgen/" + org.domi.furnace.api.GameVersion.RESOURCE_TAG + "/worldgen/";
    // 설정된 카버는 노이즈·밀도 함수처럼 worldgen/ 밖(서버 카버 OverworldCarvers 가 읽는 자리)
    private static final Map<String, String> DIRS = Map.ofEntries(
            Map.entry("minecraft:worldgen/configured_feature", BASE + "configured_feature"),
            Map.entry("minecraft:worldgen/placed_feature", BASE + "placed_feature"),
            Map.entry("minecraft:worldgen/structure", BASE + "structure"),
            Map.entry("minecraft:worldgen/structure_set", BASE + "structure_set"),
            Map.entry("minecraft:worldgen/configured_carver", "worldgen/" + org.domi.furnace.api.GameVersion.RESOURCE_TAG + "/configured_carver"),
            Map.entry("minecraft:worldgen/biome", BASE + "biome"),
            Map.entry("minecraft:worldgen/processor_list", BASE + "processor_list"),
            Map.entry("minecraft:worldgen/template_pool", BASE + "template_pool"),
            Map.entry("minecraft:worldgen/noise", "worldgen/" + org.domi.furnace.api.GameVersion.RESOURCE_TAG + "/noise"),
            Map.entry("minecraft:worldgen/density_function", "worldgen/" + org.domi.furnace.api.GameVersion.RESOURCE_TAG + "/density_function"),
            Map.entry("minecraft:worldgen/noise_settings", "worldgen/" + org.domi.furnace.api.GameVersion.RESOURCE_TAG + "/noise_settings"));
    /** 바닐라 바이옴 매개변수 목록 둘 — 정의가 코드에 든 프리셋 이름 하나뿐이다(값은 biome_parameters*.json). */
    private static final String PARAMETER_LIST = "minecraft:worldgen/multi_noise_biome_source_parameter_list";
    private static final Map<String, String> PARAMETER_LISTS = Collections.unmodifiableMap(new java.util.TreeMap<>(Map.of("minecraft:nether", "", "minecraft:overworld", "")));

    private static final Map<String, Map<String, String>> CACHE = new ConcurrentHashMap<>();

    private WorldgenIndex() {}

    /** 데이터 팩이 바꾸는 종류(생성기와 같이 팩 것이 내장 것보다 먼저다 — WorldgenData). */
    private static WorldgenPacks.Kind packKind(String registry) {
        return switch (registry) {
            case "minecraft:worldgen/structure" -> WorldgenPacks.Kind.STRUCTURE;
            case "minecraft:worldgen/structure_set" -> WorldgenPacks.Kind.STRUCTURE_SET;
            case "minecraft:worldgen/template_pool" -> WorldgenPacks.Kind.TEMPLATE_POOL;
            case "minecraft:worldgen/processor_list" -> WorldgenPacks.Kind.PROCESSOR_LIST;
            case "minecraft:worldgen/placed_feature" -> WorldgenPacks.Kind.PLACED_FEATURE;
            case "minecraft:worldgen/configured_feature" -> WorldgenPacks.Kind.CONFIGURED_FEATURE;
            case "minecraft:worldgen/configured_carver" -> WorldgenPacks.Kind.CONFIGURED_CARVER;
            case "minecraft:worldgen/biome" -> WorldgenPacks.Kind.BIOME;
            case "minecraft:worldgen/noise" -> WorldgenPacks.Kind.NOISE;
            case "minecraft:worldgen/density_function" -> WorldgenPacks.Kind.DENSITY_FUNCTION;
            case "minecraft:worldgen/noise_settings" -> WorldgenPacks.Kind.NOISE_SETTINGS;
            case PARAMETER_LIST -> WorldgenPacks.Kind.PARAMETER_LIST;
            default -> null;
        };
    }

    /**
     * 항목 id("minecraft:oak") → configured_feature·structure 는 "type", placed_feature 는 가리키는 configured_feature id(직접 적었으면 빈 문자열). id 순.
     * 모르는 레지스트리면 빈 맵.
     */
    public static Map<String, String> entries(String registry) {
        String dir = DIRS.get(registry);
        if (dir == null && !registry.equals(PARAMETER_LIST)) return Map.of();
        Map<String, String> builtin = dir == null ? PARAMETER_LISTS : CACHE.computeIfAbsent(dir, WorldgenIndex::load);
        WorldgenPacks packs = WorldgenPacks.current();
        WorldgenPacks.Kind kind = packKind(registry);
        if (kind == null || !packs.active()) return builtin;
        Map<ResourceId, String> all = new java.util.TreeMap<>(WorldgenPacks.FILE_ORDER);
        builtin.forEach((id, v) -> {
            ResourceId rid = ResourceId.parse(id);
            if (!packs.hidesBuiltin(kind, rid)) all.put(rid, v);
        });
        for (WorldgenPacks.Item it : packs.items(kind).values()) {
            all.put(it.id(), kind == WorldgenPacks.Kind.BIOME ? "" : field(it.json(), kind == WorldgenPacks.Kind.PLACED_FEATURE ? "feature" : "type"));
        }
        Map<String, String> out = new LinkedHashMap<>();
        all.forEach((id, v) -> out.put(id.toString(), v));
        return Collections.unmodifiableMap(out);
    }

    /**
     * 항목 하나의 JSON 글(서버 생성기가 읽는 내장 1.21.1 데이터 그대로, 데이터 팩 항목이면 그것). 레지스트리는 DIRS 의 것(설정된·배치된 지형지물·구조물·구조물 묶음·카버·바이옴·처리 목록·조각 목록·노이즈·밀도 함수·노이즈 설정·바이옴 매개변수 목록).
     * 모르는 레지스트리·없는 항목이면 null.
     */
    public static String json(String registry, String id) {
        String dir = DIRS.get(registry);
        if (dir == null && !PARAMETER_LIST.equals(registry) || id == null) return null;
        WorldgenPacks packs = WorldgenPacks.current();
        WorldgenPacks.Kind kind = packKind(registry);
        if (kind != null && packs.active()) {
            ResourceId rid = ResourceId.tryParse(id);
            WorldgenPacks.Item it = rid == null ? null : packs.item(kind, rid);
            if (it != null) return it.json().toString();
            if (rid != null && packs.hidesBuiltin(kind, rid)) return null;
        }
        int colon = id.indexOf(':');
        if (colon >= 0 && !id.startsWith("minecraft:")) return null;   // 내장 데이터는 minecraft 이름뿐
        String path = colon >= 0 ? id.substring(colon + 1) : id;
        if (dir == null) return PARAMETER_LISTS.containsKey("minecraft:" + path) ? "{\"preset\":\"minecraft:" + path + "\"}" : null;
        try (var in = org.domi.furnace.server.data.BuiltinResources.stream(dir + "/" + path + ".json")) {
            return in == null ? null : new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException ex) {
            throw new java.io.UncheckedIOException(ex);
        }
    }

    private static Map<String, String> load(String dir) {
        List<String> ids = listIds(dir);
        Collections.sort(ids);
        Map<String, String> out = new LinkedHashMap<>();
        for (String id : ids) {
            try (var in = org.domi.furnace.server.data.BuiltinResources.stream(dir + "/" + id + ".json")) {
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
    static List<String> listIds(String resourceDir) {
        URL url = org.domi.furnace.server.data.BuiltinResources.url(resourceDir);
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

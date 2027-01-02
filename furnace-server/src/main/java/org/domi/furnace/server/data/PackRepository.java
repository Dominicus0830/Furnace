// 팩 저장소(바닐라 PackRepository + ServerPacksSource + FolderRepositorySource).
//  - vanilla: 첫 실행 때 풀어 둔 바닐라 데이터(내장 메타데이터: 설명 dataPack.vanilla.description, 형식 48, 기능 vanilla), 아래쪽.
//  - 기능 팩: 바닐라 데이터의 data/minecraft/datapacks/<이름>(bundle·trade_rebalance), id = 이름, 위쪽, 새로 보여도 자동으로 켜지지 않음.
//  - 월드 팩: <월드>/datapacks/ 의 폴더(pack.mcmeta 있음)·.zip, id = "file/<파일 이름>", 위쪽.
//  - 플러그인 팩(Furnace): 플러그인이 데이터 팩 찾기 훅으로 알린 jar 안 폴더, id = "plugin/<namespace>/<id>", 위쪽, 월드 팩처럼 자동으로 켜짐.
package org.domi.furnace.server.data;

import org.domi.furnace.api.GameVersion;
import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.zip.ZipFile;
import org.domi.furnace.api.text.Text;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.domi.furnace.server.VanillaPort;

@VanillaPort({"net.minecraft.server.packs.repository.PackRepository", "net.minecraft.server.packs.repository.ServerPacksSource", "net.minecraft.server.packs.repository.FolderRepositorySource"})
public final class PackRepository {

    private static final Logger log = LoggerFactory.getLogger("Furnace");

    /** 1.21.1 데이터 팩 형식(version.json pack_version.data). */
    public static final int DATA_PACK_FORMAT = GameVersion.PACK_FORMAT_DATA;
    /** 이 서버의 데이터 팩 형식. 작은 번호는 1.21.10 의 version.json 이 0 이다(data_minor). */
    public static final PackMetadata.Format CURRENT_FORMAT = new PackMetadata.Format(DATA_PACK_FORMAT, 0);
    public static final String VANILLA = "vanilla";

    private final Path vanillaRoot;   // null 이면 vanilla 팩 없음(테스트)
    private final Path worldPacks;    // null 이면 월드 팩 없음
    /** 찾을 때마다 부르는 플러그인 팩 목록(없으면 null). */
    private volatile java.util.function.Supplier<List<JarPack>> pluginPacks;

    /** jar(zip) 안 폴더 하나로 된 팩. prefix 는 "" 이거나 '/' 로 끝난다. */
    public record JarPack(String id, Text title, Path jar, String prefix) {}
    private volatile Consumer<org.domi.furnace.api.datapack.DatapackDiscovery> discoveryHook;
    private Map<String, Pack> available = Map.of();
    private List<Pack> selected = List.of();

    public PackRepository(Path vanillaRoot, Path worldPacks) {
        this.vanillaRoot = vanillaRoot;
        this.worldPacks = worldPacks;
    }

    /** 월드 데이터 팩 폴더(바닐라 LevelResource.DATAPACK_DIR, "<월드>/datapacks"). 없으면 null(시험). */
    public Path worldPacksDir() { return worldPacks; }

    /** 플러그인 팩 공급자를 단다(다음 reload 부터 반영). */
    public void pluginPacks(java.util.function.Supplier<List<JarPack>> supplier) { this.pluginPacks = supplier; }

    /** 플러그인 형식의 팩 찾기 훅을 단다(다른 팩을 다 찾은 뒤에 부른다). */
    public void discoveryHook(Consumer<org.domi.furnace.api.datapack.DatapackDiscovery> hook) { this.discoveryHook = hook; }

    /** 플러그인·API 에 보이는 팩 사본. */
    public static org.domi.furnace.api.datapack.DataPacks.Pack view(Pack p, boolean enabled) {
        return new org.domi.furnace.api.datapack.DataPacks.Pack(p.id(), p.title(), p.description(), p.required(),
                org.domi.furnace.api.datapack.DataPacks.Compatibility.valueOf(p.compatibility().name()), Set.copyOf(p.requestedFeatures()),
                org.domi.furnace.api.datapack.DataPacks.Source.valueOf(p.source().name()), enabled, p.chatLink(enabled),
                p.metadata().formats().min().major(), p.metadata().formats().min().major(), p.metadata().formats().max().major());
    }

    /** 다시 찾는다(선택은 id 로 유지). */
    public synchronized void reload() {
        List<String> keep = selected.stream().map(Pack::id).toList();
        available = discover();
        selected = rebuildSelected(keep);
    }

    public synchronized void setSelected(Collection<String> ids) { selected = rebuildSelected(ids); }

    public synchronized boolean addPack(String id) {
        Pack p = available.get(id);
        if (p == null || selected.contains(p)) return false;
        List<Pack> l = new ArrayList<>(selected);
        l.add(p);
        selected = List.copyOf(l);
        return true;
    }

    public synchronized boolean removePack(String id) {
        Pack p = available.get(id);
        if (p == null || !selected.contains(p)) return false;
        List<Pack> l = new ArrayList<>(selected);
        l.remove(p);
        selected = List.copyOf(l);
        return true;
    }

    public synchronized Collection<String> availableIds() { return available.keySet(); }

    public synchronized Collection<Pack> available() { return available.values(); }

    public synchronized List<Pack> selected() { return selected; }

    public synchronized List<String> selectedIds() { return selected.stream().map(Pack::id).toList(); }

    public synchronized Pack pack(String id) { return available.get(id); }

    public synchronized boolean isAvailable(String id) { return available.containsKey(id); }

    /** 켜진 팩들이 요구하는 기능 플래그의 합. */
    public synchronized Set<String> requestedFeatures() {
        Set<String> s = new LinkedHashSet<>();
        for (Pack p : selected) s.addAll(p.requestedFeatures());
        return s;
    }

    /** 켜진 팩들의 메타데이터(아래→위). */
    public synchronized List<PackMetadata> selectedMetadata() { return selected.stream().map(Pack::metadata).toList(); }

    /** 켜진 팩들로 리소스 매니저를 연다(호출자가 닫는다). */
    public synchronized ResourceManager openResourceManager() { return new ResourceManager(openSelected(), selectedMetadata()); }

    /** 켜진 팩들을 아래→위 순서로 연다(호출자가 닫는다). */
    public synchronized List<PackResources> openSelected() { return selected.stream().map(Pack::open).toList(); }

    private List<Pack> rebuildSelected(Collection<String> ids) {
        List<Pack> l = new ArrayList<>();
        for (String id : ids) {
            Pack p = available.get(id);
            if (p != null && !l.contains(p)) l.add(p);
        }
        for (Pack p : available.values()) if (p.required() && !l.contains(p)) Pack.insert(l, p, false);
        return List.copyOf(l);
    }

    // ------------------------------------------------------------------ 찾기

    private Map<String, Pack> discover() {
        Map<String, Pack> out = new TreeMap<>();
        Pack paper = paperPack();
        if (paper != null) out.put(paper.id(), paper);
        if (vanillaRoot != null) {
            Pack v = vanillaPack();
            if (v != null) out.put(v.id(), v);
            Path features = vanillaRoot.resolve("data/minecraft/datapacks");
            discoverFolder(features, name -> name, Pack.Source.FEATURE, out);
        }
        if (worldPacks != null) {
            try {
                Files.createDirectories(worldPacks);
            } catch (IOException e) {
                log.warn("Failed to list packs in {}", worldPacks, e);
            }
            discoverFolder(worldPacks, name -> "file/" + name, Pack.Source.WORLD, out);
        }
        var plugins = pluginPacks;
        if (plugins != null) {
            for (JarPack jp : plugins.get()) {
                Pack pack = create(jp.id(), jp.title(), Pack.Source.PLUGIN, overlays -> openZip(jp.id(), jp.jar(), jp.prefix(), overlays));
                if (pack != null && out.putIfAbsent(jp.id(), pack) != null) log.warn("Duplicate pack id {}, ignoring", jp.id());
            }
        }
        var hook = discoveryHook;
        if (hook != null) hook.accept(new Discovery(out));
        return out;
    }

    /** Paper 내장 데이터 팩 id. */
    public static final String PAPER = "paper";

    /**
     * Paper 내장 데이터 팩(Paper ServerPacksSource.createBuiltinPack "paper"): 늘 켜지고(required) 맨 위에 고정, 제목은 글자 그대로 "paper".
     * 내용은 채팅 타입 paper:raw 하나 — 플러그인이 채팅 렌더러를 바꾼 채팅을 Paper 처럼 서명 채팅으로 보낼 때 쓴다(내용만, "%s").
     */
    private static Pack paperPack() {
        java.nio.charset.Charset utf8 = java.nio.charset.StandardCharsets.UTF_8;
        Map<String, byte[]> files = Map.of(
                "pack.mcmeta", """
                        {
                            "pack": {
                                "description": "Built-in Paper Datapack",
                                "min_format": %1$d,
                                "max_format": %1$d
                            }
                        }""".formatted(DATA_PACK_FORMAT).getBytes(utf8),
                "data/paper/chat_type/raw.json", """
                        {
                            "chat": {
                                "parameters": [
                                    "content"
                                ],
                                "translation_key": "%s"
                            },
                            "narration": {
                                "parameters": [
                                    "content"
                                ],
                                "translation_key": "%s"
                            }
                        }""".getBytes(utf8));
        Function<List<String>, PackResources> opener = overlays -> new PackResources.MemoryPack(PAPER, files);
        try (PackResources r = opener.apply(List.of())) {
            PackMetadata meta = PackMetadata.read(PAPER, r.getRootResource("pack.mcmeta"), log);
            if (meta == null) return null;
            Pack.Compatibility compat = Pack.Compatibility.of(meta.formats(), CURRENT_FORMAT);
            return new Pack(PAPER, Text.text(PAPER), Pack.Source.BUILT_IN, meta, compat, true, Pack.Position.TOP, true, opener);
        } catch (Exception e) {
            log.warn("Failed to read pack {} metadata", PAPER, e);
            return null;
        }
    }

    private Pack vanillaPack() {
        PackMetadata meta = new PackMetadata(Text.translatable("dataPack.vanilla.description"),
            new PackMetadata.FormatRange(CURRENT_FORMAT, CURRENT_FORMAT), Set.of(FeatureFlags.VANILLA), List.of(), List.of());
        Path root = vanillaRoot;
        return new Pack(VANILLA, Text.translatable("dataPack.vanilla.name"), Pack.Source.BUILT_IN, meta,
            Pack.Compatibility.COMPATIBLE, false, Pack.Position.BOTTOM, false, overlays -> new PackResources.PathPack(VANILLA, root));
    }

    /** 폴더 안의 팩들(바닐라 FolderRepositorySource.discoverPacks). */
    private void discoverFolder(Path dir, Function<String, String> idOf, Pack.Source source, Map<String, Pack> out) {
        if (!Files.isDirectory(dir)) return;
        try (DirectoryStream<Path> s = Files.newDirectoryStream(dir)) {
            for (Path p : s) {
                String fileName = p.getFileName().toString();
                Function<List<String>, PackResources> opener;
                if (Files.isDirectory(p) && Files.isRegularFile(p.resolve("pack.mcmeta"))) {
                    String id = idOf.apply(fileName);
                    opener = overlays -> openFolder(id, p, overlays);
                } else if (Files.isRegularFile(p) && fileName.endsWith(".zip")) {
                    String id = idOf.apply(fileName);
                    opener = overlays -> openZip(id, p, "", overlays);
                } else {
                    log.info("Found non-pack entry '{}', ignoring", p);
                    continue;
                }
                String id = idOf.apply(fileName);
                // 기능 팩은 이름 그대로가 제목(바닐라 ServerPacksSource.getPackTitle), 월드 팩은 파일 이름.
                Pack pack = create(id, Text.text(fileName), source, opener);
                if (pack != null) out.put(id, pack);
            }
        } catch (IOException e) {
            log.warn("Failed to list packs in {}", dir, e);
        }
    }

    private static PackResources openFolder(String id, Path root, List<String> overlays) {
        PackResources main = new PackResources.PathPack(id, root);
        if (overlays.isEmpty()) return main;
        List<PackResources> o = new ArrayList<>();
        for (String d : overlays) o.add(new PackResources.PathPack(id, root.resolve(d)));
        return new PackResources.Composite(main, o);
    }

    private static PackResources openZip(String id, Path file, String prefix, List<String> overlays) {
        try {
            ZipFile zip = new ZipFile(file.toFile());
            PackResources main = new PackResources.ZipPack(id, zip, prefix);
            if (overlays.isEmpty()) return main;
            List<PackResources> o = new ArrayList<>();
            for (String d : overlays) o.add(new PackResources.ZipPack(id, zip, prefix + d + "/"));
            return new PackResources.Composite(main, o);
        } catch (IOException e) {
            throw new java.io.UncheckedIOException("pack " + id + " cannot be opened", e);
        }
    }

    /** 바닐라 Pack.readPackMetadata — 메타데이터가 없거나 읽지 못하면 null(경고). */
    private static Pack create(String id, Text title, Pack.Source source, Function<List<String>, PackResources> opener) {
        return create(id, title, source, false, Pack.Position.TOP, false, opener);
    }

    /** {@link DatapackDiscovery} — Paper 처럼 지금까지 찾은 표를 그대로 고친다(같은 이름은 덮는다). */
    private record Discovery(Map<String, Pack> found) implements org.domi.furnace.api.datapack.DatapackDiscovery {

        @Override
        public Map<String, org.domi.furnace.api.datapack.DataPacks.Pack> discovered() {
            var copy = new java.util.LinkedHashMap<String, org.domi.furnace.api.datapack.DataPacks.Pack>();
            found.forEach((id, p) -> copy.put(id, view(p, false)));
            return copy;
        }

        @Override
        public boolean remove(String id) { return found.remove(id) != null; }

        @Override
        public org.domi.furnace.api.datapack.DataPacks.Pack add(String id, Text title, Path path, boolean required, boolean top, boolean fixed) {
            Function<List<String>, PackResources> opener;
            if (Files.isDirectory(path) && Files.isRegularFile(path.resolve("pack.mcmeta"))) {
                opener = overlays -> openFolder(id, path, overlays);
            } else if (Files.isRegularFile(path) && path.getFileSystem() == java.nio.file.FileSystems.getDefault()) {
                opener = overlays -> openZip(id, path, "", overlays);
            } else {
                log.info("Found non-pack entry '{}', ignoring", path);
                return null;
            }
            Pack pack = create(id, title, Pack.Source.PLUGIN, required, top ? Pack.Position.TOP : Pack.Position.BOTTOM, fixed, opener);
            if (pack == null) return null;
            found.put(id, pack);
            return view(pack, false);
        }
    }

    private static Pack create(String id, Text title, Pack.Source source, boolean required, Pack.Position position, boolean fixed,
                               Function<List<String>, PackResources> opener) {
        try (PackResources r = opener.apply(List.of())) {
            PackMetadata meta = PackMetadata.read(id, r.getRootResource("pack.mcmeta"), log);
            if (meta == null) {
                log.warn("Missing metadata in pack {}", id);
                return null;
            }
            Pack.Compatibility compat = Pack.Compatibility.of(meta.formats(), CURRENT_FORMAT);
            return new Pack(id, title, source, meta, compat, required, position, fixed, opener);
        } catch (Exception e) {
            log.warn("Failed to read pack {} metadata", id, e);
            return null;
        }
    }
}

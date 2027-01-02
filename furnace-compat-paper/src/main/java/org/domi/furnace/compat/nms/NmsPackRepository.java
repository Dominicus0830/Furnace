package org.domi.furnace.compat.nms;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackSelectionConfig;
import net.minecraft.server.packs.repository.KnownPack;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackCompatibility;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.server.packs.repository.PackSource;
import java.util.LinkedHashSet;
import java.util.Set;
import java.nio.charset.StandardCharsets;
import java.io.InputStreamReader;
import java.io.InputStream;
import java.io.IOException;
import com.google.gson.JsonParser;
import com.google.gson.JsonObject;
import net.minecraft.server.packs.resources.IoSupplier;
import net.minecraft.server.packs.metadata.MetadataSectionType;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.RepositorySource;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.flag.FeatureFlags;
import org.domi.furnace.api.datapack.DataPacks;
import org.domi.furnace.api.internal.Internals;
import org.domi.furnace.compat.CompatInternals;
import org.domi.furnace.compat.paper.Compat;

/**
 * 필드 리다이렉트 {@code MinecraftServer.packRepository}: 서버 데이터 팩 저장소를 바닐라 {@code PackRepository} 모양으로 비춘다.
 * 목록·켜진 팩은 부를 때마다 서버에서 읽고, setSelected·addPack·removePack·reload 는 서버 저장소를 바꾼다(바닐라처럼 데이터를 다시 읽지는 않음 —
 * 다시 읽기는 {@code MinecraftServer.reloadResources}). 팩 하나는 같은 내용이면 같은 {@code Pack} 객체다(서버가 다시 찾아 내용이 바뀌면 새 객체).
 */
public final class NmsPackRepository extends PackRepository {

    private static final System.Logger LOG = System.getLogger("Furnace");

    private static volatile NmsPackRepository instance;

    /** 리다이렉트 접근자(얇은 껍데기에서는 상위 생성자가 던지므로 처음 읽을 때 만든다). */
    public static PackRepository packRepository(MinecraftServer self) {
        var i = instance;
        if (i != null) return i;
        synchronized (NmsPackRepository.class) {
            if (instance == null) instance = new NmsPackRepository();
            return instance;
        }
    }

    /** Furnace 플러그인 jar 팩의 출처 — 서버처럼 "이름 (plugin)" 회색, 새로 보이면 자동으로 켠다. */
    static final PackSource PLUGIN = PackSource.create(
            c -> Component.translatable("pack.nameAndSource", c, Component.literal("plugin")).withStyle(ChatFormatting.GRAY), true);

    /** 팩 id → (만든 때의 서버 내용, 그 Pack). 내용이 같으면 같은 객체를 돌려준다. */
    private final Map<String, Cached> packs = new HashMap<>();

    private record Cached(DataPacks.Pack view, Internals.PackPlacement placement, Pack pack) {}

    private NmsPackRepository() { super(null, new RepositorySource[0]); }

    private static DataPacks api() { return Compat.furnace().dataPacks(); }

    /** 서버 저장소(또는 그 보기)인가. */
    public static boolean isServer(PackRepository repository) { return repository instanceof NmsPackRepository; }

    /** 플러그인이 만든 팩의 요구 기능 이름(Paper CraftDataPack#getRequestedFeatures). */
    public static java.util.Set<String> featureNames(Pack pack) {
        var set = pack.getRequestedFeatures();
        java.util.Set<String> out = new java.util.LinkedHashSet<>();
        if (set.contains(net.minecraft.world.flag.FeatureFlags.VANILLA)) out.add("minecraft:vanilla");
        if (set.contains(net.minecraft.world.flag.FeatureFlags.TRADE_REBALANCE)) out.add("minecraft:trade_rebalance");
        if (set.contains(net.minecraft.world.flag.FeatureFlags.REDSTONE_EXPERIMENTS)) out.add("minecraft:redstone_experiments");
        if (set.contains(net.minecraft.world.flag.FeatureFlags.MINECART_IMPROVEMENTS)) out.add("minecraft:minecart_improvements");
        return out;
    }

    public static org.bukkit.packs.DataPack.Compatibility compatibility(Pack pack) {
        return switch (pack.getCompatibility()) {
            case COMPATIBLE -> org.bukkit.packs.DataPack.Compatibility.COMPATIBLE;
            case TOO_NEW -> org.bukkit.packs.DataPack.Compatibility.NEW;
            case TOO_OLD, UNKNOWN -> org.bukkit.packs.DataPack.Compatibility.OLD;
        };
    }

    public static org.bukkit.packs.DataPack.Source source(Pack pack) {
        PackSource s = pack.getPackSource();
        if (s == PackSource.BUILT_IN) return org.bukkit.packs.DataPack.Source.BUILT_IN;
        if (s == PackSource.FEATURE) return org.bukkit.packs.DataPack.Source.FEATURE;
        if (s == PackSource.WORLD) return org.bukkit.packs.DataPack.Source.WORLD;
        return s == PackSource.SERVER ? org.bukkit.packs.DataPack.Source.SERVER : org.bukkit.packs.DataPack.Source.DEFAULT;
    }

    /** pack.mcmeta 의 pack 절을 팩을 열어 읽는다(Paper CraftDataPack 생성자와 같은 값): {형식, 지원 최소, 지원 최대}. */
    public static int[] formats(Pack pack) {
        try (PackResources resources = pack.open(); InputStream in = resources.getRootResource("pack.mcmeta").get()) {
            JsonObject section = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject().getAsJsonObject("pack");
            int format = section.get("pack_format").getAsInt();
            var supported = section.get("supported_formats");
            if (supported == null) return new int[] {format, format, format};
            if (supported.isJsonPrimitive()) return new int[] {format, supported.getAsInt(), supported.getAsInt()};
            if (supported.isJsonArray()) return new int[] {format, supported.getAsJsonArray().get(0).getAsInt(), supported.getAsJsonArray().get(1).getAsInt()};
            var range = supported.getAsJsonObject();
            return new int[] {format, range.get("min_inclusive").getAsInt(), range.get("max_inclusive").getAsInt()};
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    /** 바닐라 level.dat 의 데이터 구성: 켜진 팩(순서대로)·꺼진 팩과 서버에 켜진 기능. */
    public static net.minecraft.world.level.WorldDataConfiguration dataConfiguration() {
        List<String> enabled = api().enabled().stream().map(DataPacks.Pack::id).toList();
        List<String> disabled = api().available().stream().map(DataPacks.Pack::id).filter(id -> !enabled.contains(id)).toList();
        return new net.minecraft.world.level.WorldDataConfiguration(new net.minecraft.world.level.DataPackConfig(enabled, disabled),
                net.minecraft.world.level.Level.furnaceEnabledFeatures());
    }

    /** 서버 팩 보기 → 바닐라 Pack(같은 내용이면 같은 객체). */
    private Pack pack(DataPacks.Pack v) {
        DataPacks.Pack key = withEnabled(v, false);
        Internals.PackPlacement placement = CompatInternals.get().packPlacement(v.id());
        synchronized (packs) {
            Cached c = packs.get(v.id());
            if (c != null && c.view.equals(key) && java.util.Objects.equals(c.placement, placement)) return c.pack;
            Pack p = create(v, placement);
            packs.put(v.id(), new Cached(key, placement, p));
            return p;
        }
    }

    private static DataPacks.Pack withEnabled(DataPacks.Pack v, boolean enabled) {
        return new DataPacks.Pack(v.id(), v.title(), v.description(), v.required(), v.compatibility(), v.requestedFeatures(), v.source(), enabled,
                v.displayName(), v.packFormat(), v.minFormat(), v.maxFormat());
    }

    private static Pack create(DataPacks.Pack v, Internals.PackPlacement placement) {
        boolean fixed = placement != null && placement.fixedPosition();
        boolean top = placement != null && placement.defaultTop();
        List<String> overlays = placement == null ? List.of() : placement.overlays();
        Optional<KnownPack> known = placement == null || placement.knownPackId() == null ? Optional.empty()
                : Optional.of(KnownPack.vanilla(placement.knownPackId()));
        var location = new PackLocationInfo(v.id(), Component.fromFurnace(v.title()), source(v.source()), known);
        var metadata = new Pack.Metadata(Component.fromFurnace(v.description()), PackCompatibility.valueOf(v.compatibility().name()),
                features(v.requestedFeatures()), List.copyOf(overlays));
        var selection = new PackSelectionConfig(v.required(), top ? Pack.Position.TOP : Pack.Position.BOTTOM, fixed);
        return new Pack(location, new Resources(), metadata, selection);
    }

    private static PackSource source(DataPacks.Source s) {
        return switch (s) {
            case DEFAULT -> PackSource.DEFAULT;
            case BUILT_IN -> PackSource.BUILT_IN;
            case FEATURE -> PackSource.FEATURE;
            case WORLD -> PackSource.WORLD;
            case SERVER -> PackSource.SERVER;
            case PLUGIN -> PLUGIN;
        };
    }

    /** 바닐라 FeatureFlags.REGISTRY.fromNames — 모르는 이름은 바닐라처럼 빼고 읽는다. */
    private static FeatureFlagSet features(java.util.Set<String> names) {
        List<ResourceLocation> ids = new ArrayList<>();
        for (String n : names) {
            ResourceLocation id = ResourceLocation.tryParse(n);
            if (id != null) ids.add(id);
        }
        return FeatureFlags.REGISTRY.fromNames(ids, id -> {});
    }

    /** 팩 내용 열기: 서버가 팩 파일을 들고 있어 여기서는 이름만 가진 열린 팩을 준다(닫기는 할 일 없음). */
    private static final class Resources implements Pack.ResourcesSupplier {
        @Override
        public PackResources openPrimary(PackLocationInfo location) { return new Opened(location.id(), location); }

        @Override
        public PackResources openFull(PackLocationInfo location, Pack.Metadata metadata) { return new Opened(location.id(), location); }
    }

    /**
     * 연 팩: 파일 읽기는 서버 팩 읽기({@link Internals#packOpen})로 가며 처음 읽을 때 열고 {@link #close} 에서 닫는다(닫은 뒤 읽으면 다시 연다).
     * 자원 보기({@link NmsResourceManager})의 출처로도 쓴다. 서버 팩은 데이터 팩이라 클라이언트 리소스 쪽은 비어 있다.
     */
    static final class Opened implements PackResources {
        private final String packId;
        private final PackLocationInfo known;
        private Internals.PackFiles files;

        /** 자리를 아직 모르는 팩(이름만) — 물을 때 저장소에서 찾는다. */
        Opened(String packId) { this(packId, null); }

        Opened(String packId, PackLocationInfo known) {
            this.packId = packId;
            this.known = known;
        }

        @Override
        public String packId() { return packId; }

        /** 저장소에서 빠진 팩이면 이름만으로 만든 자리다. */
        @Override
        public PackLocationInfo location() {
            if (known != null) return known;
            Pack pack = packRepository(null).getPack(packId);
            return pack != null ? pack.location() : new PackLocationInfo(packId, Component.literal(packId), PackSource.DEFAULT, Optional.empty());
        }

        private synchronized Internals.PackFiles files() {
            if (files == null) files = CompatInternals.get().packOpen(packId);
            return files;
        }

        /** 바닐라 {@code FileUtil.validatePath}: 비었거나 {@code . ..}·구분자가 든 마디는 거절한다. */
        private static boolean safe(String segment) {
            return !segment.isEmpty() && !segment.equals(".") && !segment.equals("..") && segment.indexOf('/') < 0 && segment.indexOf('\\') < 0;
        }

        private static boolean safePath(String path) {
            for (String segment : path.split("/", -1)) if (!safe(segment)) return false;
            return true;
        }

        @Override
        public IoSupplier<InputStream> getRootResource(String... path) {
            if (path.length == 0) throw new IllegalArgumentException("Path must have at least one element");
            for (String segment : path) {
                if (!safe(segment)) throw new IllegalArgumentException("Illegal segment " + segment + " in path " + java.util.Arrays.toString(path));
            }
            var f = files();
            return f == null ? null : NmsResourceManager.supplier(f.root(String.join("/", path)));
        }

        @Override
        public IoSupplier<InputStream> getResource(PackType type, ResourceLocation id) {
            if (type != PackType.SERVER_DATA || !safe(id.getNamespace()) || !safePath(id.getPath())) return null;
            var f = files();
            return f == null ? null : NmsResourceManager.supplier(f.resource(id.getNamespace(), id.getPath()));
        }

        @Override
        public void listResources(PackType type, String namespace, String path, PackResources.ResourceOutput output) {
            if (type != PackType.SERVER_DATA || !safe(namespace) || !safePath(path)) return;
            var f = files();
            if (f != null) f.list(namespace, path, (id, open) -> output.accept(ResourceLocation.parse(id), NmsResourceManager.supplier(open)));
        }

        @Override
        public Set<String> getNamespaces(PackType type) {
            var f = type == PackType.SERVER_DATA ? files() : null;
            return f == null ? Set.of() : new LinkedHashSet<>(f.namespaces());
        }

        /** 바닐라 {@code AbstractPackResources.getMetadataSection}: pack.mcmeta 에 그 칸이 없거나 못 읽으면 null. */
        @Override
        public <T> T getMetadataSection(MetadataSectionType<T> type) throws IOException {
            IoSupplier<InputStream> meta = getRootResource("pack.mcmeta");
            if (meta == null) return null;
            try (InputStream in = meta.get()) {
                JsonObject all = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
                if (!all.has(type.name())) return null;
                return type.codec().parse(NmsAdvancementData.ops(), all.get(type.name()))
                        .ifError(error -> LOG.log(System.Logger.Level.ERROR, "Couldn't load " + type.name() + " metadata: " + error)).result().orElse(null);
            } catch (RuntimeException e) {
                LOG.log(System.Logger.Level.ERROR, "Couldn't load " + type.name() + " metadata", e);
                return null;
            }
        }

        @Override
        public synchronized void close() {
            if (files == null) return;
            files.close();
            files = null;
        }
    }

    // ---- 바닐라 PackRepository ----

    /** 바닐라 reload: 다시 찾고 켜진 목록은 이름으로 다시 맞춘다. */
    @Override
    public void reload() { api().refresh(); }

    /** Paper: pendingReload 는 이벤트에 알리는 값일 뿐이다 — 하는 일은 {@link #reload()} 와 같다. */
    @Override
    public void reload(boolean pendingReload) { reload(); }

    /** pendingReload 는 {@link #reload(boolean)} 처럼 이벤트에 알리는 값일 뿐이다. */
    @Override
    public void setSelected(Collection<String> enabled, boolean pendingReload) { CompatInternals.get().packSetSelected(List.copyOf(enabled)); }

    @Override
    public boolean addPack(String profile) { return CompatInternals.get().packAdd(profile); }

    @Override
    public boolean removePack(String profile) { return CompatInternals.get().packRemove(profile); }

    @Override
    public Collection<String> getAvailableIds() {
        return api().available().stream().map(DataPacks.Pack::id).toList();
    }

    @Override
    public Collection<Pack> getAvailablePacks() {
        return api().available().stream().map(this::pack).toList();
    }

    @Override
    public Collection<String> getSelectedIds() {
        return api().enabled().stream().map(DataPacks.Pack::id).toList();
    }

    /** 바닐라: 켜진 팩들이 요청한 기능 플래그의 합. */
    @Override
    public FeatureFlagSet getRequestedFeatureFlags() {
        java.util.Set<String> all = new java.util.LinkedHashSet<>();
        for (DataPacks.Pack p : api().enabled()) all.addAll(p.requestedFeatures());
        return features(all);
    }

    @Override
    public Collection<Pack> getSelectedPacks() {
        return api().enabled().stream().map(this::pack).toList();
    }

    @Override
    public Pack getPack(String id) {
        return api().find(id).map(this::pack).orElse(null);
    }

    @Override
    public boolean isAvailable(String id) { return api().find(id).isPresent(); }

    @Override
    public List<PackResources> openAllSelected() {
        return getSelectedPacks().stream().map(Pack::open).toList();
    }
}

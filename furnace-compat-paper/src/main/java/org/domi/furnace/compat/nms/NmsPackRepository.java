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
import net.minecraft.server.packs.repository.RepositorySource;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.flag.FeatureFlags;
import org.domi.furnace.api.datapack.DataPacks;
import org.domi.furnace.api.internal.Internals;
import org.domi.furnace.compat.paper.Compat;

/**
 * 필드 리다이렉트 {@code MinecraftServer.packRepository}: 서버 데이터 팩 저장소를 바닐라 {@code PackRepository} 모양으로 비춘다.
 * 목록·켜진 팩은 부를 때마다 서버에서 읽고, setSelected·addPack·removePack·reload 는 서버 저장소를 바꾼다(바닐라처럼 데이터를 다시 읽지는 않음 —
 * 다시 읽기는 {@code MinecraftServer.reloadResources}). 팩 하나는 같은 내용이면 같은 {@code Pack} 객체다(서버가 다시 찾아 내용이 바뀌면 새 객체).
 */
public final class NmsPackRepository extends PackRepository {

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
    private static final PackSource PLUGIN = PackSource.create(
            c -> Component.translatable("pack.nameAndSource", c, Component.literal("plugin")).withStyle(ChatFormatting.GRAY), true);

    /** 팩 id → (만든 때의 서버 내용, 그 Pack). 내용이 같으면 같은 객체를 돌려준다. */
    private final Map<String, Cached> packs = new HashMap<>();

    private record Cached(DataPacks.Pack view, Internals.PackPlacement placement, Pack pack) {}

    private NmsPackRepository() { super(new RepositorySource[0]); }

    private static DataPacks api() { return Compat.furnace().dataPacks(); }

    /** 서버 팩 보기 → 바닐라 Pack(같은 내용이면 같은 객체). */
    private Pack pack(DataPacks.Pack v) {
        DataPacks.Pack key = withEnabled(v, false);
        Internals.PackPlacement placement = Internals.get().packPlacement(v.id());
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

    /** 연 팩(이름만 — 자원은 서버가 읽는다). 자원 보기({@link NmsResourceManager})의 출처로도 쓴다. */
    record Opened(String packId, PackLocationInfo known) implements PackResources {
        /** 자리를 아직 모르는 팩(이름만) — 물을 때 저장소에서 찾는다. */
        Opened(String packId) { this(packId, null); }

        /** 저장소에서 빠진 팩이면 이름만으로 만든 자리다. */
        @Override
        public PackLocationInfo location() {
            if (known != null) return known;
            Pack pack = packRepository(null).getPack(packId);
            return pack != null ? pack.location() : new PackLocationInfo(packId, Component.literal(packId), PackSource.DEFAULT, Optional.empty());
        }

        @Override
        public void close() {}
    }

    // ---- 바닐라 PackRepository ----

    /** 바닐라 reload: 다시 찾고 켜진 목록은 이름으로 다시 맞춘다. */
    @Override
    public void reload() { api().refresh(); }

    @Override
    public void setSelected(Collection<String> enabled) { Internals.get().packSetSelected(List.copyOf(enabled)); }

    @Override
    public boolean addPack(String profile) { return Internals.get().packAdd(profile); }

    @Override
    public boolean removePack(String profile) { return Internals.get().packRemove(profile); }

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

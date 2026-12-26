// 플러그인이 만든 PackRepository 의 팩 찾기(Paper 1.21.4: 출처들을 돌고 데이터 팩 찾기 이벤트를 부른다). 서버를 비추는 저장소는 NmsPackRepository.
package org.domi.furnace.compat.nms;

import com.google.common.collect.ImmutableMap;
import io.papermc.paper.adventure.PaperAdventure;
import io.papermc.paper.datapack.Datapack;
import io.papermc.paper.datapack.DatapackSource;
import io.papermc.paper.datapack.DiscoveredDatapack;
import java.io.IOException;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Field;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;
import net.kyori.adventure.text.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackSelectionConfig;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.FolderRepositorySource;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.repository.RepositorySource;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.level.validation.ContentValidationException;
import net.minecraft.world.level.validation.DirectoryValidator;
import net.minecraft.world.level.validation.ForbiddenSymlinkInfo;
import org.bukkit.FeatureFlag;
import org.domi.furnace.api.datapack.DataPacks;
import org.domi.furnace.compat.lifecycle.PaperDatapackRegistrar;
import org.domi.furnace.compat.nms.link.LinkTarget;
import org.domi.furnace.compat.paper.CompatDatapacks;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class NmsPackDiscovery {

    private static final Logger LOG = LoggerFactory.getLogger("Furnace");

    private NmsPackDiscovery() {}

    /** 출처마다 팩을 모으고(이름 순), DATAPACK_DISCOVERY 처리기가 더하고 뺀 뒤의 목록. */
    @LinkTarget(check = "api", mutates = true)
    public static Map<String, Pack> discover(PackRepository self) {
        Map<String, Pack> found = new TreeMap<>();
        for (Object source : own(self, Set.class)) ((RepositorySource) source).loadPacks(p -> found.put(p.getId(), p));
        PaperDatapackRegistrar.fire(new Found(own(self, DirectoryValidator.class), found));
        return ImmutableMap.copyOf(found);
    }

    /** 저장소의 비공개 칸 — 그 형식의 칸은 하나뿐이다(이름은 적지 않는다). */
    private static <T> T own(PackRepository self, Class<T> type) {
        try {
            for (Field f : PackRepository.class.getDeclaredFields()) {
                if (f.getType() != type) continue;
                f.setAccessible(true);
                return type.cast(f.get(self));
            }
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
        throw new UnsupportedNmsCall("PackRepository", "the full shell PackRepository is not loaded");
    }

    private record Found(DirectoryValidator validator, Map<String, Pack> packs) implements PaperDatapackRegistrar.Packs {
        @Override
        public Map<String, DiscoveredDatapack> discovered() {
            var out = new LinkedHashMap<String, DiscoveredDatapack>();
            packs.forEach((id, p) -> out.put(id, new Discovered(p)));
            return out;
        }

        @Override public boolean remove(String id) { return packs.remove(id) != null; }

        /** Paper PaperDatapackRegistrar.discoverPack 의 뒷부분. 경고 문구도 같다. */
        @Override
        public DiscoveredDatapack add(String id, Component title, Path path, boolean required, boolean top, boolean fixed) throws IOException {
            List<ForbiddenSymlinkInfo> badLinks = new ArrayList<>();
            Pack.ResourcesSupplier resources = new FolderRepositorySource.FolderPackDetector(validator).detectPackResources(path, badLinks);
            if (!badLinks.isEmpty()) {
                LOG.warn("Ignoring potential pack entry: {}", ContentValidationException.getMessage(path, badLinks));
                return null;
            }
            if (resources == null) {
                LOG.info("Found non-pack entry '{}', ignoring", path);
                return null;
            }
            var location = new PackLocationInfo(id, PaperAdventure.asVanilla(title), NmsPackRepository.PLUGIN, Optional.empty());
            var selection = new PackSelectionConfig(required, top ? Pack.Position.TOP : Pack.Position.BOTTOM, fixed);
            Pack pack = Read.pack(location, resources, selection);
            if (pack == null) return null;
            packs.put(id, pack);
            return new Discovered(pack);
        }
    }

    /** pack.mcmeta 를 읽어 팩을 만드는 Paper 몸통 — 손 껍데기 Pack 에는 없어 이름으로 닿는다. */
    private static final class Read {
        private static final MethodHandle READ;

        static {
            try {
                READ = MethodHandles.publicLookup().findStatic(Pack.class, "readMetaAndCreate", MethodType.methodType(Pack.class,
                        PackLocationInfo.class, Pack.ResourcesSupplier.class, PackType.class, PackSelectionConfig.class));
            } catch (ReflectiveOperationException e) {
                throw new UnsupportedNmsCall("Pack.readMetaAndCreate", "the full shell Pack is not loaded");
            }
        }

        static Pack pack(PackLocationInfo location, Pack.ResourcesSupplier resources, PackSelectionConfig selection) {
            try {
                return (Pack) READ.invokeExact(location, resources, PackType.SERVER_DATA, selection);
            } catch (RuntimeException | Error e) {
                throw e;
            } catch (Throwable e) {
                throw new IllegalStateException(e);
            }
        }
    }

    /** Paper PaperDiscoveredDatapack 자리. */
    private record Discovered(Pack pack) implements DiscoveredDatapack {
        private static final Map<PackSource, DatapackSource> SOURCES = Map.of(
                PackSource.DEFAULT, DatapackSource.DEFAULT, PackSource.BUILT_IN, DatapackSource.BUILT_IN, PackSource.FEATURE, DatapackSource.FEATURE,
                PackSource.WORLD, DatapackSource.WORLD, PackSource.SERVER, DatapackSource.SERVER,
                NmsPackRepository.PLUGIN, CompatDatapacks.source(DataPacks.Source.PLUGIN));

        @Override public String getName() { return pack.getId(); }

        @Override public Component getTitle() { return PaperAdventure.asAdventure(pack.getTitle()); }

        @Override public Component getDescription() { return PaperAdventure.asAdventure(pack.getDescription()); }

        @Override public boolean isRequired() { return pack.isRequired(); }

        @Override public Datapack.Compatibility getCompatibility() { return Datapack.Compatibility.valueOf(pack.getCompatibility().name()); }

        @Override
        public Set<FeatureFlag> getRequiredFeatures() {
            return CompatDatapacks.flags(FeatureFlags.REGISTRY.toNames(pack.getRequestedFeatures()).stream()
                    .map(ResourceLocation::toString).collect(Collectors.toSet()));
        }

        @Override public DatapackSource getSource() { return SOURCES.get(pack.getPackSource()); }
    }
}

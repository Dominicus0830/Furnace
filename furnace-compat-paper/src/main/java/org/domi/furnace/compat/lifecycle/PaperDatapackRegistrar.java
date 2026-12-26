// Paper PaperDatapackRegistrar·PaperDiscoveredDatapack 자리: DATAPACK_DISCOVERY 처리기가 팩을 더하고 빼는 등록기.
package org.domi.furnace.compat.lifecycle;

import io.papermc.paper.datapack.Datapack;
import io.papermc.paper.datapack.DatapackRegistrar;
import io.papermc.paper.datapack.DatapackSource;
import io.papermc.paper.datapack.DiscoveredDatapack;
import io.papermc.paper.plugin.bootstrap.BootstrapContext;
import io.papermc.paper.plugin.configuration.PluginMeta;
import io.papermc.paper.plugin.lifecycle.event.registrar.RegistrarEvent;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import java.io.IOException;
import java.net.URI;
import java.nio.file.FileSystemNotFoundException;
import java.nio.file.FileSystems;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;
import org.bukkit.FeatureFlag;
import org.domi.furnace.api.datapack.DataPacks;
import org.domi.furnace.api.datapack.DatapackDiscovery;
import org.domi.furnace.api.text.serializer.JsonTextSerializer;
import org.domi.furnace.compat.paper.CompatDatapacks;

public final class PaperDatapackRegistrar implements DatapackRegistrar, CompatRegistrar<BootstrapContext> {

    /** 처리기가 보고 고치는 "지금까지 찾은 팩" — 서버 저장소의 것과 플러그인이 만든 저장소의 것(NmsPackDiscovery) 두 가지다. */
    public interface Packs {
        /** 이름 → 팩(찾은 차례). */
        Map<String, DiscoveredDatapack> discovered();

        boolean remove(String id);

        /** 팩이 아니거나 읽지 못하면 null. */
        DiscoveredDatapack add(String id, Component title, Path path, boolean required, boolean top, boolean fixed) throws IOException;
    }

    private final Packs packs;
    private BootstrapContext owner;
    private boolean invalid;

    private PaperDatapackRegistrar(Packs packs) { this.packs = packs; }

    /** 서버 팩 저장소가 찾을 때마다 처리기를 부른다. */
    public static void fire(DatapackDiscovery discovery) { fire(new ServerPacks(discovery)); }

    /** 팩 저장소가 찾을 때마다 처리기를 부른다(Paper callStaticRegistrarEvent). */
    public static void fire(Packs packs) {
        var type = LifecycleEvents.DATAPACK_DISCOVERY;
        if (!((LifecycleTypes.Type<?, ?, ?>) type).hasHandlers()) return;
        var registrar = new PaperDatapackRegistrar(packs);
        @SuppressWarnings({"unchecked", "rawtypes"})
        RegistrarEvent<DatapackRegistrar> event = (RegistrarEvent) new RegistrarEvents.Base<PaperDatapackRegistrar, BootstrapContext>(registrar, BootstrapContext.class);
        LifecycleRunner.callEvent(type, event, BootstrapContext.class::isInstance);
    }

    @Override
    public void setCurrentContext(BootstrapContext context) { this.owner = context; }

    @Override
    public void invalidate() { invalid = true; }

    @Override
    public boolean hasPackDiscovered(String name) { return packs.discovered().containsKey(name); }

    @Override
    public DiscoveredDatapack getDiscoveredPack(String name) {
        DiscoveredDatapack p = packs.discovered().get(name);
        if (p == null) throw new NoSuchElementException("No pack with id " + name + " was discovered");
        return p;
    }

    @Override
    public boolean removeDiscoveredPack(String name) { return packs.remove(name); }

    @Override
    public Map<String, DiscoveredDatapack> getDiscoveredPacks() { return java.util.Collections.unmodifiableMap(packs.discovered()); }

    private BootstrapContext owner() {
        if (owner == null || invalid) throw new IllegalStateException("Discovering packs is not supported outside of lifecycle events");
        return owner;
    }

    @Override
    public DiscoveredDatapack discoverPack(URI uri, String id, Consumer<Configurer> configurer) throws IOException {
        return discoverPack(owner().getPluginMeta(), path(uri), id, configurer);
    }

    @Override
    public DiscoveredDatapack discoverPack(Path path, String id, Consumer<Configurer> configurer) throws IOException {
        return discoverPack(owner().getPluginMeta(), path, id, configurer);
    }

    @Override
    public DiscoveredDatapack discoverPack(PluginMeta meta, URI uri, String id, Consumer<Configurer> configurer) throws IOException {
        return discoverPack(meta, path(uri), id, configurer);
    }

    @Override
    public DiscoveredDatapack discoverPack(PluginMeta meta, Path path, String id, Consumer<Configurer> configurer) throws IOException {
        owner();
        Objects.requireNonNull(path, "path");
        String key = meta.getName() + "/" + id;
        var options = new Options(Component.text(id));
        configurer.accept(options);
        return packs.add(key, options.title, path, options.required, options.top, options.fixed);
    }

    /** 바닐라 VanillaPackResourcesBuilder.safeGetPath — jar 안 주소는 zip 파일 시스템을 열어(열어 둔 채) 그 경로를 돌려준다. */
    private static Path path(URI uri) throws IOException {
        try {
            return Paths.get(uri);
        } catch (FileSystemNotFoundException e) {
            try {
                FileSystems.newFileSystem(uri, Map.of());
            } catch (java.nio.file.FileSystemAlreadyExistsException ignored) {
                // 그사이 다른 쪽이 열었다
            }
            return Paths.get(uri);
        }
    }

    private static final class Options implements Configurer {
        private Component title;
        private boolean required, fixed;
        private boolean top = true;

        Options(Component title) { this.title = title; }

        @Override
        public Configurer title(Component title) {
            this.title = Objects.requireNonNull(title, "title");
            return this;
        }

        @Override
        public Configurer autoEnableOnServerStart(boolean autoEnableOnServerStart) {
            this.required = autoEnableOnServerStart;
            return this;
        }

        @Override
        public Configurer position(boolean fixed, Datapack.Position position) {
            this.fixed = fixed;
            this.top = position == Datapack.Position.TOP;
            return this;
        }
    }

    private record ServerPacks(DatapackDiscovery discovery) implements Packs {
        @Override
        public Map<String, DiscoveredDatapack> discovered() {
            var out = new LinkedHashMap<String, DiscoveredDatapack>();
            discovery.discovered().forEach((id, p) -> out.put(id, new Discovered(p)));
            return out;
        }

        @Override public boolean remove(String id) { return discovery.remove(id); }

        @Override
        public DiscoveredDatapack add(String id, Component title, Path path, boolean required, boolean top, boolean fixed) {
            DataPacks.Pack added = discovery.add(id, JsonTextSerializer.json().deserialize(GsonComponentSerializer.gson().serialize(title)), path, required, top, fixed);
            return added == null ? null : new Discovered(added);
        }
    }

    private record Discovered(DataPacks.Pack pack) implements DiscoveredDatapack {
        @Override public String getName() { return pack.id(); }

        @Override public Component getTitle() { return component(pack.title()); }

        @Override public Component getDescription() { return component(pack.description()); }

        @Override public boolean isRequired() { return pack.required(); }

        @Override public Datapack.Compatibility getCompatibility() { return Datapack.Compatibility.valueOf(pack.compatibility().name()); }

        @Override public Set<FeatureFlag> getRequiredFeatures() { return CompatDatapacks.flags(pack.requestedFeatures()); }

        @Override public DatapackSource getSource() { return CompatDatapacks.source(pack.source()); }

        private static Component component(org.domi.furnace.api.text.Text text) {
            return GsonComponentSerializer.gson().deserialize(JsonTextSerializer.json().serialize(text));
        }
    }
}

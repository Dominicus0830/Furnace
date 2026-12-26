package org.domi.furnace.compat.shimgen.o3;

import io.papermc.paper.datapack.Datapack;
import io.papermc.paper.datapack.DatapackSource;
import io.papermc.paper.plugin.bootstrap.BootstrapContext;
import io.papermc.paper.plugin.configuration.PluginMeta;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import net.kyori.adventure.text.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.repository.KnownPack;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackCompatibility;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.repository.RepositorySource;
import net.minecraft.world.level.validation.DirectoryValidator;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.api.event.server.DataPacksReloadedEvent;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.lifecycle.LifecycleRunner;
import org.domi.furnace.compat.lifecycle.PluginLifecycleManager;
import org.domi.furnace.server.data.DataPackManager;
import org.domi.furnace.test.FurnaceTestServer;

/**
 * MinecraftServer.packRepository(서버 데이터 팩 비추기, 2026-12-18) — 전체 껍데기 로더에서({@link PacksShellTest}). 작은 바닐라 폴더와 월드 팩 둘로
 * 서버 저장소를 만들고, Paper 몸통 getPackRepository 로 본 목록·켜진 팩·팩 정보(제목·설명·호환·출처·필수·KnownPack)·같은 객체·켜고 끄기,
 * reloadResources 가 다시 읽기 이벤트까지 끝낸 뒤 완료되는지 본다.
 */
public final class PacksProbe {
    private PacksProbe() {}

    public static List<String> run() throws Throwable {
        FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        List<String> out = new ArrayList<>();
        DataPackManager packs = null;
        try {
            Bukkit.setServer(CraftServer.INSTANCE);
            Path tmp = Files.createTempDirectory("o3-packs");
            Path vanilla = tmp.resolve("vanilla");
            Files.createDirectories(vanilla.resolve("data/minecraft/tags/item"));
            Files.writeString(vanilla.resolve("data/minecraft/tags/item/x.json"), "{\"values\":[]}");
            pack(tmp, "mine", "\"pack\":{\"description\":\"내 팩\",\"pack_format\":61}");
            pack(tmp, "old", "\"pack\":{\"description\":\"옛 팩\",\"pack_format\":10}");
            packs = DataPackManager.start(vanilla, tmp, org.domi.furnace.server.world.storage.LevelData.create("world", 1L, true, false,
                    org.domi.furnace.server.world.GameMode.SURVIVAL, false, org.domi.furnace.server.world.Difficulty.EASY, List.of("vanilla"), List.of()),
                    org.domi.furnace.server.net.registry.RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt"), true, List.of("vanilla"), List.of());
            server.internals().dataPacks(packs);

            MinecraftServer ms = MinecraftServer.getServer();
            var getRepo = MethodHandles.publicLookup().findVirtual(ms.getClass(), "getPackRepository", MethodType.methodType(PackRepository.class)).bindTo(ms);
            var repo = (PackRepository) getRepo.invoke();
            check(out, "same repository", true, repo == getRepo.invoke());
            check(out, "available ids", List.of("file/mine", "file/old", "paper", "vanilla"), new ArrayList<>(repo.getAvailableIds()));
            check(out, "available packs", 4, repo.getAvailablePacks().size());
            List<String> selected = new ArrayList<>(repo.getSelectedIds());
            check(out, "vanilla selected", true, selected.contains("vanilla"));
            check(out, "mine auto-enabled", true, selected.contains("file/mine"));

            // 서버 레벨 데이터의 데이터 구성: 지금 켜진·꺼진 팩과 기능(CommandAPI 가 데이터를 다시 읽을 때 쓴다)
            var config = ms.getWorldData().getDataConfiguration();
            Object packConfig = ShimFurnaceProbe.call(config, "dataPacks");
            check(out, "config enabled packs", selected, new ArrayList<>((Collection<?>) ShimFurnaceProbe.call(packConfig, "getEnabled")));
            check(out, "config disabled packs", repo.getAvailableIds().stream().filter(id -> !selected.contains(id)).toList(),
                    new ArrayList<>((Collection<?>) ShimFurnaceProbe.call(packConfig, "getDisabled")));
            check(out, "config features", Bukkit.getWorlds().isEmpty() ? null : ((org.bukkit.craftbukkit.CraftWorld) Bukkit.getWorlds().get(0)).getHandle().enabledFeatures(),
                    ShimFurnaceProbe.call(config, "enabledFeatures"));

            Pack mine = repo.getPack("file/mine");
            check(out, "same pack object", true, mine == repo.getPack("file/mine"));
            check(out, "id", "file/mine", mine.getId());
            check(out, "description", "내 팩", mine.getDescription().getString());
            check(out, "compatible", PackCompatibility.COMPATIBLE, mine.getCompatibility());
            check(out, "world source", PackSource.WORLD, mine.getPackSource());
            check(out, "not required", false, mine.isRequired());
            check(out, "no known pack", Optional.empty(), mine.location().knownPackInfo());
            check(out, "old too old", PackCompatibility.TOO_OLD, repo.getPack("file/old").getCompatibility());
            Pack van = repo.getPack("vanilla");
            check(out, "vanilla bottom, not required (vanilla)", List.of(false, Pack.Position.BOTTOM), List.of(van.isRequired(), van.getDefaultPosition()));
            check(out, "vanilla source", PackSource.BUILT_IN, van.getPackSource());
            check(out, "vanilla known pack", Optional.of(KnownPack.vanilla("core")), van.location().knownPackInfo());
            Pack paper = repo.getPack("paper");
            check(out, "paper required fixed top", List.of(true, true, Pack.Position.TOP), List.of(paper.isRequired(), paper.isFixedPosition(), paper.getDefaultPosition()));
            check(out, "missing", null, repo.getPack("nope"));
            check(out, "isAvailable", List.of(true, false), List.of(repo.isAvailable("file/old"), repo.isAvailable("nope")));
            check(out, "open", "file/mine", mine.open().packId());

            // 바닐라 removePack·addPack·setSelected 는 목록만 바꾼다(다시 읽기 없음)
            check(out, "remove", true, repo.removePack("file/mine"));
            check(out, "removed", false, repo.getSelectedIds().contains("file/mine"));
            check(out, "remove again", false, repo.removePack("file/mine"));
            check(out, "add", true, repo.addPack("file/mine"));
            check(out, "added last", "file/mine", last(repo.getSelectedIds()));
            repo.setSelected(List.of("vanilla", "file/old"), false);
            List<String> sel = new ArrayList<>(repo.getSelectedIds());
            check(out, "setSelected keeps required paper", true, sel.contains("paper") && sel.contains("file/old") && !sel.contains("file/mine"));
            check(out, "selected packs match ids", sel, repo.getSelectedPacks().stream().map(Pack::getId).toList());

            // reloadResources: 서버에서 다시 읽고, 다시 읽기 이벤트(플러그인 까닭)가 끝난 뒤 완료
            List<DataPacksReloadedEvent.Cause> causes = new java.util.concurrent.CopyOnWriteArrayList<>();
            var plugin = server.plugin(CompatTestPlugin.class);
            server.api().events().subscribe(plugin, DataPacksReloadedEvent.class, e -> causes.add(e.cause()));
            @SuppressWarnings("unchecked")
            var done = (CompletableFuture<Void>) MethodHandles.publicLookup().findVirtual(ms.getClass(), "reloadResources",
                    MethodType.methodType(CompletableFuture.class, Collection.class)).bindTo(ms).invoke(List.of("vanilla", "file/mine"));
            done.get(30, TimeUnit.SECONDS);
            check(out, "event before completion", List.of(DataPacksReloadedEvent.Cause.PLUGIN), List.copyOf(causes));
            List<String> after = new ArrayList<>(repo.getSelectedIds());
            check(out, "reloaded selection", true, after.contains("file/mine") && !after.contains("file/old"));
            pluginMade(out, tmp);
        } catch (Throwable t) {
            out.add("probe threw: " + t);
            java.io.StringWriter sw = new java.io.StringWriter();
            t.printStackTrace(new java.io.PrintWriter(sw));
            out.add(sw.toString());
        } finally {
            server.close();
            if (packs != null) packs.close();
        }
        return out;
    }

    /**
     * 플러그인이 만든 저장소(1.21.4): 출처를 다시 돌고 DATAPACK_DISCOVERY 처리기가 더하고 뺀 목록이 되는지, 켜진 목록은 남은 것만 이어지고 필수 팩은
     * reload(true) 때만 켜지는지 본다. 처리기는 마지막에 걷는다.
     */
    private static void pluginMade(List<String> out, Path tmp) throws Throwable {
        Files.createSymbolicLink(tmp.resolve("datapacks/mine/data/link"), tmp.resolve("vanilla"));
        Files.createDirectories(tmp.resolve("datapacks/empty"));
        java.nio.file.PathMatcher nothingAllowed = p -> false;
        var validator = (DirectoryValidator) DirectoryValidator.class.getConstructor(java.nio.file.PathMatcher.class).newInstance(nothingAllowed);
        Path packs = tmp.resolve("datapacks");
        RepositorySource folder = (RepositorySource) Class.forName("net.minecraft.server.packs.repository.FolderRepositorySource")
                .getConstructor(Path.class, net.minecraft.server.packs.PackType.class, PackSource.class, DirectoryValidator.class)
                .newInstance(packs, net.minecraft.server.packs.PackType.SERVER_DATA, PackSource.WORLD, validator);
        var repo = new PackRepository(validator, folder);
        check(out, "own: nothing before reload", List.of(), List.copyOf(repo.getAvailableIds()));
        repo.reload();
        check(out, "own: folder packs, symlinked one ignored", List.of("file/old"), List.copyOf(repo.getAvailableIds()));
        check(out, "own: nothing selected", List.of(), List.copyOf(repo.getSelectedIds()));
        Files.delete(tmp.resolve("datapacks/mine/data/link"));
        repo.reload();
        check(out, "own: rescan", List.of("file/mine", "file/old"), List.copyOf(repo.getAvailableIds()));
        repo.setSelected(List.of("file/old", "file/mine"), false);
        repo.reload();
        check(out, "own: selection kept in order", List.of("file/old", "file/mine"), List.copyOf(repo.getSelectedIds()));

        PluginMeta meta = (PluginMeta) java.lang.reflect.Proxy.newProxyInstance(PluginMeta.class.getClassLoader(), new Class<?>[] {PluginMeta.class},
                (self, m, args) -> m.getName().equals("getName") ? "packs-probe" : null);
        var owner = (BootstrapContext) java.lang.reflect.Proxy.newProxyInstance(BootstrapContext.class.getClassLoader(), new Class<?>[] {BootstrapContext.class},
                (self, m, args) -> m.getName().equals("getPluginMeta") ? meta : null);
        var seen = new java.util.concurrent.atomic.AtomicReference<Object>();
        try {
            new PluginLifecycleManager<>(owner, () -> true).registerEventHandler(LifecycleEvents.DATAPACK_DISCOVERY, event -> {
                var r = event.registrar();
                try {
                    var old = r.getDiscoveredPack("file/old");
                    var added = r.discoverPack(packs.resolve("mine"), "extra", c -> c.title(Component.text("덤")).autoEnableOnServerStart(true));
                    var none = r.discoverPack(packs.resolve("empty"), "none", c -> { });
                    seen.set(List.of(r.getDiscoveredPacks().keySet().toString(), old.getSource(), old.getCompatibility(), r.removeDiscoveredPack("file/old"),
                            r.hasPackDiscovered("file/old"), added.getName(), added.getTitle(), added.getDescription(), added.isRequired(), added.getSource(),
                            added.getRequiredFeatures(), none == null));
                } catch (java.io.IOException e) {
                    throw new java.io.UncheckedIOException(e);
                }
            });
            repo.reload();
            check(out, "own: plain reload leaves the required one off", List.of("file/mine"), List.copyOf(repo.getSelectedIds()));
            repo.reload(true);
        } finally {
            LifecycleRunner.unregisterAllEventHandlersFor("packs-probe");
        }
        check(out, "own: handler view", List.of("[file/mine, file/old, packs-probe/extra]", DatapackSource.WORLD, Datapack.Compatibility.TOO_OLD, true, false,
                "packs-probe/extra", Component.text("덤"), Component.text("내 팩"), true, DatapackSource.PLUGIN, java.util.Set.of(), true), seen.get());
        check(out, "own: after handler", List.of("file/mine", "packs-probe/extra"), List.copyOf(repo.getAvailableIds()));
        check(out, "own: required one enabled", List.of("file/mine", "packs-probe/extra"), List.copyOf(repo.getSelectedIds()));
        repo.reload();
        check(out, "own: handler gone", List.of("file/mine", "file/old"), List.copyOf(repo.getAvailableIds()));
    }

    private static void pack(Path tmp, String name, String mcmeta) throws Exception {
        Path p = tmp.resolve("datapacks/" + name);
        Files.createDirectories(p.resolve("data"));
        Files.writeString(p.resolve("pack.mcmeta"), "{" + mcmeta + "}");
    }

    private static String last(Collection<String> c) {
        String l = null;
        for (String s : c) l = s;
        return l;
    }

    private static void check(List<String> out, String what, Object want, Object got) {
        if (!java.util.Objects.equals(want, got)) out.add(what + ": want " + want + " got " + got);
    }
}

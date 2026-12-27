package org.domi.furnace.compat.paper;

import com.google.common.graph.GraphBuilder;
import com.google.common.graph.MutableGraph;
import io.papermc.paper.plugin.provider.classloader.ConfiguredPluginClassLoader;
import io.papermc.paper.plugin.provider.classloader.PaperClassLoaderStorage;
import io.papermc.paper.plugin.configuration.PluginMeta;
import io.papermc.paper.plugin.entrypoint.classloader.group.PaperPluginClassLoaderStorage;
import io.papermc.paper.plugin.provider.entrypoint.DependencyContext;
import java.util.ArrayDeque;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** 지금 불러온 Bukkit·Paper 플러그인의 의존 관계(Paper MetaDependencyTree: 꼭 필요한 의존과 선택 의존을 모두 따라간다). */
public final class PluginDependencies implements DependencyContext {

    public static final PluginDependencies INSTANCE = new PluginDependencies();

    private PluginDependencies() {}

    /** plugin 이 depend(또는 depend 가 provides 로 내놓는 이름)에 바로나 건너서 기대는가. */
    @Override
    public boolean isTransitiveDependency(PluginMeta plugin, PluginMeta depend) {
        List<PluginMeta> loaded = loaded();
        if (loaded.stream().noneMatch(m -> m.getName().equals(plugin.getName()))) return false;   // Paper: 모르는 플러그인이면 거짓
        return reaches(loaded, plugin, depend);
    }

    /** 지금 로더를 만드는 중이라 아직 목록에 없는 plugin 에 묻는다. */
    public static boolean dependsOn(PluginMeta plugin, PluginMeta depend) { return reaches(loaded(), plugin, depend); }

    private static boolean reaches(List<PluginMeta> loaded, PluginMeta plugin, PluginMeta depend) {
        Map<String, Set<String>> edges = new HashMap<>();
        MutableGraph<String> g = graph;
        if (g == null) {
            for (PluginMeta m : loaded) edges(edges, m);
        } else {
            synchronized (INSTANCE) {
                sync(g, loaded);
                for (String n : g.nodes()) edges.put(n, new HashSet<>(g.successors(n)));   // 플러그인이 고친 줄도 따른다
            }
        }
        edges(edges, plugin);
        Set<String> seen = new HashSet<>(Set.of(plugin.getName()));
        ArrayDeque<String> todo = new ArrayDeque<>(seen);
        while (!todo.isEmpty()) for (String n : edges.getOrDefault(todo.poll(), Set.of())) if (seen.add(n)) todo.add(n);
        if (seen.contains(depend.getName())) return true;
        for (String provided : depend.getProvidedPlugins()) if (seen.contains(provided)) return true;
        return false;
    }

    /** Paper MetaDependencyTree.add: 플러그인 → 의존·선택 의존·내놓은 이름. 내놓은 이름에서 그 플러그인으로 돌아가는 줄은 Paper 에도 없다. */
    private static void edges(Map<String, Set<String>> out, PluginMeta m) {
        Set<String> to = out.computeIfAbsent(m.getName(), k -> new HashSet<>());
        to.addAll(m.getPluginDependencies());
        to.addAll(m.getPluginSoftDependencies());
        to.addAll(m.getProvidedPlugins());
    }

    /** 그 이름의 플러그인이 있는가(provides 포함). */
    @Override
    public boolean hasDependency(String pluginIdentifier) {
        for (PluginMeta m : loaded()) if (m.getName().equals(pluginIdentifier) || m.getProvidedPlugins().contains(pluginIdentifier)) return true;
        return false;
    }

    /** 플러그인이 꺼내 간 그래프(아무도 안 꺼냈으면 null — 그때는 물을 때마다 설명 파일에서 센다)와 거기 넣은 설명들. */
    private static volatile MutableGraph<String> graph;
    private static final Set<PluginMeta> IN_GRAPH = Collections.newSetFromMap(new IdentityHashMap<>());

    /** Paper PaperPluginManagerImpl#getInstanceManagerGraph: 의존 그래프 하나. 고치면 {@link #isTransitiveDependency} 의 답에도 들어간다. */
    public static MutableGraph<String> graph() {
        List<PluginMeta> loaded = loaded();
        synchronized (INSTANCE) {
            if (graph == null) graph = GraphBuilder.directed().build();
            sync(graph, loaded);
            return graph;
        }
    }

    /** 새로 읽은 플러그인은 넣고, 내린 플러그인은 뺀다(Paper MetaDependencyTree add·remove). */
    private static void sync(MutableGraph<String> g, List<PluginMeta> loaded) {
        Set<PluginMeta> now = Collections.newSetFromMap(new IdentityHashMap<>());
        now.addAll(loaded);
        IN_GRAPH.removeIf(m -> {
            if (now.contains(m)) return false;
            g.removeNode(m.getName());
            return true;
        });
        for (PluginMeta m : now) {
            if (!IN_GRAPH.add(m)) continue;
            g.addNode(m.getName());
            Map<String, Set<String>> own = new HashMap<>();
            edges(own, m);
            for (String to : own.get(m.getName())) if (!to.equals(m.getName())) g.putEdge(m.getName(), to);
        }
    }

    private static List<PluginMeta> loaded() {
        return ((PaperPluginClassLoaderStorage) PaperClassLoaderStorage.instance()).getGlobalGroup().getClassLoaders().stream()
                .map(ConfiguredPluginClassLoader::getConfiguration).toList();
    }
}

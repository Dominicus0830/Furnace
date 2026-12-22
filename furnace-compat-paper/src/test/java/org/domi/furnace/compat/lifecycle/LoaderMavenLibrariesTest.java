package org.domi.furnace.compat.lifecycle;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.bukkit.plugin.PluginDescriptionFile;
import org.domi.furnace.api.plugin.PluginFormat;
import org.domi.furnace.compat.paper.fixtures.JarCompiler;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Paper loader 의 MavenLibraryResolver: loader 가 돌려준 좌표·저장소를 서버 해석기로 푼다(HuskHomes·PlugManX·nightcore 식, 2026-12-21 실측 회귀). */
class LoaderMavenLibrariesTest {

    @TempDir
    Path tmp;

    private static final String LOADER = """
            package ml;
            import io.papermc.paper.plugin.loader.*;
            import io.papermc.paper.plugin.loader.library.impl.MavenLibraryResolver;
            import org.eclipse.aether.artifact.DefaultArtifact;
            import org.eclipse.aether.graph.Dependency;
            import org.eclipse.aether.repository.RemoteRepository;
            public final class Loader implements PluginLoader {
                @Override public void classloader(PluginClasspathBuilder b) {
                    MavenLibraryResolver r = new MavenLibraryResolver();
                    r.addDependency(new Dependency(new DefaultArtifact("com.example:lib:1.0"), null));
                    r.addRepository(new RemoteRepository.Builder("extra", "default", "https://repo.example.com/maven/").build());
                    b.addLibrary(r);
                }
            }
            """;

    @Test
    void mavenLibrariesResolveThroughTheServerHost() throws Exception {
        Path jar = JarCompiler.jar(tmp.resolve("ml.jar"), "name: Ml\nversion: '1'\nmain: ml.Main\n", Map.of("ml.Loader", LOADER));
        Path resolved = tmp.resolve("lib-1.0.jar");
        List<String> asked = new ArrayList<>();
        PluginFormat.LibraryHost host = (plugin, coordinates, repositories) -> {
            asked.add(plugin + " " + coordinates + " " + repositories);
            return List.of(resolved);
        };
        PluginDescriptionFile meta = new PluginDescriptionFile("Ml", "1", "ml.Main");
        List<Path> out = new PluginBootstraps().loaderLibraries(meta, new PluginBootstraps.Extras(null, "ml.Loader", Map.of()), jar, host, tmp);
        assertEquals(List.of(resolved), out);
        assertEquals(List.of("Ml [com.example:lib:1.0] [https://repo.example.com/maven/]"), asked);
    }
}

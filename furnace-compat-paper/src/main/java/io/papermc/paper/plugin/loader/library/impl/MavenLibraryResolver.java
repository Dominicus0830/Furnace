package io.papermc.paper.plugin.loader.library.impl;

import io.papermc.paper.plugin.loader.library.ClassPathLibrary;
import io.papermc.paper.plugin.loader.library.LibraryLoadingException;
import io.papermc.paper.plugin.loader.library.LibraryStore;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.domi.furnace.compat.lifecycle.PluginBootstraps;
import org.eclipse.aether.artifact.Artifact;
import org.eclipse.aether.graph.Dependency;
import org.eclipse.aether.repository.RemoteRepository;

/**
 * Paper API: Maven 좌표로 라이브러리를 받는다. Paper 는 Maven Resolver 로 받지만 Furnace 는 서버의 해석기(plugins.compat.libraries.declared 를 따른다)를
 * 쓴다 — Maven Central 에서 먼저, 없으면 플러그인이 {@link #addRepository} 로 더한 저장소를 차례로 시도한다(Paper 처럼 적힌 저장소 모두 허용).
 */
public class MavenLibraryResolver implements ClassPathLibrary {

    private final List<Dependency> dependencies = new ArrayList<>();
    private final List<RemoteRepository> repositories = new ArrayList<>();

    public void addDependency(Dependency dependency) {
        this.dependencies.add(dependency);
    }

    public void addRepository(RemoteRepository repository) {
        this.repositories.add(repository);
    }

    @Override
    public void register(LibraryStore store) throws LibraryLoadingException {
        if (this.dependencies.isEmpty()) return;
        List<String> coordinates = new ArrayList<>();
        for (Dependency d : this.dependencies) {
            Artifact a = d.getArtifact();
            coordinates.add(a.getGroupId() + ":" + a.getArtifactId() + ":" + a.getVersion() + (a.getClassifier().isEmpty() ? "" : ":" + a.getClassifier()));
        }
        List<Path> jars;
        try {
            jars = PluginBootstraps.resolveLibraries(coordinates, this.repositories.stream().map(RemoteRepository::getUrl).toList());
        } catch (Exception e) {
            throw new LibraryLoadingException("Error resolving libraries " + coordinates, e);
        }
        for (Path jar : jars) store.addLibrary(jar);
    }

    /** Paper: 환경 변수·시스템 속성으로 바꿀 수 있는 Maven Central 미러 주소. */
    public static final String MAVEN_CENTRAL_DEFAULT_MIRROR = defaultMirror();

    private static String defaultMirror() {
        String central = System.getenv("PAPER_DEFAULT_CENTRAL_REPOSITORY");
        if (central == null) central = System.getProperty("org.bukkit.plugin.java.LibraryLoader.centralURL");
        return central == null ? "https://maven-central.storage-download.googleapis.com/maven2" : central;
    }
}

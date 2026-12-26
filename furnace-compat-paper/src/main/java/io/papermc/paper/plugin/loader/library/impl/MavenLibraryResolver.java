package io.papermc.paper.plugin.loader.library.impl;

import org.apache.maven.repository.internal.MavenRepositorySystemUtils;
import org.eclipse.aether.DefaultRepositorySystemSession;
import org.eclipse.aether.RepositorySystem;
import org.eclipse.aether.collection.CollectRequest;
import org.eclipse.aether.connector.basic.BasicRepositoryConnectorFactory;
import org.eclipse.aether.impl.DefaultServiceLocator;
import org.eclipse.aether.repository.LocalRepository;
import org.eclipse.aether.repository.RepositoryPolicy;
import org.eclipse.aether.resolution.ArtifactResult;
import org.eclipse.aether.resolution.DependencyRequest;
import org.eclipse.aether.resolution.DependencyResolutionException;
import org.eclipse.aether.resolution.DependencyResult;
import org.eclipse.aether.spi.connector.RepositoryConnectorFactory;
import org.eclipse.aether.spi.connector.transport.TransporterFactory;
import org.eclipse.aether.transfer.AbstractTransferListener;
import org.eclipse.aether.transfer.TransferCancelledException;
import org.eclipse.aether.transfer.TransferEvent;
import org.eclipse.aether.transport.http.HttpTransporterFactory;
import org.jetbrains.annotations.NotNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.io.File;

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

    private static final Logger logger = LoggerFactory.getLogger("MavenLibraryResolver");
}

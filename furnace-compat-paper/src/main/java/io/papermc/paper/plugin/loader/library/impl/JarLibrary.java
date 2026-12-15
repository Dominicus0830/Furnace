package io.papermc.paper.plugin.loader.library.impl;

import io.papermc.paper.plugin.loader.library.ClassPathLibrary;
import io.papermc.paper.plugin.loader.library.LibraryLoadingException;
import io.papermc.paper.plugin.loader.library.LibraryStore;
import java.nio.file.Files;
import java.nio.file.Path;

/** Paper API: 이미 있는 jar 파일 하나를 클래스패스에 더한다. */
public class JarLibrary implements ClassPathLibrary {

    private final Path path;

    public JarLibrary(Path path) {
        this.path = path;
    }

    @Override
    public void register(LibraryStore store) throws LibraryLoadingException {
        if (!Files.exists(this.path)) throw new LibraryLoadingException("Could not find library at " + this.path);
        store.addLibrary(this.path);
    }
}

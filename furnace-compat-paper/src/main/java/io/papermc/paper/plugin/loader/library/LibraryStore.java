package io.papermc.paper.plugin.loader.library;

import java.nio.file.Path;

/** Paper API: 라이브러리 jar 를 받는 곳. */
public interface LibraryStore {

    void addLibrary(Path library);
}

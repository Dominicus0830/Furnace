package io.papermc.paper.plugin.loader.library;

/** Paper API: 클래스패스에 더할 라이브러리 하나(묶음). */
public interface ClassPathLibrary {

    void register(LibraryStore store) throws LibraryLoadingException;
}

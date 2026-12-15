package io.papermc.paper.plugin.loader.library;

/** Paper API: 라이브러리를 받지 못했다. */
public class LibraryLoadingException extends RuntimeException {

    public LibraryLoadingException(String message) {
        super(message);
    }

    public LibraryLoadingException(String message, Exception cause) {
        super(message, cause);
    }
}

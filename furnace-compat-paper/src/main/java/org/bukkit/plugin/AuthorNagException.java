package org.bukkit.plugin;

/** Bukkit API: 플러그인 작성자가 고쳐야 할 사용(지울 예정인 API 등)을 알리는 예외. 경고 로그의 스택 자리에 쓴다. */
@SuppressWarnings("serial")
public class AuthorNagException extends RuntimeException {

    private final String message;

    public AuthorNagException(final String message) { this.message = message; }

    @Override
    public String getMessage() { return message; }
}

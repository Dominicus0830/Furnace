package net.minecraft.server;

import java.util.function.Supplier;

/**
 * 바닐라 기동 준비 표시. 플러그인이 이 클래스를 볼 때 바닐라 서버는 언제나 준비가 끝난 뒤이므로 표시는 처음부터 참이고,
 * {@link #bootStrap()} 을 다시 부르면 바닐라처럼 아무 일도 하지 않는다. 레지스트리 내용은 {@code BuiltInRegistries} 가 서버 값으로 채운다.
 */
public class Bootstrap {
    private static volatile boolean isBootstrapped = true;

    public Bootstrap() {}

    public static void bootStrap() {}

    public static void checkBootstrapCalled(Supplier<String> callSite) {}
}

package org.spigotmc;

/**
 * Spigot 비동기 감시(Paper 1.21.1 과 같다): 틱 스레드(주 스레드·region·전역 스레드)가 아니면 오류 로그를 남기고 IllegalStateException.
 * Paper 처럼 {@link #enabled} 는 검사에 쓰지 않는다(플러그인이 읽고 쓰는 칸으로만 남아 있다).
 */
public class AsyncCatcher {

    public static boolean enabled = true;

    private static final org.slf4j.Logger LOGGER = org.slf4j.LoggerFactory.getLogger("net.minecraft.server.MinecraftServer");

    public AsyncCatcher() {}

    public static void catchOp(String reason) {
        if (org.domi.furnace.compat.thread.PrimaryThread.isPrimary() || org.domi.furnace.api.Furnace.server().scheduler().isTickThread()) return;
        LOGGER.error("Thread " + Thread.currentThread().getName() + " failed main thread check: " + reason, new Throwable());
        throw new IllegalStateException("Asynchronous " + reason + "!");
    }
}

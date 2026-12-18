package org.domi.furnace.compat.shimgen.o3;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URLClassLoader;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * 12-18 서버 틱 반복 상태(MinecraftServer.tickCount·running·tickTimesNanos·serverThread 등 리다이렉트) 정답기: Paper 몸통 getter 가
 * 서버 값(Furnace currentTick·종료 여부·틱 시간 표본·전역 틱 스레드)을 내는지, NMS 화이트리스트 강제 쓰기가 Bukkit 설정에 들어가는지,
 * getCommandStorage 가 서버 명령 저장소(/data storage)와 같은 값을 보는지 본다.
 */
@Tag("full-shells")
class ServerLoopShellTest {

    static final String WANT = """
            getTickCount=true
            isRunning=true
            hasStopped=false
            isStopped=false
            getTickTimesNanos.length=100
            getAverageTickTimeNanos=true
            getCurrentSmoothedTickTime=true
            getRunningThread=true
            isShutdown=false
            getNextTickTime=true
            """;

    @Test
    void paperServerLoopGettersReadTheServer() throws Exception {
        ClassLoader old = Thread.currentThread().getContextClassLoader();
        String values, whitelist, storage;
        try (URLClassLoader shim = new URLClassLoader("shim", ShimLoaderUrls.urls().toArray(java.net.URL[]::new), ClassLoader.getPlatformClassLoader())) {
            Class<?> sp = Class.forName(ShimServerLoopProbe.class.getName(), true, shim);
            assertTrue(sp.getClassLoader() == shim, "shim probe must come from the isolated loader");
            Thread.currentThread().setContextClassLoader(shim);
            sp.getMethod("init").invoke(null);
            try {
                values = (String) sp.getMethod("values").invoke(null);
                whitelist = (String) sp.getMethod("whitelist").invoke(null);
                storage = (String) sp.getMethod("storage").invoke(null);
            } finally {
                sp.getMethod("close").invoke(null);
            }
        } finally {
            Thread.currentThread().setContextClassLoader(old);
        }
        assertEquals(WANT, values);
        assertEquals("flip bukkit=true nms=true", whitelist);
        assertEquals("x=5 y=3 server=true cmd=true keys=true same=true", storage);
    }
}

package org.domi.furnace.server.plugin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URL;
import java.net.URLClassLoader;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;

/** 끌 때 플러그인 코드를 돌고 있는 스레드는 데몬이어도 기다리고, 쉬는 스레드는 기다리지 않는다. */
class PluginThreadsTest {

    /** 플러그인처럼 이름 없는 로더에 올릴 일. JDK 만 쓴다. */
    public static final class Work implements Runnable {
        private final AtomicBoolean done;
        private final long millis;

        public Work(AtomicBoolean done, Long millis) {
            this.done = done;
            this.millis = millis;
        }

        @Override
        public void run() {
            long end = System.nanoTime() + millis * 1_000_000L;
            while (System.nanoTime() < end) Thread.onSpinWait();
            done.set(true);
        }
    }

    private static Thread start(ClassLoader loader, AtomicBoolean done, long millis) throws Exception {
        Runnable work = (Runnable) loader.loadClass(Work.class.getName())
                .getConstructor(AtomicBoolean.class, Long.class).newInstance(done, millis);
        Thread t = new Thread(work, "plugin-save");
        t.setDaemon(true);
        t.start();
        return t;
    }

    @Test
    void waitsForPluginWorkAndNamesWhatIsLeft() throws Exception {
        URL classes = Work.class.getProtectionDomain().getCodeSource().getLocation();
        try (var loader = new URLClassLoader(new URL[] {classes}, null)) {
            var done = new AtomicBoolean();
            start(loader, done, 500);
            assertEquals(List.of(), PluginThreads.awaitBusy(5_000));
            assertTrue(done.get(), "일이 끝나기 전에 돌아왔다");

            var later = new AtomicBoolean();
            Thread slow = start(loader, later, 2_000);
            assertTrue(PluginThreads.awaitBusy(200).contains("plugin-save"));
            slow.join();
        }
    }
}

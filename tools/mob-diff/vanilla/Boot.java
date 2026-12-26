import net.minecraft.server.*;

import java.lang.reflect.*;
import java.util.concurrent.atomic.AtomicReference;

/** 바닐라 전용 서버를 이 JVM 안에서 띄우고 서버 객체를 찾는다. */
public class Boot {
    static MinecraftServer start() throws Exception {
        Main.main(new String[] {"nogui"});
        while (true) {
            for (Thread t : Thread.getAllStackTraces().keySet())
                if (t.getName().equals("Server thread")) {
                    Field h = Thread.class.getDeclaredField("holder");
                    h.setAccessible(true);
                    Object holder = h.get(t);
                    Field tk = holder.getClass().getDeclaredField("task");
                    tk.setAccessible(true);
                    Object task = tk.get(holder);
                    for (Field f : task.getClass().getDeclaredFields()) {
                        f.setAccessible(true);
                        if (f.get(task) instanceof AtomicReference<?> a
                                && a.get() instanceof MinecraftServer s
                                && s.isReady()) return s;
                    }
                }
            Thread.sleep(50);
        }
    }
}

package org.domi.furnace.compat.log;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.InputStream;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Mojang LogUtils 와 같은 필드 이름에 Paper 의 getClassLogger 가 더해지고 부른 클래스의 짧은 이름을 쓰는가. */
class LogUtilsPatchTest {

    /** 원본에서 쓰는 부분만 흉내 낸 것. */
    public static class Utils {
        private static final StackWalker STACK_WALKER = StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE);

        public static Logger getLogger() { return LoggerFactory.getLogger(STACK_WALKER.getCallerClass()); }
    }

    @Test
    void addsGetClassLogger() throws Exception {
        byte[] original;
        try (InputStream in = Utils.class.getResourceAsStream("LogUtilsPatchTest$Utils.class")) {
            original = in.readAllBytes();
        }
        byte[] patched = new LogUtilsPatch().apply(original);
        Class<?> utils = new ClassLoader(getClass().getClassLoader()) {
            Class<?> define() { return defineClass(Utils.class.getName(), patched, 0, patched.length); }
        }.define();
        assertEquals("LogUtilsPatchTest", ((Logger) utils.getMethod("getClassLogger").invoke(null)).getName());
        assertEquals(LogUtilsPatchTest.class.getName(), ((Logger) utils.getMethod("getLogger").invoke(null)).getName(), "getLogger 는 그대로 긴 이름");
        assertEquals(patched.length, new LogUtilsPatch().apply(patched).length, "이미 있으면 다시 넣지 않는다");
    }
}

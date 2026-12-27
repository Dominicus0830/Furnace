package org.domi.furnace.compat.shimgen.o3;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.net.URL;
import java.net.URLClassLoader;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * 12-27 "늘 던지던 메서드 다시 가르기"에서 채운 것 정답기: 플러그인이 NMS 물건으로 Craft 객체를 만드는 생성자·{@code getHandle()} 과
 * 도움말·데이터팩·등록부·설정 값 변환 같은 Paper 내부 메서드가 전체 껍데기 위에서 서버의 진짜 상태를 읽고 쓰는지 본다.
 */
@Tag("full-shells")
class FilledMembersShellTest {

    @Test
    @SuppressWarnings("unchecked")
    void filledMembersReadAndWriteServerState() throws Exception {
        ClassLoader old = Thread.currentThread().getContextClassLoader();
        try (URLClassLoader shim = new URLClassLoader("shim", ShimLoaderUrls.urls().toArray(URL[]::new), ClassLoader.getPlatformClassLoader())) {
            Class<?> p = Class.forName(FilledMembersProbe.class.getName(), true, shim);
            assertSame(shim, p.getClassLoader(), "probe must come from the isolated loader");
            Thread.currentThread().setContextClassLoader(shim);
            assertEquals("", String.join("\n", (List<String>) p.getMethod("run").invoke(null)));
        } finally {
            Thread.currentThread().setContextClassLoader(old);
        }
    }
}

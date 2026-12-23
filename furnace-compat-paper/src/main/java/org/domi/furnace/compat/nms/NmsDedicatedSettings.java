package org.domi.furnace.compat.nms;

import java.lang.reflect.Field;
import java.nio.file.Path;
import java.util.Properties;
import net.minecraft.server.dedicated.DedicatedServer;
import net.minecraft.server.dedicated.DedicatedServerProperties;
import net.minecraft.server.dedicated.DedicatedServerSettings;
import org.domi.furnace.compat.CompatInternals;

/**
 * 전용 서버 {@code settings} 필드 리다이렉트(2026-12-17). Paper 의 {@code DedicatedServer} 몸통은 이 필드에서 {@code getProperties()} 로
 * server.properties 값(스폰 보호 반경·명령 블록·압축 문턱 …)을 읽는다. Furnace 서버가 지금 쥔 server.properties 값으로 Paper 의
 * {@link DedicatedServerProperties} 를 그대로 만들어(명령줄 옵션은 없음 = {@code null}, Paper 도 그때는 파일 값만 쓴다) 쥐어 준다 —
 * 값 해석·기본값은 Paper 코드 그대로다. 서버 쪽 값이 바뀌면(다른 객체) 다시 만든다.
 *
 * <p>{@code DedicatedServerSettings} 의 Paper 생성자는 명령줄 옵션에서 파일 경로를 읽으므로 생성자 없이 만들고 두 필드(파일 경로·값)만 채운다.
 * 파일 경로는 Paper 기본값과 같은 {@code server.properties}. 값을 바꿔 저장하는 Paper 몸통(white-list·잠수 시간)은 손 shim 이 Furnace 서버로
 * 돌린다 — 파일을 두 곳에서 따로 쓰지 않게.
 */
public final class NmsDedicatedSettings {

    private NmsDedicatedSettings() {}

    /** 서버 값 사본 하나와 그것으로 만든 설정. */
    private record Cache(Properties source, DedicatedServerSettings settings) {}

    private static volatile Cache cache;

    /** {@code DedicatedServer.settings} 읽기. */
    public static DedicatedServerSettings settings(DedicatedServer self) {
        Properties now = CompatInternals.get().serverProperties();
        Cache c = cache;
        if (c == null || c.source() != now) cache = c = new Cache(now, build(now));
        return c.settings();
    }

    private static DedicatedServerSettings build(Properties values) {
        // Paper Settings 는 받은 Properties 에 기본값을 써 넣는다 — 서버가 준 사본은 읽기 전용이라 한 번 더 복사한다
        Properties copy = new Properties();
        copy.putAll(values);
        DedicatedServerProperties props = new DedicatedServerProperties(copy, null);
        DedicatedServerSettings out = (DedicatedServerSettings) NmsBoundBehaviors.allocate(DedicatedServerSettings.class);
        set(out, "source", Path.of("server.properties"));
        set(out, "properties", props);
        return out;
    }

    private static void set(DedicatedServerSettings target, String name, Object value) {
        try {
            Field f = DedicatedServerSettings.class.getDeclaredField(name);
            f.setAccessible(true);
            f.set(target, value);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("DedicatedServerSettings." + name, e);
        }
    }
}

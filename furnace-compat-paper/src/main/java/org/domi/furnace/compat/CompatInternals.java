// 호환 계층이 서버 다리(Internals)를 꺼내는 한 곳. Furnace#internals() 는 부른 플러그인을 알아내려고 호출 스택을 훑는다(한 번에 수 µs) —
// 호환 계층이 부를 때는 남길 이름이 없으므로 서버마다 한 번만 꺼내 둔다(시험은 한 JVM 에서 서버를 여러 번 띄운다).
package org.domi.furnace.compat;

import org.domi.furnace.api.Furnace;
import org.domi.furnace.api.internal.Internals;

public final class CompatInternals {

    private CompatInternals() {}

    private record Cached(Furnace server, Internals bridge) {}

    private static volatile Cached cached;

    /** 지금 서버의 다리. */
    public static Internals get() { return of(Furnace.server()); }

    /** 그 서버의 다리. */
    public static Internals of(Furnace server) {
        Cached c = cached;
        if (c == null || c.server != server) cached = c = new Cached(server, server.internals());
        return c.bridge;
    }
}

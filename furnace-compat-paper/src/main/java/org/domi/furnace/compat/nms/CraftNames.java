package org.domi.furnace.compat.nms;

import org.domi.furnace.api.GameVersion;
import java.lang.invoke.MethodHandles;

/**
 * CraftBukkit 버전 접미사 규칙과 리플렉션 다리(H6).
 *
 * <p>Spigot 은 CraftBukkit 을 {@code org.bukkit.craftbukkit.v1_21_R1.*} 에 두고, Paper(1.20.5 이후)와 Furnace 는 접미사 없는
 * {@code org.bukkit.craftbukkit.*} 에 둔다. 두 이름 모두로 컴파일된 플러그인이 돌도록 플러그인 클래스를 올릴 때 바이트코드의 클래스 참조를
 * 바꾸고({@link NmsClassTransformer}), 문자열로 이름을 만드는 리플렉션({@code Class.forName}·{@code ClassLoader.loadClass}·
 * {@code Lookup.findClass})은 이 클래스의 정적 메서드로 돌려 이름을 푼다.
 *
 * <p>이 서버 버전(1.21.1)의 접미사 {@value #VERSION} 만 푼다 — 다른 접미사({@code v1_20_R3} 등)는 그대로라 진짜처럼 없다
 * ({@code ClassNotFoundException}). 여러 버전 모듈을 싣고 "어느 버전 클래스가 있나"로 고르는 라이브러리가 엉뚱한 모듈을 고르지 않게 하기 위해서다.
 * 접미사가 없는 이름은 아무것도 바꾸지 않는다.
 */
public final class CraftNames {

    /** CraftBukkit 1.21·1.21.1 의 패키지 접미사. */
    public static final String VERSION = GameVersion.CRAFT_PACKAGE_SUFFIX;

    static final String PLAIN = "org.bukkit.craftbukkit.";
    static final String VERSIONED = PLAIN + VERSION + ".";
    static final String PLAIN_INTERNAL = "org/bukkit/craftbukkit/";
    static final String VERSIONED_INTERNAL = PLAIN_INTERNAL + VERSION + "/";

    /** 1.20.3 에 org.bukkit 으로 옮긴 이벤트의 옛 이름 앞머리 — Paper(CraftBukkit {@code Commodore})가 옛 플러그인의 참조를 바꾼다. */
    static final String LEGACY_EVENTS_INTERNAL = "org/spigotmc/event/entity/";
    private static final String[] MOVED_EVENTS = {"EntityMountEvent", "EntityDismountEvent"};

    private CraftNames() {}

    /** 옮긴 이벤트의 옛 이름(sep 구분)이면 새 이름, 아니면 같은 문자열. */
    private static String moved(String name, char sep) {
        if (name.indexOf("spigotmc") < 0) return name;
        for (String e : MOVED_EVENTS) {
            name = name.replace("org" + sep + "spigotmc" + sep + "event" + sep + "entity" + sep + e,
                    "org" + sep + "bukkit" + sep + "event" + sep + "entity" + sep + e);
        }
        return name;
    }

    /** 이진 이름(점 구분, 배열 이름 {@code [Lorg.bukkit...;} 포함)의 이 서버 버전 접미사를 지운다. 없으면 같은 문자열. */
    public static String canonical(String name) {
        if (name == null) return name;
        name = moved(name, '.');
        if (name.indexOf(VERSIONED) < 0) return name;
        return name.replace(VERSIONED, PLAIN);
    }

    /** 내부 이름(슬래시 구분)의 이 서버 버전 접미사를 지운다. 없으면 같은 문자열. */
    public static String canonicalInternal(String internalName) {
        if (internalName == null) return internalName;
        if (internalName.startsWith(LEGACY_EVENTS_INTERNAL)) return moved(internalName, '/');
        if (!internalName.startsWith(VERSIONED_INTERNAL)) return internalName;
        return PLAIN_INTERNAL + internalName.substring(VERSIONED_INTERNAL.length());
    }

    /**
     * 접미사 없는 CraftBukkit 이름에 이 서버 버전 접미사를 붙인다(옵션 {@code version-package=versioned} 의 이름 읽기).
     * 패키지 이름({@code org.bukkit.craftbukkit})·클래스 이름·배열 이름 모두. CraftBukkit 이 아니거나 이미 붙었으면 그대로.
     */
    public static String versioned(String name) {
        if (name == null) return null;
        if (name.equals("org.bukkit.craftbukkit")) return VERSIONED.substring(0, VERSIONED.length() - 1);
        int i = name.indexOf(PLAIN);
        if (i < 0 || name.startsWith(VERSION + ".", i + PLAIN.length())) return name;
        return name.substring(0, i) + VERSIONED + name.substring(i + PLAIN.length());
    }

    // ------------------------------------------------------------------ 리플렉션 다리 (변환된 플러그인 바이트코드가 부른다)

    /**
     * 리플렉션으로 찾는 이름: 접미사를 풀고, Spigot NMS 클래스 이름을 Mojang 이름으로 바꾼다(대응표를 쓰는 플러그인은 그 표(H7d), 아니면 {@link SpigotClassAliases})
     * (Paper 가 Spigot 이름 플러그인의 리플렉션 문자열을 바꾸는 것과 같다). 배열 이름({@code [Lnet.minecraft…;})도.
     */
    static String resolve(String name, String plugin) {
        String n = canonical(name);
        if (n == null || plugin == null || !n.contains("net.minecraft.")) return n;
        SpigotMappings m = SpigotMappings.forPlugin(plugin);
        if (n.startsWith("[")) {
            int l = n.indexOf('L');
            if (l < 0 || !n.endsWith(";")) return n;
            String element = n.substring(l + 1, n.length() - 1);
            String mapped = m != null ? m.mapClassName(element) : SpigotClassAliases.mojang(element);
            return mapped == null || mapped.equals(element) ? n : n.substring(0, l + 1) + mapped + ";";
        }
        // Spigot 이름 대응표를 쓰지 않는 플러그인도 Spigot 클래스 이름은 풀린다(Paper 와 같다)
        String mapped = m != null ? m.mapClassName(n) : SpigotClassAliases.mojang(n);
        return mapped == null || mapped.equals(n) ? n : mapped;
    }

    /** {@code Class.forName(name)} 대신 — 부른 클래스의 로더로 찾고 초기화한다(원래와 같다). 없으면 원래 이름으로 ClassNotFoundException. */
    public static Class<?> forName(String name, Class<?> caller) throws ClassNotFoundException { return forName(name, caller, null); }

    /** 위와 같고, 없는 NMS 이름이면 플러그인 이름으로 한 번 경고한다(H7a). */
    public static Class<?> forName(String name, Class<?> caller, String plugin) throws ClassNotFoundException {
        String n = resolve(name, plugin);
        try {
            return Class.forName(n, true, caller.getClassLoader());
        } catch (ClassNotFoundException e) {
            NmsReflect.classMissing(plugin, name);
            if (n == name) throw e;
            throw new ClassNotFoundException(name, e);
        } catch (LinkageError e) {
            throw initTrapAsMissing(e, n, name, plugin);
        }
    }

    /** {@code Class.forName(name, initialize, loader)} 대신. */
    public static Class<?> forName(String name, boolean initialize, ClassLoader loader) throws ClassNotFoundException {
        return forName(name, initialize, loader, null);
    }

    public static Class<?> forName(String name, boolean initialize, ClassLoader loader, String plugin) throws ClassNotFoundException {
        String n = resolve(name, plugin);
        try {
            return Class.forName(n, initialize, loader);
        } catch (ClassNotFoundException e) {
            Class<?> c = fromServer(n, initialize, loader);
            if (c != null) return c;
            NmsReflect.classMissing(plugin, name);
            if (n == name) throw e;
            throw new ClassNotFoundException(name, e);
        } catch (LinkageError e) {
            throw initTrapAsMissing(e, n, name, plugin);
        }
    }

    /**
     * 전체 껍데기(T-260)의 클래스 초기화 덫이면 "클래스 없음"(ClassNotFoundException)으로 바꾼다 — 그 클래스는 PR 전에는 없었고, 흔한 감지 관용구
     * {@code try { Class.forName(…) } catch (ClassNotFoundException e) { 대체 길 }} 이 그대로 대체 길로 가야 한다. 다른 연결 오류는 그대로 다시 던진다.
     */
    private static ClassNotFoundException initTrapAsMissing(LinkageError e, String resolved, String name, String plugin) throws LinkageError {
        if (!NmsShell.isInitTrap(e, resolved)) throw e;
        NmsReflect.classMissing(plugin, name);
        return new ClassNotFoundException(name, e);
    }

    /**
     * Paper 의 스레드 문맥 로더({@code Thread.currentThread().getContextClassLoader()})는 서버·Bukkit 클래스를 모두 본다. Furnace 의 문맥 로더는 서버 본체의
     * 시스템 로더라 호환 계층의 클래스가 안 보이므로, 그 로더로 찾다 없으면 호환 계층의 로더에서 한 번 더 찾는다. 다른 로더면 null.
     */
    private static Class<?> fromServer(String name, boolean initialize, ClassLoader loader) {
        ClassLoader server = CraftNames.class.getClassLoader();
        if (loader == null || loader == server || loader != ClassLoader.getSystemClassLoader()) return null;
        try {
            return Class.forName(name, initialize, server);
        } catch (ClassNotFoundException e) {
            return null;
        } catch (LinkageError e) {
            if (NmsShell.isInitTrap(e, name)) return null;
            throw e;
        }
    }

    /** {@code loader.loadClass(name)} 대신(loader 가 null 이면 원래처럼 NullPointerException). */
    public static Class<?> loadClass(ClassLoader loader, String name) throws ClassNotFoundException { return loadClass(loader, name, null); }

    public static Class<?> loadClass(ClassLoader loader, String name, String plugin) throws ClassNotFoundException {
        String n = resolve(name, plugin);
        try {
            return loader.loadClass(n);
        } catch (ClassNotFoundException e) {
            Class<?> c = fromServer(n, false, loader);
            if (c != null) return c;
            NmsReflect.classMissing(plugin, name);
            if (n == name) throw e;
            throw new ClassNotFoundException(name, e);
        }
    }

    /** {@code lookup.findClass(name)} 대신. */
    public static Class<?> findClass(MethodHandles.Lookup lookup, String name) throws ClassNotFoundException, IllegalAccessException {
        return findClass(lookup, name, null);
    }

    public static Class<?> findClass(MethodHandles.Lookup lookup, String name, String plugin) throws ClassNotFoundException, IllegalAccessException {
        String n = resolve(name, plugin);
        try {
            return lookup.findClass(n);
        } catch (ClassNotFoundException e) {
            NmsReflect.classMissing(plugin, name);
            if (n == name) throw e;
            throw new ClassNotFoundException(name, e);
        }
    }
}

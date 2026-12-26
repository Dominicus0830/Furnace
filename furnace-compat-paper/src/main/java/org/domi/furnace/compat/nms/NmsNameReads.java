package org.domi.furnace.compat.nms;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * 이름 읽기 다리(변환된 플러그인 바이트코드가 부른다, {@link NmsClassTransformer}). Paper 1.20.1 서버는 실행 때 NMS 가 Spigot 이름이고 CraftBukkit 패키지에
 * 버전 접미사가 있다. Furnace 는 Mojang 이름·접미사 없는 이름으로 돌므로, 플러그인이 읽는 이름을 Paper 의 이름으로 돌려준다
 * (예: {@code packet.getClass().getSimpleName().equals("PacketPlayOutChat")}). 돌려준 이름으로 다시 찾으면 {@link CraftNames}·{@link NmsReflect} 가 푼다.
 * NMS·CraftBukkit 이 아닌 것과 표에 없는 이름은 그대로다.
 */
public final class NmsNameReads {

    private NmsNameReads() {}

    /** {@code Class#getName()}. */
    public static String getName(Class<?> c, boolean versioned, String plugin) {
        if (c.isArray()) {
            Class<?> e = element(c);
            String raw = c.getName(), name = getName(e, versioned, plugin);
            return name.equals(e.getName()) ? raw : raw.substring(0, raw.indexOf('L') + 1) + name + ";";
        }
        String n = c.getName();
        if (n.startsWith("net.minecraft.")) return spigot(c, n, plugin);
        return versioned ? CraftNames.versioned(n) : n;
    }

    /** {@code Class#getSimpleName()}. */
    public static String getSimpleName(Class<?> c, boolean versioned, String plugin) {
        String simple = c.getSimpleName();
        Class<?> e = element(c);
        String n = e.getName();
        if (simple.isEmpty() || !n.startsWith("net.minecraft.")) return simple;
        String s = spigot(e, n, plugin);
        if (s.equals(n)) return simple;
        return s.substring(Math.max(s.lastIndexOf('.'), s.lastIndexOf('$')) + 1) + "[]".repeat(dimensions(c));
    }

    /** {@code Class#getTypeName()}. */
    public static String getTypeName(Class<?> c, boolean versioned, String plugin) {
        return getName(element(c), versioned, plugin) + "[]".repeat(dimensions(c));
    }

    /** {@code Class#getCanonicalName()}. */
    public static String getCanonicalName(Class<?> c, boolean versioned, String plugin) {
        String canonical = c.getCanonicalName();
        Class<?> e = element(c);
        String n = e.getName(), s = getName(e, versioned, plugin);
        return canonical == null || s.equals(n) ? canonical : s.replace('$', '.') + "[]".repeat(dimensions(c));
    }

    /** {@code Class#getPackageName()}. NMS 패키지는 두 이름표가 같다. */
    public static String getPackageName(Class<?> c, boolean versioned, String plugin) {
        return versioned ? CraftNames.versioned(c.getPackageName()) : c.getPackageName();
    }

    /** {@code Package#getName()}. */
    public static String getName(Package p, boolean versioned, String plugin) {
        return versioned ? CraftNames.versioned(p.getName()) : p.getName();
    }

    /** {@code Field#getName()}. */
    public static String getName(Field f, boolean versioned, String plugin) {
        SpigotMappings m = SpigotMappings.forPlugin(plugin);
        return m == null || !nms(f.getDeclaringClass()) ? f.getName() : m.spigotFieldName(f);
    }

    /** {@code Method#getName()}. */
    public static String getName(Method method, boolean versioned, String plugin) {
        SpigotMappings m = SpigotMappings.forPlugin(plugin);
        return m == null || !nms(method.getDeclaringClass()) ? method.getName() : m.spigotMethodName(method);
    }

    private static boolean nms(Class<?> c) { return c.getName().startsWith("net.minecraft."); }

    private static String spigot(Class<?> c, String name, String plugin) {
        SpigotMappings m = SpigotMappings.forPlugin(plugin);
        return m == null ? name : m.spigotClassName(c);
    }

    private static Class<?> element(Class<?> c) {
        while (c.isArray()) c = c.getComponentType();
        return c;
    }

    private static int dimensions(Class<?> c) {
        int n = 0;
        for (; c.isArray(); c = c.getComponentType()) n++;
        return n;
    }
}

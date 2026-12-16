package org.domi.furnace.compat.nms;

import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * 서버 행동 → 같은 단순 이름 바닐라 행동 클래스(2026-12-16, 설계 docs/compat/bound-mob-ai-views-2026-12-16.md 3장). 후보는 호환 jar 의 껍데기 참조 틀 목록
 * ({@code META-INF/furnace/shell-refs.txt}, 명세 ref 줄 — entity-behaviors.spec) 중 {@code net.minecraft.world.entity} 아래의 바닐라 {@code BehaviorControl} 구현이고
 * 추상이 아닌 것. 서버 행동 클래스 사슬을 아래부터 올라가며 처음 맞는 이름을 쓴다(서버 RunOne → 바닐라 RunOne). 보기는 생성자 없이 만든다 — 바닐라 생성자 인자는
 * 행동마다 달라 서버 값을 넣을 길이 없고, 필드는 => bound 로 서버 값을 읽으며 BehaviorControl 메서드는 -> @bound 로 서버가 돌린다.
 */
final class NmsBoundBehaviors {

    private static final String REFS = "META-INF/furnace/shell-refs.txt";

    private NmsBoundBehaviors() {}

    /** 단순 이름 → 바닐라 클래스 이름(점 꼴). */
    private static final Map<String, String> BY_SIMPLE = load();

    private static final ClassValue<Optional<Class<?>>> VANILLA = new ClassValue<>() {
        @Override
        protected Optional<Class<?>> computeValue(Class<?> server) {
            for (Class<?> c = server; c != null && c != Object.class; c = c.getSuperclass()) {
                String n = BY_SIMPLE.get(c.getSimpleName());
                if (n == null) continue;
                try {
                    Class<?> v = Class.forName(n, false, NmsBoundBehaviors.class.getClassLoader());
                    if (net.minecraft.world.entity.ai.behavior.BehaviorControl.class.isAssignableFrom(v) && !v.isInterface() && !Modifier.isAbstract(v.getModifiers())) {
                        return Optional.of(v);
                    }
                } catch (ClassNotFoundException | LinkageError e) {
                    // 껍데기가 없는 실행(일반 시험) — 위 클래스로
                }
            }
            return Optional.empty();
        }
    };

    /** 서버 행동 클래스에 맞는 바닐라 행동 클래스, 없으면 null. */
    static Class<?> vanillaClass(Class<?> server) { return VANILLA.get(server).orElse(null); }

    /** 생성자 없이 만든다. */
    static Object allocate(Class<?> c) {
        try {
            return UNSAFE.allocateInstance(c);
        } catch (InstantiationException e) {
            throw new IllegalStateException("cannot allocate " + c.getName(), e);
        }
    }

    private static final sun.misc.Unsafe UNSAFE = unsafe();

    private static sun.misc.Unsafe unsafe() {
        try {
            Field f = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
            f.setAccessible(true);
            return (sun.misc.Unsafe) f.get(null);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Map<String, String> load() {
        Map<String, String> out = new HashMap<>();
        try {
            Enumeration<URL> urls = NmsBoundBehaviors.class.getClassLoader().getResources(REFS);
            while (urls.hasMoreElements()) {
                try (InputStream in = urls.nextElement().openStream()) {
                    for (String l : new String(in.readAllBytes(), StandardCharsets.UTF_8).split("\n")) {
                        String n = l.strip();
                        if (!n.startsWith("net/minecraft/world/entity/") || n.indexOf('$') >= 0) continue;
                        out.putIfAbsent(n.substring(n.lastIndexOf('/') + 1), n.replace('/', '.'));
                    }
                }
            }
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        return Map.copyOf(out);
    }
}

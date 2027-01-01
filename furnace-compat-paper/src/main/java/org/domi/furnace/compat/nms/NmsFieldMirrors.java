package org.domi.furnace.compat.nms;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.domi.furnace.compat.i18n.CompatLang;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 거울 필드 ↔ 접근자(설계 shell-refs-and-field-redirect-2026-11-27 4.4, PR D). 리다이렉트 필드는 shim 에 같은 모양의 거울로 선언돼 리플렉션이 Paper 와 같은
 * {@link Field} 를 받지만, 거울은 값 통로가 아니다 — {@link NmsReflect} 의 걸개가 원래 호출(접근 검사·final 거절이 Paper 와 같게) 뒤 여기서 값을 접근자로 오가게 한다.
 * 거울에 쓴 값을 다시 읽지 않으므로(쓰기는 넘긴 인자 값 그대로) 다른 스레드의 리플렉션 쓰기와 섞여도 값이 사라지지 않는다(검토 5).
 * 찾기는 선언 클래스마다 {@link ClassValue} 한 번 — 리다이렉트가 아닌 필드의 걸개 비용은 그 조회뿐이다.
 */
final class NmsFieldMirrors {

    private static final Logger LOG = LoggerFactory.getLogger("Furnace");
    private static final Set<String> WARNED = ConcurrentHashMap.newKeySet();

    /** 거울 하나: 리다이렉트 줄, 필드 형식, 접근자(읽기 {@code (Decl)T}, 쓰기 {@code (Decl,T)V} 또는 null). */
    record Mirror(NmsSymbols.FieldRedirect redirect, Class<?> type, MethodHandle getter, MethodHandle setter, RuntimeException broken) {
        String target() { return redirect.decl().replace('/', '.') + "#" + redirect.name(); }

        /** 접근자를 찾지 못한 거울이면 그 실패(이 필드만 실패 — 같은 클래스의 다른 필드 리플렉션은 그대로). */
        private void check() {
            if (broken != null) throw broken;
        }

        /** 접근자 읽기(상자에 담은 필드 값). */
        Object read(Object self) {
            check();
            try {
                return getter.invoke(self);
            } catch (Throwable t) {
                throw rethrow(t);
            }
        }

        /** 접근자 쓰기. value 는 원래 {@code Field.set*} 가 받아들인 값(넓히기 전) — 필드 형식으로 넓혀 넘긴다. 쓰기 접근자가 없으면 거절. */
        void write(Object self, Object value) {
            check();
            if (setter == null) throw refuse(null, target(), CompatLang.t("nms.field-redirect-read-only"));
            try {
                setter.invoke(self, widen(value, type));
            } catch (Throwable t) {
                throw rethrow(t);
            }
        }
    }

    private static volatile NmsSymbols symbols = NmsSymbols.RUNTIME;
    private static volatile ClassValue<Map<String, Mirror>> mirrors = newMirrors();

    private NmsFieldMirrors() {}

    /** 시험용: 다른 색인(대역 shim 로더)으로 바꾼다. */
    static void use(NmsSymbols s) {
        symbols = s;
        mirrors = newMirrors();
    }

    /** 걸개를 걸 만한가 — 리다이렉트가 하나도 없으면 변환기가 걸개를 넣지 않는다. */
    static boolean active(NmsSymbols s) { return s.hasRedirects(); }

    private static ClassValue<Map<String, Mirror>> newMirrors() {
        return new ClassValue<>() {
            @Override
            protected Map<String, Mirror> computeValue(Class<?> c) { return build(c); }
        };
    }

    private static Map<String, Mirror> build(Class<?> c) {
        NmsSymbols s = symbols;
        var list = s.redirectsOf(c.getName().replace('.', '/'));
        if (list.isEmpty()) return Map.of();
        Map<String, Mirror> out = new HashMap<>();
        for (NmsSymbols.FieldRedirect fr : list) {
            Field f;
            try {
                f = c.getDeclaredField(fr.name());
            } catch (NoSuchFieldException e) {
                continue;   // 거울이 없다(빌드 시험 ShimSpecBuildTest 가 막는다) — 리플렉션은 원래 예외 그대로
            }
            if (Modifier.isStatic(f.getModifiers()) || !org.objectweb.asm.Type.getDescriptor(f.getType()).equals(fr.desc())) continue;
            try {
                Class<?> acc = accessorClass(fr.accessor().replace('/', '.'), c);
                MethodHandles.Lookup l = MethodHandles.publicLookup();
                Class<?> self = fr.objectSelf() ? Object.class : c;   // 공개가 아닌 선언 클래스는 접근자가 Object 로 받는다
                Class<?> value = fr.objectValue() ? Object.class : f.getType();   // 공개가 아닌 값 형도 마찬가지
                MethodHandle g = l.findStatic(acc, fr.getter(), MethodType.methodType(value, self));
                MethodHandle st = fr.setter() == null ? null : l.findStatic(acc, fr.setter(), MethodType.methodType(void.class, self, value));
                if (fr.objectSelf() || fr.objectValue()) {
                    g = g.asType(MethodType.methodType(f.getType(), c));
                    if (st != null) st = st.asType(MethodType.methodType(void.class, c, f.getType()));
                }
                out.put(fr.name(), new Mirror(fr, f.getType(), g, st, null));
            } catch (ReflectiveOperationException | LinkageError e) {
                // 접근자를 못 찾으면 이 필드의 리플렉션만 실패한다(거울 기본값을 조용히 주지 않는다) — 같은 클래스의 다른 필드는 그대로
                out.put(fr.name(), new Mirror(fr, f.getType(), null, null,
                        new IllegalStateException("field redirect accessor missing for " + fr.decl() + "#" + fr.name() + ": " + e, e)));
            }
        }
        return Map.copyOf(out);
    }

    /**
     * 접근자 클래스: shim 클래스의 로더(시험의 대역 shim 처럼 접근자가 shim 곁에 있을 때) → 호환 모듈 로더(껍데기 jar 의 합친 사본이 거울을 선언해도
     * 접근자는 호환 jar 에 있다) 순.
     */
    private static Class<?> accessorClass(String name, Class<?> shim) throws ClassNotFoundException {
        ClassLoader own = shim.getClassLoader();
        try {
            return Class.forName(name, true, own);
        } catch (ClassNotFoundException e) {
            ClassLoader compat = NmsFieldMirrors.class.getClassLoader();
            if (compat == own) throw e;
            return Class.forName(name, true, compat);
        }
    }

    /** 이 Field 가 리다이렉트 거울이면 그 거울, 아니면 null. */
    static Mirror of(Field f) {
        Map<String, Mirror> m = mirrors.get(f.getDeclaringClass());
        if (m.isEmpty()) return null;
        Mirror x = m.get(f.getName());
        return x != null && x.type() == f.getType() ? x : null;
    }

    /**
     * {@code Lookup.find*(refc, name, type)} 가 푼 필드가 거울이면 그 거울(JVM 필드 해석처럼 refc 부터 상위 클래스로 올라가 처음 선언한 클래스에서 멈춘다 —
     * 원래 호출이 이미 성공했으므로 인스턴스 필드다). 아니면 null.
     */
    static Mirror resolve(Class<?> refc, String name, Class<?> type) {
        if (refc == null || name == null || !symbols.redirectNames().contains(name)) return null;
        for (Class<?> k = refc; k != null; k = k.getSuperclass()) {
            Mirror m = mirrors.get(k).get(name);
            if (m != null && m.type() == type) return m;
            for (Field f : k.getDeclaredFields()) if (f.getName().equals(name)) return null;   // 같은 이름을 스스로 선언(가림)
        }
        return null;
    }

    /** 원래 핸들 h 대신 접근자 읽기 핸들(형식은 h 와 같게). */
    static MethodHandle getterLike(Mirror m, MethodHandle h) {
        m.check();
        return m.getter().asType(h.type());
    }

    /**
     * 원래 핸들 h 대신 접근자 쓰기 핸들(형식은 h 와 같게). 쓰기 접근자가 없으면 부를 때 거절하는 핸들 — 만들기만 하고 읽기만 하는 플러그인이 있다
     * (ProtocolLib 의 필드 접근자는 getter·setter 를 함께 만든다).
     */
    static MethodHandle setterLike(Mirror m, MethodHandle h, String plugin) {
        m.check();
        if (m.setter() != null) return m.setter().asType(h.type());
        return MethodHandles.dropArguments(MethodHandles.insertArguments(DENY_WRITE, 0, plugin, m.target()), 0, h.type().parameterList());
    }

    private static final MethodHandle DENY_WRITE = denyWriteHandle();

    private static MethodHandle denyWriteHandle() {
        try {
            return MethodHandles.lookup().findStatic(NmsFieldMirrors.class, "denyWrite", MethodType.methodType(void.class, String.class, String.class));
        } catch (ReflectiveOperationException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    private static void denyWrite(String plugin, String target) {
        throw refuse(plugin, target, CompatLang.t("nms.field-redirect-read-only"));
    }

    /** 거울 VarHandle 의 읽기·쓰기가 부를 접근자. 쓰기 접근자가 없으면 거절. */
    static MethodHandle handleOf(Mirror m, boolean write) {
        m.check();
        if (!write) return m.getter();
        if (m.setter() == null) throw refuse(null, m.target(), CompatLang.t("nms.field-redirect-read-only"));
        return m.setter();
    }

    /** 구멍 표에 세고 (플러그인, 대상)마다 한 번 경고한 뒤 던질 예외. plugin 이 null 이면 호출 자리에서 찾는다. */
    static UnsupportedNmsCall refuse(String plugin, String target, String why) {
        String who = plugin != null ? plugin : NmsCaller.pluginName();
        if (who == null) who = "?";
        NmsGaps.trapped(who, target, UnsupportedNmsLink.FIELD);
        if (WARNED.add(who + '\0' + target)) LOG.warn(CompatLang.t("compat.nms-unsupported-call", who, "reflection", target, why));
        return new UnsupportedNmsCall(target, why);
    }

    // ───────────────────────── 값 바꾸기 — 원래 Field.get*/set* 가 이미 넓히기 규칙을 확인했다 ─────────────────────────

    /** set* 이 받은 값을 필드 형식의 상자로(넓히기 변환). 참조 필드면 그대로. */
    static Object widen(Object v, Class<?> type) {
        if (!type.isPrimitive() || v == null) return v;
        if (type == boolean.class) return (Boolean) v;
        if (type == char.class) return (Character) v;
        long whole = v instanceof Character ch ? ch : v instanceof Number n && !(v instanceof Float || v instanceof Double) ? n.longValue() : 0;
        boolean real = v instanceof Float || v instanceof Double;
        if (type == int.class) return (int) whole;
        if (type == long.class) return whole;
        if (type == short.class) return (short) whole;
        if (type == byte.class) return (byte) whole;
        if (type == float.class) return real ? ((Number) v).floatValue() : (float) whole;
        if (type == double.class) return real ? ((Number) v).doubleValue() : (double) whole;
        throw new IllegalArgumentException("cannot widen " + v.getClass().getName() + " to " + type);
    }

    static int asInt(Object v) { return v instanceof Character c ? c : ((Number) v).intValue(); }

    static long asLong(Object v) { return v instanceof Character c ? c : ((Number) v).longValue(); }

    static float asFloat(Object v) { return v instanceof Character c ? c : ((Number) v).floatValue(); }

    static double asDouble(Object v) { return v instanceof Character c ? c : ((Number) v).doubleValue(); }

    static RuntimeException rethrow(Throwable t) {
        if (t instanceof RuntimeException r) return r;
        if (t instanceof Error e) throw e;
        return new IllegalStateException(t);
    }

    /** 시험용. */
    static void resetWarnings() { WARNED.clear(); }
}

package org.domi.furnace.compat.nms;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 필드 리다이렉트 {@code => bound} 의 대상(2026-12-16, 설계 docs/compat/bound-mob-ai-views-2026-12-16.md) — "묶였으면 서버, 아니면 자기 필드".
 * 묶인 보기({@link NmsBoundView})면 서버 객체의 같은 이름 필드, 아니면 껍데기 필드 자신(바닐라와 같은 값 자리 — 플러그인이 new 로 만든 길찾기·제어는
 * Paper 몸통 복사가 이 필드로 돈다). 자기 필드는 선언 클래스의 비공개 조회 핸들로 읽고 쓴다: 이 클래스가 거울 바로 읽기 금지의 유일한 예외다
 * (=> bound 필드는 거울이 아니라 진짜 값 자리라서).
 */
public final class NmsBoundFields {

    private NmsBoundFields() {}

    private record Own(MethodHandle getter, MethodHandle setter, Class<?> type) {}

    private static final ClassValue<ConcurrentHashMap<String, Own>> OWN = new ClassValue<>() {
        @Override
        protected ConcurrentHashMap<String, Own> computeValue(Class<?> type) { return new ConcurrentHashMap<>(); }
    };

    /** 읽기: 묶인 보기면 서버 값, 아니면 자기 필드(상자 값). */
    public static Object named(Object self, Class<?> decl, String name, String key) {
        NmsBoundView v = NmsBoundCalls.view(self);
        if (v != null) {
            Object r = v.furnaceBoundField(key);
            // 열거형 필드: 서버는 상수 이름을 준다 — 같은 이름의 바닐라 상수
            if (r instanceof String s && own(decl, name).type.isEnum()) return enumConstant(own(decl, name).type, s);
            return r;
        }
        try {
            return own(decl, name).getter.invoke(self);
        } catch (RuntimeException | Error e) {
            throw e;
        } catch (Throwable t) {
            throw new IllegalStateException(t);
        }
    }

    /** 쓰기: 묶인 보기면 서버 필드, 아니면 자기 필드. */
    public static void setNamed(Object self, Class<?> decl, String name, String key, Object value) {
        NmsBoundView v = NmsBoundCalls.view(self);
        if (v != null) {
            v.furnaceSetBoundField(key, value instanceof Enum<?> e ? e.name() : value);
            return;
        }
        Own o = own(decl, name);
        if (o.setter == null) throw new IllegalStateException(decl.getName() + "#" + name + " is final");
        try {
            o.setter.invoke(self, value);
        } catch (RuntimeException | Error e) {
            throw e;
        } catch (Throwable t) {
            throw new IllegalStateException(t);
        }
    }

    /** 공개가 아닌 선언 클래스(접근자가 이름을 못 쓴다 — 색인 object-self): 이진 이름으로 self 의 상위 사슬에서 찾는다. */
    public static Object named(Object self, String decl, String name, String key) { return named(self, declared(self, decl), name, key); }

    public static void setNamed(Object self, String decl, String name, String key, Object value) { setNamed(self, declared(self, decl), name, key, value); }

    private static Class<?> declared(Object self, String decl) {
        for (Class<?> c = self.getClass(); c != null; c = c.getSuperclass()) if (c.getName().equals(decl)) return c;
        throw new ClassCastException(self.getClass().getName() + " is not a " + decl);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Object enumConstant(Class<?> type, String name) { return Enum.valueOf((Class) type, name); }

    private static Own own(Class<?> decl, String name) {
        return OWN.get(decl).computeIfAbsent(name, n -> {
            try {
                var f = decl.getDeclaredField(n);
                var lookup = MethodHandles.privateLookupIn(decl, MethodHandles.lookup());
                MethodHandle g = lookup.unreflectGetter(f).asType(MethodType.methodType(Object.class, Object.class));
                MethodHandle s = java.lang.reflect.Modifier.isFinal(f.getModifiers()) ? null
                        : lookup.unreflectSetter(f).asType(MethodType.methodType(void.class, Object.class, Object.class));
                return new Own(g, s, f.getType());
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException("cannot reach " + decl.getName() + "#" + n, e);
            }
        });
    }
}

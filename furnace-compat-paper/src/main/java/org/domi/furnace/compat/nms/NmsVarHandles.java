package org.domi.furnace.compat.nms;

import java.lang.invoke.CallSite;
import java.lang.invoke.ConstantCallSite;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.invoke.VarHandle;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import org.domi.furnace.compat.i18n.CompatLang;
import org.objectweb.asm.Type;

/**
 * 거울 필드({@link NmsFieldMirrors})의 VarHandle. 플러그인은 Paper 와 같은 형식의 VarHandle 을 받고, 플러그인 바이트코드의 읽기·쓰기 호출
 * ({@code get}·{@code set} 과 그 Volatile·Opaque·Acquire·Release 꼴)은 {@link NmsClassTransformer} 가 {@link #site} 로 돌려 접근자로 오간다.
 *
 * <p>값을 견주고 바꾸는 접근(compareAndSet·getAndAdd 등)은 접근자 둘로 나누면 원자적이지 않으므로 돌리지 않는다. 그 호출과, 바뀌지 않은 코드
 * (JDK 의 {@code varHandleInvoker} 등)로 넘어간 핸들은 거울을 조용히 만지지 않고 {@link UnsupportedNmsCall} 로 거절된다 — 핸들의 첫 좌표에
 * 늘 던지는 거르개를 끼워 둔다.
 */
public final class NmsVarHandles {

    private NmsVarHandles() {}

    /** 거울 핸들 → 그 거울(VarHandle 의 equals 는 같은 객체다). 플러그인이 놓은 핸들은 저절로 빠진다. */
    private static final Map<VarHandle, NmsFieldMirrors.Mirror> MIRRORS = Collections.synchronizedMap(new WeakHashMap<>());

    private static final MethodHandle REFUSE, IS_MIRROR, ACCESSOR;
    /** {@code MethodHandles.filterCoordinates} — Java 22 부터 정식이고 21 에서는 미리 보기라 이름으로 부른다(실행 때는 같은 메서드다). */
    private static final Method FILTER;
    /** 거르개를 끼운 핸들의 클래스. 보통 필드·배열 핸들은 이 비교 하나로 걸러진다. */
    private static final Class<?> FILTERED;

    static {
        try {
            MethodHandles.Lookup l = MethodHandles.lookup();
            REFUSE = l.findStatic(NmsVarHandles.class, "refuse", MethodType.methodType(Object.class, String.class, String.class, Object.class));
            IS_MIRROR = l.findStatic(NmsVarHandles.class, "isMirror", MethodType.methodType(boolean.class, VarHandle.class));
            ACCESSOR = l.findStatic(NmsVarHandles.class, "accessor", MethodType.methodType(MethodHandle.class, VarHandle.AccessMode.class, MethodType.class, VarHandle.class));
            FILTER = MethodHandles.class.getMethod("filterCoordinates", VarHandle.class, int.class, MethodHandle[].class);
            FILTERED = filterFirst(MethodHandles.arrayElementVarHandle(Object[].class), MethodHandles.identity(Object[].class)).getClass();
        } catch (ReflectiveOperationException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    /** 거울 필드의 핸들 v 대신 줄 핸들(좌표·값 형식과 지원하는 접근 방식은 v 와 같다). */
    static VarHandle mirror(NmsFieldMirrors.Mirror m, VarHandle v, String plugin) {
        Class<?> self = v.coordinateTypes().get(0);
        MethodHandle refuse = MethodHandles.insertArguments(REFUSE, 0, plugin, m.target()).asType(MethodType.methodType(self, self));
        VarHandle out = filterFirst(v, refuse);
        MIRRORS.put(out, m);
        return out;
    }

    private static VarHandle filterFirst(VarHandle v, MethodHandle filter) {
        try {
            return (VarHandle) FILTER.invoke(null, v, 0, new MethodHandle[] {filter});
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Object refuse(String plugin, String target, Object self) {
        throw NmsFieldMirrors.refuse(plugin, target, CompatLang.t("nms.field-redirect-varhandle"));
    }

    /** 변환기가 돌리는 읽기·쓰기 이름. */
    static final java.util.Set<String> GETS = java.util.Set.of("get", "getVolatile", "getOpaque", "getAcquire");
    static final java.util.Set<String> SETS = java.util.Set.of("set", "setVolatile", "setOpaque", "setRelease");

    /** 변환기가 돌리는 호출인가: 인스턴스 필드 꼴의 읽기(객체 하나)·쓰기(객체와 값). 배열·바이트 보기·메모리 조각 접근은 거울일 수 없다. */
    static boolean rewrites(String name, String desc) {
        int values = GETS.contains(name) ? 0 : SETS.contains(name) ? 1 : -1;
        if (values < 0) return false;
        Type[] args = Type.getArgumentTypes(desc);
        return args.length == values + 1 && args[0].getSort() == Type.OBJECT && !args[0].getInternalName().startsWith("java/lang/foreign/");
    }

    /**
     * 바꾼 호출 자리({@code invokedynamic}, 형식은 (VarHandle, 원래 인자…)원래 반환). 거울 핸들이면 접근자를, 아니면 원래 호출과 같은 일을 한다.
     */
    public static CallSite site(MethodHandles.Lookup caller, String mode, MethodType type) {
        VarHandle.AccessMode access = VarHandle.AccessMode.valueFromMethodName(mode);
        MethodType plain = type.dropParameterTypes(0, 1);
        MethodHandle direct = MethodHandles.varHandleInvoker(access, plain);
        // (VarHandle, 인자…) → 접근자 핸들을 골라 (핸들, 인자…) 로
        MethodHandle mirrored = MethodHandles.filterArguments(MethodHandles.exactInvoker(plain), 0, MethodHandles.insertArguments(ACCESSOR, 0, access, plain));
        return new ConstantCallSite(MethodHandles.guardWithTest(IS_MIRROR, mirrored, direct));
    }

    private static boolean isMirror(VarHandle v) { return v != null && v.getClass() == FILTERED && MIRRORS.containsKey(v); }

    private static MethodHandle accessor(VarHandle.AccessMode mode, MethodType call, VarHandle v) {
        if (!v.isAccessModeSupported(mode)) throw new UnsupportedOperationException();   // JDK 와 같은 예외(final 필드 쓰기)
        MethodHandle h = NmsFieldMirrors.handleOf(MIRRORS.get(v), call.parameterCount() == 2);
        return h.asType(v.accessModeType(mode)).asType(call);
    }
}

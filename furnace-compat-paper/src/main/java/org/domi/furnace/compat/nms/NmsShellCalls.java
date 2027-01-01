package org.domi.furnace.compat.nms;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

/**
 * 전체 껍데기에만 몸통이 있는(Paper 몸통 복사) 공개 메서드를 손 코드에서 부른다. 얇은 틀에는 그 메서드가 없어 컴파일 때 이름으로 부를 수 없다.
 * 몸통이 던진 예외는 그대로 나간다. 껍데기 없이(얇은 틀만으로) 부르면 {@link UnsupportedNmsCall}.
 */
public final class NmsShellCalls {

    private NmsShellCalls() {}

    /** 정적 메서드. */
    public static Object invokeStatic(Class<?> owner, String name, MethodType type, Object... args) {
        try {
            return run(MethodHandles.publicLookup().findStatic(owner, name, type), args);
        } catch (NoSuchMethodException | IllegalAccessException e) {
            throw missing(owner, name, e);
        }
    }

    /** 생성자. */
    @SuppressWarnings("unchecked")
    public static <T> T construct(Class<T> owner, MethodType type, Object... args) {
        try {
            return (T) run(MethodHandles.publicLookup().findConstructor(owner, type), args);
        } catch (NoSuchMethodException | IllegalAccessException e) {
            throw missing(owner, "<init>", e);
        }
    }

    /** 객체 메서드(하위 클래스가 덮었으면 그것). */
    public static Object invoke(Class<?> owner, String name, MethodType type, Object self, Object... args) {
        try {
            return run(MethodHandles.publicLookup().findVirtual(owner, name, type).bindTo(java.util.Objects.requireNonNull(self, name)), args);
        } catch (NoSuchMethodException | IllegalAccessException e) {
            throw missing(owner, name, e);
        }
    }

    private static UnsupportedNmsCall missing(Class<?> owner, String name, Exception cause) {
        var u = new UnsupportedNmsCall(owner.getSimpleName() + "#" + name, "the body of this method is only in the full compatibility shells");
        u.initCause(cause);
        return u;
    }

    private static Object run(MethodHandle handle, Object[] args) {
        try {
            return handle.invokeWithArguments(args);
        } catch (RuntimeException | Error e) {
            throw e;
        } catch (Throwable t) {
            throw new IllegalStateException(t);
        }
    }
}

package org.domi.furnace.compat.nms;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** 바닐라 FenceBlock 생성자의 {@code occlusionByIndex = makeShapes(2, 1, 16, 6, 15)}. 두 메서드는 전체 껍데기에만 있어 반사로 부른다. */
public final class NmsFenceShapes {

    private NmsFenceShapes() {}

    private static final Map<Object, Object[]> SHAPES = new ConcurrentHashMap<>();

    public static Object occlusion(Object fence, Object state) {
        Object[] shapes = SHAPES.computeIfAbsent(fence, f -> (Object[]) call(f, "makeShapes",
                new Class<?>[] {float.class, float.class, float.class, float.class, float.class}, 2.0F, 1.0F, 16.0F, 6.0F, 15.0F));
        return shapes[(int) call(fence, "getAABBIndex", new Class<?>[] {state.getClass()}, state)];
    }

    private static Object call(Object target, String name, Class<?>[] types, Object... args) {
        try {
            for (Class<?> c = target.getClass(); c != null; c = c.getSuperclass()) {
                for (Method m : c.getDeclaredMethods()) {
                    if (m.getName().equals(name) && m.getParameterCount() == args.length) {
                        m.setAccessible(true);
                        return m.invoke(target, args);
                    }
                }
            }
            throw new UnsupportedNmsCall("FenceBlock#" + name, "the Paper shell of this method is not on the class path");
        } catch (java.lang.reflect.InvocationTargetException e) {
            if (e.getCause() instanceof RuntimeException r) throw r;
            throw new IllegalStateException(e.getCause());
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }
}

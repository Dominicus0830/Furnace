package org.domi.furnace.compat.nms;

import java.lang.reflect.InvocationTargetException;
import net.minecraft.world.inventory.ContainerData;

/** 창의 Paper 몸통 메서드·필드를 부른다. 그 몸통은 전체 껍데기에만 있어 손 코드의 컴파일 대상에는 없다(창 객체의 가상 호출이라 플러그인 하위 클래스의 재정의를 따른다). */
public final class NmsMenuCalls {
    private NmsMenuCalls() {}

    public static Object call(Object target, String name) { return call(target, name, new Class<?>[0]); }

    public static Object call(Object target, String name, Class<?> type, Object arg) { return call(target, name, new Class<?>[] {type}, arg); }

    public static Object call(Object target, String name, Class<?>[] types, Object... args) {
        try {
            var m = target.getClass().getMethod(name, types);
            m.setAccessible(true);
            return m.invoke(target, args);
        } catch (InvocationTargetException e) {
            throw rethrow(e.getCause());
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(target.getClass().getName() + "#" + name, e);
        }
    }

    public static Object callStatic(Object ofClass, String name, Class<?> type, Object arg) { return call(ofClass, name, type, arg); }

    /** 컴파일 대상에 없는 형을 인자로 받는 정적 메서드. */
    public static Object invokeStatic(Class<?> owner, String name, Class<?> type, Object arg) {
        try {
            return owner.getMethod(name, type).invoke(null, arg);
        } catch (InvocationTargetException e) {
            throw rethrow(e.getCause());
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(owner.getName() + "#" + name, e);
        }
    }

    /**
     * 창의 데이터 칸 읽기. 플러그인이 만든 창은 창의 칸({@code addDataSlot} 으로 단 것)이 원본이고, 서버가 연 창의 보기는 칸이 없어 그 값을 아는 창 메서드(serverGetter)에 묻는다.
     */
    public static int data(net.minecraft.world.inventory.AbstractContainerMenu menu, int id, String serverGetter) {
        return menu.furnaceServerView() ? (int) call(menu, serverGetter) : menu.furnaceDataSlots().get(id).get();
    }

    /** 바닐라 setData: 데이터 칸에 넣고 바뀐 것을 알린다. 서버가 연 창은 서버 창에 쓴다. */
    public static void setData(net.minecraft.world.inventory.AbstractContainerMenu menu, int id, int value) {
        if (menu.furnaceServerView()) {
            call(menu, "setData", new Class<?>[] {int.class, int.class}, id, value);
            return;
        }
        menu.furnaceDataSlots().get(id).set(value);
        menu.broadcastChanges();
    }

    public static ContainerData containerData(Object menu, String field) {
        for (Class<?> c = menu.getClass(); c != null; c = c.getSuperclass()) {
            try {
                var f = c.getDeclaredField(field);
                f.setAccessible(true);
                return (ContainerData) f.get(menu);
            } catch (NoSuchFieldException next) {
                // 상위에서 찾는다
            } catch (IllegalAccessException e) {
                throw new IllegalStateException(menu.getClass().getName() + "#" + field, e);
            }
        }
        throw new IllegalStateException(menu.getClass().getName() + " has no field " + field);
    }

    @SuppressWarnings("unchecked")
    private static <T extends Throwable> RuntimeException rethrow(Throwable t) throws T { throw (T) t; }
}

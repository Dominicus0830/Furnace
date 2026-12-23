package org.domi.furnace.compat.nms;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * 묶인 보기 메서드의 머리(2026-12-16, 명세 {@code -> @bound}, 생성기 BoundCalls)와 보기 찾기. 설계 docs/compat/bound-mob-ai-views-2026-12-16.md 3장.
 * <ul>
 *   <li>하위 클래스 보기: {@link NmsBoundView} 를 구현한 손 클래스(길찾기·제어) — {@link NmsBoundView#furnaceBound()} 가 참일 때.</li>
 *   <li>할당 보기: 생성자 없이 만든 바닐라 클래스 객체(행동 — 바닐라 생성자 인자가 행동마다 달라 하위 클래스로 부를 수 없다)를 {@link #bind} 로 등록한 것.</li>
 * </ul>
 * 둘 다 아니면 껍데기 자신(플러그인이 new 로 만든 것)이라 Paper 몸통·자기 필드로 돈다.
 */
public final class NmsBoundCalls {

    /** 할당 보기 → 서버 쪽 손잡이. 보기가 버려지면 같이 사라진다(바닐라 행동은 equals·hashCode 를 덮지 않는다 — 같음이 곧 같은 객체). */
    private static final Map<Object, NmsBoundView> ALLOCATED = Collections.synchronizedMap(new WeakHashMap<>());

    /**
     * 객체에 손잡이 칸이 있는 클래스(생성기 BoundCalls#slots)의 그 칸. 블록 엔티티 부품의 손잡이는 블록 엔티티를 붙들고 블록 엔티티는 부품을 붙들므로,
     * 전역 표에 두면 값이 열쇠를 붙들어 지워지지 않는다. 객체에 두면 셋이 함께 버려진다.
     */
    private static final ClassValue<java.lang.reflect.Field> SLOT = new ClassValue<>() {
        @Override
        protected java.lang.reflect.Field computeValue(Class<?> type) {
            for (Class<?> c = type; c != null; c = c.getSuperclass()) {
                for (java.lang.reflect.Field f : c.getDeclaredFields()) if (f.getName().equals("furnace$bound")) {
                        f.setAccessible(true);   // BeeData 는 공개 클래스가 아니다
                        return f;
                    }
            }
            return null;
        }
    };

    private NmsBoundCalls() {}

    /** 할당 보기를 묶는다. */
    public static void bind(Object view, NmsBoundView handle) {
        java.lang.reflect.Field slot = SLOT.get(view.getClass());
        if (slot == null) ALLOCATED.put(view, handle);
        else set(slot, view, handle);
    }

    /** 묶음을 푼다(그 뒤로는 제 필드의 값). */
    public static void unbind(Object view) {
        java.lang.reflect.Field slot = SLOT.get(view.getClass());
        if (slot == null) ALLOCATED.remove(view);
        else set(slot, view, null);
    }

    private static void set(java.lang.reflect.Field slot, Object view, Object handle) {
        try {
            slot.set(view, handle);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    /** self 가 묶인 보기면 그 손잡이, 아니면 null. */
    public static NmsBoundView view(Object self) {
        if (self instanceof NmsBoundView v) return v.furnaceBound() ? v : null;
        java.lang.reflect.Field slot = SLOT.get(self.getClass());
        if (slot != null) {
            try {
                return (NmsBoundView) slot.get(self);
            } catch (IllegalAccessException e) {
                throw new IllegalStateException(e);
            }
        }
        return ALLOCATED.isEmpty() ? null : ALLOCATED.get(self);
    }

    /** 생성 머리: 묶인 보기인가. */
    public static boolean bound(Object self) { return view(self) != null; }

    /** 생성 머리: 서버 객체가 돌린다(인자·돌려줌은 상자 꼴). */
    public static Object call(Object self, String key, Object[] args) {
        NmsBoundView v = view(self);
        if (v == null) throw new IllegalStateException("not a bound view: " + key);
        return v.furnaceBoundCall(key, args);
    }
}

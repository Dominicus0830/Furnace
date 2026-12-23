package org.domi.furnace.compat.nms;

import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import net.minecraft.core.cauldron.CauldronInteraction;

import java.util.AbstractMap;
import java.util.Map;
import java.util.Set;

/**
 * 가마솥 상호작용 표. Paper 는 기동할 때 {@code CauldronInteraction.bootStrap()} 으로 네 표를 채우는데 호환 계층에는 부르는 곳이 없다 —
 * 표를 처음 읽거나 쓸 때 한 번 부른다(클래스 초기화 안에서 바로 부르면 아이템·블록 초기화와 물려 상수가 null 로 굳을 수 있다).
 * 게임의 가마솥 클릭은 서버 표를 보므로, 플러그인이 이 표에 더한 동작은 아직 클릭에 쓰이지 않는다.
 */
public final class NmsCauldrons {

    private NmsCauldrons() {}

    private static volatile boolean filled;
    private static boolean filling;

    private static void fill() {
        if (filled) return;
        synchronized (NmsCauldrons.class) {
            if (filled || filling) return;   // filling: bootStrap 안에서 같은 스레드가 다시 들어온 것
            filling = true;
            try {
                type("").getMethod("bootStrap").invoke(null);
                filled = true;
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException("CauldronInteraction.bootStrap failed", e);
            } finally {
                filling = false;
            }
        }
    }

    private static Class<?> type(String inner) throws ClassNotFoundException {
        return Class.forName("net.minecraft.core.cauldron.CauldronInteraction" + inner, true, NmsCauldrons.class.getClassLoader());
    }

    /** Paper {@code CauldronInteraction.EMPTY}·{@code LAVA} — 빈 가마솥·용암 가마솥이 생성자에서 박는 표. */
    public static CauldronInteraction.InteractionMap constant(String field) {
        try {
            return (CauldronInteraction.InteractionMap) type("").getField(field).get(null);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Paper {@code CauldronInteraction.INTERACTIONS} 에서 이름으로. 모르는 이름이면 null. */
    public static CauldronInteraction.InteractionMap named(String name) {
        try {
            return (CauldronInteraction.InteractionMap) ((Map<?, ?>) type("").getField("INTERACTIONS").get(null)).get(name);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Paper {@code CauldronInteraction.newInteractionMap}: 없는 아이템은 "블록 기본 동작으로". */
    @SuppressWarnings("unchecked")
    public static CauldronInteraction.InteractionMap newMap(String name) {
        try {
            Class<?> action = type("");
            Object pass = java.lang.reflect.Proxy.newProxyInstance(action.getClassLoader(), new Class<?>[] {action}, (self, method, args) -> switch (method.getName()) {
                case "hashCode" -> System.identityHashCode(self);
                case "equals" -> self == args[0];
                case "toString" -> "CauldronInteraction[pass]";
                default -> Class.forName("net.minecraft.world.ItemInteractionResult", true, action.getClassLoader())
                        .getField("PASS_TO_DEFAULT_BLOCK_INTERACTION").get(null);
            });
            Object2ObjectOpenHashMap<Object, Object> real = new Object2ObjectOpenHashMap<>();
            real.defaultReturnValue(pass);
            Object map = type("$InteractionMap").getConstructor(String.class, Map.class).newInstance(name, new Table(real));
            ((Map<Object, Object>) action.getField("INTERACTIONS").get(null)).put(name, map);
            return (CauldronInteraction.InteractionMap) map;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("cannot make the cauldron table " + name, e);
        }
    }

    private static final class Table extends AbstractMap<Object, Object> {
        private final Map<Object, Object> real;

        Table(Map<Object, Object> real) { this.real = real; }

        private Map<Object, Object> m() {
            fill();
            return real;
        }

        @Override public Object get(Object key) { return m().get(key); }
        @Override public boolean containsKey(Object key) { return m().containsKey(key); }
        @Override public int size() { return m().size(); }
        @Override public Object put(Object key, Object value) { return m().put(key, value); }
        @Override public Object remove(Object key) { return m().remove(key); }
        @Override public void clear() { m().clear(); }
        @Override public Set<Entry<Object, Object>> entrySet() { return m().entrySet(); }
    }
}

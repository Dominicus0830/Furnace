package org.domi.furnace.compat.nms;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import org.domi.furnace.api.internal.EntityOverrides;

/**
 * 플러그인 NMS 엔티티 하위 클래스의 재정의 걸개(T-237, 설계 docs/compat/entity-plugin-subclass-design-2026-12-21.md). 플러그인이 엔티티 shim 을 상속해
 * 재정의한 바닐라 메서드를 서버가 바닐라와 같은 차례에 부르도록 서버 엔티티에 단다(넣을 때 {@code EntityOp.Overrides}). 서버가 부르면 shim 객체의 같은
 * 메서드를 가상 호출해 플러그인 재정의로 간다. 재정의 안의 {@code super.x()} 는 shim 의 기본 몸통 — 서버 몸통을 걸개 없이 한 번 도는 {@code DefaultCall} 이다.
 *
 * <p>클래스마다 한 번 재정의 비트를 반사로 구해 둔다. 바닐라 shim 클래스(플러그인 하위 클래스가 아님)는 비트가 0 이라 걸개를 달지 않는다.
 * 서버가 아직 부르지 않는 재정의가 있으면 클래스마다 한 번 알린다(조용히 무시하지 않는다 — 플러그인이 직접 부르는 것은 그대로 닿는다).
 */
public final class NmsEntityOverrides extends EntityOverrides {

    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("Furnace");

    /** 걸개 메서드: 비트 → 이름·인자(Mojang 이름 — 플러그인 클래스는 SpigotRemapper 가 Mojang 이름으로 바꿔 둔다). */
    private record Hook(int bit, String name, Class<?>... params) {}

    private static final List<Hook> HOOKS = List.of(new Hook(TICK, "tick"));

    private static final ClassValue<Integer> MASKS = new ClassValue<>() {
        @Override
        protected Integer computeValue(Class<?> type) { return computeMask(type); }
    };

    private final net.minecraft.world.entity.Entity shim;

    private NmsEntityOverrides(int mask, net.minecraft.world.entity.Entity shim) {
        super(mask);
        this.shim = shim;
    }

    /** 그 shim 객체의 걸개(플러그인 하위 클래스가 아니거나 걸개 메서드를 하나도 재정의하지 않았으면 null). */
    public static EntityOverrides of(net.minecraft.world.entity.Entity shim) {
        int mask = MASKS.get(shim.getClass());
        return mask == 0 ? null : new NmsEntityOverrides(mask, shim);
    }

    /** 그 클래스가 재정의한 걸개 비트(시험용). */
    static int maskOf(Class<?> type) { return MASKS.get(type); }

    @Override
    public void tick() {
        try {
            shim.tick();
        } catch (RuntimeException | VirtualMachineError fatalOrHandled) {
            if (fatalOrHandled instanceof StackOverflowError so) throw new IllegalStateException(so);
            throw fatalOrHandled;
        } catch (Error linkage) {
            // Paper guardEntityTick 은 Throwable 을 잡아 그 엔티티를 지운다 — 서버 틱 고리는 RuntimeException 을 같은 처리로 받는다
            throw new IllegalStateException(linkage);
        }
    }

    /** 플러그인 클래스인가(shim 사슬 밖): net.minecraft 밖이거나 shim 과 다른 로더. */
    private static boolean pluginClass(Class<?> k) {
        return !k.getName().startsWith("net.minecraft.") || k.getClassLoader() != net.minecraft.world.entity.Entity.class.getClassLoader();
    }

    private static int computeMask(Class<?> type) {
        if (!net.minecraft.world.entity.Entity.class.isAssignableFrom(type) || !pluginClass(type)) return 0;
        int mask = 0;
        Set<String> hooked = new TreeSet<>();
        for (Hook h : HOOKS) {
            for (Class<?> k = type; k != null && pluginClass(k); k = k.getSuperclass()) {
                if (declares(k, h.name(), h.params())) {
                    mask |= h.bit();
                    hooked.add(key(h.name(), h.params()));
                    break;
                }
            }
        }
        warnUnhooked(type, hooked);
        return mask;
    }

    private static boolean declares(Class<?> k, String name, Class<?>[] params) {
        try {
            Method m = k.getDeclaredMethod(name, params);
            int mod = m.getModifiers();
            return !Modifier.isStatic(mod) && !Modifier.isPrivate(mod) && !Modifier.isAbstract(mod) && !m.isBridge() && !m.isSynthetic();
        } catch (NoSuchMethodException e) {
            return false;
        }
    }

    /** 플러그인 클래스들이 재정의한 shim 인스턴스 메서드 중 걸개가 아닌 것 — 서버는 그 자리에서 자기 몸통을 돈다. 클래스마다 한 번 알린다. */
    private static void warnUnhooked(Class<?> type, Set<String> hooked) {
        Class<?> shimParent = type;
        while (shimParent != null && pluginClass(shimParent)) shimParent = shimParent.getSuperclass();
        if (shimParent == null) return;
        List<String> unhooked = new ArrayList<>();
        for (Class<?> k = type; k != shimParent; k = k.getSuperclass()) {
            for (Method m : k.getDeclaredMethods()) {
                int mod = m.getModifiers();
                if (Modifier.isStatic(mod) || Modifier.isPrivate(mod) || m.isBridge() || m.isSynthetic()) continue;
                String key = key(m.getName(), m.getParameterTypes());
                if (hooked.contains(key) || unhooked.contains(key)) continue;
                if (overridesShim(shimParent, m)) unhooked.add(key);
            }
        }
        if (!unhooked.isEmpty()) {
            LOG.warn(org.domi.furnace.compat.i18n.CompatLang.t("compat.nms-entity-overrides-unhooked", type.getName(), shimParent.getName(), String.join(", ", unhooked)));
        }
    }

    private static boolean overridesShim(Class<?> shimParent, Method m) {
        for (Class<?> k = shimParent; k != null && k != Object.class; k = k.getSuperclass()) {
            try {
                Method s = k.getDeclaredMethod(m.getName(), m.getParameterTypes());
                int mod = s.getModifiers();
                return !Modifier.isStatic(mod) && !Modifier.isPrivate(mod);
            } catch (NoSuchMethodException e) {
                // 더 위로
            }
        }
        return false;
    }

    private static String key(String name, Class<?>[] params) {
        StringBuilder sb = new StringBuilder(name).append('(');
        for (int i = 0; i < params.length; i++) sb.append(i == 0 ? "" : ",").append(params[i].getSimpleName());
        return sb.append(')').toString();
    }
}

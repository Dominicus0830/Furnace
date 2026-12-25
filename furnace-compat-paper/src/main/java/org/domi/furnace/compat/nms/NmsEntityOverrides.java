package org.domi.furnace.compat.nms;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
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

    private static final List<Hook> HOOKS = List.of(
            new Hook(TICK, "tick"),
            new Hook(RIDE_TICK, "rideTick"),
            new Hook(MOVE, "move", net.minecraft.world.entity.MoverType.class, net.minecraft.world.phys.Vec3.class),
            new Hook(HANDLE_PORTAL, "handlePortal"),
            new Hook(AFFECTED_BY_FLUIDS, "isAffectedByFluids"),
            new Hook(DISMOUNTS_UNDERWATER, "dismountsUnderwater"),
            new Hook(HURT, "hurtServer", net.minecraft.server.level.ServerLevel.class, net.minecraft.world.damagesource.DamageSource.class, float.class));

    /** 클래스마다: 재정의 비트와 비트 자리별 재정의 메서드 손잡이(protected 메서드도 부른다 — 가상 호출이라 더 아래 재정의로 간다). */
    private record Info(int mask, MethodHandle[] handles) {}

    private static final Info NONE = new Info(0, new MethodHandle[0]);

    private static final ClassValue<Info> INFOS = new ClassValue<>() {
        @Override
        protected Info computeValue(Class<?> type) { return computeInfo(type); }
    };

    private final net.minecraft.world.entity.Entity shim;
    private final MethodHandle[] handles;

    private NmsEntityOverrides(Info info, net.minecraft.world.entity.Entity shim) {
        super(info.mask());
        this.shim = shim;
        this.handles = info.handles();
    }

    /** 그 shim 객체의 걸개(플러그인 하위 클래스가 아니거나 걸개 메서드를 하나도 재정의하지 않았으면 null). */
    public static EntityOverrides of(net.minecraft.world.entity.Entity shim) {
        Info info = INFOS.get(shim.getClass());
        return info.mask() == 0 ? null : new NmsEntityOverrides(info, shim);
    }

    private static final Class<?>[] KNOCKBACK = {double.class, double.class, double.class, net.minecraft.world.entity.Entity.class,
            io.papermc.paper.event.entity.EntityKnockbackEvent.Cause.class};
    private static final Class<?>[] DIE = {net.minecraft.world.damagesource.DamageSource.class};
    private static final Class<?>[] INVULNERABLE = {net.minecraft.server.level.ServerLevel.class, net.minecraft.world.damagesource.DamageSource.class};

    /** 접속시킨 플러그인 플레이어가 재정의한 메서드의 걸개(재정의하지 않은 것은 null). */
    public static org.domi.furnace.api.internal.PlayerLifecycle.Hooks playerHooks(net.minecraft.server.level.ServerPlayer shim) {
        Info info = INFOS.get(shim.getClass());
        EntityOverrides hurt = (info.mask() & HURT) == 0 ? null : new NmsEntityOverrides(info, shim);
        MethodHandle knockback = override(shim, "knockback", KNOCKBACK), die = override(shim, "die", DIE), pushable = override(shim, "isPushable"),
                invulnerable = override(shim, "isInvulnerableTo", INVULNERABLE), enemy = override(shim, "canBeSeenAsEnemy"), anyone = override(shim, "canBeSeenByAnyone");
        return new org.domi.furnace.api.internal.PlayerLifecycle.Hooks(hurt,
                knockback == null ? null : (strength, dx, dz, attacker, cause) ->
                        invoke(() -> knockback.invoke(shim, strength, dx, dz, nms(attacker), io.papermc.paper.event.entity.EntityKnockbackEvent.Cause.valueOf(cause))),
                die == null ? null : source -> invoke(() -> die.invoke(shim, sourceOf(source))),
                pushable == null ? null : () -> (Boolean) invoke(() -> pushable.invoke(shim)),
                invulnerable == null ? null : source -> (Boolean) invoke(() -> invulnerable.invoke(shim, shim.serverLevel(), sourceOf(source))),
                enemy == null ? null : () -> (Boolean) invoke(() -> enemy.invoke(shim)),
                anyone == null ? null : () -> (Boolean) invoke(() -> anyone.invoke(shim)));
    }

    /** 플러그인 클래스 사슬이 재정의한 메서드 손잡이(없으면 null). */
    private static MethodHandle override(net.minecraft.server.level.ServerPlayer shim, String name, Class<?>... params) {
        for (Class<?> k = shim.getClass(); k != null && pluginClass(k); k = k.getSuperclass()) {
            Method m = declared(k, name, params);
            if (m == null) continue;
            try {
                m.setAccessible(true);
                return MethodHandles.lookup().unreflect(m);
            } catch (ReflectiveOperationException | RuntimeException e) {
                throw new IllegalStateException("cannot call " + k.getName() + "#" + name + " for the server: " + e, e);
            }
        }
        return null;
    }

    private interface Call { Object run() throws Throwable; }

    private static Object invoke(Call call) {
        try {
            return call.run();
        } catch (RuntimeException | Error e) {
            throw e;
        } catch (Throwable e) {
            throw new IllegalStateException(e);
        }
    }

    /** 그 클래스가 재정의한 걸개 비트(시험용). */
    static int maskOf(Class<?> type) { return INFOS.get(type).mask(); }

    @Override public void tick() { call0(TICK); }

    @Override public void rideTick() { call0(RIDE_TICK); }

    @Override
    public void move(int mover, double dx, double dy, double dz) {
        call2(MOVE, MOVERS[mover], new net.minecraft.world.phys.Vec3(dx, dy, dz));
    }

    @Override public void handlePortal() { call0(HANDLE_PORTAL); }

    @Override public boolean isAffectedByFluids() { return (Boolean) call0(AFFECTED_BY_FLUIDS); }

    @Override public boolean dismountsUnderwater() { return (Boolean) call0(DISMOUNTS_UNDERWATER); }

    @Override
    public boolean hurt(Hurt hurt) {
        return (Boolean) call3(HURT, shim.level(), sourceOf(hurt), hurt.amount());
    }

    /** 서버가 넘긴 피해 → 바닐라 DamageSource(원래 서버 값을 달아 둔다). 엔티티는 그 손잡이의 shim. */
    static net.minecraft.world.damagesource.DamageSource sourceOf(Hurt h) {
        var type = net.minecraft.core.RegistryAccess.SERVER.lookupOrThrow(net.minecraft.core.registries.Registries.DAMAGE_TYPE)
                .getOrThrow(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DAMAGE_TYPE,
                        net.minecraft.resources.ResourceLocation.parse(h.type())));
        double[] p = h.position();
        return new net.minecraft.world.damagesource.DamageSource(type, nms(h.direct()), nms(h.causing()),
                p == null ? null : new net.minecraft.world.phys.Vec3(p[0], p[1], p[2])).furnaceOrigin(h.origin());
    }

    /** 바닐라 DamageSource → 서버로 보낼 피해(shim {@code Entity#hurtServer} — 플러그인 재정의 안의 super.hurtServer 나 바닐라 엔티티 직접 피해). */
    public static Hurt hurtOf(net.minecraft.world.damagesource.DamageSource source, float amount) {
        String type = source.typeHolder().unwrapKey().map(k -> k.location().toString())
                .orElseThrow(() -> new IllegalArgumentException("Entity#hurtServer: damage type " + source.type().msgId() + " is not registered"));
        var pos = source.sourcePositionRaw();
        return new Hurt(type, amount, api(source.getEntity()), api(source.getDirectEntity()),
                pos == null ? null : new double[] {pos.x, pos.y, pos.z}, source.furnaceOrigin());
    }

    private static net.minecraft.world.entity.Entity nms(org.domi.furnace.api.entity.Entity e) {
        if (e == null) return null;
        if (e instanceof org.domi.furnace.api.entity.Player p) return ((org.bukkit.craftbukkit.entity.CraftPlayer) org.domi.furnace.compat.paper.Compat.player(p)).getHandle();
        return ((org.bukkit.craftbukkit.entity.CraftEntity) org.domi.furnace.compat.paper.Compat.entity(e)).getHandle();
    }

    /** 월드의 엔티티 손잡이(월드 밖 엔티티는 서버가 찾을 수 없어 없는 것으로). */
    private static org.domi.furnace.api.entity.Entity api(net.minecraft.world.entity.Entity e) {
        return e == null ? null : e.furnaceHandleOrNull();
    }

    /** 서버 Entity.MOVER_* 서수 → 바닐라 MoverType(이름으로 — 서수는 같지만 껍데기 열거형 순서에 기대지 않는다). */
    private static final net.minecraft.world.entity.MoverType[] MOVERS = {net.minecraft.world.entity.MoverType.valueOf("SELF"),
            net.minecraft.world.entity.MoverType.valueOf("PLAYER"), net.minecraft.world.entity.MoverType.valueOf("PISTON"),
            net.minecraft.world.entity.MoverType.valueOf("SHULKER_BOX"), net.minecraft.world.entity.MoverType.valueOf("SHULKER")};

    /**
     * 플러그인 재정의를 부른다(call0·call2). 재정의가 던진 것은 그대로 — 단 RuntimeException 이 아닌 오류(연결 오류·스택 넘침)는 IllegalStateException 으로 감싼다:
     * Paper guardEntityTick 은 Throwable 을 잡아 그 엔티티를 지우고, 서버 틱 고리는 RuntimeException 을 같은 처리로 받는다. 메모리 부족 같은 VM 오류는 그대로.
     */
    private Object call0(int bit) {
        try {
            return (Object) handles[Integer.numberOfTrailingZeros(bit)].invokeExact((Object) shim);
        } catch (Throwable e) {
            throw rethrow(e);
        }
    }

    private Object call2(int bit, Object a, Object b) {
        try {
            return (Object) handles[Integer.numberOfTrailingZeros(bit)].invokeExact((Object) shim, a, b);
        } catch (Throwable e) {
            throw rethrow(e);
        }
    }

    private Object call3(int bit, Object a, Object b, Object c) {
        try {
            return (Object) handles[Integer.numberOfTrailingZeros(bit)].invokeExact((Object) shim, a, b, c);
        } catch (Throwable e) {
            throw rethrow(e);
        }
    }

    private static RuntimeException rethrow(Throwable e) {
        if (e instanceof RuntimeException r) return r;
        if (e instanceof StackOverflowError) return new IllegalStateException(e);
        if (e instanceof VirtualMachineError v) throw v;
        return new IllegalStateException(e);
    }

    private static final Set<Class<?>> PLACED_WARNED = java.util.concurrent.ConcurrentHashMap.newKeySet();

    /**
     * 플러그인이 만든 플레이어를 접속시킬 때({@code placeNewPlayer}): 그 하위 클래스의 재정의는 서버가 아직 부르지 않는다
     * (docs/compat/plugin-made-player-2026-12-23.md 4~7단계에서 잇는다) — 클래스마다 한 번 알린다.
     */
    public static void warnPlacedPlayer(Class<?> type) {
        if (pluginClass(type) && PLACED_WARNED.add(type)) {
            // 접속시킨 플레이어에게 서버가 부르는(또는 Paper 도 부르지 않는) 것: tick·aiStep·hurt
            warnUnhooked(type, Set.of(key("tick", new Class<?>[0]), key("aiStep", new Class<?>[0]), key("doTick", new Class<?>[0]), key("knockback", KNOCKBACK), key("die", DIE), key("isPushable", new Class<?>[0]), key("isInvulnerableTo", INVULNERABLE),
                    key("canBeSeenAsEnemy", new Class<?>[0]), key("canBeSeenByAnyone", new Class<?>[0]),
                    key("hurtServer", new Class<?>[] {net.minecraft.server.level.ServerLevel.class, net.minecraft.world.damagesource.DamageSource.class, float.class})));
        }
    }

    /** 플러그인 클래스인가(shim 사슬 밖): net.minecraft 밖이거나 shim 과 다른 로더. */
    private static boolean pluginClass(Class<?> k) {
        return !k.getName().startsWith("net.minecraft.") || k.getClassLoader() != net.minecraft.world.entity.Entity.class.getClassLoader();
    }

    private static Info computeInfo(Class<?> type) {
        if (!net.minecraft.world.entity.Entity.class.isAssignableFrom(type) || !pluginClass(type)) return NONE;
        int mask = 0;
        MethodHandle[] handles = new MethodHandle[HOOKS.size()];
        Set<String> hooked = new TreeSet<>();
        for (Hook h : HOOKS) {
            for (Class<?> k = type; k != null && pluginClass(k); k = k.getSuperclass()) {
                Method m = declared(k, h.name(), h.params());
                if (m == null) continue;
                try {
                    m.setAccessible(true);
                    // (Object, Object…)Object 꼴로 맞춰 invokeExact 로 부른다(틱마다 배열·반사 없이)
                    handles[Integer.numberOfTrailingZeros(h.bit())] = MethodHandles.lookup().unreflect(m).asType(java.lang.invoke.MethodType.genericMethodType(h.params().length + 1));
                } catch (ReflectiveOperationException | RuntimeException e) {
                    throw new IllegalStateException("cannot call " + k.getName() + "#" + h.name() + " for the server: " + e, e);
                }
                mask |= h.bit();
                hooked.add(key(h.name(), h.params()));
                break;
            }
        }
        // 플레이어 하위 클래스는 접속시킬 때 알린다(warnPlacedPlayer) — 걸리는 입구가 그때 이어진다
        if (!net.minecraft.server.level.ServerPlayer.class.isAssignableFrom(type)) warnUnhooked(type, hooked);
        return mask == 0 ? NONE : new Info(mask, handles);
    }

    /** 그 클래스가 선언한 재정의 메서드(정적·private·추상·다리 메서드 제외), 없으면 null. */
    private static Method declared(Class<?> k, String name, Class<?>[] params) {
        try {
            Method m = k.getDeclaredMethod(name, params);
            int mod = m.getModifiers();
            return !Modifier.isStatic(mod) && !Modifier.isPrivate(mod) && !Modifier.isAbstract(mod) && !m.isBridge() && !m.isSynthetic() ? m : null;
        } catch (NoSuchMethodException e) {
            return null;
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

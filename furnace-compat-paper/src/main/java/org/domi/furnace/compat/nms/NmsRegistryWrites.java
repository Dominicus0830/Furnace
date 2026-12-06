package org.domi.furnace.compat.nms;

import java.util.function.Supplier;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.WritableRegistry;
import net.minecraft.resources.ResourceKey;

/**
 * 바닐라 {@code Registry.register*} — 등록이 바닐라 부트스트랩 자리(바닐라 클래스의 정적 초기화, 또는 레지스트리 부트스트랩)에서 오면
 * shim 레지스트리에 잇는다: 서버 값으로 만든 레지스트리는 같은 이름의 서버 값을, {@link NmsBootstrapRegistry} 는 받은 값을 바닐라 번호에 넣는다.
 * 그 밖(플러그인이 서버가 뜬 뒤 부르는 등록)은 바닐라·Paper 처럼 얼린 레지스트리 오류다.
 */
public final class NmsRegistryWrites {

    private NmsRegistryWrites() {}

    private static final ThreadLocal<int[]> BOOTSTRAP = ThreadLocal.withInitial(() -> new int[1]);
    private static final StackWalker WALKER = StackWalker.getInstance();

    /** 레지스트리 부트스트랩을 돌리는 동안의 등록도 부트스트랩 등록으로 본다(바닐라 {@code bootstrap(Registry)} 꼴). */
    static Object duringBootstrap(Supplier<Object> run) {
        int[] d = BOOTSTRAP.get();
        d[0]++;
        try {
            return run.get();
        } finally {
            d[0]--;
        }
    }

    /** 지금 스택에 바닐라 클래스(net.minecraft·com.mojang)의 정적 초기화가 있는가. */
    static boolean inVanillaClassInit() {
        return WALKER.walk(s -> s.anyMatch(f -> f.getMethodName().equals("<clinit>")
                && (f.getClassName().startsWith("net.minecraft.") || f.getClassName().startsWith("com.mojang."))));
    }

    static boolean bootstrapping() { return BOOTSTRAP.get()[0] > 0 || inVanillaClassInit(); }

    @SuppressWarnings("unchecked")
    public static <V, T extends V> Holder.Reference<V> registerForHolder(Registry<V> registry, ResourceKey<V> key, T value) {
        if (registry instanceof NmsMappedRegistry<?> m && bootstrapping()) return ((NmsMappedRegistry<V>) m).bootstrapRegister(key, value);
        return ((WritableRegistry<V>) registry).register(key, value, net.minecraft.core.RegistrationInfo.BUILT_IN);
    }

    /** 바닐라는 넘긴 값을 돌려준다 — 서버 값에 이었으면 그 서버 값이다. */
    @SuppressWarnings("unchecked")
    public static <V, T extends V> T register(Registry<V> registry, ResourceKey<V> key, T value) {
        if (registry instanceof NmsMappedRegistry<?> m && bootstrapping()) return (T) ((NmsMappedRegistry<V>) m).bootstrapValue(key, value);
        return (T) ((WritableRegistry<V>) registry).register(key, value, net.minecraft.core.RegistrationInfo.BUILT_IN).value();
    }
}

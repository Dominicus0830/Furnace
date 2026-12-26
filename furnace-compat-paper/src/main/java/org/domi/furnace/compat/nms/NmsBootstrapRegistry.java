package org.domi.furnace.compat.nms;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.core.DefaultedRegistry;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import org.domi.furnace.api.Furnace;

/**
 * 서버에 값이 없는 내장 레지스트리 shim(기억 종류·발전 과제 조건·구조물 조각 종류 등) — 바닐라 {@code BuiltInRegistries.registerSimple} 처럼
 * 값은 그 값을 가진 클래스의 초기화(Paper 몸통 복사)가 등록하고, 처음 읽을 때 부트스트랩(그 클래스의 값 하나 읽기)으로 그 초기화를 일으킨다.
 * <ul>
 * <li>번호는 등록 순서가 아니라 바닐라 번호(서버 내장 레지스트리 목록 {@code registries/builtin-<판>.txt}의 순서)다 — 초기화 조각이 하나 빠져도 뒤 번호가 밀리지 않는다.</li>
 * <li>바닐라 목록에 없는 이름, 이미 있는 이름, 클래스 초기화·부트스트랩 밖의 등록은 바닐라 얼린 레지스트리처럼 거절한다({@link NmsRegistryWrites}).</li>
 * <li>클래스 초기화 중에(같은 스레드) 읽으면 그때까지 등록된 것만 보인다(바닐라 부트스트랩 중 읽기와 같다).</li>
 * </ul>
 */
public class NmsBootstrapRegistry<T> extends NmsMappedRegistry<T> {

    private final Function<Registry<T>, Object> bootstrap;
    private volatile Map<ResourceLocation, Integer> vanillaIds;
    private volatile boolean loaded;
    private volatile int registered;
    private final ThreadLocal<Boolean> loading = new ThreadLocal<>();

    public NmsBootstrapRegistry(ResourceKey<? extends Registry<T>> key, Function<Registry<T>, Object> bootstrap) { this(key, null, bootstrap); }

    NmsBootstrapRegistry(ResourceKey<? extends Registry<T>> key, ResourceLocation defaultKey, Function<Registry<T>, Object> bootstrap) {
        super(key, defaultKey);
        this.bootstrap = bootstrap;
    }

    /** 기본값 있는 것(바닐라 {@code registerDefaulted}). */
    public static <T> NmsBootstrapRegistry<T> defaulted(ResourceKey<? extends Registry<T>> key, ResourceLocation defaultKey, Function<Registry<T>, Object> bootstrap) {
        return new Defaulted<>(key, java.util.Objects.requireNonNull(defaultKey, "defaultKey"), bootstrap);
    }

    /** 기본값이 있고 값이 자기 손잡이를 쥔 것(바닐라 {@code registerDefaultedWithIntrusiveHolders} — 게임 이벤트). */
    public static <T> NmsBootstrapRegistry<T> intrusive(ResourceKey<? extends Registry<T>> key, ResourceLocation defaultKey, Function<Registry<T>, Object> bootstrap) {
        return new Intrusive<>(key, java.util.Objects.requireNonNull(defaultKey, "defaultKey"), bootstrap);
    }

    /** 바닐라 번호표(서버 내장 레지스트리 목록) — 처음 쓸 때 서버에서 받는다. */
    private Map<ResourceLocation, Integer> vanillaIds() {
        Map<ResourceLocation, Integer> m = vanillaIds;
        if (m == null) {
            List<String> ids = Furnace.server().gameRegistries().builtIn(key().location().toString());
            Map<ResourceLocation, Integer> out = new HashMap<>();
            for (int i = 0; i < ids.size(); i++) out.put(new ResourceLocation(ids.get(i)), i);
            vanillaIds = m = Map.copyOf(out);
        }
        return m;
    }

    /**
     * 처음 읽을 때 부트스트랩을 돌려 값을 가진 클래스를 초기화한다(또는 바닐라 {@code bootstrap(Registry)} 처럼 부트스트랩이 직접 등록한다).
     * 그 클래스가 이 스레드에서 초기화 중이면(되부름) JVM 이 곧바로 돌려주므로 그때는 다 읽었다고 적지 않는다 —
     * 다른 스레드는 다음 읽기에서 부트스트랩을 다시 지나며 초기화가 끝나기를 기다린다.
     */
    @Override
    protected void beforeRead() {
        super.beforeRead();
        if (loaded || loading.get() != null) return;
        loading.set(Boolean.TRUE);
        int before = registered;
        try {
            NmsRegistryWrites.duringBootstrap(() -> bootstrap.apply(this));
        } catch (RuntimeException | LinkageError e) {
            // 바닐라 부트스트랩은 실패하지 않는다 — shim 은 등록 조각 일부가 못 돌 수 있다. 그때까지 등록된 것만 두고(번호는 바닐라 번호) 다시 돌리지 않는다
            NmsShell.staticValueFailed(getClass(), e);
            loaded = true;
        } finally {
            loading.remove();
        }
        // 부트스트랩 동안 등록이 있었으면(그 자리에서 초기화를 끝냈거나 bootstrap(Registry) 꼴) 다시 돌리면 겹친다 — 다 읽은 것이다
        if (registered != before || !NmsRegistryWrites.inVanillaClassInit()) loaded = true;
    }

    @Override
    protected synchronized Holder.Reference<T> bootstrapRegister(ResourceKey<T> k, T value) {
        if (k == null || !k.registry().equals(key().location())) throw new IllegalStateException("Registry is already frozen (trying to add key " + k + ")");
        Integer id = vanillaIds().get(k.location());
        if (id == null) throw new IllegalStateException("Registry is already frozen (trying to add key " + k + ")");
        if (getHolderRaw(k.location()) != null) throw new IllegalStateException("Adding duplicate key '" + k + "' to registry");
        registered++;
        return put(id, k.location(), value);
    }

    /** 바닐라 목록 이름 가운데 아직 등록되지 않은 것(시험·진단용). */
    public List<ResourceLocation> missing() {
        beforeRead();
        return vanillaIds().keySet().stream().filter(l -> getHolderRaw(l) == null).sorted(java.util.Comparator.comparing(ResourceLocation::toString)).toList();
    }

    @Override
    public String toString() { return "Registry[" + key() + " (Stable)]"; }

    static class Defaulted<T> extends NmsBootstrapRegistry<T> implements DefaultedRegistry<T> {
        Defaulted(ResourceKey<? extends Registry<T>> key, ResourceLocation defaultKey, Function<Registry<T>, Object> bootstrap) { super(key, defaultKey, bootstrap); }

        @Override
        public ResourceLocation getDefaultKey() { return defaultKey(); }
    }

    /** 값의 생성자가 {@code createIntrusiveHolder(this)} 로 받아 간 손잡이를 등록할 때 이름에 묶는다. */
    private static final class Intrusive<T> extends Defaulted<T> {
        private final Map<T, Holder.Reference<T>> waiting = java.util.Collections.synchronizedMap(new java.util.IdentityHashMap<>());

        Intrusive(ResourceKey<? extends Registry<T>> key, ResourceLocation defaultKey, Function<Registry<T>, Object> bootstrap) { super(key, defaultKey, bootstrap); }

        /** 바닐라: 얼기 전(클래스 초기화·부트스트랩)에만 된다. 그 밖은 얼린 레지스트리처럼 던진다. */
        @Override
        public Holder.Reference<T> createIntrusiveHolder(T value) {
            if (!NmsRegistryWrites.bootstrapping()) return super.createIntrusiveHolder(value);
            return waiting.computeIfAbsent(value, Holder.Reference::furnaceIntrusive);
        }

        @Override
        protected Holder.Reference<T> waitingHolder(T value) { return waiting.remove(value); }
    }
}

package org.bukkit.craftbukkit;

import java.util.Iterator;
import java.util.stream.Stream;
import org.bukkit.Keyed;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;

/**
 * Paper CraftRegistry — 서버 레지스트리에서 오는 Bukkit 레지스트리(관측표 registry.*: 상태 효과·현수막 무늬·장식 재료·무늬 등, T-264 P2d).
 * Furnace 는 값 목록을 따로 들고 있으므로(고정 목록·데이터 팩 장식 등) 그 몸에 그대로 맡긴다 — 몸을 하위 클래스로 두면 getClass() 가 Paper 와
 * 달라진다. Paper 생성자는 NMS 레지스트리를 받아 Furnace 생성자는 하위(WritableCraftRegistry)가 부를 수 있게 protected 이고 호환 계층은 CompatRegistries 로 만든다.
 */
public class CraftRegistry<B extends Keyed, M> implements Registry<B> {

    private final Registry<B> body;
    private final java.util.function.BiFunction<? super NamespacedKey, M, B> toBukkit;

    protected CraftRegistry(Registry<B> body) {
        this.body = body;
        this.toBukkit = null;
    }

    /**
     * Paper: NMS 레지스트리의 값을 toBukkit 으로 바꿔 보여 주는 Bukkit 레지스트리. bukkitClass 는 Paper 가 상수 초기화를 깨우는 데,
     * serializationUpdater 는 옛 저장 이름 변환에 쓰는데 Furnace 의 이 몸은 둘 다 쓰지 않는다.
     */
    public CraftRegistry(Class<?> bukkitClass, net.minecraft.core.Registry<M> minecraft,
            java.util.function.BiFunction<? super NamespacedKey, M, B> toBukkit,
            java.util.function.BiFunction<NamespacedKey, org.bukkit.craftbukkit.util.ApiVersion, NamespacedKey> serializationUpdater) {
        this.toBukkit = toBukkit;
        this.body = new Registry<B>() {
            private final java.util.Map<NamespacedKey, B> cache = new java.util.concurrent.ConcurrentHashMap<>();

            @Override
            public B get(NamespacedKey key) {
                M value = minecraft.getValue(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(key.getNamespace(), key.getKey()));
                return value == null ? null : cache.computeIfAbsent(key, k -> toBukkit.apply(k, value));
            }

            @Override
            public Stream<B> stream() {
                return minecraft.keySet().stream().map(k -> get(new NamespacedKey(k.getNamespace(), k.getPath())));
            }

            @Override
            public Iterator<B> iterator() { return stream().iterator(); }
        };
    }

    @Override
    public B get(NamespacedKey key) { return body.get(key); }

    @Override
    public NamespacedKey getKey(B value) { return body.getKey(value); }

    @Override
    public Stream<B> stream() { return body.stream(); }

    @Override
    public Iterator<B> iterator() { return body.iterator(); }

    @Override
    public String toString() { return body.toString(); }

    @Override
    public boolean hasTag(io.papermc.paper.registry.tag.TagKey<B> key) {
        String id = serverId();
        return key.registryKey().key().asString().equals(id)
                && org.domi.furnace.compat.paper.CompatTags.registries().tag(id, key.key().asString()).isPresent();
    }

    /** 내용은 물을 때마다 읽는다(데이터 팩 리로드 뒤 새 내용 — Paper 의 이름 붙은 태그 묶음과 같다). */
    @Override
    public io.papermc.paper.registry.tag.Tag<B> getTag(io.papermc.paper.registry.tag.TagKey<B> key) {
        if (!hasTag(key)) throw new java.util.NoSuchElementException("No tag " + key + " found");
        String id = key.registryKey().key().asString(), tag = key.key().asString();
        return new io.papermc.paper.registry.set.NamedRegistryKeySetImpl<>(key, () ->
                org.domi.furnace.compat.paper.CompatTags.registries().tag(id, tag).orElse(java.util.List.of()).stream()
                        .map(e -> io.papermc.paper.registry.TypedKey.create(key.registryKey(), net.kyori.adventure.key.Key.key(e))).toList());
    }

    private String serverId() {
        for (var e : io.papermc.paper.registry.PaperRegistries.all()) {
            if (e.registry().get() == this) return e.serverId();
        }
        throw new UnsupportedOperationException(this + " doesn't have tags");
    }

    /** Paper CraftRegistry.getMinecraftRegistry() — 서버의 레지스트리 묶음(T-264, 덫 계측 11-23 에서 6개 플러그인이 리플렉션으로 부름). */
    public static net.minecraft.core.RegistryAccess getMinecraftRegistry() { return net.minecraft.core.RegistryAccess.SERVER; }

    /** Paper 와 같다: 묶음에 없는 레지스트리는 {@code lookupOrThrow} 의 "Missing registry". */
    public static <E> net.minecraft.core.Registry<E> getMinecraftRegistry(net.minecraft.resources.ResourceKey<net.minecraft.core.Registry<E>> key) {
        return getMinecraftRegistry().lookupOrThrow(key);
    }

    /** Paper 1.21.4: NMS 보관함을 Bukkit 값으로(없으면 null). 서버 표를 그대로 보여 주는 레지스트리는 바꾸는 함수가 없으니 이름으로 찾은 값을 준다. 열쇠 없는(직접) 보관함은 받지 않는다. */
    public B createBukkit(net.minecraft.core.Holder<M> minecraft) {
        if (minecraft == null) return null;
        NamespacedKey key = org.bukkit.craftbukkit.util.CraftNamespacedKey.fromMinecraft(minecraft.unwrapKey().orElseThrow().location());
        return toBukkit == null ? get(key) : toBukkit.apply(key, minecraft.value());
    }

    /** Paper: 레지스트리 묶음은 서버가 켜질 때 한 번만 정한다 — 플러그인이 부를 때는 늘 이미 정해져 있다. */
    public static void setMinecraftRegistry(net.minecraft.core.RegistryAccess registry) {
        throw new IllegalStateException("Registry already set");
    }
}

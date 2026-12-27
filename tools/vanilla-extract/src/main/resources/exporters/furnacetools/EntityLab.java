package furnacetools;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.core.Holder;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.tags.TagKey;
import net.minecraft.tags.TagLoader;
import net.minecraft.tags.TagManager;
import net.minecraft.util.RandomSource;
import net.minecraft.util.profiling.InactiveProfiler;
import net.minecraft.world.damagesource.DamageSources;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/** 서버 없이 엔티티를 만들어 보는 도우미(공용 — Vanilla 와 함께 먼저 컴파일한다). */
public final class EntityLab {
    private EntityLab() {}

    @SuppressWarnings("unchecked")
    static Entity create(EntityType<?> t, Level level) throws Exception {
        // EntityType.create 는 레벨의 기능 깃발(서버 설정)을 보므로 공장을 바로 부른다
        Field ff = EntityType.class.getDeclaredField("factory");
        ff.setAccessible(true);
        @SuppressWarnings("unchecked")
        var factory = (EntityType.EntityFactory<Entity>) ff.get(t);
        Entity e = factory.create((EntityType<Entity>) t, level);
        if (e != null) return e;
        if (t == EntityType.FISHING_BOBBER) {   // 공장이 없는 종류: (EntityType, Level) 생성자
            Constructor<?> c = net.minecraft.world.entity.projectile.FishingHook.class.getDeclaredConstructor(EntityType.class, Level.class);
            c.setAccessible(true);
            return (Entity) c.newInstance(t, level);
        }
        throw new IllegalStateException("EntityType.create returned null");
    }

    /** 내장 레지스트리 + 바닐라 부트스트랩이 정의한 데이터 팩 레지스트리(늑대·그림 변형, 피해 종류 등). 데이터 팩 레지스트리는 키 이름순으로 등록한다. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    static RegistryAccess registryAccess() {
        var lookup = VanillaRegistries.createLookup();
        Map<ResourceKey<?>, Registry<?>> data = new HashMap<>();
        var loaded = new ArrayList<net.minecraft.resources.RegistryDataLoader.RegistryData<?>>(net.minecraft.resources.RegistryDataLoader.WORLDGEN_REGISTRIES);
        loaded.addAll(net.minecraft.resources.RegistryDataLoader.DIMENSION_REGISTRIES);
        loaded.forEach(reg -> {
            ResourceKey key = reg.key();
            if (lookup.lookup(key).isEmpty()) return;   // 빈 데이터 팩 레지스트리(차원 등)
            net.minecraft.core.HolderLookup.RegistryLookup rl = lookup.lookupOrThrow(key);
            MappedRegistry r = new MappedRegistry(key, com.mojang.serialization.Lifecycle.stable());
            // 진짜 서버는 데이터 팩 파일을 이름순(TreeMap)으로 읽어 등록한다 — getAny()(그림 처음 값)가 이 차례를 따른다
            ((java.util.stream.Stream<?>) rl.listElements())
                    .sorted(java.util.Comparator.comparing(ref -> Vanilla.location(((Holder.Reference<?>) ref).key()).toString())).forEach(ref -> Registry.register(r, ((Holder.Reference) ref).key(), ((Holder.Reference) ref).value()));
            data.put(key, r.freeze());
        });
        List<Registry<?>> all = new ArrayList<>(data.values());
        for (Registry<?> r : (Iterable<Registry<?>>) (Iterable<?>) BuiltInRegistries.REGISTRY) if (!data.containsKey(r.key())) all.add(r);
        return new RegistryAccess.ImmutableRegistryAccess(all).freeze();
    }

    /** 생성자를 거치지 않은 ServerLevel: 엔티티 생성자가 읽는 난수·레지스트리·프로파일러·피해 원천만 채운다. */
    static Level fakeLevel(RegistryAccess access) throws Exception {
        Field uf = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
        uf.setAccessible(true);
        sun.misc.Unsafe u = (sun.misc.Unsafe) uf.get(null);
        Level level = (Level) u.allocateInstance(ServerLevel.class);
        put(u, level, Level.class, "random", RandomSource.create(0L));
        put(u, level, Level.class, "threadSafeRandom", RandomSource.createThreadSafe());
        put(u, level, Level.class, "registryAccess", access);
        put(u, level, Level.class, "profiler", (java.util.function.Supplier<?>) () -> InactiveProfiler.INSTANCE);
        put(u, level, Level.class, "damageSources", new DamageSources(access));
        // 마을 주민 뇌는 시각을, 위더 보스바는 표시 이름(팀 → 점수판)을 읽는다: 시각 0 인 세계 정보, 빈 점수판을 가진 서버
        put(u, level, Level.class, "levelData", java.lang.reflect.Proxy.newProxyInstance(EntityLab.class.getClassLoader(),
                new Class<?>[] {net.minecraft.world.level.storage.WritableLevelData.class}, (proxy, m, args) -> zero(m.getReturnType())));
        Object server = u.allocateInstance(net.minecraft.server.dedicated.DedicatedServer.class);
        put(u, server, net.minecraft.server.MinecraftServer.class, "scoreboard",
                new net.minecraft.server.ServerScoreboard((net.minecraft.server.MinecraftServer) server));
        put(u, level, ServerLevel.class, "server", server);
        return level;
    }

    static Object zero(Class<?> t) {
        if (t == long.class) return 0L;
        if (t == int.class) return 0;
        if (t == boolean.class) return false;
        if (t == float.class) return 0F;
        if (t == double.class) return 0D;
        return null;
    }

    static void put(sun.misc.Unsafe u, Object o, Class<?> owner, String name, Object v) throws Exception {
        Field f = owner.getDeclaredField(name);
        u.putObject(o, u.objectFieldOffset(f), v);
    }

    static <T> void bind(Registry<T> reg, ResourceManager rm) {
        ResourceKey<? extends Registry<T>> key = reg.key();
        TagLoader<Holder<T>> loader = new TagLoader<>(id -> reg.getHolder(ResourceKey.create(key, id)), TagManager.getTagDir(key));
        Map<TagKey<T>, List<Holder<T>>> m = new LinkedHashMap<>();
        for (Map.Entry<ResourceLocation, Collection<Holder<T>>> e : loader.loadAndBuild(rm).entrySet()) {
            m.put(TagKey.create(key, e.getKey()), List.copyOf(e.getValue()));
        }
        reg.bindTags(m);
    }
}

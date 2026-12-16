package org.domi.furnace.compat.shimgen.o3;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.lang.reflect.WildcardType;
import java.util.Arrays;
import java.util.Map;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.test.FurnaceTestServer;

/**
 * Incendo cloud 2.0.1 의 네이티브 Brigadier 준비 경로(cloud-bukkit {@code RegistryReflection}·{@code MinecraftArgumentTypes}·
 * {@code CommandBuildContextSupplier})가 하는 리플렉션을 그대로 따라 한다. 따로 된 로더(전체 껍데기 jar 가 앞)에 올라가 시험 서버를 띄운다.
 * cloud 의 코드를 시험에 복사하지 않고 같은 단계(필드 찾기·메서드 찾기·`getDeclaredFields()[0]`)만 적는다.
 */
public final class ShimCloudProbe {
    static FurnaceTestServer server;

    private ShimCloudProbe() {}

    public static void init() throws Exception {
        server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        Bukkit.setServer(CraftServer.INSTANCE);
        server.tick(1);
    }

    public static void close() {
        if (server != null) server.close();
        server = null;
    }

    private static Class<?> mc(String name) throws ClassNotFoundException { return Class.forName("net.minecraft." + name); }

    /** RegistryReflection: BuiltInRegistries 의 "Registry<? extends Registry<?>>" 정적 필드. */
    public static Field registryRegistryField() throws Exception {
        Class<?> registry = mc("core.Registry");
        Field f = Arrays.stream(registry.getDeclaredFields()).filter(it -> it.getType().equals(registry)).findFirst().orElseGet(() -> {
            try {
                return Arrays.stream(mc("core.registries.BuiltInRegistries").getDeclaredFields()).filter(it -> {
                    if (!it.getType().equals(registry) || !Modifier.isStatic(it.getModifiers())) return false;
                    Type g = it.getGenericType();
                    if (!(g instanceof ParameterizedType p)) return false;
                    Type v = p.getActualTypeArguments()[0];
                    while (v instanceof WildcardType w) v = w.getUpperBounds()[0];
                    return v instanceof ParameterizedType pt ? pt.getRawType().equals(registry) : v.equals(registry);
                }).findFirst().orElseThrow(() -> new IllegalStateException("Could not find Registry Registry field"));
            } catch (ClassNotFoundException e) {
                throw new IllegalStateException(e);
            }
        });
        f.setAccessible(true);
        return f;
    }

    /** RegistryReflection.get: Registry 의 "ResourceLocation 하나 받아 Object 를 돌려주는" 첫 메서드. */
    public static Object registryGet(Object registry, String id) throws Exception {
        Class<?> registryClass = mc("core.Registry");
        Class<?> loc = mc("resources.ResourceLocation");
        Method get = Arrays.stream(registryClass.getDeclaredMethods())
                .filter(it -> it.getParameterCount() == 1 && it.getParameterTypes()[0].equals(loc) && it.getReturnType().equals(Object.class))
                .findFirst().orElseThrow(() -> new IllegalStateException("Could not find Registry#get(Identifier)"));
        Object key = loc.getMethod("parse", String.class).invoke(null, id);
        return get.invoke(registry, key);
    }

    /** MinecraftArgumentTypes.ArgumentTypeGetterImpl: 등록 번호표의 값 → BY_CLASS 에서 거꾸로 클래스를 찾는다. 못 찾으면 IllegalArgumentException. */
    public static Class<?> argumentClass(String id) throws Exception {
        Object root = registryRegistryField().get(null);
        Object registry = registryGet(root, "command_argument_type");
        if (registry == null) throw new NullPointerException("root registry has no command_argument_type");
        Field byClass = mc("commands.synchronization.ArgumentTypeInfos").getDeclaredFields()[0];
        byClass.setAccessible(true);
        Map<?, ?> map = (Map<?, ?>) byClass.get(null);
        Object info = registryGet(registry, id);
        for (Map.Entry<?, ?> e : map.entrySet()) if (e.getValue() == info) return (Class<?>) e.getKey();
        throw new IllegalArgumentException(id);
    }

    /** 루트 레지스트리가 담은 레지스트리 이름 목록(정렬). */
    public static String rootKeys() throws Exception {
        Object root = registryRegistryField().get(null);
        if (root == null) return "null";
        java.util.Set<?> keys = (java.util.Set<?>) root.getClass().getMethod("keySet").invoke(root);
        return keys.stream().map(String::valueOf).sorted().collect(java.util.stream.Collectors.joining(","));
    }

    public static String describeRoot() throws Exception {
        Object root = registryRegistryField().get(null);
        return root == null ? "null" : root.getClass().getName();
    }

    // ---- CommandBuildContextSupplier(cloud-bukkit): 1.20.5+ 길 — 정적 팩토리 + 서버의 세계 데이터·기능 플래그 ----
    public static Object buildContext() throws Exception {
        Class<?> ctxClass = mc("commands.CommandBuildContext");
        Class<?> server = mc("server.MinecraftServer");
        java.lang.reflect.Constructor<?> ctr = null;
        try { ctr = ctxClass.getDeclaredConstructors()[0]; } catch (Exception e) { ctr = null; }
        if (ctr != null) throw new IllegalStateException("CommandBuildContext is an interface in 1.21.1 but has a constructor here");
        java.util.List<Method> factories = Arrays.stream(ctxClass.getDeclaredMethods())
                .filter(it -> it.getParameterCount() == 2 && ctxClass.isAssignableFrom(it.getReturnType()) && Modifier.isStatic(it.getModifiers())).toList();
        if (factories.isEmpty()) throw new IllegalStateException("Could not find CommandBuildContext factory method");
        Method create = factories.size() == 1 ? factories.get(0) : factories.get(1);
        Class<?> worldData = mc("world.level.storage.WorldData");
        Method getWorldData = Arrays.stream(server.getDeclaredMethods())
                .filter(it -> it.getParameterCount() == 0 && !Modifier.isStatic(it.getModifiers()) && it.getReturnType().equals(worldData)).findFirst()
                .orElseThrow(() -> new IllegalStateException("Could not find MinecraftServer#getWorldData method"));
        Class<?> flags = mc("world.flag.FeatureFlagSet");
        Method enabled = Arrays.stream(worldData.getDeclaredMethods())
                .filter(it -> it.getParameterCount() == 0 && it.getReturnType().equals(flags) && !Modifier.isStatic(it.getModifiers())).findFirst()
                .orElseThrow(() -> new IllegalStateException("Could not find enabledFeatures method"));
        Class<?> regAcc = create.getParameterTypes()[0];
        Method registryAccess = Arrays.stream(server.getDeclaredMethods()).filter(m -> regAcc.isAssignableFrom(m.getReturnType())).findFirst()
                .orElseThrow(() -> new IllegalStateException("Cannot find MinecraftServer#registryAccess"));
        Object srv = server.getDeclaredMethod("getServer").invoke(null);
        Object wd = getWorldData.invoke(srv);
        Object fl = enabled.invoke(wd);
        return create.invoke(null, registryAccess.invoke(srv), fl);
    }

    /** BukkitBrigadierMapper 의 인자 만들기: 그 id 의 클래스를 찾고 cloud 가 하는 대로 생성자를 불러 본다. 성공하면 클래스 이름. */
    public static String instantiate(String id) throws Exception {
        Class<?> cls = argumentClass(id);
        java.lang.reflect.Constructor<?> c = cls.getDeclaredConstructors()[0];
        c.setAccessible(true);
        Object arg;
        switch (id) {
            case "entity" -> arg = c.newInstance(true, false);
            case "vec3", "vec2" -> arg = cls.getDeclaredConstructor(boolean.class).newInstance(true);
            case "resource_key" -> {
                Class<?> rk = mc("resources.ResourceKey");
                Object loc = mc("resources.ResourceLocation").getMethod("parse", String.class).invoke(null, "enchantment");
                arg = c.newInstance(rk.getMethod("createRegistryKey", mc("resources.ResourceLocation")).invoke(null, loc));
            }
            default -> arg = c.getParameterCount() == 1 ? c.newInstance(buildContext()) : c.newInstance();
        }
        return arg.getClass().getName();
    }

    /** cloud 가 만든 인자 → Furnace 명령 트리 인자 형("KIND:option", 못 알아보면 "null"). */
    public static String furnaceKind(String id) throws Exception {
        Class<?> cls = argumentClass(id);
        java.lang.reflect.Constructor<?> c = cls.getDeclaredConstructors()[0];
        c.setAccessible(true);
        Object arg = switch (id) {
            case "entity" -> c.newInstance(true, false);
            case "vec3", "vec2" -> cls.getDeclaredConstructor(boolean.class).newInstance(true);
            case "resource_key" -> {
                Class<?> rk = mc("resources.ResourceKey");
                Object loc = mc("resources.ResourceLocation").getMethod("parse", String.class).invoke(null, "enchantment");
                yield c.newInstance(rk.getMethod("createRegistryKey", mc("resources.ResourceLocation")).invoke(null, loc));
            }
            default -> c.getParameterCount() == 1 ? c.newInstance(buildContext()) : c.newInstance();
        };
        var t = org.domi.furnace.compat.command.NativeArgumentTypes.furnaceType((com.mojang.brigadier.arguments.ArgumentType<?>) arg);
        return t instanceof org.domi.furnace.api.command.CommandBuilder.ArgType.Vanilla v ? v.kind() + ":" + v.option() : String.valueOf(t);
    }

    /** 레지스트리 번호표(command_argument_type)가 Paper 와 같은 순서·같은 이름으로 모두 채워졌는가 — 이름 순서 목록. */
    public static String argumentTypeIds() throws Exception {
        Object root = registryRegistryField().get(null);
        Object registry = registryGet(root, "command_argument_type");
        Method byId = registry.getClass().getMethod("byId", int.class);
        Method getKey = registry.getClass().getMethod("getKey", Object.class);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; ; i++) {
            Object v = byId.invoke(registry, i);
            if (v == null) break;
            sb.append(getKey.invoke(registry, v)).append(',');
        }
        return sb.toString();
    }

    /** 루트 레지스트리가 돌려주는 레지스트리가 BuiltInRegistries 의 그 필드와 같은 객체인가(블록·아이템·소리). */
    public static String rootIdentity() throws Exception {
        Object root = registryRegistryField().get(null);
        Class<?> bir = mc("core.registries.BuiltInRegistries");
        StringBuilder sb = new StringBuilder();
        for (String n : new String[] {"block", "item", "sound_event", "command_argument_type"}) {
            Object viaRoot = registryGet(root, n);
            Object viaField = bir.getField(n.toUpperCase()).get(null);
            sb.append(n).append('=').append(viaRoot == viaField).append(';');
        }
        return sb.toString();
    }

    /** 레지스트리 없이 클래스 이름으로 바로 cloud 식 생성(생성자 첫 번째). */
    public static String direct(String className, String kind) throws Exception {
        Class<?> cls = Class.forName(className);
        java.lang.reflect.Constructor<?> c = cls.getDeclaredConstructors()[0];
        c.setAccessible(true);
        Object arg = switch (kind) {
            case "ctx" -> c.newInstance(buildContext());
            case "bool2" -> c.newInstance(true, false);
            case "bool1" -> c.newInstance(true);
            case "none" -> c.newInstance();
            default -> throw new IllegalArgumentException(kind);
        };
        return arg.getClass().getName();
    }
}

package furnacetools;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.file.Path;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;

/**
 * 모든 추출 도구가 쓰는 공용 도우미. 판마다 달라지는 부분(부트스트랩 방법, 판 이름, 저장소 위치)을 여기 한 곳에 모은다.
 * 도구 소스는 Mojang 이름만 쓴다 — 난독화 jar 는 실행기가 공식 대응표로 이름을 풀어 준다(tools/vanilla-extract/README.md).
 */
public final class Vanilla {
    private Vanilla() {}

    /** 바닐라 레지스트리를 채운다(서버를 띄우지 않고 블록·아이템 표만 쓸 수 있게). */
    public static void boot() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        if (exists("net.minecraft.core.component.DataComponentInitializers")) bindServerData();
    }

    /**
     * 26.1 부터 아이템 기본 컴포넌트가, 26.3 부터 길을 막는가·질식하는가 같은 블록 성질이 데이터(태그)에서 온다. 부트스트랩만 하면 아이템은
     * 예외가 나고 태그는 조용히 비어 있으므로, 서버가 데이터를 읽은 뒤 하는 일(ReloadableServerResources.updateComponentsAndStaticRegistryTags)을
     * 바닐라 기본 데이터팩으로 한다. 그 전 판은 결과가 그대로이도록 하지 않는다.
     */
    private static void bindServerData() {
        try {
            Class<?> type = Class.forName("net.minecraft.server.packs.PackType");
            Object pack = callStatic(Class.forName("net.minecraft.server.packs.repository.ServerPacksSource"), "createVanillaPackSource");
            if (has(pack.getClass(), "fullResources", 0)) pack = call(pack, "fullResources");   // 26.3 부터 묶음을 한 번 더 감싼다
            Object packs = Class.forName("net.minecraft.server.packs.resources.MultiPackResourceManager").getConstructors()[0]
                    .newInstance(type.getField("SERVER_DATA").get(null), java.util.List.of(pack));
            Object access = callStatic(net.minecraft.core.RegistryAccess.class, "fromRegistryOfRegistries", net.minecraft.core.registries.BuiltInRegistries.REGISTRY);
            for (Object tags : (java.util.List<?>) callStatic(net.minecraft.tags.TagLoader.class, "loadTagsForExistingRegistries", packs, access)) call(tags, "apply");
            Object initializers = net.minecraft.core.registries.BuiltInRegistries.class.getField("DATA_COMPONENT_INITIALIZERS").get(null);
            for (Object components : (java.util.List<?>) call(initializers, "build", lookup())) call(components, "apply");
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("서버 데이터를 묶는 방법이 바뀌었다 — 도구를 맞춰야 한다", e);
        }
    }

    /** 바닐라 기본 데이터(데이터 팩 레지스트리까지). 26.3 부터 월드 것과 다시 읽는 것(전리품 표 등)으로 나뉘었고, 이것은 월드 쪽이다. */
    public static net.minecraft.core.HolderLookup.Provider lookup() {
        Class<?> type = net.minecraft.data.registries.VanillaRegistries.class;
        return (net.minecraft.core.HolderLookup.Provider) callStatic(type, has(type, "createLookup", 0) ? "createLookup" : "createWorldLookup");
    }

    /**
     * 블록 상태의 소리 묶음. 26.3 까지는 SoundType 객체, 26.4.1 부터는 데이터 팩 레지스트리 block_sound_set 의 값(정하지 않은 블록은 빈 묶음)이다.
     * 같은 묶음은 같은 객체다.
     */
    public static Object sounds(net.minecraft.world.level.block.state.BlockState st) {
        if (has(st.getClass(), "getSoundType", 0)) return call(st, "getSoundType");
        return ((java.util.Optional<?>) call(st, "getSounds")).map(Vanilla::soundSet).orElseGet(() -> {
            try {
                return Class.forName("net.minecraft.world.level.block.sounds.BlockSoundSet").getField("EMPTY").get(null);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        });
    }

    private static final java.util.Map<Object, Object> SOUND_SETS = new java.util.HashMap<>();

    /** block_sound_set 의 키 → 값(26.4.1+). */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static Object soundSet(Object key) {
        if (SOUND_SETS.isEmpty()) {
            net.minecraft.resources.ResourceKey registry = (net.minecraft.resources.ResourceKey) call(key, "registryKey");
            ((net.minecraft.core.HolderLookup.RegistryLookup<?>) lookup().lookupOrThrow(registry)).listElements().forEach(h -> SOUND_SETS.put(h.key(), h.value()));
        }
        Object v = SOUND_SETS.get(key);
        if (v == null) throw new IllegalStateException("없는 소리 묶음: " + key);
        return v;
    }

    /** 소리 묶음의 크기(volume)·높이(pitch). */
    public static Object soundNumber(Object sounds, String name) {
        return call(sounds, has(sounds.getClass(), name, 0) ? name : "get" + Character.toUpperCase(name.charAt(0)) + name.substring(1));
    }

    /** 소리 묶음의 소리 식별자(kind: break step place hit fall). 26.4.1 부터 소리마다 없을 수 있어 그 전의 빈 소리 이름으로 적는다. */
    public static String sound(Object sounds, String kind) {
        String record = kind + "Sound";
        if (!has(sounds.getClass(), record, 0)) return soundId(call(sounds, "get" + Character.toUpperCase(kind.charAt(0)) + kind.substring(1) + "Sound"));
        return ((java.util.Optional<?>) call(sounds, record)).map(h -> soundId(call(h, "value"))).orElse("minecraft:intentionally_empty");
    }

    /** 그 이름의 클래스가 이 판에 있는가. */
    public static boolean exists(String className) {
        return type(className) != null;
    }

    /** 이 판의 클래스, 없으면 null. */
    public static Class<?> type(String className) {
        try {
            return Class.forName(className, false, Vanilla.class.getClassLoader());   // 초기화하지 않는다(부트스트랩 전에도 묻는다)
        } catch (ClassNotFoundException gone) {
            return null;
        }
    }

    /** 그 클래스가 선언한 필드(비공개 포함)가 있는가. */
    public static boolean hasField(Class<?> type, String name) {
        for (var f : type.getDeclaredFields()) if (f.getName().equals(name)) return true;
        return false;
    }

    /** 엔티티 종류의 상수 필드. 26.2 부터 EntityType 이 아니라 EntityTypes 에 있다. */
    public static java.lang.reflect.Field entityConstant(net.minecraft.world.entity.EntityType<?> t) throws IllegalAccessException {
        Class<?> moved = type("net.minecraft.world.entity.EntityTypes");
        for (Class<?> holder : moved == null ? new Class<?>[] {net.minecraft.world.entity.EntityType.class} : new Class<?>[] {moved}) {
            for (var f : holder.getDeclaredFields()) {
                if (java.lang.reflect.Modifier.isStatic(f.getModifiers()) && f.getType() == net.minecraft.world.entity.EntityType.class && f.get(null) == t) return f;
            }
        }
        throw new IllegalStateException("no EntityType constant for " + t);
    }

    /** 엔티티 종류의 이름이 이것인가(상수가 있는 클래스가 판마다 다르다). */
    public static boolean is(net.minecraft.world.entity.EntityType<?> t, String id) {
        return net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(t).toString().equals(id);
    }

    /** 움직임을 막는가. 26.3 부터 메서드가 없고 태그 blocks_motion 이다. */
    public static boolean blocksMotion(net.minecraft.world.level.block.state.BlockState st) {
        return has(st.getClass(), "blocksMotion", 0) ? (boolean) call(st, "blocksMotion") : inBlockTag(st, "BLOCKS_MOTION");
    }

    private static boolean inBlockTag(net.minecraft.world.level.block.state.BlockState st, String constant) {
        try {
            return (boolean) call(st, "is", net.minecraft.tags.BlockTags.class.getField(constant).get(null));
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("이 판에 없는 블록 태그 상수: " + constant, e);
        }
    }

    /** 실행기가 `-Dfurnace.mc` 로 넘긴 판 이름(예 1.21.1). */
    public static String mc() {
        String v = System.getProperty("furnace.mc");
        if (v == null) throw new IllegalStateException("-Dfurnace.mc 가 없다 — 도구는 vanilla-extract 실행기로 돌린다");
        return v;
    }

    /** 실행기가 `-Dfurnace.repo` 로 넘긴 저장소 루트. */
    public static Path repo() {
        String v = System.getProperty("furnace.repo");
        if (v == null) throw new IllegalStateException("-Dfurnace.repo 가 없다 — 도구는 vanilla-extract 실행기로 돌린다");
        return Path.of(v);
    }

    // ---- 판마다 모양이 바뀐 바닐라 호출 ----
    // 도구 소스 하나가 여러 판에서 컴파일되어야 하므로, 판마다 서명이 달라진 것은 실행 중에 있는 쪽을 골라 부른다.
    // 어느 쪽도 없으면 예외로 그 도구가 실패한다(조용히 건너뛰지 않는다).

    /** 그 이름과 인자 수의 public 메서드가 있는가. */
    public static boolean has(Class<?> type, String name, int params) {
        for (Method m : type.getMethods()) if (m.getName().equals(name) && m.getParameterCount() == params) return true;
        return false;
    }

    /** 이름과 인자가 맞는 public 메서드를 부른다. */
    public static Object call(Object target, String name, Object... args) {
        return invoke(target.getClass(), target, name, args);
    }

    /** 이름과 인자가 맞는 public static 메서드를 부른다. */
    public static Object callStatic(Class<?> type, String name, Object... args) {
        return invoke(type, null, name, args);
    }

    private static Object invoke(Class<?> type, Object target, String name, Object[] args) {
        for (Method m : type.getMethods()) {
            if (!m.getName().equals(name) || !fits(m.getParameterTypes(), args)) continue;
            try {
                m.setAccessible(true);   // 비공개 클래스가 구현한 public 메서드
                return m.invoke(target, args);
            } catch (InvocationTargetException e) {
                if (e.getCause() instanceof RuntimeException r) throw r;
                if (e.getCause() instanceof Error r) throw r;
                throw new IllegalStateException(e.getCause());
            } catch (IllegalAccessException e) {
                throw new IllegalStateException(e);
            }
        }
        throw new IllegalStateException("이 판에 없는 메서드: " + type.getName() + "#" + name + "(인자 " + args.length + "개) — 도구를 맞춰야 한다");
    }

    private static boolean fits(Class<?>[] params, Object[] args) {
        if (params.length != args.length) return false;
        for (int i = 0; i < params.length; i++) {
            Class<?> p = params[i];
            if (p.isPrimitive()) p = java.lang.invoke.MethodType.methodType(p).wrap().returnType();
            if (args[i] == null ? params[i].isPrimitive() : !p.isInstance(args[i])) return false;
        }
        return true;
    }

    /** ResourceKey 의 식별자(1.21.11 부터 location() → identifier()). toString 은 `네임스페이스:경로`. */
    public static Object location(Object key) {
        return call(key, has(key.getClass(), "identifier", 0) ? "identifier" : "location");
    }

    /** ResourceKey 식별자의 경로 부분. */
    public static String path(Object key) {
        return (String) call(location(key), "getPath");
    }

    /** SoundEvent 의 식별자 문자열(1.21.3 부터 record: getLocation() → location()). */
    public static String soundId(Object soundEvent) {
        return call(soundEvent, has(soundEvent.getClass(), "getLocation", 0) ? "getLocation" : "location").toString();
    }

    /**
     * 결과 머리말에 적는 "이 파일을 만든 도구" 경로. 결과 리소스에 이미 커밋된 머리말과 글자까지 같게 하려고 이전 위치
     * (tools/vanilla-data/)를 그대로 적는다 — 다음 판으로 올릴 때 결과를 새로 쓰면서 이 한 곳만 바꾸면 된다.
     */
    public static String generator(String className) {
        return "tools/vanilla-data/" + className + ".java";
    }
}

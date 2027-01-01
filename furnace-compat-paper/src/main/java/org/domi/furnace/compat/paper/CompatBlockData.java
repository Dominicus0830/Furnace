package org.domi.furnace.compat.paper;

import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import org.bukkit.Material;
import org.bukkit.block.data.BlockData;
import org.bukkit.craftbukkit.block.data.CraftBlockData;
import org.domi.furnace.compat.CompatInternals;

/** 서버가 주는 BlockData: 종류에 맞는 Bukkit 하위 인터페이스를 붙인 {@link CraftBlockData} 를 만든다(값과 메서드는 모두 거기에 있다). */
public class CompatBlockData extends CraftBlockData {

    CompatBlockData(org.domi.furnace.api.world.BlockData data, Set<String> specified) { super(data, specified); }

    /** Paper reloadCache: 읽어 본 문자열을 잊는다(다음에 다시 읽는다). */
    public static void forgetParsed() { parsed = new Parsed(null, new java.util.concurrent.ConcurrentHashMap<>()); }

    private static final java.util.Map<String, java.lang.reflect.Constructor<? extends CompatBlockData>> SUBCLASSES = new java.util.concurrent.ConcurrentHashMap<>();
    private static final java.util.concurrent.atomic.AtomicInteger GENERATED = new java.util.concurrent.atomic.AtomicInteger();

    /** 블록 → 붙일 Bukkit 하위 인터페이스(Paper 1.21.1 의 org.bukkit.craftbukkit.block.impl.Craft* 가 구현하는 것과 같다). */
    private static final java.util.Map<String, String[]> ROLES = roles();

    private static java.util.Map<String, String[]> roles() {
        java.util.Map<String, String[]> out = new java.util.HashMap<>();
        try (var in = CompatBlockData.class.getResourceAsStream("/blockdata-interfaces-" + org.domi.furnace.api.GameVersion.RESOURCE_TAG + ".tsv")) {
            for (String line : new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8).split("\n")) {
                int tab = line.indexOf('\t');
                if (line.startsWith("#") || tab < 0 || tab == line.length() - 1) continue;
                out.put(line.substring(0, tab), java.util.Arrays.stream(line.substring(tab + 1).split(","))
                        .map(n -> "org/bukkit/block/data/" + n.replace('.', '/')).toArray(String[]::new));
            }
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
        return out;
    }

    /** 종류에 맞는 하위 클래스로 만든다(없으면 이 클래스 그대로). */
    static CompatBlockData make(org.domi.furnace.api.world.BlockData data, Set<String> specified) {
        var c = SUBCLASSES.get(data.type());
        if (c == null) c = SUBCLASSES.computeIfAbsent(data.type(), CompatBlockData::constructorFor);
        if (c.getDeclaringClass() == CompatBlockData.class) return new CompatBlockData(data, specified);
        try {
            return c.newInstance(data, specified);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("BlockData subclass " + c, e);
        }
    }

    private static java.lang.reflect.Constructor<? extends CompatBlockData> constructorFor(String type) {
        try {
            return subclassFor(type).getDeclaredConstructor(org.domi.furnace.api.world.BlockData.class, Set.class);
        } catch (NoSuchMethodException e) {
            throw new IllegalStateException("BlockData subclass for " + type, e);
        }
    }

    private static Class<? extends CompatBlockData> subclassFor(String type) {
        String[] ifaces = ROLES.get(type);
        if (ifaces == null) return CompatBlockData.class;
        String self = "org/domi/furnace/compat/paper/CompatBlockData$G" + GENERATED.incrementAndGet();
        String sup = "org/domi/furnace/compat/paper/CompatBlockData";
        org.objectweb.asm.ClassWriter cw = new org.objectweb.asm.ClassWriter(0);
        cw.visit(org.objectweb.asm.Opcodes.V21, org.objectweb.asm.Opcodes.ACC_FINAL | org.objectweb.asm.Opcodes.ACC_SYNTHETIC, self, null, sup, ifaces);
        String desc = "(Lorg/domi/furnace/api/world/BlockData;Ljava/util/Set;)V";
        var mv = cw.visitMethod(0, "<init>", desc, null, null);
        mv.visitCode();
        mv.visitVarInsn(org.objectweb.asm.Opcodes.ALOAD, 0);
        mv.visitVarInsn(org.objectweb.asm.Opcodes.ALOAD, 1);
        mv.visitVarInsn(org.objectweb.asm.Opcodes.ALOAD, 2);
        mv.visitMethodInsn(org.objectweb.asm.Opcodes.INVOKESPECIAL, sup, "<init>", desc, false);
        mv.visitInsn(org.objectweb.asm.Opcodes.RETURN);
        mv.visitMaxs(3, 3);
        mv.visitEnd();
        cw.visitEnd();
        try {
            @SuppressWarnings("unchecked")
            Class<? extends CompatBlockData> c = (Class<? extends CompatBlockData>) java.lang.invoke.MethodHandles.lookup().defineClass(cw.toByteArray());
            return c;
        } catch (IllegalAccessException e) {
            throw new IllegalStateException("BlockData subclass " + self, e);
        }
    }

    /** Material 의 기본 상태. 블록이 아니면 IllegalArgumentException. */
    /** 옛 (재료, 데이터 값) → 블록 데이터(Paper CraftLegacy 표). */
    public static BlockData fromLegacy(Material material, byte data) {
        java.util.Objects.requireNonNull(material, "material");
        Material legacy = material.isLegacy() ? material : LegacyMaterials.toLegacy(material);
        return create(LegacyBlockData.state(legacy.name(), data));
    }

    public static BlockData create(Material material) {
        Objects.requireNonNull(material, "Material cannot be null");
        return make(defaultOf(material), Set.of());
    }

    /** "oak_stairs[facing=north]" 같은 문자열(종류 앞 minecraft: 는 생략 가능) — 적지 않은 속성은 기본값. 잘못이면 IllegalArgumentException. */
    public static BlockData create(String text) {
        Objects.requireNonNull(text, "data cannot be null");
        var types = Compat.furnace().blockTypes();
        Parsed cache = parsed;
        if (cache.types != types) parsed = cache = new Parsed(types, new java.util.concurrent.ConcurrentHashMap<>());
        CompatBlockData known = cache.byText.get(text);
        if (known == null) {
            known = parse(text);
            if (cache.byText.size() < 4096) cache.byText.put(text, known);
        }
        return known.clone();
    }

    /** 읽어 본 문자열 → 결과(플러그인은 같은 문자열을 되풀이해 읽는다 — Paper 의 stringDataCache). 줄 때마다 복제하므로 여기 든 것은 바뀌지 않는다. */
    private record Parsed(org.domi.furnace.api.world.BlockTypes types, java.util.concurrent.ConcurrentHashMap<String, CompatBlockData> byText) {}

    private static volatile Parsed parsed = new Parsed(null, new java.util.concurrent.ConcurrentHashMap<>());

    private static CompatBlockData parse(String text) {
        org.domi.furnace.api.world.BlockData parsed = org.domi.furnace.api.world.BlockData.parse(text);
        return merged(parsed.type(), parsed.properties());
    }

    /**
     * 종류와 속성 문자열("[facing=north]" 또는 null). CraftBukkit newData 처럼 등록 이름 뒤에 문자열을 그대로 붙여 읽으므로 대괄호 없는 "facing=north" 는
     * IllegalArgumentException("Could not parse data: …")이다. 블록이 아닌 종류도 IllegalArgumentException.
     */
    public static BlockData create(Material material, String properties) {
        Objects.requireNonNull(material, "Material cannot be null");
        if (!material.isBlock()) throw new IllegalArgumentException("Cannot get data for not block " + material);
        if (properties == null) return create(material);
        String full = material.getKey() + properties;
        try {
            return create(full);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Could not parse data: " + full, e);
        }
    }

    private static org.domi.furnace.api.world.BlockData defaultOf(Material m) {
        var t = Compat.furnace().blockTypes().get(m.getKey().toString());
        if (t.isEmpty() || !m.isBlock()) throw new IllegalArgumentException("Cannot get default block state for " + m);
        return t.get().defaultData();
    }

    private static CompatBlockData merged(String type, Map<String, String> given) {
        var t = Compat.furnace().blockTypes().get(type);
        if (t.isEmpty()) throw new IllegalArgumentException("Could not parse data: unknown block " + type);
        Map<String, String> all = new TreeMap<>(t.get().defaultData().properties());
        for (var e : given.entrySet()) {
            var info = t.get().property(e.getKey());
            if (info.isEmpty()) throw new IllegalArgumentException("Could not parse data: " + type + " has no property " + e.getKey());
            if (!info.get().accepts(e.getValue())) throw new IllegalArgumentException("Could not parse data: " + e.getValue() + " is not a value of " + type + "[" + e.getKey() + "]");
            all.put(e.getKey(), e.getValue());
        }
        return make(new org.domi.furnace.api.world.BlockData(type, all), Set.copyOf(given.keySet()));
    }

    public static BlockData of(org.domi.furnace.api.world.BlockData data) { return make(data, null); }

    /** NMS 상태 → 모든 속성이 적힌 BlockData. */
    public static CompatBlockData ofState(net.minecraft.world.level.block.state.BlockState state) {
        Objects.requireNonNull(state, "state");
        int id = state.furnaceStateId();
        var d = Compat.furnace().blockTypes().byStateId(id).orElseThrow(() -> new IllegalStateException("state id unknown to the server " + id));
        return make(d, null);
    }

    @Override
    public CompatBlockData clone() { return (CompatBlockData) super.clone(); }
}

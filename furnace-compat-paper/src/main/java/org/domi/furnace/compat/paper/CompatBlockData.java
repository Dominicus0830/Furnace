package org.domi.furnace.compat.paper;

import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import org.bukkit.Material;
import org.bukkit.block.data.BlockData;
import org.bukkit.craftbukkit.block.data.CraftBlockData;
import org.domi.furnace.compat.CompatInternals;

/** Furnace BlockData(종류 + 이름 기반 속성) 위의 Bukkit BlockData. NMS 상태와는 상태 번호로 오간다({@link CraftBlockData}). */
public class CompatBlockData extends CraftBlockData {

    private org.domi.furnace.api.world.BlockData data;
    /** 문자열에서 만들었으면 사용자가 적은 속성 이름, 세상에서 읽었으면 null(모두 적힘). */
    private final Set<String> specified;

    CompatBlockData(org.domi.furnace.api.world.BlockData data, Set<String> specified) {
        this.data = data;
        this.specified = specified;
    }

    public org.domi.furnace.api.world.BlockData furnace() { return data; }

    // ---- 종류별 하위 인터페이스(Ageable·Directional 등)가 쓰는 속성 접근. 속성 이름은 바닐라 이름이다. ----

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

    public boolean hasProp(String name) { return data.properties().containsKey(name); }

    /** 속성 값 문자열. 이 블록에 없으면 IllegalStateException. */
    public String rawProp(String name) {
        String v = data.properties().get(name);
        if (v == null) throw new IllegalStateException(data.type() + " has no property " + name);
        return v;
    }

    public java.util.List<String> propValues(String name) {
        return Compat.furnace().blockTypes().get(data.type()).flatMap(t -> t.property(name)).map(pi -> pi.values()).orElse(java.util.List.of());
    }

    public void setRawProp(String name, String value) {
        var pi = Compat.furnace().blockTypes().get(data.type()).flatMap(t -> t.property(name));
        if (pi.isEmpty() || !pi.get().accepts(value)) throw new IllegalArgumentException("Cannot set property " + name + " of " + data.type() + " to " + value);
        Map<String, String> all = new TreeMap<>(data.properties());
        all.put(name, value);
        data = new org.domi.furnace.api.world.BlockData(data.type(), all);
    }

    public int intProp(String name) { return Integer.parseInt(rawProp(name)); }

    public void setIntProp(String name, int value) { setRawProp(name, Integer.toString(value)); }

    public int maxProp(String name) {
        int max = Integer.MIN_VALUE;
        for (String v : propValues(name)) max = Math.max(max, Integer.parseInt(v));
        return max;
    }

    public int minProp(String name) { return propValues(name).stream().mapToInt(Integer::parseInt).min().orElseThrow(); }

    /** prefix0 … prefix(n-1) 중 true 인 번호. */
    public java.util.Set<Integer> trueIndexes(String prefix, int n) {
        java.util.Set<Integer> out = new java.util.LinkedHashSet<>();
        for (int i = 0; i < n; i++) if (boolProp(prefix + i)) out.add(i);
        return java.util.Collections.unmodifiableSet(out);
    }

    public boolean boolProp(String name) { return Boolean.parseBoolean(rawProp(name)); }

    public void setBoolProp(String name, boolean value) { setRawProp(name, Boolean.toString(value)); }

    @Override
    public org.bukkit.block.BlockState createBlockState() {
        return CompatBlockStates.create(null, new org.domi.furnace.api.world.BlockPos(0, 0, 0), of(data));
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
    public net.minecraft.world.level.block.state.BlockState getState() {
        int id = Compat.furnace().blockTypes().stateId(data);
        if (id < 0) throw new IllegalStateException("state unknown to the server " + data);
        return net.minecraft.world.level.block.Block.stateById(id);
    }

    @Override
    public Material getMaterial() { return Compat.material(data.type()); }

    // ---- 상태 속성(바닐라 상태 표 — BlockStateInternals)

    private static org.domi.furnace.api.internal.BlockStateInternals states() { return CompatInternals.get().blockStates(); }

    /** 상태 번호(서버가 모르면 -1). */
    private int stateIdOrNeg() { return Compat.furnace().blockTypes().stateId(data); }

    private boolean flag(int bit) {
        int id = stateIdOrNeg();
        return id >= 0 && (states().table().flags()[id] & bit) != 0;
    }

    @Override
    public int getLightEmission() {
        int id = stateIdOrNeg();
        return id < 0 ? 0 : states().table().lightEmission()[id];
    }

    @Override
    public boolean isOccluding() { return flag(org.domi.furnace.api.internal.BlockStateInternals.CAN_OCCLUDE); }

    @Override
    public boolean isRandomlyTicked() {
        int id = stateIdOrNeg();
        return id >= 0 && states().blockRandomTicksProperty(id);
    }

    /** Paper Block.isDestroyable(allowPermanentBlockBreakExploits 꺼짐)이 거짓인 10종 — 피스톤 반응이 BLOCK 이 된다. */
    private static final Set<String> INDESTRUCTIBLE = Set.of("minecraft:barrier", "minecraft:bedrock", "minecraft:end_portal_frame",
            "minecraft:end_portal", "minecraft:end_gateway", "minecraft:command_block", "minecraft:repeating_command_block", "minecraft:chain_command_block",
            "minecraft:structure_block", "minecraft:jigsaw");

    /** Paper BlockStateBase.getPistonPushReaction: 부술 수 없는 블록은 BLOCK, 아니면 블록 속성 값. */
    @Override
    public org.bukkit.block.PistonMoveReaction getPistonMoveReaction() {
        if (INDESTRUCTIBLE.contains(data.type())) return org.bukkit.block.PistonMoveReaction.BLOCK;
        int id = stateIdOrNeg();
        return org.bukkit.block.PistonMoveReaction.getById(id < 0 ? 0 : states().table().pushReaction()[id]);
    }

    @Override
    public org.bukkit.SoundGroup getSoundGroup() {
        int id = stateIdOrNeg();
        String row = states().blockSoundType(id);
        if (row == null) throw new IllegalStateException("no sound type for state " + id);
        return org.bukkit.craftbukkit.CraftSoundGroup.of(row);
    }

    @Override
    public boolean requiresCorrectToolForDrops() {
        int id = stateIdOrNeg();
        return id >= 0 && org.domi.furnace.compat.nms.NmsChunks.bridge().stateRequiresCorrectTool(id);
    }

    /** Paper CraftBlockData.getDestroySpeed: 도구 규칙 속도, 1 보다 크면 considerEnchants 일 때 효율 인챈트 값을 더한다. */
    @Override
    public float getDestroySpeed(org.bukkit.inventory.ItemStack itemStack, boolean considerEnchants) {
        Objects.requireNonNull(itemStack, "ItemStack cannot be null");
        return org.domi.furnace.compat.nms.NmsChunks.bridge().destroySpeed(CompatItems.toFurnace(itemStack), stateIdOrNeg(), considerEnchants);
    }

    /** Paper CraftBlockData.isPreferredTool: 맞는 도구가 필요 없거나 그 도구가 맞는 도구. */
    @Override
    public boolean isPreferredTool(org.bukkit.inventory.ItemStack tool) {
        Objects.requireNonNull(tool, "ItemStack cannot be null");
        int id = stateIdOrNeg();
        if (id < 0 || !org.domi.furnace.compat.nms.NmsChunks.bridge().stateRequiresCorrectTool(id)) return true;
        return org.domi.furnace.compat.nms.NmsChunks.bridge().correctToolForDrops(CompatItems.toFurnace(tool), id);
    }

    @Override
    public boolean isFaceSturdy(org.bukkit.block.BlockFace face, org.bukkit.block.BlockSupport support) {
        Objects.requireNonNull(face, "BlockFace cannot be null");
        Objects.requireNonNull(support, "BlockSupport cannot be null");
        int dir = switch (face) {
            case DOWN -> 0;
            case UP -> 1;
            case NORTH -> 2;
            case SOUTH -> 3;
            case WEST -> 4;
            case EAST -> 5;
            default -> throw new IllegalArgumentException("Unsupported face " + face);
        };
        int id = stateIdOrNeg();
        return id >= 0 && states().faceSturdy(id, dir, support.ordinal());
    }

    @Override
    public String getAsString() { return data.toString(); }

    @Override
    public String getAsString(boolean hideUnspecified) {
        if (!hideUnspecified || specified == null) return data.toString();
        Map<String, String> shown = new TreeMap<>();
        for (var e : data.properties().entrySet()) if (specified.contains(e.getKey())) shown.put(e.getKey(), e.getValue());
        return new org.domi.furnace.api.world.BlockData(data.type(), shown).toString();
    }

    @Override
    public boolean matches(BlockData other) {
        if (!(other instanceof CompatBlockData o) || !o.data.type().equals(data.type())) return false;
        for (var e : o.data.properties().entrySet()) {
            if (o.specified != null && !o.specified.contains(e.getKey())) continue;
            if (!e.getValue().equals(data.properties().get(e.getKey()))) return false;
        }
        return true;
    }

    @Override
    public org.bukkit.Material getPlacementMaterial() {
        String item = getState().getBlock().asItem().furnaceKey().toString();
        return item.equals("minecraft:air") ? Material.AIR : Compat.material(item);
    }

    @Override
    public BlockData merge(BlockData other) {
        CompatBlockData o = (CompatBlockData) other;
        if (o.specified == null || o.specified.isEmpty()) throw new IllegalArgumentException("Data not created via string parsing");
        if (!o.data.type().equals(data.type())) throw new IllegalArgumentException(String.format("States have different types (got %s, expected %s)", o.data.type(), data.type()));
        Map<String, String> all = new TreeMap<>(data.properties());
        for (String k : o.specified) all.put(k, o.data.properties().get(k));
        return make(new org.domi.furnace.api.world.BlockData(data.type(), all), null);
    }

    @Override
    public CompatBlockData clone() { return make(data, specified); }

    @Override
    public boolean equals(Object o) { return o instanceof CompatBlockData b && b.data.equals(data); }

    @Override
    public int hashCode() { return data.hashCode(); }

    @Override
    public String toString() { return "CraftBlockData{" + data + "}"; }

    // ---- 1.20.1: 버팀·돌리기

    @Override
    public boolean isSupported(org.bukkit.block.Block block) {
        com.google.common.base.Preconditions.checkArgument(block != null, "block must not be null");
        return block.canPlace(this);
    }

    @Override
    public boolean isSupported(org.bukkit.Location location) {
        com.google.common.base.Preconditions.checkArgument(location != null, "location must not be null");
        return isSupported(location.getBlock());
    }

    /** 바닐라 {@code BlockState#rotate}. Bukkit 열거 순서는 바닐라 Rotation 과 같다. */
    @Override
    public void rotate(org.bukkit.block.structure.StructureRotation rotation) {
        transform(0, rotation.ordinal());
    }

    /** 바닐라 {@code BlockState#mirror}. Bukkit 열거 순서는 바닐라 Mirror 와 같다. */
    @Override
    public void mirror(org.bukkit.block.structure.Mirror mirror) {
        transform(mirror.ordinal(), 0);
    }

    private void transform(int mirror, int rotation) {
        int id = stateIdOrNeg();
        if (id < 0) throw new IllegalStateException("state unknown to the server " + data);
        int out = CompatInternals.get().chunks().transformState(id, mirror, rotation);
        if (out != id) data = Compat.furnace().blockTypes().byStateId(out).orElseThrow(() -> new IllegalStateException("state id unknown to the server " + out));
    }
}

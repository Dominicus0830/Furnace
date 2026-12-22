package org.domi.furnace.compat.paper;

import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import org.bukkit.Material;
import org.bukkit.block.data.BlockData;
import org.bukkit.craftbukkit.block.data.CraftBlockData;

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

    private static final java.util.Map<String, Class<? extends CompatBlockData>> SUBCLASSES = new java.util.concurrent.ConcurrentHashMap<>();
    private static final java.util.concurrent.atomic.AtomicInteger GENERATED = new java.util.concurrent.atomic.AtomicInteger();

    /** 속성 이름 → 붙일 Bukkit 인터페이스. 속성이 있는 블록만 그 인터페이스가 된다(instanceof 로 종류를 가르는 플러그인이 맞게). */
    private static final java.util.Map<String, Class<?>> ROLE = java.util.Map.ofEntries(
            java.util.Map.entry("age", org.bukkit.block.data.Ageable.class),
            java.util.Map.entry("facing", org.bukkit.block.data.Directional.class),
            java.util.Map.entry("level", org.bukkit.block.data.Levelled.class),
            java.util.Map.entry("lit", org.bukkit.block.data.Lightable.class),
            java.util.Map.entry("powered", org.bukkit.block.data.Powerable.class),
            java.util.Map.entry("waterlogged", org.bukkit.block.data.Waterlogged.class),
            java.util.Map.entry("half", org.bukkit.block.data.Bisected.class),
            java.util.Map.entry("open", org.bukkit.block.data.Openable.class),
            java.util.Map.entry("rotation", org.bukkit.block.data.Rotatable.class),
            java.util.Map.entry("axis", org.bukkit.block.data.Orientable.class),
            java.util.Map.entry("snowy", org.bukkit.block.data.Snowable.class),
            java.util.Map.entry("attached", org.bukkit.block.data.Attachable.class));

    /** 블록 종류 이름 → 붙일 Bukkit 하위 종류 인터페이스(Paper 의 org.bukkit.block.data.type.*). 속성이 모자란 종류는 건너뛴다. */
    private static final java.util.Map<String, Class<?>> TYPE_ROLE = java.util.Map.ofEntries(
            java.util.Map.entry("note_block", org.bukkit.block.data.type.NoteBlock.class),
            java.util.Map.entry("tripwire", org.bukkit.block.data.type.Tripwire.class),
            java.util.Map.entry("fire", org.bukkit.block.data.type.Fire.class),
            java.util.Map.entry("observer", org.bukkit.block.data.type.Observer.class),
            java.util.Map.entry("farmland", org.bukkit.block.data.type.Farmland.class));

    private static final java.util.List<String> FACES = java.util.List.of("north", "east", "south", "west", "up", "down");

    /** 종류에 맞는 하위 클래스로 만든다(없으면 이 클래스 그대로). */
    static CompatBlockData make(org.domi.furnace.api.world.BlockData data, Set<String> specified) {
        Class<? extends CompatBlockData> c = SUBCLASSES.computeIfAbsent(data.type(), t -> subclassFor(t, data));
        if (c == CompatBlockData.class) return new CompatBlockData(data, specified);
        try {
            return c.getDeclaredConstructor(org.domi.furnace.api.world.BlockData.class, Set.class).newInstance(data, specified);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("BlockData subclass " + c, e);
        }
    }

    private static Class<? extends CompatBlockData> subclassFor(String type, org.domi.furnace.api.world.BlockData sample) {
        java.util.TreeSet<String> ifaces = new java.util.TreeSet<>();
        var info = Compat.furnace().blockTypes().get(type);
        for (var e : ROLE.entrySet()) {
            if (!sample.properties().containsKey(e.getKey())) continue;
            if (e.getKey().equals("half")) {
                var vals = info.flatMap(t -> t.property("half")).map(pi -> pi.values()).orElse(java.util.List.of());
                if (!(vals.contains("top") || vals.contains("upper"))) continue;
            }
            ifaces.add(e.getValue().getName().replace('.', '/'));
        }
        // MultipleFacing: 동서남북이 모두 true/false 속성인 블록(울타리·덩굴·불·철사·유리판). 벽·레드스톤 가루는 값이 none/side/up 이라 빠진다.
        boolean multi = true;
        for (String f : FACES.subList(0, 4)) {
            var vals = info.flatMap(t -> t.property(f)).map(pi -> pi.values()).orElse(java.util.List.of());
            if (!(vals.contains("true") && vals.contains("false"))) { multi = false; break; }
        }
        if (multi) ifaces.add(org.bukkit.block.data.MultipleFacing.class.getName().replace('.', '/'));
        Class<?> typed = TYPE_ROLE.get(type.contains(":") ? type.substring(type.indexOf(':') + 1) : type);
        if (typed != null && roleFits(typed, sample)) ifaces.add(typed.getName().replace('.', '/'));
        else if ((type.endsWith("_bed") || type.equals("bed")) && sample.properties().containsKey("part") && sample.properties().containsKey("occupied")) ifaces.add(org.bukkit.block.data.type.Bed.class.getName().replace('.', '/'));
        // 이름으로 가르는 종류 인터페이스(속성 이름만으로는 상자·피스톤 등과 구분되지 않는다)
        if (sample.properties().containsKey("shape") && type.endsWith("_stairs")) ifaces.add("org/bukkit/block/data/type/Stairs");
        if (sample.properties().containsKey("type") && type.endsWith("_slab")) ifaces.add("org/bukkit/block/data/type/Slab");
        if (ifaces.isEmpty()) return CompatBlockData.class;
        String self = "org/domi/furnace/compat/paper/CompatBlockData$G" + GENERATED.incrementAndGet();
        String sup = "org/domi/furnace/compat/paper/CompatBlockData";
        org.objectweb.asm.ClassWriter cw = new org.objectweb.asm.ClassWriter(0);
        cw.visit(org.objectweb.asm.Opcodes.V21, org.objectweb.asm.Opcodes.ACC_FINAL | org.objectweb.asm.Opcodes.ACC_SYNTHETIC, self, null, sup, ifaces.toArray(new String[0]));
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

    /** 그 종류 인터페이스가 쓰는 속성이 이 블록에 다 있는가(없으면 붙이지 않아 호출이 예외를 내지 않게). */
    private static boolean roleFits(Class<?> role, org.domi.furnace.api.world.BlockData sample) {
        var p = sample.properties();
        if (role == org.bukkit.block.data.type.NoteBlock.class) return p.containsKey("note") && p.containsKey("instrument") && p.containsKey("powered");
        if (role == org.bukkit.block.data.type.Farmland.class) return p.containsKey("moisture");
        return true;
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

    public boolean boolProp(String name) { return Boolean.parseBoolean(rawProp(name)); }

    public void setBoolProp(String name, boolean value) { setRawProp(name, Boolean.toString(value)); }

    @Override
    public org.bukkit.block.BlockState createBlockState() {
        return CompatBlockStates.create(null, new org.domi.furnace.api.world.BlockPos(0, 0, 0), of(data));
    }

    /** Material 의 기본 상태. 블록이 아니면 IllegalArgumentException. */
    public static BlockData create(Material material) {
        Objects.requireNonNull(material, "Material cannot be null");
        return make(defaultOf(material), Set.of());
    }

    /** "oak_stairs[facing=north]" 같은 문자열(종류 앞 minecraft: 는 생략 가능) — 적지 않은 속성은 기본값. 잘못이면 IllegalArgumentException. */
    public static BlockData create(String text) {
        Objects.requireNonNull(text, "data cannot be null");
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

    private static BlockData merged(String type, Map<String, String> given) {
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

    private static org.domi.furnace.api.internal.BlockStateInternals states() { return org.domi.furnace.api.internal.Internals.get().blockStates(); }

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
    public org.bukkit.Color getMapColor() {
        int id = stateIdOrNeg();
        return org.bukkit.Color.fromRGB(id < 0 ? 0 : states().table().mapColor()[id] & 0xFFFFFF);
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
    public void copyTo(BlockData other) {
        CompatBlockData o = (CompatBlockData) other;
        for (var e : data.properties().entrySet()) {
            if (o.data.properties().containsKey(e.getKey())) o.setRawProp(e.getKey(), e.getValue());
        }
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
}

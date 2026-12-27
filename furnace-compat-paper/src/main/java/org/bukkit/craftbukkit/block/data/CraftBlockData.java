package org.bukkit.craftbukkit.block.data;

import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.Property;
import org.bukkit.Material;
import org.bukkit.block.data.BlockData;
import org.bukkit.craftbukkit.block.CraftBlock;
import org.domi.furnace.compat.CompatInternals;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.compat.paper.CompatBlockData;
import org.domi.furnace.compat.paper.CompatBlockStates;
import org.domi.furnace.compat.paper.CompatItems;

/**
 * CraftBukkit BlockData. 값은 Furnace BlockData(종류 + 이름 기반 속성)이고 NMS 상태와는 상태 번호로 오간다. 서버가 주는 것은 종류별 Bukkit 인터페이스를 붙인
 * {@link CompatBlockData} 이고, 종류별 CraftBukkit 클래스({@code org.bukkit.craftbukkit.block.impl.Craft*})는 플러그인이 직접 만들 때 이 클래스 위에서 Paper 몸통 그대로 돈다.
 */
public class CraftBlockData implements BlockData {

    private org.domi.furnace.api.world.BlockData data;
    /** 문자열에서 만들었으면 사용자가 적은 속성 이름, 세상에서 읽었거나 고친 뒤면 null(모두 적힘). */
    private Set<String> specified;

    protected CraftBlockData() { throw new AssertionError("Template Constructor"); }

    protected CraftBlockData(BlockState state) { this(of(state), null); }

    /** 호환 모듈 전용. */
    protected CraftBlockData(org.domi.furnace.api.world.BlockData data, Set<String> specified) {
        this.data = data;
        this.specified = specified;
    }

    private static org.domi.furnace.api.world.BlockData of(BlockState state) {
        int id = Objects.requireNonNull(state, "state").furnaceStateId();
        return Compat.furnace().blockTypes().byStateId(id).orElseThrow(() -> new IllegalStateException("state id unknown to the server " + id));
    }

    public org.domi.furnace.api.world.BlockData furnace() { return data; }

    /** 플러그인이 {@link #register} 로 바꿔 둔 만들기(Paper 는 모든 종류를 여기 적지만 서버가 주는 것은 {@link CompatBlockData} 다). */
    private static final Map<Class<?>, com.google.common.base.Function<BlockState, CraftBlockData>> MAP = new ConcurrentHashMap<>();

    private static void register(Class<? extends net.minecraft.world.level.block.Block> nms, com.google.common.base.Function<BlockState, CraftBlockData> bukkit) {
        com.google.common.base.Preconditions.checkState(MAP.put(nms, bukkit) == null, "Duplicate mapping %s->%s", nms, bukkit);
    }

    /** NMS 상태 → Bukkit BlockData(모든 속성이 적힌 사본). */
    public static CraftBlockData fromData(BlockState state) { return createData(state); }

    public static CraftBlockData createData(BlockState state) {
        if (!MAP.isEmpty()) {
            var given = MAP.get(state.getBlock().getClass());
            if (given != null) return given.apply(state);
        }
        return CompatBlockData.ofState(state);
    }

    /** 종류와 속성 문자열("[facing=north]" 또는 null). 잘못이면 IllegalArgumentException. */
    public static CraftBlockData newData(Material material, String data) {
        return (CraftBlockData) (material == null ? CompatBlockData.create(data) : CompatBlockData.create(material, data));
    }

    private static CraftBlockData createNewData(Material material, String data) { return newData(material, data); }

    /** Paper: 문자열로 만든 것의 갈무리를 비운다. */
    public static void reloadCache() { CompatBlockData.forgetParsed(); }

    // ---- 종류별 CraftBukkit 클래스가 쓰는 NMS 속성 접근(Paper 와 같다)

    private static final Map<Class<?>, Enum<?>[]> ENUM_VALUES = new ConcurrentHashMap<>();

    private static Enum<?> constant(Class<?> type, int ordinal) { return ENUM_VALUES.computeIfAbsent(type, c -> (Enum<?>[]) c.getEnumConstants())[ordinal]; }

    /** 열거형은 순서가 같다(방향만 이름으로 잇는다). */
    @SuppressWarnings("unchecked")
    private static <B extends Enum<B>> B toBukkit(Enum<?> nms, Class<B> bukkit) {
        return (B) (nms instanceof Direction d ? CraftBlock.notchToBlockFace(d) : constant(bukkit, nms.ordinal()));
    }

    @SuppressWarnings("unchecked")
    public static <N extends Enum<N> & net.minecraft.util.StringRepresentable> N toNMS(Enum<?> bukkit, Class<N> nms) {
        return (N) (Enum<?>) (bukkit instanceof org.bukkit.block.BlockFace f ? CraftBlock.blockFaceToNotch(f) : constant(nms, bukkit.ordinal()));
    }

    protected <T extends Comparable<T>> T get(Property<T> property) { return getState().getValue(property); }

    protected <B extends Enum<B>> B get(EnumProperty<?> property, Class<B> bukkit) { return toBukkit((Enum<?>) getState().getValue(property), bukkit); }

    protected <B extends Enum<B>> Set<B> getValues(EnumProperty<?> property, Class<B> bukkit) {
        var out = com.google.common.collect.ImmutableSet.<B>builder();
        for (Object v : property.getPossibleValues()) out.add(toBukkit((Enum<?>) v, bukkit));
        return out.build();
    }

    public <T extends Comparable<T>, V extends T> void set(Property<T> property, V value) { put(getState().setValue(property, value)); }

    protected <B extends Enum<B>, N extends Enum<N> & net.minecraft.util.StringRepresentable> void set(EnumProperty<N> property, Enum<B> value) {
        put(getState().setValue(property, toNMS(value, property.getValueClass())));
    }

    private void put(BlockState state) {
        data = of(state);
        specified = null;
    }

    // ---- 종류별 하위 인터페이스(Ageable·Directional 등)가 쓰는 속성 접근. 속성 이름은 바닐라 이름이다. ----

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
        specified = null;   // Paper set: 문자열에서 읽은 기록이 사라진다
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
        return CompatBlockStates.create(null, new org.domi.furnace.api.world.BlockPos(0, 0, 0), CompatBlockData.of(data));
    }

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
        if (!(other instanceof CraftBlockData o) || !o.data.type().equals(data.type())) return false;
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
        CraftBlockData o = (CraftBlockData) other;
        if (o.specified == null || o.specified.isEmpty()) throw new IllegalArgumentException("Data not created via string parsing");
        if (!o.data.type().equals(data.type())) throw new IllegalArgumentException(String.format("States have different types (got %s, expected %s)", o.data.type(), data.type()));
        Map<String, String> all = new TreeMap<>(data.properties());
        for (String k : o.specified) all.put(k, o.data.properties().get(k));
        CraftBlockData out = clone();
        out.data = new org.domi.furnace.api.world.BlockData(data.type(), all);
        out.specified = null;
        return out;
    }

    @Override
    public CraftBlockData clone() {
        try {
            return (CraftBlockData) super.clone();
        } catch (CloneNotSupportedException e) {
            throw new AssertionError("Clone not supported", e);
        }
    }

    @Override
    public boolean equals(Object o) { return o instanceof CraftBlockData b && b.data.equals(data); }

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

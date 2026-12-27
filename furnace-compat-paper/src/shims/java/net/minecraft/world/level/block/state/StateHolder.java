package net.minecraft.world.level.block.state;

import java.util.Collection;
import java.util.Collections;
import java.util.Iterator;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import net.minecraft.world.level.block.state.properties.Property;
import org.domi.furnace.compat.nms.NmsStateCodec;

/**
 * 속성 값 묶음을 가진 상태(Mojang 이름 shim, N0). 예외 문구·toString({@code Block{minecraft:oak_stairs}[facing=north,half=bottom,…]})·
 * {@code cycle} 의 다음 값 고르기는 바닐라 와 같다. 값 바꾸기는 바닐라처럼 미리 만든 상태 표에서 찾아 같은 객체를 돌려준다.
 */
class StateHolder {

    public static final String NAME_TAG = "Name";
    public static final String PROPERTIES_TAG = "Properties";

    /**
     * 바닐라: 속성 값 코덱({@code StateDefinition} 이 만든 {@code MapCodec}). Furnace 는 상태마다 같은 결과를 내는 진짜 코덱({@link NmsStateCodec})을 준다.
     * DataFixerUpper 는 호환 계층 jar 에 없고 그 묶음을 쓰는 플러그인이 있을 때만 서버가 붙이므로, 상태를 만들 때 DFU 가 보이지 않으면 null 이다
     * (그 서버에서는 코덱 타입 자체가 없어 아무도 이 필드를 코덱으로 쓸 수 없다). 묶음이 상태 표가 만들어진 뒤에 붙으면 그 앞에 만든 상태는 null 로 남는다.
     */
    protected final com.mojang.serialization.MapCodec<S> propertiesCodec;
    protected final O owner;
    private final com.google.common.collect.ImmutableMap<Property<?>, Comparable<?>> values;

    protected StateHolder(O owner, Map<Property<?>, Comparable<?>> values) {
        this.owner = owner;
        this.values = com.google.common.collect.ImmutableMap.copyOf(values);   // 속성은 동일 객체끼리만 같다(Property#equals)
        this.propertiesCodec = createPropertiesCodec();
    }

    /** Paper 생성자. 코덱은 넘겨받은 것 대신 늘 만드는 것을 쓴다. */
    protected StateHolder(O owner, com.google.common.collect.ImmutableMap<Property<?>, Comparable<?>> values,
            com.mojang.serialization.MapCodec<S> propertiesCodec) {
        this(owner, (Map<Property<?>, Comparable<?>>) values);
        this.furnaceOwn = true;
    }

    /** 플러그인이 Paper 생성자로 만든 상태인가. 서버의 상태는 이웃 표가 처음부터 다 차 있는 것과 같다. */
    private boolean furnaceOwn;
    /** {@link #populateNeighbours} 가 채운 이웃(속성 → 값 → 상태). 서버의 상태와 아직 안 채운 상태는 null. */
    private Map<Property<?>, Map<Comparable<?>, S>> furnaceNeighbours;

    /** 바닐라: 같은 상태 표의 이웃(속성 하나만 다른 상태)을 한 번 채운다. 이미 찼으면(서버의 상태는 늘) IllegalStateException. */
    public void populateNeighbours(Map<Map<Property<?>, Comparable<?>>, S> states) {
        if (!furnaceOwn || furnaceNeighbours != null) throw new IllegalStateException();
        Map<Property<?>, Map<Comparable<?>, S>> table = new java.util.HashMap<>();
        for (var e : values.entrySet()) {
            Map<Comparable<?>, S> row = new java.util.HashMap<>();
            for (Comparable<?> value : e.getKey().getPossibleValues()) {
                if (value.equals(e.getValue())) continue;
                Map<Property<?>, Comparable<?>> other = new java.util.HashMap<>(values);
                other.put(e.getKey(), value);
                row.put(value, states.get(other));
            }
            table.put(e.getKey(), row);
        }
        furnaceNeighbours = table;
    }

    /** DFU 가 보일 때만 코덱을 만든다(DFU 타입은 이 클래스를 로드할 때가 아니라 여기서 처음 쓰인다). */
    private com.mojang.serialization.MapCodec<S> createPropertiesCodec() {
        if (!org.domi.furnace.compat.nms.NmsDfu.visible()) return null;
        try {
            return NmsStateCodec.of(this);
        } catch (LinkageError e) {
            org.domi.furnace.compat.nms.NmsDfu.markBroken(e);
            return null;
        }
    }

    /** 호환 모듈 전용: 이 상태가 속한 주인의 기본 상태(바닐라 {@code StateDefinition.any()} 자리 — 속성 코덱이 입력에 없는 속성을 채울 때 쓴다). */
    public abstract S furnaceDefaultState();

    /** 이 상태에서 한 속성만 바꾼 상태(같은 주인의 표에서 찾는다). 값이 허용되는지는 부르는 쪽이 이미 확인했다. */
    protected abstract S withValue(Property<?> property, Comparable<?> value);

    public <T extends Comparable<T>> S cycle(Property<T> property) { return setValue(property, findNextInCollection(property.getPossibleValues(), getValue(property))); }

    protected static <T> T findNextInCollection(Collection<T> values, T current) {
        Iterator<T> it = values.iterator();
        while (it.hasNext()) {
            if (it.next().equals(current)) return it.hasNext() ? it.next() : values.iterator().next();
        }
        return it.next();
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder().append(owner);
        if (!values.isEmpty()) {
            sb.append('[');
            sb.append(values.entrySet().stream().map(StateHolder::entry).collect(Collectors.joining(",")));
            sb.append(']');
        }
        return sb.toString();
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static String entry(Map.Entry<Property<?>, Comparable<?>> e) {
        Property p = e.getKey();
        return p.getName() + "=" + p.getName((Comparable) e.getValue());
    }

    public Collection<Property<?>> getProperties() { return Collections.unmodifiableCollection(values.keySet()); }

    public <T extends Comparable<T>> boolean hasProperty(Property<T> property) { return values.containsKey(property); }

    public <T extends Comparable<T>> T getValue(Property<T> property) {
        Comparable<?> v = values.get(property);
        if (v == null) throw new IllegalArgumentException("Cannot get property " + property + " as it does not exist in " + owner);
        return property.getValueClass().cast(v);
    }

    public <T extends Comparable<T>> Optional<T> getOptionalValue(Property<T> property) {
        Comparable<?> v = values.get(property);
        return v == null ? Optional.empty() : Optional.of(property.getValueClass().cast(v));
    }

    @SuppressWarnings("unchecked")
    public <T extends Comparable<T>, V extends T> S setValue(Property<T> property, V value) {
        Comparable<?> current = values.get(property);
        if (current == null) throw new IllegalArgumentException("Cannot set property " + property + " as it does not exist in " + owner);
        if (current.equals(value)) return (S) this;
        if (!property.getPossibleValues().contains(value)) {
            throw new IllegalArgumentException("Cannot set property " + property + " to " + value + " on " + owner + ", it is not an allowed value");
        }
        return furnaceNeighbours != null ? furnaceNeighbours.get(property).get(value) : withValue(property, value);
    }

    @SuppressWarnings("unchecked")
    public <T extends Comparable<T>, V extends T> S trySetValue(Property<T> property, V value) {
        return hasProperty(property) ? setValue(property, value) : (S) this;
    }

    public com.google.common.collect.ImmutableMap<Property<?>, Comparable<?>> getValues() { return values; }
}

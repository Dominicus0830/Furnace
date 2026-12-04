package net.minecraft.world.level.block.state;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import net.minecraft.world.level.block.state.properties.Property;

/**
 * 한 주인(블록)의 속성 목록과 가능한 상태 전부(Mojang 이름 shim, N0). 속성은 이름순, 상태는 바닐라 상태 번호 순서다.
 * {@code Builder} 는 속성 모으기({@code add}, 바닐라와 같은 검사·오류 문구)까지 있고, 상태를 만드는 {@code create} 는 없다
 * (플러그인이 블록을 등록할 수 없다 — 합치기가 던지는 몸통을 단다). 블록의 {@code createBlockStateDefinition} 연결(T-263)이 이것을 쓴다.
 */
class StateDefinition {

    /** 바닐라와 같은 속성·값 이름 규칙. */
    static final Pattern NAME_PATTERN = Pattern.compile("^[a-z0-9_]+$");

    private final O owner;
    private final Map<String, Property<?>> propertiesByName;
    private final List<S> states;
    /** getPossibleStates 의 Guava 사본(처음 부를 때 만든다 — Guava 는 그 메서드를 부르는 플러그인이 있을 때만 붙으므로 필드 형식에 쓰지 않는다). */
    private volatile Object immutableStates;

    /** 호환 모듈 전용 — 블록 shim 이 만든다(속성은 이름순 Map, 상태는 번호 순). */
    public StateDefinition(O owner, Map<String, Property<?>> propertiesByName, List<S> states) {
        this.owner = owner;
        this.propertiesByName = Collections.unmodifiableMap(propertiesByName);
        this.states = List.copyOf(states);
    }

    /** 바닐라처럼 Guava ImmutableList(Orebfuscator 가 그 서술자로 부른다). */
    public com.google.common.collect.ImmutableList<S> getPossibleStates() {
        Object o = immutableStates;
        if (o == null) immutableStates = o = com.google.common.collect.ImmutableList.copyOf(states);
        @SuppressWarnings("unchecked") var list = (com.google.common.collect.ImmutableList<S>) o;
        return list;
    }

    public S any() { return states.get(0); }

    public O getOwner() { return owner; }

    public Collection<Property<?>> getProperties() { return propertiesByName.values(); }

    public Property<?> getProperty(String name) { return propertiesByName.get(name); }

    @Override
    public String toString() {
        return "StateDefinition{block=" + owner + ", properties="
                + propertiesByName.values().stream().map(Property::getName).collect(Collectors.toList()) + "}";
    }

    /** 속성 모으기(바닐라 1.21.1 Builder 의 생성자·add·검사를 그대로 옮김 — 같은 순서·같은 오류 문구). */
    public static class Builder<O, S extends StateHolder<O, S>> {
        private final O owner;
        private final Map<String, Property<?>> properties = com.google.common.collect.Maps.newHashMap();

        public Builder(O owner) {
            this.owner = owner;
        }

        public Builder<O, S> add(Property<?>... properties) {
            for (Property<?> property : properties) {
                this.validateProperty(property);
                this.properties.put(property.getName(), property);
            }
            return this;
        }

        private <T extends Comparable<T>> void validateProperty(Property<T> property) {
            String name = property.getName();
            if (!NAME_PATTERN.matcher(name).matches()) {
                throw new IllegalArgumentException(this.owner + " has invalidly named property: " + name);
            }
            Collection<T> values = property.getPossibleValues();
            if (values.size() <= 1) {
                throw new IllegalArgumentException(this.owner + " attempted use property " + name + " with <= 1 possible values");
            }
            for (T value : values) {
                String valueName = property.getName(value);
                if (!NAME_PATTERN.matcher(valueName).matches()) {
                    throw new IllegalArgumentException(this.owner + " has property: " + name + " with invalidly named value: " + valueName);
                }
            }
            if (this.properties.containsKey(name)) {
                throw new IllegalArgumentException(this.owner + " has duplicate property: " + name);
            }
        }
    }
}

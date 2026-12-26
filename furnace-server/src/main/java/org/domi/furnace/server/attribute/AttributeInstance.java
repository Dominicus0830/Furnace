// 바닐라 AttributeInstance: 기본값 + 수정자(UUID 로 유일). 값은 바닐라 calculateValue 와 같은 순서·같은 부동소수 연산으로 계산하고 범위로 자른다.
package org.domi.furnace.server.attribute;

import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.domi.furnace.server.VanillaPort;

@VanillaPort("net.minecraft.world.entity.ai.attributes.AttributeInstance")
public final class AttributeInstance {
    private final Attribute attribute;
    private double base;
    // 바꿀 때마다 새 불변 사본으로 갈아 끼운다 — 다른 region 스레드가 읽는 중(전리품 luck 등)이어도 ConcurrentModificationException 이 없다.
    private volatile State state = State.EMPTY;
    private double cached;
    private boolean dirty = true;
    private final Runnable onDirty;
    // 바닐라 AttributeMap.attributes 에 실제로 만들어진 인스턴스인가. 공급자 틀(AttributeSupplier)의 값만 읽은 속성은 저장·전송하지 않는다.
    private boolean present;

    public AttributeInstance(Attribute attribute, Runnable onDirty) {
        this.attribute = attribute;
        this.base = attribute.defaultValue();
        this.onDirty = onDirty;
    }

    public Attribute attribute() { return attribute; }

    public double baseValue() { return base; }

    public boolean present() { return present; }

    /** 바닐라 LivingEntity.getAttribute: 값이 그대로여도 처음이면 만들고 바뀐 것으로 친다(createInstance → replaceFrom → setDirty). */
    public AttributeInstance materialize() {
        if (!present) setDirty();
        return this;
    }

    /** 새로 만들었지만 바뀐 것으로 치지 않는다(바닐라 registerAttribute). */
    void markPresent() { present = true; }

    /** 공급자 틀로 되돌린다({@link AttributeMap#supplierDone}). */
    void unmaterialize() { present = false; }

    public void setBaseValue(double v) {
        if (v == base) {
            materialize();   // 바닐라는 getAttribute 를 거친 뒤 setBaseValue 를 부른다
            return;
        }
        base = v;
        setDirty();
    }

    /** 바닐라 modifierById(Object2ObjectArrayMap): 넣은 순서. */
    public Map<UUID, AttributeModifier> modifiers() { return state.byId; }

    public boolean hasModifier(UUID id) { return state.byId.containsKey(id); }

    public AttributeModifier getModifier(UUID id) { return state.byId.get(id); }

    /** 바닐라 addPermanentModifier: 엔티티와 함께 저장된다. 같은 UUID 가 이미 있으면 IllegalArgumentException. */
    public void addPermanentModifier(AttributeModifier m) { add(m, false); }

    /** 바닐라 addTransientModifier: 저장하지 않는다. 같은 UUID 가 이미 있으면 IllegalArgumentException. */
    public void addTransientModifier(AttributeModifier m) { add(m, true); }

    private void add(AttributeModifier m, boolean isTransient) {
        if (state.byId.containsKey(m.id())) throw new IllegalArgumentException("Modifier is already applied on this attribute!");
        state = state.with(m, isTransient);
        setDirty();
    }

    /** removeModifier 뒤 addPermanentModifier. */
    public void addOrReplaceModifier(AttributeModifier m) {
        state = state.without(m.id()).with(m, false);
        setDirty();
    }

    /** removeModifier 뒤 addTransientModifier(바닐라 addTransientAttributeModifiers 와 같은 차례). */
    public void addOrReplaceTransientModifier(AttributeModifier m) {
        state = state.without(m.id()).with(m, true);
        setDirty();
    }

    /** 수정자 여러 개를 차례로 addOrReplaceModifier 한 것과 같은 결과를 상태 복사 한 번으로 만든다(플레이어 값 계산이 매번 새 인스턴스에 몇 개씩 단다). */
    public void addAllModifiers(java.util.Collection<AttributeModifier> mods) {
        if (mods.isEmpty()) return;
        Map<UUID, AttributeModifier> byId = new LinkedHashMap<>(state.byId);
        ModifierOrder[] o = state.order.clone();
        Set<UUID> t = state.transientIds;
        for (AttributeModifier m : mods) {
            AttributeModifier old = byId.remove(m.id());
            if (old != null) for (int k = 0; k < 3; k++) o[k] = o[k].remove(m.id());
            byId.put(m.id(), m);
            o[State.op(m)] = o[State.op(m)].put(m);
            t = State.withTransient(t, m.id(), false);
        }
        state = new State(Collections.unmodifiableMap(byId), o, t);
        setDirty();
    }

    /**
     * 저장본에서 읽은 수정자(바닐라 AttributeInstance.load 의 한 줄). 같은 UUID 가 이미 있으면 목록에서는 새것으로 바뀌지만
     * 값 계산에 쓰는 집합에는 옛것이 남는다(HashSet.add) — 바닐라와 같다.
     */
    void loadModifier(AttributeModifier m) { state = state.with(m, false); }

    /** 바닐라 load: 저장본의 값을 그대로 두고 늘 바뀐 것으로 친다. */
    void load(double base, java.util.List<AttributeModifier> mods) {
        this.base = base;
        for (AttributeModifier m : mods) loadModifier(m);
        setDirty();
    }

    /** 저장하지 않는 수정자인가(AttributeMap.save 가 뺀다). */
    public boolean isTransient(UUID id) { return state.transientIds.contains(id); }

    public boolean removeModifier(UUID id) {
        State s = state;
        if (!s.byId.containsKey(id)) return false;
        state = s.without(id);
        setDirty();
        return true;
    }

    public void removeModifiers() {
        for (UUID id : state.byId.keySet()) removeModifier(id);
    }

    /** 값이 바뀐 것으로 친다(바닐라 setDirty): 다시 계산하고, 모음의 보낼 목록·갱신 목록에 든다. */
    void setDirty() {
        dirty = true;
        present = true;
        onDirty.run();
    }

    public double value() {
        if (dirty) {
            cached = compute();
            dirty = false;
        }
        return cached;
    }

    /**
     * 캐시를 건드리지 않고 지금 값을 계산한다(소유 스레드 밖에서 읽는 사본용 — base 는 최근 값일 수 있다).
     * 바닐라 calculateValue: d = base + Σadd(차례로); e = d; e += d × baseMul(차례로); e ×= (1 + totalMul)(차례로).
     */
    public double compute() {
        State s = state;
        double d = base;
        ModifierOrder o = s.order[AttributeModifier.ADD_VALUE];
        for (int i = 0; i < o.size(); i++) d += o.at(i).amount();
        double e = d;
        o = s.order[AttributeModifier.ADD_MULTIPLIED_BASE];
        for (int i = 0; i < o.size(); i++) e += d * o.at(i).amount();
        o = s.order[AttributeModifier.ADD_MULTIPLIED_TOTAL];
        for (int i = 0; i < o.size(); i++) e *= 1.0 + o.at(i).amount();
        return attribute.sanitize(e);
    }

    /** 수정자 전체(넣은 순서) + 연산별 바닐라 순회 순서 + 저장 안 하는 UUID. 불변. */
    private record State(Map<UUID, AttributeModifier> byId, ModifierOrder[] order, Set<UUID> transientIds) {
        static final State EMPTY = new State(Map.of(),
                new ModifierOrder[] {ModifierOrder.EMPTY, ModifierOrder.EMPTY, ModifierOrder.EMPTY}, Set.of());

        /** 범위 밖 연산 값은 ADD_VALUE 로 본다. */
        static int op(AttributeModifier m) {
            int o = m.operation();
            return o == AttributeModifier.ADD_MULTIPLIED_BASE || o == AttributeModifier.ADD_MULTIPLIED_TOTAL ? o : AttributeModifier.ADD_VALUE;
        }

        private static Set<UUID> withTransient(Set<UUID> t, UUID id, boolean isTransient) {
            if (isTransient == t.contains(id)) return t;
            Set<UUID> n = new HashSet<>(t);
            if (isTransient) n.add(id); else n.remove(id);
            return Set.copyOf(n);
        }

        State with(AttributeModifier m, boolean isTransient) {
            Map<UUID, AttributeModifier> next = new LinkedHashMap<>(byId);
            next.put(m.id(), m);
            ModifierOrder[] o = order.clone();
            int k = op(m);
            o[k] = o[k].put(m);
            return new State(Collections.unmodifiableMap(next), o, withTransient(transientIds, m.id(), isTransient));
        }

        State without(UUID id) {
            AttributeModifier old = byId.get(id);
            if (old == null) return this;
            Map<UUID, AttributeModifier> next = new LinkedHashMap<>(byId);
            next.remove(id);
            ModifierOrder[] o = order.clone();
            int k = op(old);
            o[k] = o[k].remove(id);
            return new State(Collections.unmodifiableMap(next), o, withTransient(transientIds, id, false));
        }
    }
}

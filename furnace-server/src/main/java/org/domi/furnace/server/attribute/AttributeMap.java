// 바닐라 AttributeMap: 엔티티가 가진 속성들(종류별 공급자가 정한 것만). 바뀐 것은 모아 두었다가 update_attributes 로 보낸다.
package org.domi.furnace.server.attribute;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtList;
import org.domi.furnace.server.VanillaPort;

@VanillaPort("net.minecraft.world.entity.ai.attributes.AttributeMap")
public final class AttributeMap {
    private final Map<Attribute, AttributeInstance> instances = new LinkedHashMap<>();
    /** 같은 인스턴스를 속성 번호로(틱마다 많이 부르는 value/get 을 해시 없이). 인스턴스는 빼지 않는다. */
    private AttributeInstance[] byId = new AttributeInstance[0];
    private final Set<AttributeInstance> dirty = new LinkedHashSet<>();
    // 바닐라 attributesToUpdate: 동기화와 별개로 LivingEntity.refreshDirtyAttributes 가 비운다(최대 체력 클램프 등)
    private final Set<AttributeInstance> toUpdate = new LinkedHashSet<>();
    /** 기본값·수정자가 바뀔 때마다 오른다(저장용 스냅샷을 다시 뜰지 판단). */
    private int version;

    public AttributeInstance register(Attribute a) {
        boolean[] added = new boolean[1];
        AttributeInstance r = instances.computeIfAbsent(a, k -> {
            added[0] = true;
            AttributeInstance[] self = new AttributeInstance[1];
            self[0] = new AttributeInstance(k, () -> { dirty.add(self[0]); toUpdate.add(self[0]); version++; });
            if (k.id() >= byId.length) byId = java.util.Arrays.copyOf(byId, Math.max(k.id() + 1, byId.length * 2));
            byId[k.id()] = self[0];
            return self[0];
        });
        if (added[0]) {
            r.markPresent();
            version++;   // 새 속성도 저장·스냅샷에 들어가므로 바뀐 것으로 센다(바닐라 registerAttribute 처럼 클라이언트로는 보내지 않는다)
        }
        return r;
    }

    public AttributeMap add(Attribute a, double base) {
        register(a).setBaseValue(base);
        dirty.clear();
        toUpdate.clear();   // 처음 설정은 바뀜으로 치지 않는다(처음 보일 때 전부 보낸다)
        return this;
    }

    /**
     * 공급자(바닐라 AttributeSupplier) 채우기가 끝났다. 지금 있는 것은 값만 읽히는 틀이고, 저장·전송 목록에는 그 뒤에 실제로 쓰인 것
     * ({@link AttributeInstance#materialize})만 든다. {@link #snapshot}(플러그인이 보는 값)은 그대로 전부다.
     */
    public AttributeMap supplierDone() {
        for (AttributeInstance i : instances.values()) i.unmaterialize();
        dirty.clear();
        toUpdate.clear();
        return this;
    }

    public int version() { return version; }

    /** resetBaseValue: 공급자에 없는 속성이면 false, 있으면 만들어진 인스턴스의 기본값을 공급자 값으로 되돌리고 true(수정자는 그대로). */
    public boolean resetBaseValue(Attribute a) {
        AttributeInstance i = get(a);
        if (i == null || i.supplierBase() == null) return false;
        if (i.present()) i.setBaseValue(i.supplierBase());
        return true;
    }

    /** 한 속성의 어느 순간 값(불변 — 수정자 맵은 갈아 끼우는 사본이라 그대로 공유한다). */
    public record View(Attribute attribute, double base, double value, Map<String, AttributeModifier> modifiers) { }

    private Map<Attribute, View> snapshot = Map.of();
    private int snapshotVersion = -1;

    /**
     * 모든 속성의 읽기 전용 스냅샷. 버전이 같으면 이전 것을 그대로 돌려줘 핸들을 자주 만들어도 싸다. 이 맵을 쥔 region 스레드에서만 부른다
     * (돌려준 값은 불변이라 다른 스레드로 넘겨도 된다).
     */
    /** {@link #snapshot()} 인데 캐시(버전 스냅샷·인스턴스 값 캐시)를 건드리지 않는다 — 소유 스레드가 아닌 곳이 맨 처음 한 번 뜰 때(최근 값). */
    public Map<Attribute, View> snapshotDetached() {
        Map<Attribute, View> out = new LinkedHashMap<>();
        for (AttributeInstance i : new ArrayList<>(instances.values())) out.put(i.attribute(), new View(i.attribute(), i.baseValue(), i.compute(), i.modifiers()));
        return java.util.Collections.unmodifiableMap(out);
    }

    public Map<Attribute, View> snapshot() {
        if (snapshotVersion == version) return snapshot;
        Map<Attribute, View> out = new LinkedHashMap<>();
        for (AttributeInstance i : instances.values()) out.put(i.attribute(), new View(i.attribute(), i.baseValue(), i.value(), i.modifiers()));
        snapshot = java.util.Collections.unmodifiableMap(out);
        snapshotVersion = version;
        return snapshot;
    }

    public boolean has(Attribute a) { return get(a) != null; }

    public AttributeInstance get(Attribute a) {
        int id = a.id();
        return id < byId.length ? byId[id] : null;
    }

    public double value(Attribute a) {
        AttributeInstance i = get(a);
        return i == null ? a.defaultValue() : i.value();
    }

    public double baseValue(Attribute a) {
        AttributeInstance i = get(a);
        return i == null ? a.defaultValue() : i.baseValue();
    }

    /** 처음 보일 때 보낼 속성들(바닐라 getSyncableAttributes: 만들어진 것 중 syncable). */
    public List<AttributeInstance> syncable() {
        List<AttributeInstance> out = new ArrayList<>();
        for (AttributeInstance i : instances.values()) if (i.present() && i.attribute().syncable()) out.add(i);
        return out;
    }

    public List<AttributeInstance> all() { return new ArrayList<>(instances.values()); }

    /** 바닐라 attributesToSync 의 지금 내용(꺼내지 않는다). */
    public List<Attribute> pendingSync() { return dirty.stream().map(AttributeInstance::attribute).filter(Attribute::syncable).toList(); }

    /** 바닐라 attributesToUpdate 의 지금 내용(꺼내지 않는다). */
    public List<Attribute> pendingUpdate() { return toUpdate.stream().map(AttributeInstance::attribute).toList(); }

    /** 보낼 목록을 이것들로 바꾼다(가지지 않은 속성은 IllegalArgumentException). */
    public void pendingSync(java.util.Collection<Attribute> attributes) { replace(dirty, attributes); }

    /** 갱신 목록을 이것들로 바꾼다. */
    public void pendingUpdate(java.util.Collection<Attribute> attributes) { replace(toUpdate, attributes); }

    private void replace(Set<AttributeInstance> set, java.util.Collection<Attribute> attributes) {
        var next = attributes.stream().map(this::owned).toList();
        set.clear();
        set.addAll(next);
    }

    /** 바닐라 AttributeInstance.setDirty: 값이 그대로여도 바뀐 것으로 친다. */
    public void markDirty(Attribute a) { owned(a).setDirty(); }

    private AttributeInstance owned(Attribute a) {
        AttributeInstance i = get(a);
        if (i == null) throw new IllegalArgumentException("Can't find attribute " + a.name());
        return i;
    }

    /** 바뀐 속성들을 꺼내고 비운다(getAttributesToSync — 동기화 대상 전부 sendable 로 본다). */
    public List<AttributeInstance> takeDirty() {
        if (dirty.isEmpty()) return List.of();   // 틱마다 엔티티마다 불린다 — 바뀐 것이 없으면 목록·반복자를 만들지 않는다
        List<AttributeInstance> out = new ArrayList<>();
        for (AttributeInstance i : dirty) if (i.attribute().syncable()) out.add(i);
        dirty.clear();
        return out;
    }

    /** 갱신 대기 속성을 꺼내고 비운다(바닐라 getAttributesToUpdate + clear). */
    public List<Attribute> takeToUpdate() {
        if (toUpdate.isEmpty()) return List.of();
        List<Attribute> out = new ArrayList<>();
        for (AttributeInstance i : toUpdate) out.add(i.attribute());
        toUpdate.clear();
        return out;
    }

    public NbtList save() { return save((a, id) -> false); }

    /** 바닐라처럼 만들어진 속성만, 그중 skip 이 참인 수정자는 빼고 저장한다(바닐라 AttributeInstance.save 는 permanent 수정자만 — 장비 같은 transient 는 뺀다). */
    public NbtList save(java.util.function.BiPredicate<Attribute, String> skip) {
        NbtList list = new NbtList((byte) 10);
        for (AttributeInstance i : instances.values()) {
            if (!i.present()) continue;
            NbtCompound t = new NbtCompound();
            t.putString("id", i.attribute().name());
            t.put("base", i.baseValue());
            NbtList mods = new NbtList((byte) 10);
            for (AttributeModifier m : i.modifiers().values()) {
                if (i.isTransient(m.id()) || skip.test(i.attribute(), m.id())) continue;
                NbtCompound mt = new NbtCompound();
                mt.putString("id", m.id());
                mt.put("amount", m.amount());
                mt.putString("operation", m.operationName());
                mods.add(mt);
            }
            if (mods.size() > 0) t.putList("modifiers", mods);
            list.add(t);
        }
        return list;
    }

    public void load(NbtList list) {
        if (list == null) return;
        for (int k = 0; k < list.size(); k++) {
            if (!(list.get(k) instanceof NbtCompound t) || !(t.tags().get("id") instanceof String id)) continue;
            Attribute a = Attribute.byName(id);
            AttributeInstance i = a == null ? null : instances.get(a);
            if (i == null) continue;
            i.materialize();   // 바닐라 load 는 getInstance 를 거친다 — 파일에 있던 속성은 값이 같아도 다시 저장한다
            i.setBaseValue(t.tags().get("base") instanceof Number n ? n.doubleValue() : 0.0);   // Packed 코덱: base 가 없으면 0
            i.removeModifiers();   // 바닐라 load 는 비우지 않는다(만들 때 단 기본 수정자는 남는다) — 달라질 수 있는 가정: 저장 목록이 그 상태를 이미 담는다
            if (t.tags().get("modifiers") instanceof NbtList mods) {
                for (int j = 0; j < mods.size(); j++) {
                    if (mods.get(j) instanceof NbtCompound mt && mt.tags().get("id") instanceof String mid && mt.tags().get("amount") instanceof Number amt) {
                        String op = mt.tags().get("operation") instanceof String o ? o : "add_value";
                        i.addOrReplaceModifier(new AttributeModifier(mid.indexOf(':') < 0 ? "minecraft:" + mid : mid, amt.doubleValue(), AttributeModifier.operationOf(op)));
                    }
                }
            }
        }
        // 바닐라는 읽은 속성을 바뀐 것으로 남긴다(페어링 뒤 첫 갱신에 한 번 더 나간다)
    }
}

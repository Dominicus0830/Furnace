package net.minecraft.world.entity.ai.attributes;

import com.google.common.collect.Multimap;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import org.domi.furnace.compat.nms.NmsAttributes;
import org.domi.furnace.compat.nms.NmsEntityFields;

/**
 * 속성 모음(Mojang 이름 shim, 효과·프로필·속성 묶음). {@code LivingEntity#getAttributes()} 가 주는 것은 상태를 들지 않고 서버의 그 엔티티 속성을
 * 본다(/attribute 명령·장비·효과 수정자와 같은 상태). 각 속성은 {@link AttributeInstance} 의 주인 스레드 규칙을 그대로 따른다(주인 스레드면 곧바로,
 * 다른 스레드의 쓰기는 주인에게 넘김). 플러그인이 {@code new AttributeMap(AttributeSupplier)} 로 만든 것은 엔티티와 이어지지 않고 바닐라처럼 제 값을 든다.
 */
class AttributeMap {

    /** 이어진 엔티티. 플러그인이 만든 모음이면 null. */
    private final LivingEntity furnaceSelf;

    // 바닐라 이름의 필드. 앞의 셋은 플러그인이 만든 모음만 쓴다.
    private final Map<Attribute, AttributeInstance> attributes = new HashMap<>();
    private final Set<AttributeInstance> dirtyAttributes;
    /** 기본 속성(플러그인이 리플렉션으로 읽는다). */
    private final AttributeSupplier supplier;

    public AttributeMap(AttributeSupplier defaultAttributes) {
        this.furnaceSelf = null;
        this.supplier = defaultAttributes;
        this.dirtyAttributes = new HashSet<>();
    }

    private AttributeMap(LivingEntity self) {
        this.furnaceSelf = self;
        this.supplier = AttributeSupplier.furnaceOf(handle(self).type());
        this.dirtyAttributes = new Pending("LivingEntity#attributesToSync");
    }

    /** 호환 모듈 전용: 그 엔티티의 속성 모음. */
    public static AttributeMap furnaceOf(LivingEntity self) { return new AttributeMap(self); }

    private static org.domi.furnace.api.entity.LivingEntity handle(LivingEntity self) { return (org.domi.furnace.api.entity.LivingEntity) self.getBukkitEntity().furnaceHandle(); }

    /** 서버가 든 대기 목록(보낼 속성)의 보기: 읽을 때마다 지금 내용이고, 비우고 더하고 빼는 것이 서버에 닿는다. */
    private final class Pending extends java.util.AbstractSet<AttributeInstance> {
        private final String key;

        Pending(String key) { this.key = key; }

        private List<String> names() {
            String joined = (String) NmsEntityFields.named(furnaceSelf, key);
            return joined.isEmpty() ? List.of() : List.of(joined.split(","));
        }

        private static String name(AttributeInstance i) { return NmsAttributes.name(i.getAttribute()); }

        private void write(List<String> names) { NmsEntityFields.setNamed(furnaceSelf, key, String.join(",", names)); }

        @Override public int size() { return names().size(); }

        @Override public boolean contains(Object o) { return o instanceof AttributeInstance i && names().contains(name(i)); }

        @Override public void clear() { write(List.of()); }

        @Override
        public boolean add(AttributeInstance i) {
            List<String> now = new ArrayList<>(names());
            if (now.contains(name(i))) return false;
            now.add(name(i));
            write(now);
            return true;
        }

        @Override
        public boolean remove(Object o) {
            List<String> now = new ArrayList<>(names());
            if (!(o instanceof AttributeInstance i) || !now.remove(name(i))) return false;
            write(now);
            return true;
        }

        @Override
        public java.util.Iterator<AttributeInstance> iterator() {
            var all = names().iterator();
            return new java.util.Iterator<>() {
                private AttributeInstance last;

                @Override public boolean hasNext() { return all.hasNext(); }

                @Override public AttributeInstance next() { return last = getInstance(NmsAttributes.attribute(all.next())); }

                @Override
                public void remove() {
                    if (last == null) throw new IllegalStateException();
                    Pending.this.remove(last);
                    last = null;
                }
            };
        }
    }

    private void onAttributeModified(AttributeInstance instance) {
        if (instance.getAttribute().isClientSyncable()) dirtyAttributes.add(instance);
    }

    public Set<AttributeInstance> getDirtyAttributes() { return dirtyAttributes; }

    /** 바닐라: 그 엔티티가 가진 속성이면 그 속성, 아니면 null. 엔티티와 이어지지 않은 모음은 처음 물을 때 기본 속성에서 만든다. */
    public AttributeInstance getInstance(Attribute attribute) {
        if (furnaceSelf != null) return furnaceSelf.getAttribute(attribute);
        return attributes.computeIfAbsent(attribute, h -> supplier.createInstance(this::onAttributeModified, h));
    }

    /** 이미 있는 속성만(이어지지 않은 모음은 새로 만들지 않는다 — 값 읽기가 저장 내용을 늘리지 않게). */
    private AttributeInstance had(Attribute attribute) { return furnaceSelf != null ? getInstance(attribute) : attributes.get(attribute); }

    public boolean hasAttribute(Attribute attribute) { return had(attribute) != null || furnaceSelf == null && supplier.hasAttribute(attribute); }

    public boolean hasModifier(Attribute attribute, UUID id) {
        AttributeInstance i = had(attribute);
        return i != null ? i.getModifier(id) != null : furnaceSelf == null && supplier.hasModifier(attribute, id);
    }

    private static IllegalArgumentException missing(Attribute attribute) { return new IllegalArgumentException("Can't find attribute " + NmsAttributes.name(attribute)); }

    public double getValue(Attribute attribute) {
        AttributeInstance i = had(attribute);
        if (i != null) return i.getValue();
        if (furnaceSelf != null) throw missing(attribute);
        return supplier.getValue(attribute);
    }

    public double getBaseValue(Attribute attribute) {
        AttributeInstance i = had(attribute);
        if (i != null) return i.getBaseValue();
        if (furnaceSelf != null) throw missing(attribute);
        return supplier.getBaseValue(attribute);
    }

    /** 없는 속성·없는 수정자는 IllegalArgumentException(바닐라 문구). */
    public double getModifierValue(Attribute attribute, UUID id) {
        AttributeInstance i = had(attribute);
        if (i == null && furnaceSelf != null) throw missing(attribute);
        if (i == null) return supplier.getModifierValue(attribute, id);
        AttributeModifier m = i.getModifier(id);
        if (m == null) throw new IllegalArgumentException("Can't find modifier " + id + " on attribute " + NmsAttributes.name(attribute));
        return m.getAmount();
    }

    public AttributeInstance getInstance(Holder<Attribute> attribute) { return getInstance(attribute.value()); }

    public boolean hasAttribute(Holder<Attribute> attribute) { return hasAttribute(attribute.value()); }

    public boolean hasModifier(Holder<Attribute> attribute, UUID id) { return hasModifier(attribute.value(), id); }

    public double getModifierValue(Holder<Attribute> attribute, UUID id) { return getModifierValue(attribute.value(), id); }

    /** 바닐라: 같은 UUID 가 있으면 바꿔 달고(저장되지 않는다), 엔티티가 그 속성을 안 가지면 건너뛴다. */
    public void addTransientAttributeModifiers(Multimap<Attribute, AttributeModifier> modifiers) {
        modifiers.forEach((attribute, modifier) -> {
            AttributeInstance i = getInstance(attribute);
            if (i != null) {
                i.removeModifier(modifier);
                i.addTransientModifier(modifier);
            }
        });
    }

    public void removeAttributeModifiers(Multimap<Attribute, AttributeModifier> modifiers) {
        modifiers.asMap().forEach((attribute, list) -> {
            AttributeInstance i = getInstance(attribute);
            if (i != null) list.forEach(i::removeModifier);
        });
    }

    /** 가진 속성 전부(엔티티와 이어졌으면 서버 순서). */
    private List<AttributeInstance> all() {
        if (furnaceSelf == null) return new ArrayList<>(attributes.values());
        List<AttributeInstance> out = new ArrayList<>();
        for (var key : org.domi.furnace.compat.paper.EntityStates.attributeKeys(handle(furnaceSelf))) {
            AttributeInstance i = getInstance(NmsAttributes.attribute(key.key()));
            if (i != null) out.add(i);
        }
        return out;
    }

    /** 바닐라: 그 모음의 속성마다, 이쪽도 가졌으면 값과 수정자를 통째로 옮겨 온다. */
    public void assignValues(AttributeMap other) {
        for (AttributeInstance from : other.all()) {
            AttributeInstance to = getInstance(from.getAttribute());
            if (to != null) to.replaceFrom(from);
        }
    }

    /** 바닐라 저장 모양(속성마다 하나). 서버 엔티티는 가진 속성을 처음부터 모두 들어, 바닐라가 아직 안 만든 속성도 적힌다. */
    public net.minecraft.nbt.ListTag save() {
        var out = new net.minecraft.nbt.ListTag();
        for (AttributeInstance i : all()) out.add(i.save());
        return out;
    }

    /** 바닐라 읽기: 모르는 이름은 건너뛰고, 엔티티가 안 가진 속성도 건너뛴다. */
    public void load(net.minecraft.nbt.ListTag list) {
        for (int k = 0; k < list.size(); k++) {
            var tag = list.getCompound(k);
            String name = tag.getString("Name");
            ResourceLocation id = ResourceLocation.tryParse(name);
            Attribute attribute = id == null ? null : net.minecraft.core.registries.BuiltInRegistries.ATTRIBUTE.get(id);
            if (attribute == null) {
                LOG.log(System.Logger.Level.WARNING, "Ignoring unknown attribute '" + name + "'");
                continue;
            }
            AttributeInstance i = getInstance(attribute);
            if (i != null) i.load(tag);
        }
    }

    private static final System.Logger LOG = System.getLogger("AttributeMap");

    /** Paper: 이 엔티티에 속성을 새로 단다(이미 있으면 처음 값으로 되돌린다 — Paper 도 새 것으로 갈아 끼운다). */
    public void registerAttribute(Attribute attribute) {
        if (furnaceSelf == null) {
            attributes.put(attribute, new AttributeInstance(attribute, i -> { }));
            return;
        }
        var entity = handle(furnaceSelf);
        AttributeInstance had = getInstance(attribute);
        if (had != null) {
            had.replaceFrom(new AttributeInstance(attribute, i -> { }));
            return;
        }
        var a = NmsAttributes.furnace(attribute);
        if (entity instanceof org.domi.furnace.api.entity.Player) entity.registerAttribute(a);
        else org.domi.furnace.compat.paper.EntityStates.write(entity, org.domi.furnace.api.entity.LivingEntityState.class, s -> s.registerAttribute(a), "AttributeMap#registerAttribute");
    }

    /** 클라이언트에 동기하는 속성(공격력·공격 넉백 같은 것은 빠진다). */
    public Collection<AttributeInstance> getSyncableAttributes() {
        List<AttributeInstance> out = all();
        out.removeIf(i -> !i.getAttribute().isClientSyncable());
        return out;
    }
}

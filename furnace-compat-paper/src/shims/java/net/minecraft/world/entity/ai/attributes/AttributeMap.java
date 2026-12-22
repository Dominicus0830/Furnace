package net.minecraft.world.entity.ai.attributes;

import com.google.common.collect.Multimap;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import org.domi.furnace.compat.nms.NmsAttributes;

/**
 * 한 엔티티의 속성 모음(Mojang 이름 shim, 효과·프로필·속성 묶음) — {@code LivingEntity#getAttributes()} 가 준다. 따로 상태를 들지 않고 서버의 그 엔티티 속성을
 * 본다(/attribute 명령·장비·효과 수정자와 같은 상태). 각 속성은 {@link AttributeInstance} 의 주인 스레드 규칙을 그대로 따른다(주인 스레드면 곧바로,
 * 다른 스레드의 쓰기는 주인에게 넘김). 엔티티에 붙지 않은 모음({@code new AttributeMap(AttributeSupplier)})·
 * 값 복사({@code assignAllValues})·동기 대기 목록({@code getAttributesToSync}·{@code getAttributesToUpdate})은 두지 않았다(부르면 없는 멤버).
 */
class AttributeMap {

    private final org.domi.furnace.api.entity.LivingEntity entity;

    /** 바닐라 이름의 필드(플러그인이 리플렉션으로 읽는다): 엔티티 종류의 기본 속성. */
    private final AttributeSupplier supplier;

    private AttributeMap(org.domi.furnace.api.entity.LivingEntity entity) {
        this.entity = entity;
        this.supplier = AttributeSupplier.furnaceOf(NmsAttributes.defaults(entity.type()));
    }

    /** 호환 모듈 전용: 그 엔티티의 속성 모음. */
    public static AttributeMap furnaceOf(org.domi.furnace.api.entity.LivingEntity entity) { return new AttributeMap(entity); }

    /** 바닐라: 그 엔티티가 가진 속성이면 그 속성, 아니면 null. */
    public AttributeInstance getInstance(Holder<Attribute> attribute) { return AttributeInstance.furnaceOf(entity, attribute); }

    public boolean hasAttribute(Holder<Attribute> attribute) { return getInstance(attribute) != null; }

    public boolean hasModifier(Holder<Attribute> attribute, ResourceLocation id) {
        AttributeInstance i = getInstance(attribute);
        return i != null && i.getModifier(id) != null;
    }

    private AttributeInstance need(Holder<Attribute> attribute) {
        AttributeInstance i = getInstance(attribute);
        if (i == null) throw new IllegalArgumentException("Can't find attribute " + attribute.getRegisteredName());
        return i;
    }

    public double getValue(Holder<Attribute> attribute) { return need(attribute).getValue(); }

    public double getBaseValue(Holder<Attribute> attribute) { return need(attribute).getBaseValue(); }

    /** 없는 속성·없는 수정자는 IllegalArgumentException(바닐라 문구). */
    public double getModifierValue(Holder<Attribute> attribute, ResourceLocation id) {
        AttributeModifier m = need(attribute).getModifier(id);
        if (m == null) throw new IllegalArgumentException("Can't find modifier " + id + " on attribute " + attribute.getRegisteredName());
        return m.amount();
    }

    /** 바닐라: 같은 id 가 있으면 바꿔 달고(저장되지 않는다), 엔티티가 그 속성을 안 가지면 건너뛴다. */
    public void addTransientAttributeModifiers(Multimap<Holder<Attribute>, AttributeModifier> modifiers) {
        modifiers.forEach((attribute, modifier) -> {
            AttributeInstance i = getInstance(attribute);
            if (i != null) {
                i.removeModifier(modifier.id());
                i.addTransientModifier(modifier);
            }
        });
    }

    public void removeAttributeModifiers(Multimap<Holder<Attribute>, AttributeModifier> modifiers) {
        modifiers.asMap().forEach((attribute, list) -> {
            AttributeInstance i = getInstance(attribute);
            if (i != null) list.forEach(m -> i.removeModifier(m.id()));
        });
    }

    /** 이 엔티티가 가진 속성 전부(서버 순서). */
    private List<AttributeInstance> all() {
        List<AttributeInstance> out = new ArrayList<>();
        for (var key : org.domi.furnace.compat.paper.EntityStates.attributeKeys(entity)) {
            AttributeInstance i = getInstance(NmsAttributes.holder(key.key()));
            if (i != null) out.add(i);
        }
        return out;
    }

    /** 바닐라: 그 모음의 속성마다, 이쪽도 가졌으면 값과 수정자를 통째로 옮겨 온다. */
    public void assignAllValues(AttributeMap other) {
        for (AttributeInstance from : other.all()) {
            AttributeInstance to = getInstance(from.getAttribute());
            if (to != null) to.replaceFrom(from);
        }
    }

    /** 바닐라: 기본값만 옮겨 온다. */
    public void assignBaseValues(AttributeMap other) {
        for (AttributeInstance from : other.all()) {
            AttributeInstance to = getInstance(from.getAttribute());
            if (to != null) to.setBaseValue(from.getBaseValue());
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
            ResourceLocation id = ResourceLocation.tryParse(tag.getString("id"));
            if (id == null) {
                LOG.log(System.Logger.Level.WARNING, "Ignoring malformed attribute '" + tag.getString("id") + "'");
                continue;
            }
            var holder = net.minecraft.core.registries.BuiltInRegistries.ATTRIBUTE.getHolder(id);
            if (holder.isEmpty()) {
                LOG.log(System.Logger.Level.WARNING, "Ignoring unknown attribute '" + id + "'");
                continue;
            }
            AttributeInstance i = getInstance(holder.get());
            if (i != null) i.load(tag);
        }
    }

    private static final System.Logger LOG = System.getLogger("AttributeMap");

    /** Paper: 이 엔티티에 속성을 새로 단다(이미 있으면 처음 값으로 되돌린다 — Paper 도 새 것으로 갈아 끼운다). */
    public void registerAttribute(Holder<Attribute> attribute) {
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
        List<AttributeInstance> out = new ArrayList<>();
        for (var key : org.domi.furnace.compat.paper.EntityStates.attributeKeys(entity)) {
            Holder<Attribute> h = NmsAttributes.holder(key.key());
            if (h.value().isClientSyncable()) {
                AttributeInstance i = getInstance(h);
                if (i != null) out.add(i);
            }
        }
        return out;
    }
}

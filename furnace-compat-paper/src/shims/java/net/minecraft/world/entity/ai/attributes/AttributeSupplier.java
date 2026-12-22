package net.minecraft.world.entity.ai.attributes;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import org.domi.furnace.compat.nms.NmsAttributes;

/**
 * 엔티티 종류의 기본 속성(Mojang 이름 shim) — 플러그인은 {@code AttributeMap} 의 {@code supplier} 필드를 리플렉션으로 꺼내 읽고, {@code Builder} 로 제
 * 묶음을 만든다. 바닐라와 같은 모양(속성 → 엔티티에 붙지 않은 속성 값)이고, 엔티티 종류의 것은 서버의 종류별 기본값으로 만든다.
 */
class AttributeSupplier {

    /** 종류별 기본 속성(값이 바뀌지 않아 하나를 나눠 쓴다). */
    private static final Map<String, AttributeSupplier> FURNACE_BY_TYPE = new ConcurrentHashMap<>();

    private final Map<Holder<Attribute>, AttributeInstance> instances;

    AttributeSupplier(Map<Holder<Attribute>, AttributeInstance> instances) { this.instances = instances; }

    /** 호환 모듈 전용: 그 엔티티 종류의 기본 속성(기본 속성이 없는 종류는 빈 묶음). */
    public static AttributeSupplier furnaceOf(String entityType) {
        AttributeSupplier had = FURNACE_BY_TYPE.get(entityType);
        if (had != null) return had;
        Map<String, Double> defaults = NmsAttributes.defaults(entityType);
        if (defaults == null) return new AttributeSupplier(Map.of());
        Map<Holder<Attribute>, AttributeInstance> made = new HashMap<>();
        defaults.forEach((id, base) -> {
            Holder<Attribute> h = NmsAttributes.holder(id);
            boolean[] frozen = new boolean[1];
            AttributeInstance i = new AttributeInstance(h, x -> {   // 바닐라 Builder.create: 다 만든 뒤에는 못 바꾼다
                if (frozen[0]) throw new UnsupportedOperationException("Tried to change value for default attribute instance: " + h.getRegisteredName());
            });
            i.setBaseValue(base);
            frozen[0] = true;
            made.put(h, i);
        });
        AttributeSupplier s = new AttributeSupplier(Map.copyOf(made));
        FURNACE_BY_TYPE.put(entityType, s);
        return s;
    }

    /** 바닐라: 없는 속성은 IllegalArgumentException. */
    private AttributeInstance getAttributeInstance(Holder<Attribute> attribute) {
        AttributeInstance i = instances.get(attribute);
        if (i == null) throw new IllegalArgumentException("Can't find attribute " + attribute.getRegisteredName());
        return i;
    }

    public double getValue(Holder<Attribute> attribute) { return getAttributeInstance(attribute).getValue(); }

    public double getBaseValue(Holder<Attribute> attribute) { return getAttributeInstance(attribute).getBaseValue(); }

    public double getModifierValue(Holder<Attribute> attribute, ResourceLocation id) {
        AttributeModifier m = getAttributeInstance(attribute).getModifier(id);
        if (m == null) throw new IllegalArgumentException("Can't find modifier " + id + " on attribute " + attribute.getRegisteredName());
        return m.amount();
    }

    /** 바닐라: 이 묶음의 값으로 시작하는 새 속성(값이 바뀌면 updateCallback). 묶음에 없는 속성이면 null. */
    public AttributeInstance createInstance(Consumer<AttributeInstance> updateCallback, Holder<Attribute> attribute) {
        AttributeInstance base = instances.get(attribute);
        if (base == null) return null;
        AttributeInstance i = new AttributeInstance(attribute, updateCallback);
        i.replaceFrom(base);
        return i;
    }

    public boolean hasAttribute(Holder<Attribute> attribute) { return instances.containsKey(attribute); }

    public boolean hasModifier(Holder<Attribute> attribute, ResourceLocation id) {
        AttributeInstance i = instances.get(attribute);
        return i != null && i.getModifier(id) != null;
    }
}

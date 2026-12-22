package net.minecraft.world.entity.ai.attributes;

import java.util.Map;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;

/**
 * 엔티티 종류의 기본 속성(Mojang 이름 shim) — 플러그인은 {@code AttributeMap} 의 {@code supplier} 필드를 리플렉션으로 꺼내 읽는다. 값은 서버의 종류별 기본 속성 표이고 수정자는 없다.
 */
class AttributeSupplier {

    /** 속성 이름("minecraft:generic.max_health") → 기본값. */
    private final Map<String, Double> furnaceDefaults;

    private AttributeSupplier(Map<String, Double> furnaceDefaults) { this.furnaceDefaults = furnaceDefaults; }

    /** 호환 모듈 전용: 그 종류의 기본 속성(기본 속성이 없는 종류는 빈 표). */
    public static AttributeSupplier furnaceOf(Map<String, Double> defaults) { return new AttributeSupplier(defaults == null ? Map.of() : defaults); }

    /** 바닐라: 없는 속성은 IllegalArgumentException. */
    public double getBaseValue(Holder<Attribute> attribute) {
        Double v = furnaceDefaults.get(attribute.getRegisteredName());
        if (v == null) throw new IllegalArgumentException("Can't find attribute " + attribute.getRegisteredName());
        return v;
    }

    public double getValue(Holder<Attribute> attribute) { return attribute.value().sanitizeValue(getBaseValue(attribute)); }

    public double getModifierValue(Holder<Attribute> attribute, ResourceLocation id) {
        getBaseValue(attribute);
        throw new IllegalArgumentException("Can't find modifier " + id + " on attribute " + attribute.getRegisteredName());
    }

    public boolean hasAttribute(Holder<Attribute> attribute) { return furnaceDefaults.containsKey(attribute.getRegisteredName()); }

    public boolean hasModifier(Holder<Attribute> attribute, ResourceLocation id) { return false; }
}

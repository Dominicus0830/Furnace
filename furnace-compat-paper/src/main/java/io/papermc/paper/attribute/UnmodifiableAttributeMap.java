package io.papermc.paper.attribute;

import java.util.Map;
import org.bukkit.attribute.Attributable;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;

/** Paper: 엔티티 종류의 기본 속성(바닐라 AttributeSupplier) 보기. 없는 속성은 null, 등록은 UnsupportedOperationException. */
public class UnmodifiableAttributeMap implements Attributable {

    /** 속성 이름("minecraft:generic.max_health") → 기본값. Paper 생성자는 NMS AttributeSupplier 를 받는다. */
    private final Map<String, Double> handle;

    public UnmodifiableAttributeMap(Map<String, Double> handle) {
        this.handle = handle;
    }

    /** Paper 생성자: NMS 종류별 기본 속성 묶음에서 기본값을 읽는다. */
    public UnmodifiableAttributeMap(net.minecraft.world.entity.ai.attributes.AttributeSupplier handle) {
        this(defaults(handle));
    }

    private static Map<String, Double> defaults(net.minecraft.world.entity.ai.attributes.AttributeSupplier supplier) {
        Map<String, Double> values = new java.util.HashMap<>();
        for (Attribute a : Attribute.values()) {
            String id = a.getKey().toString();
            var nms = org.domi.furnace.compat.nms.NmsAttributes.attribute(id);
            if (nms != null && supplier.hasAttribute(nms)) values.put(id, supplier.getBaseValue(nms));
        }
        return values;
    }

    @Override
    public AttributeInstance getAttribute(Attribute attribute) {
        Double base = this.handle.get(attribute.getKey().toString());
        return base == null ? null : new UnmodifiableAttributeInstance(base, attribute);
    }

    @Override
    public void registerAttribute(Attribute attribute) {
        throw new UnsupportedOperationException("Cannot register new attributes here");
    }
}

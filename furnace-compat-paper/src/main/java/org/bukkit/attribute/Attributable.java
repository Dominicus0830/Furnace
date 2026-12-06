package org.bukkit.attribute;

/** Paper 1.21.1 Attributable: 속성을 가진 것(살아 있는 엔티티). */
public interface Attributable {

    /** 그 속성의 인스턴스, 이 엔티티가 그 속성을 안 가지면 null. */
    AttributeInstance getAttribute(Attribute attribute);

    /** 없던 속성을 붙인다. */
    void registerAttribute(Attribute attribute);
}

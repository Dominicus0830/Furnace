package org.bukkit;

/**
 * Paper 1.21.1 Nameable: 이름을 붙일 수 있는 것(엔티티, 이름 붙인 용기·신호기·현수막·마법 부여대 상태). Adventure 글이나 레거시 § 문자열로 읽고 쓴다.
 */
public interface Nameable {

    /** Paper: 붙인 이름 글, 없으면 null. */
    net.kyori.adventure.text.Component customName();

    /** Paper: 이름을 붙인다(서식 그대로). null 이면 뗀다. */
    void customName(net.kyori.adventure.text.Component customName);

    /** 붙인 이름(§ 서식 코드 포함), 없으면 null. */
    String getCustomName();

    /** 이름을 붙인다. null·빈 문자열이면 뗀다. */
    void setCustomName(String name);
}

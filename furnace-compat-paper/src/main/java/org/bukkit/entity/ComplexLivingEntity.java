// 생성됨: tools/compat/gen-bukkit-entity-classes.py — 손으로 고치려면 이 줄을 지운다.
package org.bukkit.entity;

/** Paper ComplexLivingEntity: 여러 몸통으로 된 생물. */
public interface ComplexLivingEntity extends LivingEntity {

    /** 몸통 부분들. */
    java.util.Set<ComplexEntityPart> getParts();
}

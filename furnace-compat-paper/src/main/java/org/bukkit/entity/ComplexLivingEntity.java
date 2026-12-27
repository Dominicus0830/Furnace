package org.bukkit.entity;

/** Paper ComplexLivingEntity: 여러 몸통으로 된 생물. */
public interface ComplexLivingEntity extends LivingEntity {

    /** 몸통 부분들. */
    java.util.Set<ComplexEntityPart> getParts();
}

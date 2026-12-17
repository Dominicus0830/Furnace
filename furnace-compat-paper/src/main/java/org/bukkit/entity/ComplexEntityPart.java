package org.bukkit.entity;

/** Paper 1.21.1 ComplexEntityPart: 여러 몸통으로 된 엔티티의 한 부분. */
public interface ComplexEntityPart extends Entity {

    ComplexLivingEntity getParent();
}

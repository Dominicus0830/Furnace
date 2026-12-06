package org.bukkit.entity;

/** Paper 1.21.1 Sittable — 앉기(길든 동물·여우·판다·낙타). */
public interface Sittable {

    boolean isSitting();

    void setSitting(boolean sitting);
}

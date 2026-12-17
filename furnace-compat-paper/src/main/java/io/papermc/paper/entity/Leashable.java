package io.papermc.paper.entity;

/** Paper 1.21.1 Leashable: 목줄에 맬 수 있는 엔티티(몹·보트). */
public interface Leashable extends org.bukkit.entity.Entity {

    /** 목줄에 매여 있는가. */
    boolean isLeashed();

    /** 목줄을 쥔 엔티티. @throws IllegalStateException 매여 있지 않을 때 */
    org.bukkit.entity.Entity getLeashHolder() throws IllegalStateException;

    /** holder 에 맨다(null 이면 푼다). 이미 매여 있으면 먼저 푼다. 쥘 수 없으면 false. */
    boolean setLeashHolder(org.bukkit.entity.Entity holder);
}

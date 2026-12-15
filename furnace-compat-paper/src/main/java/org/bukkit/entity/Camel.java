package org.bukkit.entity;

public interface Camel extends AbstractHorse, Sittable {

    boolean isDashing();

    void setDashing(boolean dashing);
}

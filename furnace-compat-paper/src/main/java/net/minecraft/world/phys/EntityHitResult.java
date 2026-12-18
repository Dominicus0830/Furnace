package net.minecraft.world.phys;

import net.minecraft.world.entity.Entity;

/** 엔티티에 맞은 자리 shim(Mojang 이름). 바닐라 1.21.1 과 같은 필드·생성자 — 투사체 맞음 이벤트가 쓴다. */
public class EntityHitResult extends HitResult {

    private final Entity entity;

    public EntityHitResult(Entity entity) {
        this(entity, new Vec3(entity.getX(), entity.getY(), entity.getZ()));
    }

    public EntityHitResult(Entity entity, Vec3 location) {
        super(location);
        this.entity = entity;
    }

    public Entity getEntity() { return entity; }

    @Override
    public Type getType() { return Type.ENTITY; }
}

// 바닐라 EntityDimensions: 몸 크기. 고정(fixed)이면 배율을 곱해도 그대로다.
package org.domi.furnace.server.entity;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.EntityDimensions")
public record EntityDimensions(float width, float height, boolean fixed) {

    public EntityDimensions scale(float f) { return scale(f, f); }

    public EntityDimensions scale(float w, float h) { return !fixed && (w != 1.0F || h != 1.0F) ? scalable(width * w, height * h) : this; }

    public static EntityDimensions scalable(float w, float h) { return new EntityDimensions(w, h, false); }

    public static EntityDimensions fixed(float w, float h) { return new EntityDimensions(w, h, true); }

    /** EntityType.getDimensions. */
    public static EntityDimensions of(EntityType type) {
        var info = EntityTypeProps.of(type.name());
        return new EntityDimensions(type.width(), type.height(), info != null && info.fixed());
    }
}

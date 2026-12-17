package org.domi.furnace.compat.nms;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.sensing.Sensing;

/**
 * 바닐라 {@code Mob.sensing}(2026-12-17): 생성자는 껍데기의 Paper 몸통이고, 틱마다 비우는 시야 캐시는 서버 몹이 들고 있어
 * {@link #tick} 은 할 일이 없고 {@link #hasLineOfSight} 는 서버 몹에 묻는다(같은 틱 안에서는 캐시된 답 — Paper 와 같다).
 */
public final class NmsLinkedSensing extends Sensing {

    private final Mob mob;

    public NmsLinkedSensing(Mob mob) {
        super(mob);
        this.mob = mob;
    }

    @Override
    public void tick() {}

    @Override
    public boolean hasLineOfSight(Entity entity) {
        return mob.furnaceSightEdit("Sensing#hasLineOfSight", entity.getUUID());
    }
}

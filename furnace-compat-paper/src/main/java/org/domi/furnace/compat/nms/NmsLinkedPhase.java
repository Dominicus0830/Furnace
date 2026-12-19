package org.domi.furnace.compat.nms;

import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.enderdragon.phases.AbstractDragonPhaseInstance;
import net.minecraft.world.entity.boss.enderdragon.phases.EnderDragonPhase;

/** 바닐라 단계 객체 하나(손 {@code EnderDragonPhaseManager} 가 단계마다 하나 만든다): 단계 종류와 앉은 상태를 서버 드래곤의 같은 단계에 묻는다. */
public final class NmsLinkedPhase extends AbstractDragonPhaseInstance {

    private final EnderDragon owner;
    private final int id;

    public NmsLinkedPhase(EnderDragon dragon, int id) {
        super(dragon);
        this.owner = dragon;
        this.id = id;
    }

    @Override
    public boolean isSitting() {
        return (Boolean) owner.furnaceDragonPhaseEdit("DragonPhaseInstance#isSitting", "sitting", id);
    }

    @Override
    @SuppressWarnings("rawtypes")
    public EnderDragonPhase getPhase() {
        return EnderDragonPhase.getById(id);
    }
}

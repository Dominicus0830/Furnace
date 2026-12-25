package org.domi.furnace.compat.nms;

import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.enderdragon.phases.EnderDragonPhase;
import net.minecraft.world.entity.boss.enderdragon.phases.DragonSittingFlamingPhase;
import net.minecraft.world.phys.Vec3;

/** 바닐라 {@code DragonSittingFlamingPhase} 객체의 서버 단계 묶음(2026-12-19): 생성자는 껍데기의 Paper 몸통, 동작은 {@link NmsLinkedPhaseOps} 가 서버 단계에 묻는다. */
public final class NmsLinkedSittingFlamingPhase extends DragonSittingFlamingPhase {

    private static final int ID = 5;
    private final EnderDragon owner;

    public NmsLinkedSittingFlamingPhase(EnderDragon dragon) {
        super(dragon);
        this.owner = dragon;
    }

    @Override public boolean isSitting() { return NmsLinkedPhaseOps.isSitting(owner, ID); }

    @Override public void doServerTick(net.minecraft.server.level.ServerLevel level) { NmsLinkedPhaseOps.tick(owner, ID); }

    @Override public void begin() { NmsLinkedPhaseOps.begin(owner, ID); }

    @Override public void end() { NmsLinkedPhaseOps.end(owner, ID); }

    @Override public float getFlySpeed() { return NmsLinkedPhaseOps.flySpeed(owner, ID); }

    @Override public float getTurnSpeed() { return NmsLinkedPhaseOps.turnSpeed(owner, ID); }

    @Override public Vec3 getFlyTargetLocation() { return NmsLinkedPhaseOps.flyTarget(owner, ID); }

    @Override public float onHurt(net.minecraft.world.damagesource.DamageSource source, float amount) { return NmsLinkedPhaseOps.onHurt(owner, ID, source, amount); }

    @Override
    @SuppressWarnings("rawtypes")
    public EnderDragonPhase getPhase() { return EnderDragonPhase.getById(ID); }

    @Override
    public void resetFlameCount() {
        owner.furnaceDragonPhaseEdit("DragonSittingFlamingPhase#resetFlameCount", "resetFlames", ID);
    }
}

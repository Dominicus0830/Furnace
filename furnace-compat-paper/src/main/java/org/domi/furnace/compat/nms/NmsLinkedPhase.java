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

    private Object edit(String what, String op) { return owner.furnaceDragonPhaseEdit("DragonPhaseInstance#" + what, op, id); }

    @Override public void doServerTick() { edit("doServerTick", "tick"); }

    @Override public void begin() { edit("begin", "begin"); }

    @Override public void end() { edit("end", "end"); }

    @Override public float getFlySpeed() { return (Float) edit("getFlySpeed", "flySpeed"); }

    @Override public float getTurnSpeed() { return (Float) edit("getTurnSpeed", "turnSpeed"); }

    @Override
    public net.minecraft.world.phys.Vec3 getFlyTargetLocation() {
        var v = (double[]) edit("getFlyTargetLocation", "flyTarget");
        return v == null ? null : new net.minecraft.world.phys.Vec3(v[0], v[1], v[2]);
    }
}

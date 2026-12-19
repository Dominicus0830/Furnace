package org.domi.furnace.compat.nms;

import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.phys.Vec3;

/** 서버 드래곤 단계 하나(id)에 묶인 단계 객체들의 공용 위임(2026-12-19). 단계 종류마다 바닐라 하위 클래스가 달라 {@code NmsLinked*Phase} 11개가 이 정적 메서드를 부른다. */
public final class NmsLinkedPhaseOps {

    private NmsLinkedPhaseOps() {}

    private static Object edit(EnderDragon d, int id, String what, String op) { return d.furnaceDragonPhaseEdit("DragonPhaseInstance#" + what, op, id); }

    public static boolean isSitting(EnderDragon d, int id) { return (Boolean) edit(d, id, "isSitting", "sitting"); }

    public static void tick(EnderDragon d, int id) { edit(d, id, "doServerTick", "tick"); }

    public static void begin(EnderDragon d, int id) { edit(d, id, "begin", "begin"); }

    public static void end(EnderDragon d, int id) { edit(d, id, "end", "end"); }

    public static float flySpeed(EnderDragon d, int id) { return (Float) edit(d, id, "getFlySpeed", "flySpeed"); }

    public static float turnSpeed(EnderDragon d, int id) { return (Float) edit(d, id, "getTurnSpeed", "turnSpeed"); }

    public static Vec3 flyTarget(EnderDragon d, int id) {
        var v = (double[]) edit(d, id, "getFlyTargetLocation", "flyTarget");
        return v == null ? null : new Vec3(v[0], v[1], v[2]);
    }

    /** 바닐라 onHurt: 단계가 피해량을 바꾼다. 피해 종류 키·직접 맞힌 엔티티는 서버 단계로 넘어간다. */
    public static float onHurt(EnderDragon d, int id, net.minecraft.world.damagesource.DamageSource source, float amount) {
        String key = source.typeHolder().unwrapKey().map(k -> k.location().getPath()).orElse(source.getMsgId());
        var direct = source.getDirectEntity();
        return (Float) d.furnaceDragonPhaseEdit("DragonPhaseInstance#onHurt", "onHurt", id, direct == null ? null : direct.getUUID(), new double[] {amount}, key);
    }

    /** 단계 id 에 맞는 바닐라 하위 클래스의 묶인 객체(바닐라 EnderDragonPhase 상수 순서 0~10). */
    public static net.minecraft.world.entity.boss.enderdragon.phases.DragonPhaseInstance create(EnderDragon d, int id) {
        return switch (id) {
            case 0 -> new NmsLinkedHoldingPatternPhase(d);
            case 1 -> new NmsLinkedStrafePlayerPhase(d);
            case 2 -> new NmsLinkedLandingApproachPhase(d);
            case 3 -> new NmsLinkedLandingPhase(d);
            case 4 -> new NmsLinkedTakeoffPhase(d);
            case 5 -> new NmsLinkedSittingFlamingPhase(d);
            case 6 -> new NmsLinkedSittingScanningPhase(d);
            case 7 -> new NmsLinkedSittingAttackingPhase(d);
            case 8 -> new NmsLinkedChargePlayerPhase(d);
            case 9 -> new NmsLinkedDeathPhase(d);
            default -> new NmsLinkedHoverPhase(d);
        };
    }
}

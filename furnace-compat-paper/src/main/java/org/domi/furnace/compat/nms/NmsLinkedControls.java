package org.domi.furnace.compat.nms;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import org.domi.furnace.api.internal.ChunkInternals.ControlEdit;

/**
 * 몹 제어 보기(2026-12-16, 설계 docs/compat/bound-mob-ai-views-2026-12-16.md): 월드에 있는 몹의 바닐라 {@code getMoveControl}·{@code getLookControl}·
 * {@code getJumpControl} 과 {@code moveControl}·{@code lookControl}·{@code jumpControl}·{@code bodyRotationControl} 필드는 서버 몹의 그 제어에 묶인 보기다.
 * 서버 제어의 종류와 같은 공개 바닐라 클래스(이동: 땅·날기·헤엄, 시선: 땅·헤엄)의 하위 클래스라 {@code instanceof FlyingMoveControl} 이 맞고, 공개 메서드는
 * 전부 서버 제어의 같은 메서드를 부른다. 필드({@code wantedX} 등)는 명세 {@code => bound} 줄로 서버 필드에 닿는다. 생성자는 껍데기의 진짜 생성자(Paper 몸통)다.
 * 플러그인이 {@code new MoveControl(mob)} 로 만든 것은 묶이지 않은 바닐라 객체 그대로(제 필드로 Paper 몸통이 돈다).
 */
public final class NmsLinkedControls {

    private NmsLinkedControls() {}

    /** 보기 공통: 몹과 제어 번호. 보기 생성자가 상위 생성자를 다 부른 뒤에야 몹이 정해져 묶인다. */
    public interface Linked extends NmsBoundView {
        Mob furnaceMob();

        int furnaceWhich();

        @Override
        default boolean furnaceBound() { return furnaceMob() != null; }

        @Override
        default Object furnaceBoundField(String key) { return edit(furnaceMob(), furnaceWhich(), key, new ControlEdit.GetNamedField(key)); }

        @Override
        default void furnaceSetBoundField(String key, Object value) { edit(furnaceMob(), furnaceWhich(), key, new ControlEdit.SetNamedField(key, value)); }
    }

    static Object edit(Mob mob, int which, String what, ControlEdit e) { return mob.furnaceControlEdit(what, which, e); }

    private static String kind(Mob mob, int which, String what) { return (String) edit(mob, which, what, new ControlEdit.Kind()); }

    private static Object field(Mob mob, int which, String key) { return edit(mob, which, key, new ControlEdit.GetNamedField(key)); }

    /** 서버 몹의 제어 보기(종류에 맞는 클래스). 몹이 서버 몹이 아니면 UnsupportedNmsCall. */
    public static Object create(Mob mob, int which) {
        String what = WHAT[which];
        String kind = kind(mob, which, what);
        return switch (kind) {
            case "MoveControl" -> new Move(mob);
            case "FlyingMoveControl" -> new FlyingMove(mob, (Integer) field(mob, which, "FlyingMoveControl#maxTurn"), (Boolean) field(mob, which, "FlyingMoveControl#hoversInPlace"));
            case "SmoothSwimmingMoveControl" -> new SmoothMove(mob, (Integer) field(mob, which, "SmoothSwimmingMoveControl#maxTurnX"),
                    (Integer) field(mob, which, "SmoothSwimmingMoveControl#maxTurnY"), (Float) field(mob, which, "SmoothSwimmingMoveControl#inWaterSpeedModifier"),
                    (Float) field(mob, which, "SmoothSwimmingMoveControl#outsideWaterSpeedModifier"), (Boolean) field(mob, which, "SmoothSwimmingMoveControl#applyGravity"));
            case "LookControl" -> new Look(mob);
            case "SmoothSwimmingLookControl" -> new SmoothLook(mob, (Integer) field(mob, which, "SmoothSwimmingLookControl#maxYRotFromCenter"));
            case "JumpControl" -> new Jump(mob);
            case "BodyRotationControl" -> new Body(mob);
            default -> throw new UnsupportedNmsCall(what, "control kind " + kind);
        };
    }

    /** 이 보기가 지금 서버 제어 종류와 맞는가. */
    public static boolean matches(Mob mob, int which, Object view) {
        if (!(view instanceof Linked l) || l.furnaceWhich() != which) return false;
        String kind = kind(mob, which, WHAT[which]);
        return switch (kind) {
            case "MoveControl" -> view instanceof Move;
            case "FlyingMoveControl" -> view instanceof FlyingMove;
            case "SmoothSwimmingMoveControl" -> view instanceof SmoothMove;
            case "LookControl" -> view instanceof Look;
            case "SmoothSwimmingLookControl" -> view instanceof SmoothLook;
            case "JumpControl" -> view instanceof Jump;
            case "BodyRotationControl" -> view instanceof Body;
            default -> false;
        };
    }

    private static final String[] WHAT = {"Mob#getMoveControl", "Mob#getLookControl", "Mob#getJumpControl", "Mob#bodyRotationControl"};

    // ------------------------------------------------------------------ 이동

    /** 이동 보기 몸통. */
    static final class M {
        private M() {}

        static Object e(Linked v, String what, ControlEdit e) { return edit(v.furnaceMob(), ControlEdit.MOVE, "MoveControl#" + what, e); }

        static boolean hasWanted(Linked v) { return (Boolean) e(v, "hasWanted", new ControlEdit.Test("hasWanted")); }

        static double get(Linked v, String what) { return (Double) e(v, what, new ControlEdit.Get(what)); }

        static void setWanted(Linked v, double x, double y, double z, double speed) { e(v, "setWantedPosition", new ControlEdit.SetWanted(x, y, z, speed)); }

        static void strafe(Linked v, float forward, float right) { e(v, "strafe", new ControlEdit.Strafe(forward, right)); }

        static void tick(Linked v) { e(v, "tick", new ControlEdit.Run("tick")); }
    }

    /** 서버 MoveControl(과 몹마다 다른 안쪽 이동 제어)에 묶인 보기. */
    public static final class Move extends net.minecraft.world.entity.ai.control.MoveControl implements Linked {
        private final Mob owner;

        Move(Mob mob) {
            super(mob);
            this.owner = mob;
        }

        @Override public Mob furnaceMob() { return owner; }
        @Override public int furnaceWhich() { return ControlEdit.MOVE; }
        @Override public boolean hasWanted() { return M.hasWanted(this); }
        @Override public double getSpeedModifier() { return M.get(this, "getSpeedModifier"); }
        @Override public void setWantedPosition(double x, double y, double z, double speed) { M.setWanted(this, x, y, z, speed); }
        @Override public void strafe(float forward, float right) { M.strafe(this, forward, right); }
        @Override public void tick() { M.tick(this); }
        @Override public double getWantedX() { return M.get(this, "getWantedX"); }
        @Override public double getWantedY() { return M.get(this, "getWantedY"); }
        @Override public double getWantedZ() { return M.get(this, "getWantedZ"); }
    }

    /** 서버 FlyingMoveControl 에 묶인 보기. */
    public static final class FlyingMove extends net.minecraft.world.entity.ai.control.FlyingMoveControl implements Linked {
        private final Mob owner;

        FlyingMove(Mob mob, int maxTurn, boolean hoversInPlace) {
            super(mob, maxTurn, hoversInPlace);
            this.owner = mob;
        }

        @Override public Mob furnaceMob() { return owner; }
        @Override public int furnaceWhich() { return ControlEdit.MOVE; }
        @Override public boolean hasWanted() { return M.hasWanted(this); }
        @Override public double getSpeedModifier() { return M.get(this, "getSpeedModifier"); }
        @Override public void setWantedPosition(double x, double y, double z, double speed) { M.setWanted(this, x, y, z, speed); }
        @Override public void strafe(float forward, float right) { M.strafe(this, forward, right); }
        @Override public void tick() { M.tick(this); }
        @Override public double getWantedX() { return M.get(this, "getWantedX"); }
        @Override public double getWantedY() { return M.get(this, "getWantedY"); }
        @Override public double getWantedZ() { return M.get(this, "getWantedZ"); }
    }

    /** 서버 SmoothSwimmingMoveControl 에 묶인 보기. */
    public static final class SmoothMove extends net.minecraft.world.entity.ai.control.SmoothSwimmingMoveControl implements Linked {
        private final Mob owner;

        SmoothMove(Mob mob, int maxTurnX, int maxTurnY, float inWater, float outsideWater, boolean applyGravity) {
            super(mob, maxTurnX, maxTurnY, inWater, outsideWater, applyGravity);
            this.owner = mob;
        }

        @Override public Mob furnaceMob() { return owner; }
        @Override public int furnaceWhich() { return ControlEdit.MOVE; }
        @Override public boolean hasWanted() { return M.hasWanted(this); }
        @Override public double getSpeedModifier() { return M.get(this, "getSpeedModifier"); }
        @Override public void setWantedPosition(double x, double y, double z, double speed) { M.setWanted(this, x, y, z, speed); }
        @Override public void strafe(float forward, float right) { M.strafe(this, forward, right); }
        @Override public void tick() { M.tick(this); }
        @Override public double getWantedX() { return M.get(this, "getWantedX"); }
        @Override public double getWantedY() { return M.get(this, "getWantedY"); }
        @Override public double getWantedZ() { return M.get(this, "getWantedZ"); }
    }

    // ------------------------------------------------------------------ 시선

    /** 시선 보기 몸통. */
    static final class K {
        private K() {}

        static Object e(Linked v, String what, ControlEdit e) { return edit(v.furnaceMob(), ControlEdit.LOOK, "LookControl#" + what, e); }

        static void lookAt(Linked v, double x, double y, double z, Float yMax, Float xMax) { e(v, "setLookAt", new ControlEdit.LookAt(x, y, z, yMax, xMax)); }

        /** 바닐라 {@code setLookAt(entity, …)}: 그 엔티티의 x·바닐라 getWantedY(생물은 눈높이, 아니면 상자 가운데)·z. */
        static void lookAt(Linked v, net.minecraft.world.entity.Entity e, Float yMax, Float xMax) {
            double y;
            if (e instanceof net.minecraft.world.entity.LivingEntity) y = e.getY() + e.getEyeHeight();   // 바닐라 getEyeY
            else {
                var bb = e.getBoundingBox();
                y = (bb.minY + bb.maxY) / 2.0;
            }
            lookAt(v, e.getX(), y, e.getZ(), yMax, xMax);
        }

        static void tick(Linked v) { e(v, "tick", new ControlEdit.Run("tick")); }

        static boolean lookingAtTarget(Linked v) { return (Boolean) e(v, "isLookingAtTarget", new ControlEdit.Test("isLookingAtTarget")); }

        static double get(Linked v, String what) { return (Double) e(v, what, new ControlEdit.Get(what)); }
    }

    /** 서버 LookControl(과 몹마다 다른 안쪽 시선 제어)에 묶인 보기. */
    public static final class Look extends net.minecraft.world.entity.ai.control.LookControl implements Linked {
        private final Mob owner;

        Look(Mob mob) {
            super(mob);
            this.owner = mob;
        }

        @Override public Mob furnaceMob() { return owner; }
        @Override public int furnaceWhich() { return ControlEdit.LOOK; }
        @Override public void setLookAt(Vec3 v) { K.lookAt(this, v.x, v.y, v.z, null, null); }
        @Override public void setLookAt(net.minecraft.world.entity.Entity e) { K.lookAt(this, e, null, null); }
        @Override public void setLookAt(net.minecraft.world.entity.Entity e, float yMax, float xMax) { K.lookAt(this, e, yMax, xMax); }
        @Override public void setLookAt(double x, double y, double z) { K.lookAt(this, x, y, z, null, null); }
        @Override public void setLookAt(double x, double y, double z, float yMax, float xMax) { K.lookAt(this, x, y, z, yMax, xMax); }
        @Override public void tick() { K.tick(this); }
        @Override public boolean isLookingAtTarget() { return K.lookingAtTarget(this); }
        @Override public double getWantedX() { return K.get(this, "getWantedX"); }
        @Override public double getWantedY() { return K.get(this, "getWantedY"); }
        @Override public double getWantedZ() { return K.get(this, "getWantedZ"); }
    }

    /** 서버 SmoothSwimmingLookControl 에 묶인 보기. */
    public static final class SmoothLook extends net.minecraft.world.entity.ai.control.SmoothSwimmingLookControl implements Linked {
        private final Mob owner;

        SmoothLook(Mob mob, int maxYRotFromCenter) {
            super(mob, maxYRotFromCenter);
            this.owner = mob;
        }

        @Override public Mob furnaceMob() { return owner; }
        @Override public int furnaceWhich() { return ControlEdit.LOOK; }
        @Override public void setLookAt(Vec3 v) { K.lookAt(this, v.x, v.y, v.z, null, null); }
        @Override public void setLookAt(net.minecraft.world.entity.Entity e) { K.lookAt(this, e, null, null); }
        @Override public void setLookAt(net.minecraft.world.entity.Entity e, float yMax, float xMax) { K.lookAt(this, e, yMax, xMax); }
        @Override public void setLookAt(double x, double y, double z) { K.lookAt(this, x, y, z, null, null); }
        @Override public void setLookAt(double x, double y, double z, float yMax, float xMax) { K.lookAt(this, x, y, z, yMax, xMax); }
        @Override public void tick() { K.tick(this); }
        @Override public boolean isLookingAtTarget() { return K.lookingAtTarget(this); }
        @Override public double getWantedX() { return K.get(this, "getWantedX"); }
        @Override public double getWantedY() { return K.get(this, "getWantedY"); }
        @Override public double getWantedZ() { return K.get(this, "getWantedZ"); }
    }

    // ------------------------------------------------------------------ 점프·몸통

    /** 서버 JumpControl(토끼 것 포함)에 묶인 보기. */
    public static final class Jump extends net.minecraft.world.entity.ai.control.JumpControl implements Linked {
        private final Mob owner;

        Jump(Mob mob) {
            super(mob);
            this.owner = mob;
        }

        @Override public Mob furnaceMob() { return owner; }
        @Override public int furnaceWhich() { return ControlEdit.JUMP; }
        @Override public void jump() { edit(owner, ControlEdit.JUMP, "JumpControl#jump", new ControlEdit.Run("jump")); }
        @Override public void tick() { edit(owner, ControlEdit.JUMP, "JumpControl#tick", new ControlEdit.Run("tick")); }
    }

    /** 서버 BodyRotationControl(팬텀 것 포함)에 묶인 보기 — 바닐라에서 몹의 private 필드라 리플렉션으로만 닿는다. */
    public static final class Body extends net.minecraft.world.entity.ai.control.BodyRotationControl implements Linked {
        private final Mob owner;

        Body(Mob mob) {
            super(mob);
            this.owner = mob;
        }

        @Override public Mob furnaceMob() { return owner; }
        @Override public int furnaceWhich() { return ControlEdit.BODY; }
        @Override public void clientTick() { edit(owner, ControlEdit.BODY, "BodyRotationControl#clientTick", new ControlEdit.Run("clientTick")); }
    }
}

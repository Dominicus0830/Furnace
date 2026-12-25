package org.domi.furnace.compat.nms;

/** 엔티티 사슬 연결 명세(src/shimspec/entity.spec)의 위임 대상(T-232). 몸통은 핵심 층(서버 다리)에 있고 여기는 한 줄 잇기만 한다. */
public final class NmsEntityOps {

    private NmsEntityOps() {}

    /** 바닐라 {@code clearContent}(상자 배·상자/깔때기 수레): 전리품 표를 푼 뒤 칸을 비운다(서버 {@code ContainerEntity}). */
    public static void clearContent(net.minecraft.world.entity.Entity self) { self.furnaceClearContent(); }

    /**
     * 아이템·낙하 블록·점화된 TNT 의 {@code teleport}: 바닐라 재정의가 {@code super} 뒤에 하는 일(합치기·복제 틱·usedPortal)은 닿은 region 에서 서버 엔티티가
     * 한다 — 부른 자리에서는 이미 떠난 엔티티라 건드릴 수 없다.
     */
    public static net.minecraft.world.entity.Entity teleport(net.minecraft.world.entity.Entity self,
                                                                    net.minecraft.world.level.portal.TeleportTransition transition) {
        return self.furnaceTeleport(transition);
    }

    /** Relative 집합 → Furnace 의 Entity.TP_RELATIVE_* 비트. */
    public static int relativeBits(java.util.Set<net.minecraft.world.entity.Relative> relative) {
        int bits = 0;
        // switch 는 쓰지 않는다 — 열거형 switch 는 합성 클래스(…$1)를 만들어 서명 관문의 "없는 형식" 차이가 된다
        if (relative.contains(net.minecraft.world.entity.Relative.X)) bits |= org.domi.furnace.api.entity.Entity.TP_RELATIVE_X;
        if (relative.contains(net.minecraft.world.entity.Relative.Y)) bits |= org.domi.furnace.api.entity.Entity.TP_RELATIVE_Y;
        if (relative.contains(net.minecraft.world.entity.Relative.Z)) bits |= org.domi.furnace.api.entity.Entity.TP_RELATIVE_Z;
        if (relative.contains(net.minecraft.world.entity.Relative.Y_ROT)) bits |= org.domi.furnace.api.entity.Entity.TP_RELATIVE_YAW;
        if (relative.contains(net.minecraft.world.entity.Relative.X_ROT)) bits |= org.domi.furnace.api.entity.Entity.TP_RELATIVE_PITCH;
        if (relative.contains(net.minecraft.world.entity.Relative.DELTA_X)) bits |= org.domi.furnace.api.entity.Entity.TP_RELATIVE_VELOCITY_X;
        if (relative.contains(net.minecraft.world.entity.Relative.DELTA_Y)) bits |= org.domi.furnace.api.entity.Entity.TP_RELATIVE_VELOCITY_Y;
        if (relative.contains(net.minecraft.world.entity.Relative.DELTA_Z)) bits |= org.domi.furnace.api.entity.Entity.TP_RELATIVE_VELOCITY_Z;
        if (relative.contains(net.minecraft.world.entity.Relative.ROTATE_DELTA)) bits |= org.domi.furnace.api.entity.Entity.TP_RELATIVE_VELOCITY_ROTATION;
        return bits;
    }

    /** Paper {@code ServerPlayer#teleport(전이)} 의 같은 레벨 가지. 취소면 거짓. 도착 뒤 처리까지 부른다. */
    public static boolean playerTransition(net.minecraft.server.level.ServerPlayer player, net.minecraft.world.level.portal.TeleportTransition t) {
        var p = t.position();
        var v = t.deltaMovement();
        int keep = org.domi.furnace.api.entity.Entity.TP_RETAIN_PASSENGERS | org.domi.furnace.api.entity.Entity.TP_RETAIN_OPEN_INVENTORY
                | (t.asPassenger() ? org.domi.furnace.api.entity.Entity.TP_RETAIN_VEHICLE : 0);
        if (!NmsChunks.bridge().playerTransitionNow(player.getBukkitEntity().furnaceHandle(), p.x, p.y, p.z, v.x, v.y, v.z, t.yRot(), t.xRot(),
                relativeBits(t.relatives()), t.cause().name(), keep)) return false;
        t.postTeleportTransition().onTransition(player);
        return true;
    }

    /** 바닐라 {@code PositionMoveRotation#calculateAbsolute}: 상대로 준 축을 지금 값에 더한 도착 값 {x, y, z, yaw, pitch, 속도 x, y, z}. */
    public static double[] absolute(net.minecraft.world.entity.Entity self, net.minecraft.world.level.portal.TeleportTransition t) {
        return absolute(self, t.position(), t.deltaMovement(), t.yRot(), t.xRot(), t.relatives());
    }

    /** 위와 같고 값을 풀어 받는 판. */
    public static double[] absolute(net.minecraft.world.entity.Entity self, net.minecraft.world.phys.Vec3 p, net.minecraft.world.phys.Vec3 d, float yRot, float xRot,
                                    java.util.Set<net.minecraft.world.entity.Relative> rel) {
        float yaw = (rel.contains(net.minecraft.world.entity.Relative.Y_ROT) ? self.getYRot() : 0.0F) + yRot;
        float pitch = (rel.contains(net.minecraft.world.entity.Relative.X_ROT) ? self.getXRot() : 0.0F) + xRot;
        boolean rotate = rel.contains(net.minecraft.world.entity.Relative.ROTATE_DELTA);
        boolean dx = rel.contains(net.minecraft.world.entity.Relative.DELTA_X), dy = rel.contains(net.minecraft.world.entity.Relative.DELTA_Y),
                dz = rel.contains(net.minecraft.world.entity.Relative.DELTA_Z);
        var v = dx || dy || dz ? self.getKnownMovement() : net.minecraft.world.phys.Vec3.ZERO;
        if (rotate) v = v.xRot((float) Math.toRadians(self.getXRot() - pitch)).yRot((float) Math.toRadians(self.getYRot() - yaw));
        return new double[] {
                (rel.contains(net.minecraft.world.entity.Relative.X) ? self.getX() : 0.0) + p.x,
                (rel.contains(net.minecraft.world.entity.Relative.Y) ? self.getY() : 0.0) + p.y,
                (rel.contains(net.minecraft.world.entity.Relative.Z) ? self.getZ() : 0.0) + p.z,
                yaw, pitch, dx ? v.x + d.x : d.x, dy ? v.y + d.y : d.y, dz ? v.z + d.z : d.z};
    }

    /** 벡스의 {@code restoreFrom}: 엔티티 몫 뒤에 Paper 처럼 주인(저장되지 않는 값)을 옮긴다. */
    public static void restoreVex(net.minecraft.world.entity.monster.Vex self, net.minecraft.world.entity.Entity original) {
        self.furnaceRestoreBase(original);
        if (!(original instanceof net.minecraft.world.entity.monster.Vex vex)) return;
        try {
            // getOwner·setOwner 는 전체 껍데기에만 있다
            var lookup = java.lang.invoke.MethodHandles.publicLookup();
            Class<net.minecraft.world.entity.Mob> mob = net.minecraft.world.entity.Mob.class;
            Class<net.minecraft.world.entity.monster.Vex> type = net.minecraft.world.entity.monster.Vex.class;
            Object owner = lookup.findVirtual(type, "getOwner", java.lang.invoke.MethodType.methodType(mob)).invoke(vex);
            lookup.findVirtual(type, "setOwner", java.lang.invoke.MethodType.methodType(void.class, mob)).invoke(self, (net.minecraft.world.entity.Mob) owner);
        } catch (NoSuchMethodException | IllegalAccessException e) {
            throw new UnsupportedNmsCall("Vex#restoreFrom", "this build has no Paper bodies for the shell classes");
        } catch (RuntimeException | Error e) {
            throw e;
        } catch (Throwable e) {
            throw new IllegalStateException(e);
        }
    }
}

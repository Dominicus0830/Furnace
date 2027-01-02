// 바닐라 ServerGamePacketListenerImpl.handleMoveVehicle: 플레이어가 조종하는 뿌리 탈것의 위치를 클라이언트가 보낸다(클라이언트 권위).
// 서버는 너무 빠른 이동(거리² − 속도² 가 100 과 Paper moved-too-quickly 한도 중 큰 값 넘음)과 충돌로 어긋난 이동(move 뒤 0.25 넘게 차이)만 되돌린다. 어긋난 이동은 Paper 처럼 처음부터
// 끼어 있던 탈것도 되돌리고, 새로 무엇과 겹치거나 안 켜진 청크로 들어가는 이동도 되돌린다(바닐라는 끼어 있던 탈것이면 그냥 받는다).
// 탈것을 가진 region 스레드에서 부른다.
package org.domi.furnace.server.entity;

import org.domi.furnace.server.config.PaperSettings;
import org.domi.furnace.server.entity.ai.control.Mth;
import org.domi.furnace.server.net.protocol.play.MoveVehicle;

public final class VehicleMoves {

    private VehicleMoves() {}

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(VehicleMoves.class);

    /** 결과: 받아들임·무시(조종 중이 아님)·되돌림(MoveVehicle 을 보냈다). */
    public enum Result { ACCEPTED, IGNORED, REJECTED }

    /** Entity.getGravity: 중력 없음이면 0, 생물은 중력 속성, 그 밖은 종류의 기본 중력(보트·수레 0.04). */
    static double gravityOf(Entity v) {
        if (v.isNoGravity()) return 0.0;
        if (v instanceof LivingEntity le) return le.attributeValue(org.domi.furnace.server.attribute.Attribute.GRAVITY);
        return v.defaultGravity();
    }

    /** 값이 NaN·무한이면 연결을 끊어야 한다(multiplayer.disconnect.invalid_vehicle_movement). */
    public static boolean invalid(double x, double y, double z, float yRot, float xRot) {
        return Double.isNaN(x) || Double.isNaN(y) || Double.isNaN(z) || !Float.isFinite(xRot) || !Float.isFinite(yRot);
    }

    public static Result handle(Player p, double px, double py, double pz, float pyRot, float pxRot, boolean onGround) {
        if (!(p.rootVehicle() instanceof Entity v) || v.getControllingPassenger() != p || v != p.lastVehicle) return Result.IGNORED;
        if (v.isRemoved() || p.vitals().isDeadOrDying() || p.isSleeping()) return Result.IGNORED;   // Paper: isImmobile·isRemoved
        double ox = v.x(), oy = v.y(), oz = v.z();
        double tx = Math.clamp(px, -3.0E7, 3.0E7), ty = Math.clamp(py, -2.0E7, 2.0E7), tz = Math.clamp(pz, -3.0E7, 3.0E7);
        float yRot = Mth.wrapDegrees(pyRot), xRot = Mth.wrapDegrees(pxRot);
        double dx = tx - p.vehicleFirstGood[0], dy = ty - p.vehicleFirstGood[1], dz = tz - p.vehicleFirstGood[2];
        double speedSqr = v.vx() * v.vx() + v.vy() * v.vy() + v.vz() * v.vz();
        double distSqr = dx * dx + dy * dy + dz * dz;
        // Paper: 지금 자리와 마지막으로 받아들인 자리에서 잰 거리도 본다(한 칸 여유)
        distSqr = Math.max(distSqr, Math.max(lengthSqr(tx - ox, ty - oy, tz - oz),
                lengthSqr(tx - p.vehicleLastGood[0], ty - p.vehicleLastGood[1], tz - p.vehicleLastGood[2])) - 1.0);
        if (distSqr - speedSqr > PaperSettings.current().movedTooQuicklyLimit(100.0, 1, p.vitals().moveCheckSpeed() * 2.0)) {
            log.warn("{} (vehicle of {}) moved too quickly! {},{},{}", v, p.name(), dx, dy, dz);
            p.send(MoveVehicle.of(v));
            return Result.REJECTED;
        }
        AABB oldBox = v.boundingBox();
        dx = tx - p.vehicleLastGood[0];
        dy = ty - p.vehicleLastGood[1];
        dz = tz - p.vehicleLastGood[2];
        double requestedDy = dy;   // 비행 킥 판정은 move 전에 요청한 세로 변위로 한다
        boolean wasOnGroundBelow = v.verticalCollisionBelow;
        if (v instanceof LivingEntity le && le.onClimbable()) le.resetFallDistance();
        v.move(Entity.MOVER_PLAYER, dx, dy, dz);
        dx = tx - v.x();
        dy = 0.0;   // 바닐라: if (dy > -0.5 || dy < 0.5) dy = 0 — 언제나 참
        dz = tz - v.z();
        distSqr = dx * dx + dy * dy + dz * dz;
        boolean wrong = false;
        if (distSqr > PaperSettings.current().movedWronglyThreshold()) {
            wrong = true;
            log.warn("{} (vehicle of {}) moved wrongly! {}", v, p.name(), Math.sqrt(distSqr));
        }
        v.absMoveTo(tx, ty, tz, yRot, xRot);
        if (wrong && v.level().noCollision(v, oldBox) || entersSomethingNew(v, oldBox, v.boundingBox())) {   // 잘못 움직였어도 옛 자리가 이미 끼어 있었으면 받아 준다(바닐라)
            v.absMoveTo(ox, oy, oz, yRot, xRot);
            p.send(MoveVehicle.of(v));
            return Result.REJECTED;
        }
        v.recordMovementThroughBlocks(ox, oy, oz, v.x(), v.y(), v.z());
        // 바닐라 handleMoveVehicle 의 checkMovementStatistics 는 탄 플레이어(passenger)라 아무것도 안 한다 — 탑승 거리 통계는 Player.rideTick 에서
        // clientVehicleIsFloating: 내려앉는 중이 아니고(요청 dy ≥ -0.03125), 이동 전에 바닥에 닿아 있지 않았고, 비행 허용이 아니고, 탈것에 중력이 있고, 주변에 블록이 없다
        p.clientVehicleIsFloating = requestedDy >= -0.03125 && !wasOnGroundBelow && !v.level().flightAllowed() && !v.isNoGravity()
                && PlayerMoveValidator.noBlocksAround(v.level(), v.boundingBox());
        p.handlePlayerKnownMovement(v.x() - ox, v.y() - oy, v.z() - oz);
        // 1.21.4: 클라이언트가 모는 탈것의 move 는 낙하를 재지 않는다 — 패킷의 onGround 와 실제로 옮겨진 만큼으로 여기서 잰다
        v.setOnGroundWithMovement(onGround, v.x() - ox, v.y() - oy, v.z() - oz);
        v.doCheckFallDamage(v.x() - ox, v.y() - oy, v.z() - oz, onGround);
        p.vehicleLastGood[0] = v.x();
        p.vehicleLastGood[1] = v.y();
        p.vehicleLastGood[2] = v.z();
        return Result.ACCEPTED;
    }

    private static double lengthSqr(double x, double y, double z) { return x * x + y * y + z * z; }

    /** Paper hasNewCollision: 옮긴 몸통이 전에는 안 겹치던 충돌 모양과 겹치거나, 전에는 안 닿던 안 켜진 청크에 들어갔는가. */
    private static boolean entersSomethingNew(Entity v, AABB oldBox, AABB newBox) {
        if (oldBox.equals(newBox)) return false;
        if (!chunksLoaded(v, newBox) && chunksLoaded(v, oldBox)) return true;
        AABB old = oldBox.deflate(1.0E-5F);
        for (var shape : v.level().collisions(v, oldBox.minY(), newBox.deflate(1.0E-5F))) {
            if (!shape.overlaps(old, 0.0, 0.0, 0.0)) return true;
        }
        return false;
    }

    private static boolean chunksLoaded(Entity v, AABB b) {
        return v.level().hasChunksAt(Entity.floor(b.minX()), Entity.floor(b.minZ()), Entity.floor(b.maxX()), Entity.floor(b.maxZ()));
    }

    /** 받아들인 이동을 무른다(플러그인이 PlayerMoveEvent 를 취소했을 때): 탈것을 옮기기 전 자리로 되돌리고 조종하는 클라이언트에 알린다. */
    public static void undo(Player p, Entity v, double x, double y, double z, float yRot, float xRot) {
        v.absMoveTo(x, y, z, yRot, xRot);
        p.vehicleLastGood[0] = v.x();
        p.vehicleLastGood[1] = v.y();
        p.vehicleLastGood[2] = v.z();
        p.send(MoveVehicle.of(v));
    }
}

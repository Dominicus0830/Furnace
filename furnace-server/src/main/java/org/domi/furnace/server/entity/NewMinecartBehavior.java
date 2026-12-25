// 바닐라 NewMinecartBehavior(1.21.3 minecart_improvements 실험): 한 틱에 레일을 여러 걸음 따라가고 걸음마다 자리를 모아 보낸다. 화면 보간(lerp*)은 클라이언트 몫이라 없다.
package org.domi.furnace.server.entity;

import java.util.ArrayList;
import java.util.List;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.types.BaseRailBlock;
import org.domi.furnace.server.entity.ai.control.Mth;
import org.domi.furnace.server.net.protocol.play.MoveMinecart;
import org.domi.furnace.server.world.GameMode;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.vehicle.NewMinecartBehavior")
final class NewMinecartBehavior extends MinecartBehavior {

    private static final float SQRT_OF_TWO = (float) Math.sqrt(2.0F);

    /** 지난 방송 뒤 모인 걸음. EntityTracker 가 보내고 비운다. */
    final List<MoveMinecart.Step> lerpSteps = new ArrayList<>();

    /** TrackIteration: 한 틱 안의 걸음 상태. */
    private static final class Iteration {
        double movementLeft;
        boolean firstIteration = true, hasGainedSlopeSpeed, hasHalted, hasBoosted;

        boolean shouldIterate() { return firstIteration || movementLeft > 1.0E-5F; }
    }

    NewMinecartBehavior(AbstractMinecart minecart) { super(minecart); }

    @Override
    void tick() {
        AbstractMinecart m = minecart;
        Pos pos = m.getCurrentBlockPosOrRailBelow();
        int state = level().getBlockState(pos);
        if (m.isFirstTick()) {
            m.setOnRails(BaseRailBlock.isRail(state));
            adjustToRails(pos, state, true);
        }
        m.applyGravity();
        moveAlongTrack();
    }

    @Override
    void moveAlongTrack() {
        AbstractMinecart m = minecart;
        for (Iteration it = new Iteration(); it.shouldIterate() && m.isAlive(); it.firstIteration = false) {
            Vec3 velocity = velocity();
            Pos pos = m.getCurrentBlockPosOrRailBelow();
            int state = level().getBlockState(pos);
            boolean rail = BaseRailBlock.isRail(state);
            if (m.isOnRails() != rail) {
                m.setOnRails(rail);
                adjustToRails(pos, state, false);
            }
            if (rail) {
                m.resetFallDistance();
                m.setOldPosAndRot();
                if (B.is(state, AbstractMinecart.ACTIVATOR_RAIL)) m.activateMinecart(pos.x(), pos.y(), pos.z(), AbstractMinecart.POWERED.is(state));
                String shape = AbstractMinecart.SHAPE.valueName(state);
                Vec3 track = calculateTrackSpeed(velocity.horizontal(), it, pos, state, shape);
                if (it.firstIteration) it.movementLeft = track.horizontalDistance();
                else it.movementLeft += track.horizontalDistance() - velocity.horizontalDistance();
                setVelocity(track);
                it.movementLeft = m.makeStepAlongTrack(pos, shape, it.movementLeft);
            } else {
                m.comeOffTrack();
                it.movementLeft = 0.0;
            }

            Vec3 at = position();
            Vec3 moved = at.subtract(new Vec3(m.xOld, m.yOld, m.zOld));
            double d = moved.length();
            if (d > 1.0E-5F) {
                if (!(moved.horizontalDistanceSqr() > 1.0E-5F)) {
                    if (!m.isOnRails()) m.setXRot(m.onGround() ? 0.0F : m.xRot() + 0.2F * Mth.wrapDegrees(0.0F - m.xRot()));
                } else {
                    float yaw = 180.0F - (float) (Math.atan2(moved.z(), moved.x()) * 180.0 / Math.PI);
                    float pitch = m.onGround() && !m.isOnRails() ? 0.0F : 90.0F - (float) (Math.atan2(moved.horizontalDistance(), moved.y()) * 180.0 / Math.PI);
                    yaw += m.isFlipped() ? 180.0F : 0.0F;
                    pitch *= m.isFlipped() ? -1.0F : 1.0F;
                    setRotation(yaw, pitch);
                }
                lerpSteps.add(new MoveMinecart.Step(at, velocity(), m.yRot(), m.xRot(), (float) Math.min(d, getMaxSpeed())));
            } else if (velocity.horizontalDistanceSqr() > 0.0) {
                lerpSteps.add(new MoveMinecart.Step(at, velocity(), m.yRot(), m.xRot(), 1.0F));
            }
            if (d > 1.0E-5F || it.firstIteration) {
                m.applyEffectsFromBlocks();
                m.applyEffectsFromBlocks();
            }
        }
    }

    private Vec3 calculateTrackSpeed(Vec3 speed, Iteration it, Pos pos, int state, String shape) {
        Vec3 v = speed;
        if (!it.hasGainedSlopeSpeed) {
            Vec3 slope = calculateSlopeSpeed(speed, shape);
            if (slope.horizontalDistanceSqr() != speed.horizontalDistanceSqr()) {
                it.hasGainedSlopeSpeed = true;
                v = slope;
            }
        }
        if (it.firstIteration) {
            Vec3 input = calculatePlayerInputSpeed(v);
            if (input.horizontalDistanceSqr() != v.horizontalDistanceSqr()) {
                it.hasHalted = true;
                v = input;
            }
        }
        if (!it.hasHalted) {
            Vec3 halt = calculateHaltTrackSpeed(v, state);
            if (halt.horizontalDistanceSqr() != v.horizontalDistanceSqr()) {
                it.hasHalted = true;
                v = halt;
            }
        }
        if (it.firstIteration) {
            v = minecart.applyNaturalSlowdown(v);
            if (v.lengthSqr() > 0.0) v = v.normalize().scale(Math.min(v.length(), minecart.getMaxSpeed()));
        }
        if (!it.hasBoosted) {
            Vec3 boost = calculateBoostTrackSpeed(v, pos, state);
            if (boost.horizontalDistanceSqr() != v.horizontalDistanceSqr()) {
                it.hasBoosted = true;
                v = boost;
            }
        }
        return v;
    }

    private Vec3 calculateSlopeSpeed(Vec3 v, String shape) {
        double d = Math.max(0.0078125, v.horizontalDistance() * 0.02);
        if (minecart.isInWater()) d *= 0.2;
        return switch (shape) {
            case "ascending_east" -> v.add(-d, 0.0, 0.0);
            case "ascending_west" -> v.add(d, 0.0, 0.0);
            case "ascending_north" -> v.add(0.0, 0.0, d);
            case "ascending_south" -> v.add(0.0, 0.0, -d);
            default -> v;
        };
    }

    /** 탄 플레이어가 누른 방향으로 멈춘 수레를 조금 민다. */
    private Vec3 calculatePlayerInputSpeed(Vec3 v) {
        if (minecart.firstPassenger() instanceof Player p) {
            Vec3 intent = p.getLastClientMoveIntent();
            if (intent.lengthSqr() > 0.0) {
                Vec3 n = intent.normalize();
                if (n.lengthSqr() > 0.0 && v.horizontalDistanceSqr() < 0.01) return v.add(new Vec3(n.x(), 0.0, n.z()).normalize().scale(0.001));
            }
        }
        return v;
    }

    private static Vec3 calculateHaltTrackSpeed(Vec3 v, int state) {
        if (B.is(state, AbstractMinecart.POWERED_RAIL) && !AbstractMinecart.POWERED.is(state)) return v.length() < 0.03 ? Vec3.ZERO : v.scale(0.5);
        return v;
    }

    private Vec3 calculateBoostTrackSpeed(Vec3 v, Pos pos, int state) {
        if (!B.is(state, AbstractMinecart.POWERED_RAIL) || !AbstractMinecart.POWERED.is(state)) return v;
        if (v.length() > 0.01) return v.normalize().scale(v.length() + 0.06);
        Vec3 dir = minecart.getRedstoneDirection(pos);
        return dir.lengthSqr() <= 0.0 ? v : dir.scale(v.length() + 0.2);
    }

    @Override
    double stepAlongTrack(Pos pos, String shape, double remaining) {
        if (remaining < 1.0E-5F) return 0.0;
        AbstractMinecart m = minecart;
        Vec3 from = position();
        int[][] exits = AbstractMinecart.exits(shape);
        int[] a = exits[0], b = exits[1];
        Vec3 heading = velocity().horizontal();
        if (heading.length() < 1.0E-5F) {
            setVelocity(Vec3.ZERO);
            return 0.0;
        }
        boolean slope = a[1] != b[1];
        Vec3 second = new Vec3(b[0] * 0.5, 0.0, b[2] * 0.5);
        Vec3 exit = new Vec3(a[0] * 0.5, 0.0, a[2] * 0.5);
        if (heading.dot(exit) < heading.dot(second)) exit = second;
        Vec3 target = bottomCenter(pos).add(exit).add(0.0, 0.1, 0.0).add(exit.normalize().scale(1.0E-5F));
        if (slope && !isDescending(heading, shape)) target = target.add(0.0, 1.0, 0.0);
        Vec3 toward = target.subtract(from).normalize();
        heading = toward.scale(heading.length() / toward.horizontalDistance());
        Vec3 to = from.add(heading.normalize().scale(remaining * (slope ? SQRT_OF_TWO : 1.0F)));
        if (from.distanceToSqr(target) <= from.distanceToSqr(to)) {
            remaining = target.subtract(to).horizontalDistance();
            to = target;
        } else {
            remaining = 0.0;
        }
        m.move(Entity.MOVER_SELF, to.x() - from.x(), to.y() - from.y(), to.z() - from.z());
        int state = level().getBlockState(new Pos(Entity.floor(to.x()), Entity.floor(to.y()), Entity.floor(to.z())));
        if (slope) {
            if (BaseRailBlock.isRail(state) && restAtVShape(shape, AbstractMinecart.SHAPE.valueName(state))) return 0.0;
            double d = target.horizontal().subtract(position().horizontal()).length();
            double y = target.y() + (isDescending(heading, shape) ? d : -d);
            if (m.y() < y) m.setPos(m.x(), y, m.z());
        }
        if (position().subtract(from).length() < 1.0E-5F && to.subtract(from).length() > 1.0E-5F) {
            setVelocity(Vec3.ZERO);
            return 0.0;
        }
        setVelocity(heading);
        return remaining;
    }

    /** V 자 바닥의 느린 수레는 멈춘다. */
    private boolean restAtVShape(String from, String to) {
        Vec3 v = velocity();
        if (v.lengthSqr() < 0.005 && to.startsWith("ascending_") && isDescending(v, from) && !isDescending(v, to)) {
            setVelocity(Vec3.ZERO);
            return true;
        }
        return false;
    }

    /** 레일 선 위에 자리·방향을 붙인다(첫 틱, 레일에 오르내릴 때). */
    private void adjustToRails(Pos pos, int state, boolean initial) {
        if (!BaseRailBlock.isRail(state)) return;
        AbstractMinecart m = minecart;
        String shape = AbstractMinecart.SHAPE.valueName(state);
        int[][] exits = AbstractMinecart.exits(shape);
        Vec3 a = new Vec3(exits[0][0] * 0.5, exits[0][1] * 0.5, exits[0][2] * 0.5);
        Vec3 b = new Vec3(exits[1][0] * 0.5, exits[1][1] * 0.5, exits[1][2] * 0.5);
        Vec3 first = a.horizontal(), second = b.horizontal();
        if (velocity().length() > 1.0E-5F && velocity().dot(first) < velocity().dot(second) || isDescending(second, shape)) {
            Vec3 swap = first;
            first = second;
            second = swap;
        }
        float yaw = 180.0F - (float) (Math.atan2(first.z(), first.x()) * 180.0 / Math.PI);
        yaw += m.isFlipped() ? 180.0F : 0.0F;
        Vec3 at = position();
        Vec3 onRail;
        if (a.x() != b.x() && a.z() != b.z()) {   // 굽은 레일
            Vec3 line = b.subtract(a);
            Vec3 rel = at.subtract(bottomCenter(pos)).subtract(a);
            Vec3 along = line.scale(line.dot(rel) / line.dot(line));
            onRail = bottomCenter(pos).add(a).add(along);
            yaw = 180.0F - (float) (Math.atan2(along.z(), along.x()) * 180.0 / Math.PI);
            yaw += m.isFlipped() ? 180.0F : 0.0F;
        } else {
            boolean alongX = a.x() - b.x() != 0.0;
            boolean alongZ = a.z() - b.z() != 0.0;
            onRail = new Vec3(alongZ ? pos.x() + 0.5 : at.x(), pos.y(), alongX ? pos.z() + 0.5 : at.z());
        }
        setPosition(onRail);
        float pitch = 0.0F;
        if (a.y() != b.y()) {
            double d = bottomCenter(pos).add(second).subtract(position()).length();
            setPosition(position().add(0.0, d + 0.1, 0.0));
            pitch = m.isFlipped() ? 45.0F : -45.0F;
        } else {
            setPosition(position().add(0.0, 0.1, 0.0));
        }
        setRotation(yaw, pitch);
        double d = position().subtract(at).length();
        if (d > 0.0) lerpSteps.add(new MoveMinecart.Step(position(), velocity(), m.yRot(), m.xRot(), initial ? 0.0F : (float) d));
    }

    private void setRotation(float yaw, float pitch) {
        double d = Math.abs(yaw - minecart.yRot());
        if (d >= 175.0 && d <= 185.0) {
            minecart.setFlipped(!minecart.isFlipped());
            yaw -= 180.0F;
            pitch *= -1.0F;
        }
        pitch = Math.clamp(pitch, -45.0F, 45.0F);
        minecart.setXRot(pitch % 360.0F);
        minecart.setYRot(yaw % 360.0F);
    }

    private static boolean isDescending(Vec3 v, String shape) {
        return switch (shape) {
            case "ascending_east" -> v.x() < 0.0;
            case "ascending_west" -> v.x() > 0.0;
            case "ascending_north" -> v.z() > 0.0;
            case "ascending_south" -> v.z() < 0.0;
            default -> false;
        };
    }

    @Override
    boolean pushAndPickupEntities() {
        boolean picked = pickupEntities(minecart.boundingBox().inflate(0.2, 0.0, 0.2));
        if (!minecart.horizontalCollision && !minecart.verticalCollision) return false;
        boolean pushed = pushEntities(minecart.boundingBox().inflate(1.0E-7));
        return picked && !pushed;
    }

    /** EntitySelector.pushableBy(수레). */
    private List<Entity> pushable(AABB box) {
        return level().getEntities(minecart, box, e -> !e.isSpectator() && e.isPushable() && !e.collisionExempt(minecart));
    }

    private boolean pickupEntities(AABB box) {
        if (!minecart.isRideable() || minecart.isVehicle()) return false;
        for (Entity e : pushable(box)) {
            if (!(e instanceof IronGolem) && !(e instanceof AbstractMinecart) && !minecart.isVehicle() && !e.isPassenger()) {
                if (minecart.collides(e) && e.startRiding(minecart)) return true;   // collides: Paper VehicleEntityCollisionEvent
            }
        }
        return false;
    }

    private boolean pushEntities(AABB box) {
        boolean any = false;
        if (minecart.isRideable()) {
            for (Entity e : pushable(box)) {
                if ((e instanceof IronGolem || e instanceof AbstractMinecart || minecart.isVehicle() || e.isPassenger()) && minecart.collides(e)) {
                    e.push(minecart);
                    any = true;
                }
            }
            List<Player> players = new ArrayList<>();   // 플레이어는 Entity 가 아니라 따로 본다
            level().forEachPlayerIn(box, players::add);
            for (Player p : players) {
                if (p.isAlive() && p.gameMode() != GameMode.SPECTATOR && (minecart.isPassengerOfSameVehicle(p) || minecart.collides(p))) {
                    pushedByPlayer(p);
                    any = true;
                }
            }
        } else {
            for (Entity e : level().getEntities(minecart, box, e -> !e.isSpectator())) {
                if (!minecart.hasPassenger(e) && e.isPushable() && e instanceof AbstractMinecart && minecart.collides(e)) {
                    e.push(minecart);
                    any = true;
                }
            }
        }
        return any;
    }

    /** getMaxSpeed: 게임 규칙 minecartMaxSpeed(블록/초), 플러그인이 정한 값이 있으면 그것. 물속은 절반. */
    @Override
    double getMaxSpeed() {
        if (minecart.maxSpeedSet) return minecart.isInWater() ? minecart.maxSpeed / 2.0 : minecart.maxSpeed;
        return level().gameRuleInt("minecartMaxSpeed") * (minecart.isInWater() ? 0.5 : 1.0) / 20.0;
    }

    @Override
    double getSlowdownFactor() { return minecart.frictionState == 1 ? 1.0 : minecart.isVehicle() || !minecart.slowWhenEmpty ? 0.997 : 0.975; }

    private Vec3 position() { return new Vec3(minecart.x(), minecart.y(), minecart.z()); }

    private void setPosition(Vec3 v) { minecart.setPos(v.x(), v.y(), v.z()); }

    private Vec3 velocity() { return new Vec3(minecart.vx(), minecart.vy(), minecart.vz()); }

    private void setVelocity(Vec3 v) { minecart.setDeltaMovement(v.x(), v.y(), v.z()); }

    private static Vec3 bottomCenter(Pos pos) { return new Vec3(pos.x() + 0.5, pos.y(), pos.z() + 0.5); }
}

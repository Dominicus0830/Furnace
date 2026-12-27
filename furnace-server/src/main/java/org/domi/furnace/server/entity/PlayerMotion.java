package org.domi.furnace.server.entity;

import org.domi.furnace.server.attribute.Attribute;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockInfo;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.Fluids;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.types.BedBlock;
import org.domi.furnace.server.block.types.BubbleColumnBlock;
import org.domi.furnace.server.block.types.HoneyBlock;
import org.domi.furnace.server.block.types.PowderSnowBlock;
import org.domi.furnace.server.block.types.SweetBerryBushBlock;
import org.domi.furnace.server.block.types.WebBlock;
import org.domi.furnace.server.block.types.SlimeBlock;
import org.domi.furnace.server.effect.MobEffect;
import org.domi.furnace.server.effect.MobEffectInstance;
import org.domi.furnace.server.entity.ai.control.Mth;
import org.domi.furnace.server.entity.motion.MotionBody;
import org.domi.furnace.server.entity.motion.Travel;
import org.domi.furnace.server.world.GameMode;

/**
 * 서버가 아는 플레이어 속도 — 바닐라 {@code LivingEntity} 의 속도 상태와 그것을 바꾸는 코드의 "물리 그림자"
 * (설계 furnace/designs/player-server-velocity-2026-12-04.md 2장, 2a 단계).
 *
 * <p>위치 권한은 클라이언트 이동 패킷이다. 바닐라 {@code ServerGamePacketListenerImpl.tick} 도 {@code doTick()}(= travel) 뒤에
 * {@code absMoveTo(firstGood…)} 로 자리를 마지막으로 받아들인 클라이언트 자리로 되돌린다 — 서버 travel 이 남기는 것은 속도와 충돌 상태뿐이다.
 * 그래서 틱 안의 서버 move 는 그림자 자리({@code sx, sy, sz})에서만 일어나고 플레이어 자리는 건드리지 않는다.
 *
 * <p><b>스레드·잠금 규칙(검토 필수 3):</b> 속도 상태는 <b>플레이어 주인 region 스레드만</b> 고친다(작업용 필드 — 잠금 없음). 다른 스레드가 읽는 값은 틱·패킷 처리 끝에
 * 올리는 불변 스냅샷({@link #velocity()} 등, volatile)이다. 다른 region·플러그인 스레드에서 오는 쓰기(2b 의 넉백·폭발·{@code setVelocity})는
 * 직접 고치지 않고 주인 스레드 작업({@code Player.runOnOwner} → {@code drainOwnerTasks})으로 넘긴다. 그래서 이 클래스는 어떤 잠금도 잡지 않고
 * 안에서 vitals 같은 다른 잠금을 잡아도 순서 문제가 없다(vitals → motion 순서·motion → vitals 순서 모두 안전). 이벤트는 값을 떠서 밖에서 낸다.
 */
public final class PlayerMotion implements MotionBody {
    /** Paper 의 달리기 점프 가로 가속 0.25초 거름(jumpFromGround 의 lastJumpTime). 기본은 바닐라(끔) — 결정 항목 2026-12-04-paper-sprint-jump-250ms. */
    private static volatile boolean sprintJumpFilter;
    /** 점프 시계(System.nanoTime) — 시험에서 바꿔 끼운다. */
    private static volatile java.util.function.LongSupplier clock = System::nanoTime;

    public static void sprintJumpFilter(boolean on) { sprintJumpFilter = on; }

    static void clock(java.util.function.LongSupplier c) { clock = c; }

    private static final int SCAFFOLDING = B.id("scaffolding"), POWDER_SNOW = B.id("powder_snow");

    private final Player p;
    /** 다른 스레드가 읽는 값(volatile 불변). 주인 스레드가 {@link #publish()} 로 올린다. */
    private record Snapshot(double vx, double vy, double vz, boolean hasImpulse, boolean onGround, boolean verticalCollisionBelow) {}

    private volatile Snapshot published = new Snapshot(0, 0, 0, false, false, false);

    // ---- 상태(주인 스레드만)
    private double vx, vy, vz;
    private boolean hasImpulse;
    private double moveVx, moveVy, moveVz;
    /** 바닐라 onGround 한 칸: 이동 패킷이 정하고(handleMovePlayer 의 {@code onGround = packet.isOnGround()}), 서버 travel 의 move 가 덮는다. */
    private boolean onGround;
    private boolean horizontalCollision, verticalCollision, verticalCollisionBelow;
    /** mainSupportingBlockPos · onGroundNoBlocks (Entity.checkSupportingBlock). */
    private volatile Pos supporting;   // 다른 스레드(호환 계층 읽기)도 본다 — 불변 값이라 volatile 로 충분
    private boolean onGroundNoBlocks;
    /** Paper lastJumpTime. */
    private long lastJumpTime;
    /** makeStuckInBlock: 다음 서버 move 앞에 곱할 배수(0 이면 없음). */
    private double stuckX, stuckY, stuckZ;
    /** 이번 틱의 서버 move 가 돈 그림자 자리(끝)·꿀 미끄럼 칸 — Region 이 같은 틱에 칸 순회(피해·통계·불)를 이 자리에서 한다. */
    private boolean shadowMoved;
    private double shadowX, shadowY, shadowZ;
    private Pos honeySlidePos;

    // ---- 틱 안 임시(서버 move 의 그림자 자리·유체 상태)
    private ChunkLevel level;
    private double sx, sy, sz;
    /** 바닐라 {@code xo, yo, zo}: 서버 틱이 시작할 때의 플레이어 자리(바닐라 baseTick 의 setOldPosAndRot). 첫 틱 전에는 NaN 이라 지금 자리를 돌려준다. */
    private volatile double oldX = Double.NaN, oldY = Double.NaN, oldZ = Double.NaN;

    /** 바닐라 onGroundNoBlocks(Entity.checkSupportingBlock). */
    public boolean onGroundNoBlocks() { return onGroundNoBlocks; }

    public double oldX() { return Double.isNaN(oldX) ? p.x() : oldX; }

    public double oldY() { return Double.isNaN(oldY) ? p.y() : oldY; }

    /** 서버 틱이 구한 발 칸의 블록 상태 번호(바닐라 getInBlockState 캐시) — 어느 스레드에서든 읽는다. 아직 틱 전이면 -1. */
    private volatile int inBlockState = -1;

    public int inBlockState() { return inBlockState; }

    public double oldZ() { return Double.isNaN(oldZ) ? p.z() : oldZ; }

    /** 바닐라 {@code yRotO, xRotO}: 틱이 시작할 때의 방향. 첫 틱 전에는 NaN 이라 지금 방향을 돌려준다. */
    private volatile float oldYaw = Float.NaN, oldPitch = Float.NaN;

    public float oldYaw() { return Float.isNaN(oldYaw) ? p.yaw() : oldYaw; }

    public float oldPitch() { return Float.isNaN(oldPitch) ? p.pitch() : oldPitch; }

    public void setOldYaw(float v) { oldYaw = v; }

    public void setOldPitch(float v) { oldPitch = v; }

    public void setOldX(double v) { oldX = v; }

    public void setOldY(double v) { oldY = v; }

    public void setOldZ(double v) { oldZ = v; }
    private volatile boolean eyeInWater, eyeInLava;   // Entity.fluidOnEyes: 눈이 어느 유체 안인가(호환 계층 읽기)
    private volatile double waterHeight, lavaHeight;   // 다른 스레드(호환 계층 읽기)도 본다
    private boolean wasTouchingWater;
    private final double[] fluidScratch = new double[4];

    PlayerMotion(Player p) { this.p = p; }

    // ------------------------------------------------------------------ 읽기·쓰기(잠금)

    /** getDeltaMovement. */
    public double[] velocity() {
        Snapshot s = published;
        return new double[] {s.vx(), s.vy(), s.vz()};
    }

    /** setDeltaMovement (hurtMarked 는 건드리지 않는다). 주인 스레드만 부른다. */
    public void setVelocity(double x, double y, double z) {
        vx = x;
        vy = y;
        vz = z;
        publish();
    }

    /** Entity.push: 속도에 더하고 hasImpulse 를 세운다(hurtMarked 는 건드리지 않는다 — 보내기는 호출한 쪽 몫). 주인 스레드만. */
    public void push(double x, double y, double z) {
        vx += x;
        vy += y;
        vz += z;
        hasImpulse = true;
        publish();
    }

    /** 마지막 move 의 세로 충돌(주인 스레드 값). */
    public boolean verticalCollision() { return verticalCollision; }

    public void setCollision(boolean horizontal, boolean vertical, boolean below) {
        horizontalCollision = horizontal;
        verticalCollision = vertical;
        verticalCollisionBelow = below;
        publish();
    }

    public boolean hasImpulse() { return published.hasImpulse(); }

    public void setHasImpulse(boolean v) { hasImpulse = v; publish(); }

    // ServerEntity 의 tickCount·ap(보는 사람에게 마지막으로 보낸 속도)
    private static final int UPDATE_INTERVAL = 2;   // EntityType.PLAYER.updateInterval
    private int trackerTicks;
    private double sentVx, sentVy, sentVz;

    /**
     * ServerEntity.sendChanges 의 속도 부분: 플레이어는 평소에 속도를 보내지 않고, 튕겼거나(hasImpulse) 겉날개로 나는 동안에만 보는 사람에게 보낸다
     * (본인에게는 안 보낸다). 보낼 것이 없으면 null. 주인 스레드.
     */
    org.domi.furnace.server.net.protocol.play.SetEntityMotion takeTrackedVelocity() {
        int t = trackerTicks++;
        if (t % UPDATE_INTERVAL != 0 && !hasImpulse) return null;
        boolean send = (hasImpulse || p.isFallFlying()) && t > 0 && p.vehicle() == null;
        if (hasImpulse) setHasImpulse(false);
        if (!send) return null;
        double mx = vx - sentVx, my = vy - sentVy, mz = vz - sentVz;
        double d = mx * mx + my * my + mz * mz;
        if (!(d > 1.0E-7 || d > 0.0 && vx * vx + vy * vy + vz * vz == 0.0)) return null;
        velocityShown();
        return new org.domi.furnace.server.net.protocol.play.SetEntityMotion(p.entityId(), vx, vy, vz);
    }

    /** sendPairingData: 누가 새로 보기 시작하면 지금 속도를 보낸 것으로 친다. */
    public void velocityShown() {
        sentVx = vx;
        sentVy = vy;
        sentVz = vz;
    }

    /** 되살아난 플레이어는 새 엔티티다. */
    void resetTracker() {
        trackerTicks = 0;
        sentVx = sentVy = sentVz = 0.0;
        setHasImpulse(false);
    }

    public void setOnGroundNoBlocks(boolean v) { onGroundNoBlocks = v; }

    /** 이번 틱 서버 move 의 소리 시점 속도(주인 스레드, tick 뒤에 읽는다). */
    public double[] moveVelocity() { return new double[] {moveVx, moveVy, moveVz}; }

    /** 이동 패킷이 정한 땅 여부(handleMovePlayer ③·⑤). 주인 스레드만. */
    public void packetOnGround(boolean g) {
        onGround = g;
        publish();
    }

    /** 저장 파일의 Motion·OnGround 를 되살린다(바닐라 Entity.load). region 에 넣기 전이나 주인 스레드에서만. */
    void restore(double x, double y, double z, boolean ground) {
        vx = x;
        vy = y;
        vz = z;
        onGround = ground;
        publish();
    }

    /** 바닐라 {@code onGround} 한 칸의 지금 값(패킷 값 또는 서버 travel 의 충돌 결과). */
    public boolean serverOnGround() { return published.onGround(); }

    public boolean verticalCollisionBelow() { return published.verticalCollisionBelow(); }

    private void publish() { published = new Snapshot(vx, vy, vz, hasImpulse, onGround, verticalCollisionBelow); }

    // ------------------------------------------------------------------ 점프(handleMovePlayer ①)

    /**
     * 이동 패킷이 점프를 알리는가: 서버가 아는 땅이 참이고 패킷은 땅이 아니고 위로 움직였다(바닐라 {@code player.onGround() && !packet.isOnGround() && d7 > 0}).
     * 이벤트·점프는 부른 쪽이 잠금 밖에서 이어 한다.
     */
    public boolean isJumpPacket(boolean packetOnGround, boolean movedUp) {
        return onGround && !packetOnGround && movedUp;
    }

    /** LivingEntity.jumpFromGround (Paper 판): y = 점프 힘, 달리기면 가로 (−sin·0.2, cos·0.2) — Paper 는 직전 점프 250ms 안이면 가로를 더하지 않는다. */
    public void jumpFromGround(ChunkLevel lvl) {
        float f = jumpPower(lvl, p.x(), p.y(), p.z());
        if (!(f > 1.0E-5F)) return;
        long time = clock.getAsLong();
        boolean canCrit = true;
        if (sprintJumpFilter) {
            canCrit = false;
            if (time - lastJumpTime > (long) 0.250e9) {
                lastJumpTime = time;
                canCrit = true;
            }
        }
        vy = f;
        if (p.sprinting() && canCrit) {
            float f1 = p.yaw() * 0.017453292F;
            vx += (double) (-Mth.sin(f1)) * 0.2;
            vz += (double) Mth.cos(f1) * 0.2;
        }
        hasImpulse = true;
        publish();
    }

    /** getJumpPower: 0.42 × 블록 점프 계수 + 점프 강화(0.1 × (레벨+1)). */
    private float jumpPower(ChunkLevel lvl, double x, double y, double z) {
        float factor = BlockInfo.get().jumpFactor(B.block(lvl.getBlockState(new Pos(Entity.floor(x), Entity.floor(y), Entity.floor(z)))));
        if ((double) factor == 1.0) {
            Pos below = Entity.onPos(lvl, supporting, x, y, z, 0.500001F);
            factor = BlockInfo.get().jumpFactor(B.block(lvl.getBlockState(below)));
        }
        MobEffectInstance boost = p.vitals().getEffect(MobEffect.JUMP_BOOST);
        float boostPower = boost == null ? 0.0F : 0.1F * (boost.amplifier() + 1.0F);
        return 0.42F * factor + boostPower;
    }

    // ------------------------------------------------------------------ 클라이언트 이동의 서버 move (handleMovePlayer ②)

    /**
     * {@code player.move(MoverType.PLAYER, d)} 가 속도에 남기는 것: 충돌 축 속도 0, 착지면 블록의 updateEntityAfterFallOn(슬라임·침대 튐),
     * 블록 속도 계수. 충돌은 이동 검증이 이미 계산했다(같은 collide) — 받아 쓴다.
     *
     * @param req 충돌 전 요청 이동(maybeBackOffFromEdge 뒤), got 충돌 뒤 이동, pos 옮긴 뒤 자리
     */
    public void afterClientMove(ChunkLevel lvl, double[] req, double[] got, double px, double py, double pz) {
        finishMove(lvl, req[0], req[1], req[2], got[0], got[1], got[2], px, py, pz);
        publish();
    }

    // ------------------------------------------------------------------ 틱 (ServerPlayer.doTick → LivingEntity.tick)

    /**
     * 플레이어 region 틱 한 번의 서버 물리: baseTick 의 유체 밀기 → aiStep 의 속도 부분 → Player.travel. 자리는 그림자에서만 움직이고
     * 플레이어 자리는 그대로다(바닐라 {@code absMoveTo(firstGood…)} 와 같은 결과). 탈것 탄 동안은 속도가 0(Player.rideTick),
     * 겉날개 비행 중에는 {@link ElytraFlight} 가 굴리는 속도를 이어받는다(겉날개 합치기는 별도 커밋).
     */
    public void tick(ChunkLevel lvl) {
        oldX = p.x();   // 바닐라 baseTick 맨 앞의 setOldPosAndRot: 이 틱이 시작할 때의 자리
        oldY = p.y();
        oldZ = p.z();
        oldYaw = p.yaw();
        oldPitch = p.pitch();
        p.movementEmission.walkDistO = p.movementEmission.walkDist;
        shadowMoved = false;   // 조기 반환(차량·겉날개·관전자)에서도 낡은 그림자 자리를 남기지 않는다
        honeySlidePos = null;
        try {
            if (p.vehicle() != null) {
                vx = vz = 0.0;
                vy = ridingFall();
                onGround = false;
                return;
            }
            if (p.isFallFlying()) {
                level = lvl;
                if (lvl == null) return;
                sx = p.x();
                sy = p.y();
                sz = p.z();
                vx = p.flyVx;
                vy = p.flyVy;
                vz = p.flyVz;
                baseTickFluids();
                if ((wasTouchingWater || lavaHeight > 0.0) && !p.vitals().isFlying()) {   // travel: 물·용암 갈래가 겉날개 갈래보다 앞이다
                    aiStepAndTravel();
                    p.flyVx = vx;
                    p.flyVy = vy;
                    p.flyVz = vz;
                } else {
                    elytraBody();
                }
                return;
            }
            level = lvl;
            sx = p.x();
            sy = p.y();
            sz = p.z();
            boolean spectator = p.gameMode() == GameMode.SPECTATOR;
            // ServerPlayer.doTick (Paper): valid && !isSpectator() || !touchingUnloadedChunk()
            if (spectator && touchingUnloadedChunk()) return;
            baseTickFluids();
            aiStepAndTravel();
        } finally {
            level = null;   // 월드를 내릴 때 붙잡지 않는다
            p.serverOnGround(onGround);
            publish();
        }
    }

    /**
     * 탄 플레이어의 y 속도: 탈것이 rideTick 에서 0 으로 지운 뒤 doTick 의 travel 이 중력 한 번을 준다(-0.0784) — 탄 채로 쏜 화살·던진 것이 이 속도를
     * 물려받는다. 배 위에서는 물에 닿지 않은 것으로 친다(updateInWaterStateAndDoWaterCurrentPushing).
     */
    private double ridingFall() {
        boolean wet = p.wasTouchingWater && !(p.vehicle() instanceof org.domi.furnace.server.entity.Boat b && !b.isUnderWater());
        return org.domi.furnace.server.entity.motion.Travel.fallFromRest(this, wet && !p.vitals().isFlying());
    }

    /** ElytraFlight.travel 이 부르는 단독 진입(시험·겉날개 한 걸음). */
    public void elytraTravel(ChunkLevel lvl) {
        shadowMoved = false;
        honeySlidePos = null;
        try {
            level = lvl;
            sx = p.x();
            sy = p.y();
            sz = p.z();
            elytraBody();
        } finally {
            level = null;
            publish();
        }
    }

    /**
     * LivingEntity.travel 의 겉날개 분기(서버 몫): 낙하 거리 보정 → 활강 공식 → move(SELF)(걸어 오르기·블록 속도 계수·끼임·칸 안 효과까지 같은 move) →
     * 운동에너지 피해(fly_into_wall) → 땅이면 해제. 속도는 Player.flyV* 와 이어진다(로켓·넉백·이동 검증이 읽는다).
     */
    private void elytraBody() {
        // aiStep: 0.003 미만 축은 0
        vx = Math.abs(p.flyVx) < 0.003 ? 0.0 : p.flyVx;
        vy = Math.abs(p.flyVy) < 0.003 ? 0.0 : p.flyVy;
        vz = Math.abs(p.flyVz) < 0.003 ? 0.0 : p.flyVz;
        double vyBefore = vy;
        double gravity = org.domi.furnace.server.entity.ElytraFlight.GRAVITY;
        if (vy <= 0.0 && p.vitals().hasEffect(MobEffect.SLOW_FALLING)) gravity = Math.min(gravity, 0.01);
        p.vitals().checkSlowFallDistance(vy);   // Entity.checkSlowFallDistance
        double[] look = org.domi.furnace.server.block.Clip.viewVector(p.pitch(), p.yaw());
        double speedBefore = Math.sqrt(vx * vx + vz * vz);
        double[] v = org.domi.furnace.server.entity.ElytraFlight.glide(vx, vy, vz, look[0], look[1], look[2], p.pitch(), gravity);
        vx = v[0];
        vy = v[1];
        vz = v[2];
        moveSelf(vx, vy, vz);
        p.flyVx = vx;
        p.flyVy = vy;
        p.flyVz = vz;
        if (horizontalCollision) {
            double speedAfter = Math.sqrt(vx * vx + vz * vz);
            float dmg = org.domi.furnace.server.entity.ElytraFlight.crashDamage(speedBefore, speedAfter);
            if (dmg > 0.0F) {
                org.domi.furnace.server.entity.Shields.playSoundExceptSelf(p, level, (int) dmg > 4 ? "minecraft:entity.player.big_fall" : "minecraft:entity.player.small_fall", 1.0F, 1.0F);
                p.vitals().hurt(org.domi.furnace.server.entity.damage.DamageType.byKey("fly_into_wall"), dmg);
            }
        }
        if (onGround && (!p.isFallFlying() || org.domi.furnace.server.entity.ElytraFlight.toggleGlide(p, false))) {   // Paper LivingEntity.travel: 깃발이 켜져 있을 때만 이벤트
            p.setFallFlying(false);
            p.fallFlyTicks = 0;
        }
        if (p.vitals().isFlying() && p.vehicle() == null) {   // Player.travel 의 창조 비행 갈래: super.travel(겉날개 포함)을 한 번 돈 뒤 y 속도를 비행값으로 되돌리고 공유 플래그 7 을 끈다
            vy = vyBefore * 0.6;
            p.flyVy = vy;
            if (!p.isFallFlying() || org.domi.furnace.server.entity.ElytraFlight.toggleGlide(p, false)) {   // Paper Player.travel: 취소하면 깃발을 안 끈다
                p.setFallFlying(false);
                p.fallFlyTicks = 0;
            }
        }
    }

    /** Entity.updateInWaterStateAndDoFluidPushing. Player.isPushedByFluid = !abilities.flying. */
    private void baseTickFluids() {
        waterHeight = lavaHeight = 0.0;
        double[] out = fluidScratch;
        boolean pushed = !p.vitals().isFlying();
        boolean touchingWater = !touchingUnloadedChunk() && Entity.scanFluid(level, box(), true, pushed, true, vx, vz, 0.014, out);
        if (!touchingUnloadedChunk()) {
            addPush(out);
            waterHeight = out[3];
        }
        wasTouchingWater = touchingWater;
        if (touchingWater) {   // updateInWaterStateAndDoFluidPushing: 물에 닿으면 낙하 거리 초기화·불 끄기
            p.vitals().resetFallDistance();
            p.clearFire();
        }
        if (!touchingUnloadedChunk()) {
            double lavaSpeed = level.ultraWarm() ? 0.007 : 0.0023333333333333335;
            Entity.scanFluid(level, box(), false, pushed, true, vx, vz, lavaSpeed, out);
            addPush(out);
            lavaHeight = out[3];
        }
        updateFluidOnEyes();
    }

    /** Entity.updateFluidOnEyes: 눈 높이 - 0.11111111 칸의 유체 표면이 그 위인가(서버 엔티티의 같은 이름 메서드와 같은 식). */
    private void updateFluidOnEyes() {
        eyeInWater = eyeInLava = false;
        double eye = p.eyeY() - 0.11111111F;
        Pos at = new Pos((int) Math.floor(p.x()), (int) Math.floor(eye), (int) Math.floor(p.z()));
        int fluid = level.getFluidState(at);
        double top = (float) at.y() + org.domi.furnace.server.block.FluidTicker.height(fluid, level, at);
        if (top > eye && !Fluids.isEmpty(fluid)) {
            eyeInWater = Fluids.isWater(fluid);
            eyeInLava = Fluids.isLava(fluid);
        }
    }

    public boolean eyeInWater() { return eyeInWater; }

    public boolean eyeInLava() { return eyeInLava; }

    private void addPush(double[] out) {
        if (out[0] != 0.0 || out[1] != 0.0 || out[2] != 0.0) {
            vx += out[0];
            vy += out[1];
            vz += out[2];
        }
    }

    /** LivingEntity.aiStep 의 속도 부분(걷기 입력은 서버가 모른다 — setPlayerInput 은 탈것 탄 때만) + Player.travel. */
    private void aiStepAndTravel() {
        // 0.003 미만 축은 0
        if (Math.abs(vx) < 0.003) vx = 0.0;
        if (Math.abs(vy) < 0.003) vy = 0.0;
        if (Math.abs(vz) < 0.003) vz = 0.0;
        // jumping 은 서버에서 늘 거짓(noJumpDelay = 0), xxa·zza·yya = 0
        boolean flying = p.vitals().isFlying();
        if (p.swimming) {   // Player.travel 의 수영 y 보정
            double look = -Mth.sin(p.pitch() * 0.017453292F);
            double k = look < -0.2 ? 0.085 : 0.06;
            if (look <= 0.0 || !Fluids.isEmpty(level.getFluidState(new Pos(Entity.floor(sx), Entity.floor(sy + 1.0 - 0.1), Entity.floor(sz))))) {
                vy += (look - vy) * k;
            }
        }
        if (flying) {
            double d0 = vy;
            Travel.travel(this, 0.0F, 0.0F, 0.0F);
            vy = d0 * 0.6;
        } else {
            Travel.travel(this, 0.0F, 0.0F, 0.0F);
        }
    }

    // ------------------------------------------------------------------ Entity.move(SELF) 의 그림자 판

    private org.domi.furnace.server.entity.AABB box() { return p.boundingBox().move(sx - p.x(), sy - p.y(), sz - p.z()); }

    private boolean touchingUnloadedChunk() {
        var b = box().inflate(1.0);
        return !level.hasChunksAt(Entity.floor(b.minX()), Entity.floor(b.minZ()), Entity.ceil(b.maxX()), Entity.ceil(b.maxZ()));
    }

    /**
     * 틱 밖의 서버 move(SELF) 하나(급류 돌진의 땅 띄우기): 그림자를 플레이어 자리에서 시작해 옮긴다. 위치는 다음 이동 패킷이 덮어쓰지만
     * 충돌이 속도에 미치는 일(천장에 막히면 Y 속도 0)과 충돌 상태는 바닐라 move 와 같다. 주인 스레드만.
     */
    public void moveOnce(ChunkLevel lvl, double dx, double dy, double dz) {
        if (lvl == null || p.vehicle() != null || p.gameMode() == GameMode.SPECTATOR) return;
        level = lvl;
        sx = p.x();
        sy = p.y();
        sz = p.z();
        moveSelf(dx, dy, dz);
        shadowMoved = false;   // 틱의 끝 처리(칸 순회·소리)는 틱이 따로 한다 — 이 이동의 표시를 남기지 않는다
        publish();
    }

    /**
     * 플러그인이 부른 바닐라 {@code Entity.move(type, vec)}: 지금 자리에서 충돌을 보고 서버 자리를 옮긴다(클라이언트에는 알리지 않는다 — 다음 이동 패킷을
     * 이동 검증이 이 자리와 견줘 받거나 되돌린다, {@code setPos} 와 같다). 낙하 피해는 플레이어는 이동 패킷에서 받으므로 주지 않는다. 주인 스레드만.
     *
     * @param backOff 웅크린 가장자리 멈춤(Player.maybeBackOffFromEdge — SELF·PLAYER 이동만)
     */
    public void pluginMove(ChunkLevel lvl, double dx, double dy, double dz, boolean backOff) {
        if (lvl == null) return;
        level = lvl;
        try {
            sx = p.x();
            sy = p.y();
            sz = p.z();
            moveSelf(dx, dy, dz, backOff);
            shadowMoved = false;   // 틱의 끝 처리(칸 순회·소리)는 틱이 따로 한다
            p.setPosRaw(sx, sy, sz);
            if (p.gameMode() != GameMode.SPECTATOR) p.applyRotation(p.yaw(), p.pitch(), onGround);
        } finally {
            level = null;
            publish();
        }
    }

    @Override
    public void moveSelf(double dx, double dy, double dz) { moveSelf(dx, dy, dz, true); }

    private void moveSelf(double dx, double dy, double dz, boolean backOff) {
        boolean spectator = p.gameMode() == GameMode.SPECTATOR;   // noPhysics
        if (spectator) {
            sx += dx;
            sy += dy;
            sz += dz;
            return;
        }
        if (stuckX * stuckX + stuckY * stuckY + stuckZ * stuckZ > 1.0E-7) {   // Entity.move: stuckSpeedMultiplier
            dx *= stuckX;
            dy *= stuckY;
            dz *= stuckZ;
            stuckX = stuckY = stuckZ = 0.0;
            vx = vy = vz = 0.0;
        }
        var box = box();
        float step = p.maxUpStep;
        if (backOff) {
            double[] back = PlayerMoveValidator.maybeBackOffFromEdge(level, p, box, onGround, step, dx, dy, dz);
            dx = back[0];
            dz = back[2];
        }
        double[] m = Entity.collideMove(level, p, box, onGround, step, dx, dy, dz);
        double lenSqr = m[0] * m[0] + m[1] * m[1] + m[2] * m[2];
        double nx = sx, ny = sy, nz = sz;
        if (lenSqr > 1.0E-7) {
            nx += m[0];
            ny += m[1];
            nz += m[2];
        }
        finishMove(level, dx, dy, dz, m[0], m[1], m[2], nx, ny, nz);
        sx = nx;
        sy = ny;
        sz = nz;
        shadowMoved = true;
        shadowX = nx;
        shadowY = ny;
        shadowZ = nz;
        insideBlocksShadow();
    }

    /**
     * LivingEntity.knockback 의 속도 갱신(주인 스레드): (x/2 − nx, 땅이면 min(0.4, y/2 + strength) 아니면 y, z/2 − nz).
     * nx·nz 는 방향을 정규화해 strength 를 곱한 값. 땅 여부는 서버 move 가 정한 값(패킷의 onGround 가 아니다).
     */
    public void applyKnockback(double strength, double nx, double nz) {
        double[] n = knockedBack(strength, nx, nz);
        setVelocity(n[0], n[1], n[2]);
    }

    /** 밀린 뒤의 속도(아직 쓰지 않는다). */
    double[] knockedBack(double strength, double nx, double nz) {
        return new double[] {vx / 2.0 - nx, onGround ? Math.min(0.4, vy / 2.0 + strength) : vy, vz / 2.0 - nz};
    }

    /** 이번 틱의 서버 move 가 돌았는가와 그 끝 자리(그림자) — tick 뒤에 읽는다(주인 스레드). */
    public boolean shadowMoved() { return shadowMoved; }
    public double shadowX() { return shadowX; }
    public double shadowY() { return shadowY; }
    public double shadowZ() { return shadowZ; }
    /** 이번 move 에서 꿀 미끄럼이 일어난 첫 칸(없으면 null). */
    public Pos honeySlidePos() { return honeySlidePos; }
    /** 예약된 끼임 배수(시험용, 0 이면 없음). */
    double[] stuckMultiplier() { return new double[] {stuckX, stuckY, stuckZ}; }

    /** Player.makeStuckInBlock: 날고 있으면 걸리지 않는다. */
    private void makeStuckInBlock(double mx, double my, double mz) {
        if (p.vitals().isFlying()) return;
        stuckX = mx;
        stuckY = my;
        stuckZ = mz;
    }

    /**
     * Entity.checkInsideBlocks 의 속도에 닿는 효과를 그림자 자리에서(바닐라 서버 travel 의 move 가 두 번째로 도는 칸 순회).
     * 거미줄·가루눈·달콤한 열매 덤불의 끼임 배수(다음 move 앞), 거품 기둥의 세로 속도, 꿀 미끄럼의 세로 속도(-0.05).
     * 피해·소리·입자·진행 과제·통계·불은 클라이언트 move 쪽 순회가 이미 하며 여기서는 하지 않는다(두 번 세지 않게 — 다음 단계에서 옮긴다).
     * 실제 자리·낙하 거리는 건드리지 않는다.
     */
    private void insideBlocksShadow() {
        var bb = box();   // 실제 몸 상자(죽거나 잠든 플레이어는 폭 0.2F) — 바닐라 getBoundingBox 의 1e-7 안쪽
        int x0 = Entity.floor(bb.minX() + 1.0E-7), x1 = Entity.floor(bb.maxX() - 1.0E-7);
        int y0 = Entity.floor(bb.minY() + 1.0E-7), y1 = Entity.floor(bb.maxY() - 1.0E-7);
        int z0 = Entity.floor(bb.minZ() + 1.0E-7), z1 = Entity.floor(bb.maxZ() - 1.0E-7);
        if (!level.hasChunksAt(x0, z0, x1, z1)) return;
        boolean slid = false;
        int feet = level.getBlockState(new Pos(Entity.floor(sx), Entity.floor(sy), Entity.floor(sz)));   // getInBlockState
        inBlockState = feet;
        for (int bx = x0; bx <= x1; bx++) for (int by = y0; by <= y1; by++) for (int bz = z0; bz <= z1; bz++) {
            var pos = new Pos(bx, by, bz);
            int st = level.getBlockState(pos);
            var beh = B.behavior(st);
            if (beh instanceof WebBlock) {
                makeStuckInBlock(WebBlock.STUCK_XZ, WebBlock.STUCK_Y, WebBlock.STUCK_XZ);
            } else if (beh instanceof SweetBerryBushBlock) {
                makeStuckInBlock(SweetBerryBushBlock.STUCK_XZ, SweetBerryBushBlock.STUCK_Y, SweetBerryBushBlock.STUCK_XZ);
            } else if (beh instanceof PowderSnowBlock) {
                p.setInPowderSnowTick();   // setIsInPowderSnow(true): 가만히 서 있어도 이 순회가 켜서 언다
                if (B.is(feet, POWDER_SNOW)) makeStuckInBlock(PowderSnowBlock.STUCK_XZ, PowderSnowBlock.STUCK_Y, PowderSnowBlock.STUCK_XZ);
            } else if (beh instanceof BubbleColumnBlock) {
                boolean drag = BubbleColumnBlock.isDrag(st);
                if (B.isAir(level.getBlockState(pos.above()))) {
                    vy = BubbleColumnBlock.aboveVy(drag, vy);
                    BubbleColumnBlock.aboveParticles(level, pos);
                } else {
                    vy = BubbleColumnBlock.insideVy(drag, vy);
                }
            } else if (!slid && beh instanceof HoneyBlock
                    && HoneyBlock.isSlidingDown(pos, onGround, sx, sy, sz, vy, p.bbWidth())) {
                slid = true;
                honeySlidePos = pos;   // 첫 칸이 vy 를 -0.05 로 묶어 다음 칸은 미끄러짐 판정이 거짓
                double f = HoneyBlock.slideScale(vy);
                vx *= f;
                vy = -0.05;
                vz *= f;
            }
        }
    }

    /**
     * Entity.move 의 collide 뒤 — 충돌 상태·받침 블록·충돌 축 속도 0·updateEntityAfterFallOn·블록 속도 계수.
     * 낙하 피해는 ServerPlayer.checkFallDamage 가 비어 있고(클라이언트 이동의 doCheckFallDamage 가 한다), 블록 안 효과·불·통계는 별도 단계라
     * 여기서 하지 않는다(이동 패킷 쪽에서 이미 도는 것과 두 번 세지 않게).
     */
    private void finishMove(ChunkLevel lvl, double dx, double dy, double dz, double mx, double my, double mz, double px, double py, double pz) {
        boolean collX = !Entity.equalish(dx, mx), collZ = !Entity.equalish(dz, mz);
        horizontalCollision = collX || collZ;
        verticalCollision = dy != my;
        verticalCollisionBelow = verticalCollision && dy < 0.0;
        onGround = verticalCollisionBelow;
        checkSupportingBlock(lvl, verticalCollisionBelow, mx, mz, px, py, pz);
        Pos onPosLegacy = Entity.onPos(lvl, supporting, px, py, pz, 0.2F);
        int onState = lvl.getBlockState(onPosLegacy);
        if (horizontalCollision) {
            if (collX) vx = 0.0;
            if (collZ) vz = 0.0;
        }
        if (dy != my) updateEntityAfterFallOn(onState);
        moveVx = vx;   // Entity.move 의 걸음/헤엄 소리가 보는 deltaMovement: 충돌 0·낙하 뒤, 블록 속도 계수·중력·마찰 앞
        moveVy = vy;
        moveVz = vz;
        float f = Entity.feetSpeedFactor(lvl.getBlockState(new Pos(Entity.floor(px), Entity.floor(py), Entity.floor(pz))));
        if (Float.isNaN(f)) f = Entity.belowSpeedFactor(lvl, Entity.onPos(lvl, supporting, px, py, pz, 0.500001F));
        vx *= f;
        vz *= f;
    }

    /** BlockBehavior.updateEntityAfterFallOn: 기본은 세로 속도 0, 슬라임·침대는 튄다(플레이어는 생물 → 계수 1, 웅크리면 튀지 않는다). */
    private void updateEntityAfterFallOn(int state) {
        var beh = B.behavior(state);
        boolean suppress = p.sneaking();   // isSuppressingBounce: 웅크림
        if (beh instanceof SlimeBlock) {
            if (suppress) vy = 0.0;
            else if (vy < 0.0) vy = -vy * 1.0;
        } else if (beh instanceof BedBlock) {
            if (suppress) vy = 0.0;
            else if (vy < 0.0) vy = -vy * 0.66F * 1.0;
        } else {
            vy = vy * 0.0;
        }
    }

    private void checkSupportingBlock(ChunkLevel lvl, boolean ground, double mx, double mz, double px, double py, double pz) {
        if (ground) {
            var b = p.boundingBox().move(px - p.x(), py - p.y(), pz - p.z());
            var below = new org.domi.furnace.server.entity.AABB(b.minX(), b.minY() - 1.0E-6, b.minZ(), b.maxX(), b.minY(), b.maxZ());
            Pos found = lvl.findSupportingBlock(p, below, px, py, pz);
            if (found != null || onGroundNoBlocks) {
                supporting = found;
            } else {
                supporting = lvl.findSupportingBlock(p, below.move(-mx, 0.0, -mz), px, py, pz);
                found = supporting;
            }
            onGroundNoBlocks = found == null;
        } else {
            onGroundNoBlocks = false;
            supporting = null;
        }
    }

    // ------------------------------------------------------------------ MotionBody (Travel 이 읽는 몸)

    @Override public ChunkLevel level() { return level; }
    @Override public double y() { return sy; }
    @Override public float yRot() { return p.yaw(); }
    @Override public double vx() { return vx; }
    @Override public double vy() { return vy; }
    @Override public double vz() { return vz; }
    @Override public void setDeltaMovement(double x, double y, double z) { vx = x; vy = y; vz = z; }
    @Override public void addDeltaMovement(double x, double y, double z) { vx += x; vy += y; vz += z; }
    @Override public boolean onGround() { return onGround; }
    @Override public boolean horizontalCollision() { return horizontalCollision; }
    @Override public boolean jumping() { return false; }
    @Override public float speed() { return (float) p.attributes().value(Attribute.MOVEMENT_SPEED); }
    @Override public boolean isSprinting() { return p.sprinting(); }
    @Override public boolean isInWater() { return wasTouchingWater; }
    @Override public boolean isInLava() { return lavaHeight > 0.0; }
    @Override public boolean isAffectedByFluids() { return !p.vitals().isFlying(); }
    @Override public boolean canStandOnFluidHere() { return false; }
    /** mainSupportingBlockPos(없으면 null) — 어느 스레드에서든. */
    public Pos supportingBlockPos() { return supporting; }

    @Override public double fluidHeight(boolean water) { return water ? waterHeight : lavaHeight; }
    @Override public double getFluidJumpThreshold() { return p.eyeHeight() < 0.4 ? 0.0 : 0.4; }
    @Override public float getWaterSlowDown() { return 0.8F; }
    @Override public int depthStrider() { return Enchants.level("minecraft:depth_strider", p); }
    @Override public boolean hasEffect(MobEffect e) { return p.vitals().hasEffect(e); }
    @Override public MobEffectInstance getEffect(MobEffect e) { return p.vitals().getEffect(e); }
    @Override public boolean isNoGravity() { return false; }
    @Override public boolean shouldDiscardFriction() { return p.vitals().frictionState() == 1; }   // Paper: !state.toBooleanOrElse(true)

    /** LivingEntity.isSuppressingSlidingDownLadder(웅크림) — handleOnClimbable 에서 플레이어만, 비계 칸이면 제외. */
    @Override
    public boolean suppressSlidingDownLadder() {
        return p.sneaking() && !B.is(level.getBlockState(new Pos(Entity.floor(sx), Entity.floor(sy), Entity.floor(sz))), SCAFFOLDING);
    }

    /** getInBlockState 가 가루눈이고 canEntityWalkOnPowderSnow(가죽 장화 — #powder_snow_walkable_mobs 에 플레이어는 없다). */
    @Override
    public boolean inWalkablePowderSnow() {
        return B.is(level.getBlockState(new Pos(Entity.floor(sx), Entity.floor(sy), Entity.floor(sz))), POWDER_SNOW)
                && org.domi.furnace.server.block.types.PowderSnowBlock.canEntityWalkOnPowderSnow(p);
    }

    @Override public void resetFallDistance() {}

    /** onClimbable: 사다리·덩굴(climbable 태그) 또는 아래가 받쳐 주는 다락문. 관전자는 아니다. */
    @Override
    public boolean onClimbable() {
        if (p.gameMode() == GameMode.SPECTATOR) return false;
        Pos pos = new Pos(Entity.floor(sx), Entity.floor(sy), Entity.floor(sz));
        int st = level.getBlockState(pos);
        boolean climbable = B.isTag(st, "minecraft:climbable");
        if (!climbable && !org.domi.furnace.server.block.types.TrapDoorBlock.isTrapDoor(st)) return false;
        return climbable || org.domi.furnace.server.block.types.TrapDoorBlock.usableAsLadder(st, level.getBlockState(pos.below()));
    }

    @Override
    public Pos getBlockPosBelowThatAffectsMyMovement() { return Entity.onPos(level, supporting, sx, sy, sz, 0.500001F); }

    @Override
    public boolean isFree(double dx, double dy, double dz) {
        var bb = box().move(dx, dy, dz);
        return level.noCollision(p, bb) && !level.containsAnyLiquid(bb);
    }
}

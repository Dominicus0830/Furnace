// 바닐라 ThrownEnderpearl: 던진 엔더 진주. 맞은 자리로 주인이 순간이동한다(다른 차원에 있어도). 플레이어 주인만 피해 5 를 받고 5% 확률로 엔더마이트가 나온다.
package org.domi.furnace.server.entity;

import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.net.io.nbt.NbtCompound;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.projectile.ThrownEnderpearl")
public class ThrownEnderpearl extends ThrowableProjectile {
    public ThrownEnderpearl(ChunkLevel level, int id) { super(EntityType.ENDER_PEARL, level, id); }

    @Override protected String defaultItem() { return "minecraft:ender_pearl"; }

    // 1.21.8: 진주는 투사체 값이 아니라 일반 엔티티의 거품 기둥 움직임을 쓴다
    @Override
    public void onAboveBubbleCol(boolean down, org.domi.furnace.server.block.BlockLevel level, org.domi.furnace.server.block.Pos pos) {
        handleAboveBubbleCol(down, level, pos);
    }

    @Override
    public void onInsideBubbleColumn(boolean down) { handleInsideBubbleCol(down); }

    /** 청크를 다시 붙들 때까지 남은 틱(바닐라 ticketTimer). */
    private long ticketTimer;

    private static final int TICKET_RADIUS = 2, TICKET_TICKS = 40;

    @Override
    public void setOwner(Targetable o) {
        deregisterFromCurrentOwner();
        super.setOwner(o);
        registerToCurrentOwner();
    }

    @Override
    public void setOwnerUuid(java.util.UUID id) {
        deregisterFromCurrentOwner();
        super.setOwnerUuid(id);
        registerToCurrentOwner();
    }

    private void deregisterFromCurrentOwner() {
        if (getOwner() instanceof Player p) p.deregisterEnderPearl(this);
    }

    private void registerToCurrentOwner() {
        if (getOwner() instanceof Player p) p.registerEnderPearl(this);
    }

    /** 같은 레벨에 없으면 다른 레벨에서도 찾는다. 플레이어가 아닌 주인은 스레드가 달라 같은 레벨에서만 찾는다. */
    @Override
    protected Targetable findOwner(java.util.UUID id) {
        Targetable here = super.findOwner(id);
        return here != null ? here : level.onlinePlayer(id);
    }

    /** ThrownEnderpearl.tick: 던진 플레이어가 죽어 있고 그쪽 월드의 enderPearlsVanishOnDeath 면 사라진다. 나는 동안 둘레 청크를 붙든다. */
    @Override
    public void tick() {
        int cx = floor(x()) >> 4, cz = floor(z()) >> 4;
        Player p = getOwner() instanceof Player o && !o.isDisconnected() ? o : null;
        if (p != null && !p.isAlive() && (p.currentLevel == null ? level : p.currentLevel).gameRule("enderPearlsVanishOnDeath")) {
            discard(org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.DESPAWN);
        } else {
            super.tick();
        }
        if (!isAlive()) return;
        int nx = floor(x()) >> 4, nz = floor(z()) >> 4;
        if ((--ticketTimer <= 0L || cx != nx || cz != nz) && p != null) {
            p.registerEnderPearl(this);
            level.resetEmptyTime();
            holdChunks(level, nx, nz);
            ticketTimer = TICKET_TICKS - 1;
        }
    }

    /** ServerPlayer.placeEnderPearlTicket: 진주 둘레 청크를 잠시 붙든다. */
    static void holdChunks(ChunkLevel level, int cx, int cz) {
        if (level instanceof org.domi.furnace.server.world.RegionLevel rl) rl.world().addTicket(cx, cz, TICKET_RADIUS, TICKET_TICKS);
    }

    /** ThrownEnderpearl.teleport: 어디로 옮겨지든 도착한 자리에 포털 티켓을 둔다. */
    @Override
    protected void afterDimensionArrival() {
        if (level instanceof org.domi.furnace.server.world.RegionLevel rl) rl.world().placePortalTicket(floor(x()), floor(z()));
    }

    /** 엔드에서 오버월드로는 주인이 크레딧을 본 뒤에만 간다. */
    @Override
    public boolean canTeleport(String from, String to) {
        return super.canTeleport(from, to)
                && !(from.equals("minecraft:the_end") && to.equals("minecraft:overworld") && getOwner() instanceof Player p && !p.seenCredits);
    }

    /** 엔드 관문에 닿으면 주인이 닿은 것으로 친다(enter_block 발전 과제). */
    @Override
    protected void onInsideBlock(int state) {
        super.onInsideBlock(state);
        if (!(org.domi.furnace.server.block.B.behavior(state) instanceof org.domi.furnace.server.block.types.EndGatewayBlock) || !(getOwner() instanceof Player p)) return;
        p.runOnOwner(() -> {
            var adv = p.advancements();
            if (adv != null && adv.hasListeners("minecraft:enter_block") && level instanceof org.domi.furnace.server.world.RegionLevel rl) {
                adv.trigger("minecraft:enter_block", org.domi.furnace.server.loot.LootBlockState.of(rl.world().blockRegistry(), state));
            }
        });
    }

    @Override
    protected void onRemoval(RemovalReason reason) {
        if (reason != RemovalReason.UNLOADED_WITH_PLAYER) deregisterFromCurrentOwner();
        super.onRemoval(reason);
    }

    @Override
    protected void onHitEntity(Hit hit) {
        Targetable owner = getOwner();
        Damage dmg = new Damage("thrown", false, false, false);
        if (EntityTarget.unwrap(hit.target()) instanceof Entity le) le.hurtByVia(dmg, 0.0F, owner, this);
        else org.domi.furnace.server.entity.damage.DamageContext.run(org.domi.furnace.server.entity.damage.DamageContext.Extras.direct(this), () -> hit.target().hurtByMob(dmg, 0.0F, owner instanceof Mob m ? m : null));   // 플레이어 등: 이벤트 직접 엔티티는 이 투사체(Paper)
    }

    @Override
    protected void onHit(Hit hit) {
        super.onHit(hit);
        for (int i = 0; i < 32; i++) {   // 입자는 클라이언트 몫이지만 인자 평가로 엔티티 난수는 서버에서도 쓰인다
            random.nextDouble();
            random.nextGaussian();
            random.nextGaussian();
        }
        if (isRemoved()) return;
        Targetable owner = getOwner();
        // isAllowedToTeleportOwner: 살아 있고 자고 있지 않을 때. 플레이어는 다른 차원에 있어도 된다. 옮길 자리는 맞기 직전(이번 틱을 시작한) 자리다
        if (owner instanceof Player p) {
            if (!p.isDisconnected()) teleportPlayer(p);
        } else if (owner instanceof Entity e && (e instanceof LivingEntity le ? le.isAlive() && !le.isSleeping() : e.isAlive())) {
            if (e.vehicle() != null) Entity.dismount(e, org.domi.furnace.api.event.entity.DismountReason.TELEPORT);
            // Paper Entity.teleport: EntityTeleportEvent 가 정한 자리로, 속도는 그대로. 취소하면 낙하 거리는 두고 소리만 난다
            var to = level.gameEvents().entityChangeDimension(e, new org.domi.furnace.server.plugin.GameEvents.Arrival(e.dimensionKey(), xOld, yOld, zOld, e.yRot(), e.xRot(),
                    e.vx(), e.vy(), e.vz()), null, false);
            if (to != null && !e.isRemoved()) {
                if (to.dimension().equals(e.dimensionKey())) {
                    e.teleportSameDimension(new TeleportTransition(level, to.x(), to.y(), to.z(), to.vx(), to.vy(), to.vz(), to.yaw(), to.pitch()));
                } else {
                    e.changeDimensionTo(to.dimension(), to.x(), to.y(), to.z(), to.yaw(), to.pitch(), to.vx(), to.vy(), to.vz(), () -> { });
                }
                e.resetFallDistance();
            }
            playTeleportSound(level, xOld, yOld, zOld);
        }
        discard(org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.HIT);
    }

    /**
     * 플레이어 주인: 진주가 있는 차원의 자리로 옮기고, 닿은 뒤 엔더마이트·포털 대기·낙하 거리·피해 5·소리. 주인이 다른 region 이나 다른 차원에 있으면 그
     * 스레드에서 한다 — 진주는 기다리지 않고 사라진다. 순간이동(PlayerTeleportEvent ENDER_PEARL)이 취소되면 아무 일도 없다(Paper).
     */
    private void teleportPlayer(Player p) {
        double ox = xOld, oy = yOld, oz = zOld;
        String dimension = level.dimension();
        boolean mite = random.nextFloat() < 0.05F && level.gameRule("doMobSpawning"), cooldown = isOnPortalCooldown();
        p.runOnOwner(() -> {
            if (p.isDisconnected() || !p.isAlive() || p.isSleeping()) return;
            if (p.vehicle() != null) Entity.dismount(p, org.domi.furnace.api.event.entity.DismountReason.TELEPORT);
            p.pearlTeleport(dimension, ox, oy, oz, () -> {
                if (mite) spawnMite(p.x(), p.y(), p.z(), p.yaw(), p.pitch());
                if (cooldown) p.setPortalCooldown();
                p.vitals().resetFallDistance();
                p.vitals().resetCurrentImpulseContext();
                org.domi.furnace.server.entity.damage.DamageContext.run(org.domi.furnace.server.entity.damage.DamageContext.Extras.damager(this),
                        () -> p.vitals().hurt(org.domi.furnace.server.entity.damage.DamageType.byKey("ender_pearl"), 5.0F));   // Paper enderPearl().customEventDamager(this)
                atPearl(ox, oz, l -> playTeleportSound(l, ox, oy, oz));
            });
        });
    }

    private void spawnMite(double mx, double my, double mz, float yaw, float pitch) {
        atPearl(mx, mz, l -> {
            Endermite mite = new Endermite(l, l.nextEntityId());
            mite.moveTo(mx, my, mz, yaw, pitch);
            l.addFreshEntity(mite);
        });
    }

    /** 진주가 있던 레벨에서: 지금 그 region 스레드면 곧바로, 아니면 그 칸의 주인에게 넘긴다. */
    private void atPearl(double bx, double bz, java.util.function.Consumer<ChunkLevel> task) {
        if (level.isOwnerThread()) task.accept(level);
        else level.runAtEntityOwner(bx, bz, task);
    }

    /** ThrownEnderpearl.playSound: 맞기 직전 자리에서 플레이어 순간이동 소리. */
    private static void playTeleportSound(ChunkLevel level, double x, double y, double z) {
        level.playSound(null, x, y, z, "minecraft:entity.player.teleport", "players", 1.0F, 1.0F);
    }

    /** Paper fixes.disable-unloaded-chunk-enderpearl-exploit(1.21.3 부터 기본 끔): 저장에서 읽은 진주는 주인을 잊는다. */
    @Override
    protected void readAdditionalSaveData(NbtCompound tag) {
        super.readAdditionalSaveData(tag);
        forgetOwner();
    }

    /** 같은 설정: 틱하던 진주가 틱 범위를 벗어나도 주인을 잊는다(Paper EntityCallbacks.onTickingEnd). */
    public void forgetOwner() {
        if (level.game().bool(org.domi.furnace.server.config.game.GameKeys.PEARL_EXPLOIT_FIX)) setOwnerUuid(null);
    }
}

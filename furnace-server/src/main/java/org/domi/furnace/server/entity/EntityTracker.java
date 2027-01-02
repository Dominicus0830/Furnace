// 바닐라 ChunkMap.TrackedEntity + ServerEntity: 누가 이 엔티티를 보는지(seenBy)와 보는 사람에게 보낼 변화.
// 보임 판정은 엔티티가 구역을 옮기거나 플레이어가 움직일 때(이동 패킷마다)·처음 넣을 때만 다시 한다. 변화는 갱신 주기(종류별)마다,
// 또는 속도 변화(hasImpulse)·데이터 변화 때 위치(1/4096 델타 → 넘치거나 400 번째·땅 닿음 변화면 순간이동)·속도·데이터·머리를 보낸다.
package org.domi.furnace.server.entity;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.domi.furnace.server.net.protocol.Packet;
import org.domi.furnace.server.net.protocol.play.AddEntity;
import org.domi.furnace.server.net.protocol.play.MoveEntity;
import org.domi.furnace.server.net.protocol.play.RemoveEntities;
import org.domi.furnace.server.net.protocol.play.RotateHead;
import org.domi.furnace.server.net.protocol.play.SetEntityData;
import org.domi.furnace.server.net.protocol.play.SetEntityMotion;
import org.domi.furnace.server.net.protocol.play.MoveMinecart;
import org.domi.furnace.server.net.protocol.play.EntityPositionSync;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.ai.behavior.EntityTracker")
public final class EntityTracker {

    /** 보는 플레이어 쪽에서 필요한 것: 시야 거리(청크)·그 청크가 보내졌는지. */
    public interface Viewers {
        int viewDistance(Player p);

        boolean chunkTracked(Player p, int chunkX, int chunkZ);

        /** p 가 e 를 새로 보기 시작했다(seenBy 에 들어감) — 레벨이 플레이어별 "보는 엔티티" 색인을 고친다(T-017). */
        default void startedSeeing(Player p, Entity e) {}

        /** 플러그인 removePlayer 로 붙잡혀 주변이 바뀌기 전까지 다시 보이면 안 되는가({@link Player#holdTrack}). */
        default boolean held(Player p, Entity e) { return false; }
    }

    private final Entity entity;
    private int range;
    private int rangeY = -1;
    private int updateInterval;
    private final boolean trackDelta;
    /** 보는 플레이어 → 이 region 에 없는 채로 지난 틱 수(넘겨진 플레이어를 잠시 기다린다). */
    private final Map<Player, Integer> seenBy = new LinkedHashMap<>();
    /** seenBy 의 보는 사람 사본 — 바뀔 때만 다시 만든다. 다른 스레드가 읽는다(호환 계층의 NMS 추적 방송). */
    private volatile Player[] viewers = {};
    public long lastSectionKey;
    // ServerEntity
    private double baseX, baseY, baseZ;
    private double lastVx, lastVy, lastVz;
    private int yRotp, xRotp, yHeadRotp;
    private int tickCount, teleportDelay;
    private boolean wasOnGround;
    private List<SetEntityData.Item> trackedDataValues;
    /** ServerEntity.lastPassengers·wasRiding. */
    private List<Rider> lastPassengers = List.of();
    private boolean wasRiding;

    /** range: 바닐라 getEffectiveRange(블록, 방송 거리 비율 적용). */
    public EntityTracker(Entity entity, int range) {
        this.entity = entity;
        this.range = range;
        this.updateInterval = entity.pluginTrackingInterval > 0 ? entity.pluginTrackingInterval : entity.type().updateInterval();
        this.trackDelta = entity.type().trackDeltas();
        this.lastSectionKey = entity.sectionKey();
        this.baseX = entity.trackingX();
        this.baseY = entity.trackingY();
        this.baseZ = entity.trackingZ();
        this.lastVx = entity.vx();
        this.lastVy = entity.vy();
        this.lastVz = entity.vz();
        this.yRotp = angle(entity.yRot());
        this.xRotp = angle(entity.xRot());
        this.yHeadRotp = angle(entity.yHeadRot());
        this.wasOnGround = entity.onGround();
        this.trackedDataValues = entity.entityData().nonDefaultValues();
    }

    /**
     * Paper(모스라이즈) NearbyPlayers 의 "그 청크 주변 플레이어" 표지: 청크 (cx, cz) 가 시야(청크) 안에 드는 플레이어 번호 집합과 청크 자체.
     * 같은 값이면 Paper 추적기가 다시 보지 않는 상태다.
     */
    public static long nearbyKey(int cx, int cz, Iterable<Player> players, java.util.function.ToIntFunction<Player> viewDistance) {
        int[] ids = new int[8];
        int n = 0;
        for (Player p : players) {
            if (p.isDisconnected()) continue;
            var c = p.chunkPos();
            if (Math.max(Math.abs(c.x() - cx), Math.abs(c.z() - cz)) > viewDistance.applyAsInt(p)) continue;
            if (n == ids.length) ids = java.util.Arrays.copyOf(ids, n * 2);
            ids[n++] = p.entityId();
        }
        java.util.Arrays.sort(ids, 0, n);
        long h = ((long) cx << 32) ^ (cz & 0xFFFFFFFFL);
        for (int i = 0; i < n; i++) h = (h ^ ids[i]) * 0x9E3779B97F4A7C15L;
        return h ^ n;
    }

    /** Mth.packDegrees: floor(deg * 256 / 360) 를 바이트로 감는다(바뀌었는지 비교도 감긴 값으로). */
    static int angle(float deg) { return (byte) Entity.floor(deg * 256.0F / 360.0F); }

    public Entity entity() { return entity; }

    public boolean isSeenBy(Player p) { return seenBy.containsKey(p); }

    /** 저장소에 줄이 있는 보는 사람마다 bits[줄 × words + w] 에 bit 를 켠다(구역의 보임 거울). */
    void markViewers(EntityStore store, long[] bits, int w, int words, long bit) {
        for (Player p : seenBy.keySet()) {
            int slot = store.slotOf(p);
            if (slot >= 0) bits[slot * words + w] |= bit;
        }
    }

    public int seenByCount() { return seenBy.size(); }

    /** 높이 추적 거리(블록), -1 = 따지지 않음(기본). */
    public void setVerticalRange(int rangeY) {
        if (this.rangeY == rangeY) return;
        this.rangeY = rangeY;
        EntityStore.viewChanged(entity, null);
    }

    public int verticalRange() { return rangeY; }

    /** 추적 거리(블록, 방송 비율 적용). */
    public int range() { return range; }

    /** 추적 거리를 바꾼다(플러그인). 보임은 부른 쪽이 {@link #updatePlayers} 로 다시 정한다. */
    public void setRange(int range) {
        this.range = range;
        EntityStore.viewChanged(entity, null);
    }

    /** 갱신 간격을 바꾼다(플러그인, 1 이상). */
    public void setUpdateInterval(int ticks) { this.updateInterval = ticks; }

    /** 보는 사람마다(엔티티를 다른 레벨로 옮길 때 그 레벨 색인에 올린다). */
    public void forEachViewer(java.util.function.Consumer<Player> out) {
        for (Player p : seenBy.keySet()) out.accept(p);
    }

    // ------------------------------------------------------------------ 보임(TrackedEntity.updatePlayer)

    public void updatePlayers(Iterable<Player> players, Viewers v) {
        for (Player p : players) updatePlayer(p, v);
    }

    /** 지금 자리·청크·규칙으로 p 에게 보여야 하는가(붙잡기는 뺀다). */
    public boolean visibleTo(Player p, Viewers v) {
        double dx = p.x() - entity.x(), dz = p.z() - entity.z();
        double r = Math.min(range, v.viewDistance(p) * 16);
        // chunkUntracked: 죽고 20틱 뒤 ChunkMap 에서 빠진 플레이어는 리스폰까지 아무것도 보지 않는다
        if (rangeY >= 0 && Math.abs(p.y() - entity.y()) > rangeY) return false;
        return !p.chunkUntracked() && dx * dx + dz * dz <= r * r && entity.broadcastToPlayer(p) && v.chunkTracked(p, entity.chunkX(), entity.chunkZ())
                && org.domi.furnace.server.entity.view.EntityViewRules.canSee(p, entity.uuid());   // 플러그인 숨기기(규칙이 없으면 바로 참)
    }

    /** 보임을 다시 정한다. 끝난 뒤 p 가 이 엔티티를 보는가(seenBy 에 있는가)를 돌려준다. */
    public boolean updatePlayer(Player p, Viewers v) {
        if (p.isDisconnected()) {
            if (seenBy.remove(p) != null) {
                publish(p);
                untracked(p);
            }
            return false;
        }
        if (visibleTo(p, v)) {
            if (!seenBy.containsKey(p)) {
                if (v.held(p, entity)) return false;
                seenBy.put(p, 0);
                publish(p);
                v.startedSeeing(p, entity);
                addPairing(p);
            } else {
                seenBy.put(p, 0);
            }
            return true;
        } else if (seenBy.remove(p) != null) {
            publish(p);
            removePairing(p);
        }
        return false;
    }

    /**
     * region 이 매 틱: 이 region 에 없는 보는 사람(다른 region 으로 넘겨졌거나 나감)을 grace 틱 뒤 뺀다. 나간 사람에게는 보내지 않는다.
     */
    public void dropAbsent(java.util.function.Predicate<Player> present, int graceTicks) {
        int before = seenBy.size();
        for (Iterator<Map.Entry<Player, Integer>> it = seenBy.entrySet().iterator(); it.hasNext(); ) {
            var e = it.next();
            Player p = e.getKey();
            if (p.isDisconnected()) {
                it.remove();
                untracked(p);
            } else if (present.test(p)) {
                e.setValue(0);
            } else if (e.getValue() + 1 >= graceTicks) {
                it.remove();
                p.send(new RemoveEntities(List.of(entity.id())));
                stoppedSeeing(p);
            } else {
                e.setValue(e.getValue() + 1);
            }
        }
        if (seenBy.size() != before) publish(null);
    }

    /** 엔티티가 없어졌다(broadcastRemoved) — 보는 사람 모두에게 지운다. */
    public void broadcastRemoved() {
        for (Player p : seenBy.keySet()) {
            if (p.isDisconnected()) continue;
            p.send(new RemoveEntities(List.of(entity.id())));
            stoppedSeeing(p);
        }
        seenBy.clear();
        publish(null);
    }

    /** 바닐라 TrackedEntity.broadcastRemoved 그대로: 보는 사람 모두에게 지우되 seenBy 는 그대로 둔다(다시 보이게 하지 않는다). */
    public void sendRemovedKeepViewers() {
        for (Player p : seenBy.keySet()) {
            if (p.isDisconnected()) continue;
            removePairing(p);
        }
    }

    public void removePlayer(Player p) {
        if (seenBy.remove(p) != null) {
            publish(p);
            removePairing(p);
        }
    }

    /** 보는 사람 목록 사본(플러그인 모습 규칙이 바뀌어 다시 스폰할 때). */
    public List<Player> viewersSnapshot() { return new ArrayList<>(seenBy.keySet()); }

    /** 보는 사람 사본(바닐라 seenBy) — 아무 스레드. 주인 스레드의 마지막 변경까지 보인다. */
    public List<Player> viewersAnyThread() { return List.of(viewers); }

    /** seenBy 가 바뀌었다(p 하나 — 끝에 붙었거나 빠졌다, 여럿이면 null) — 사본과 구역의 보임 거울을 맞춘다. */
    private void publish(Player p) {
        Player[] cur = viewers, next;
        boolean added = p != null && seenBy.containsKey(p);
        if (p == null || seenBy.size() != cur.length + (added ? 1 : -1)) {   // 여럿이 바뀌는 도중에 처리기가 하나를 더 바꾼 때도 통째로
            next = seenBy.keySet().toArray(new Player[0]);
        } else if (added) {
            next = java.util.Arrays.copyOf(cur, cur.length + 1);
            next[cur.length] = p;
        } else {
            next = new Player[cur.length - 1];
            int i = 0;
            while (cur[i] != p) i++;
            System.arraycopy(cur, 0, next, 0, i);
            System.arraycopy(cur, i + 1, next, i, next.length - i);
        }
        viewers = next;
        EntityStore.viewChanged(entity, p);
    }

    /** 패킷 없이 보는 사람에서 뺀다(차원 이동 — 지우라는 패킷은 {@link Player#takeLeftBehind} 로 나간다). 보고 있었으면 참. */
    public boolean forgetPlayer(Player p) {
        if (seenBy.remove(p) == null) return false;
        publish(p);
        stoppedSeeing(p);
        return true;
    }

    /** addPairing: 스폰 묶음(add_entity, 데이터, 속도). */
    private void addPairing(Player p) {
        p.flushGathered();   // 처리기가 이 연결에 바로 쓰는 것보다 앞에
        // Paper TrackedEntity.updatePlayer: PlayerTrackEntityEvent 가 취소되면 보는 사람 목록에는 있되 스폰 묶음을 보내지 않는다
        if (entity.level() != null && !entity.level().gameEvents().playerTrackEntity(p, entity)) return;
        sendPairing(p);
    }

    /** Entity.stopSeenByPlayer: 플러그인 PlayerUntrackEntityEvent 와 종류별 뒤처리(보스 막대). */
    private void stoppedSeeing(Player p) {
        untracked(p);
        entity.onStopSeenBy(p);
    }

    private void untracked(Player p) {
        p.flushGathered();
        if (entity.level() != null) entity.level().gameEvents().playerUntrackEntity(p, entity);
    }

    /** ServerEntity.addPairing 의 보내기(플러그인이 직접 부를 때 — 보는 사람 목록·사건은 건드리지 않는다): 묶음 하나로 보내고 보기 시작을 알린다. */
    public void sendPairing(Player p) {
        p.sendBundle(pairingPackets());   // ServerEntity.addPairing: ClientboundBundlePacket — 한 작업으로 써서 다른 패킷이 끼지 않는다
        entity.onStartSeenBy(p);
    }

    /** ServerEntity.removePairing(플러그인이 직접 부를 때 — 보는 사람 목록은 건드리지 않는다). */
    public void sendUnpairing(Player p) { removePairing(p); }

    /** 마지막으로 보낸 값 {baseX, baseY, baseZ, 속도 x, y, z, yRotp, xRotp, yHeadRotp}(ServerEntity.getPositionBase·getLastSent*). 주인 스레드. */
    public double[] sentState() { return new double[] {baseX, baseY, baseZ, lastVx, lastVy, lastVz, yRotp, xRotp, yHeadRotp}; }

    /** ServerEntity.sendPairingData: 스폰 묶음의 패킷들(보는 사람과 상관없음). 주인 스레드. */
    public List<Packet> pairingPackets() {
        List<Packet> list = new ArrayList<>(4);
        double sx = entity.spawnX(baseX), sy = entity.spawnY(baseY), sz = entity.spawnZ(baseZ);   // 걸린 엔티티는 붙은 블록 자리
        Packet custom = entity.customSpawnPacket(sx, sy, sz);
        list.add(custom != null ? custom : new AddEntity(entity.id(), entity.uuid(), entity.type().id(), sx, sy, sz, xRotp, yRotp, yHeadRotp,
                entity.spawnData(), lastVx, lastVy, lastVz));
        if (trackedDataValues != null) list.add(new SetEntityData(entity.id(), trackedDataValues));
        if (entity instanceof LivingEntity le) {
            var syncable = le.attributes().syncable();
            if (!syncable.isEmpty()) list.add(new org.domi.furnace.server.net.protocol.play.UpdateAttributes(entity.id(), syncable));
        }
        if (trackDelta && !(entity instanceof LivingEntity)) list.add(new SetEntityMotion(entity.id(), lastVx, lastVy, lastVz));   // 살아 있는 것이 아니면
        if (entity instanceof LivingEntity le) {
            java.util.List<org.domi.furnace.server.net.protocol.play.SetEquipment.Entry> eq = new ArrayList<>();
            for (EquipmentSlot slot : EquipmentSlot.values()) {
                ItemStack st = le.getItemBySlot(slot);
                if (!st.isEmpty()) eq.add(new org.domi.furnace.server.net.protocol.play.SetEquipment.Entry(slot, st));
            }
            if (!eq.isEmpty()) list.add(new org.domi.furnace.server.net.protocol.play.SetEquipment(entity.id(),
                    eq));
        }
        if (entity.isVehicle()) list.add(org.domi.furnace.server.net.protocol.play.SetPassengers.of(entity));
        if (entity.isPassenger()) list.add(org.domi.furnace.server.net.protocol.play.SetPassengers.of(entity.vehicle()));
        if (entity instanceof Leashable m && m.isLeashed()) list.add(new org.domi.furnace.server.net.protocol.play.SetEntityLink(entity.id(), m.getLeashHolder().id()));   // aqt.addPairing
        return list;
    }

    private void removePairing(Player p) {
        p.send(new RemoveEntities(List.of(entity.id())));
        stoppedSeeing(p);
    }

    /** 보는 사람 모두에게(broadcast). */
    public void broadcast(Packet pkt) {
        for (Player p : viewers) p.send(pkt);   // seenBy 와 같은 사람·같은 순서 — 엔티티마다 사람 수만큼 도는 길이라 연결 목록을 따라가지 않는다
    }

    // ------------------------------------------------------------------ 변화(ServerEntity.sendChanges)

    public void sendChanges() {
        List<Rider> riders = entity.passengers();
        if (riders != lastPassengers && !riders.equals(lastPassengers)) {
            broadcast(org.domi.furnace.server.net.protocol.play.SetPassengers.of(entity));
            for (Rider r : lastPassengers) {   // 내린 플레이어는 연결이 지금 자리로 다시 맞춘다
                if (r instanceof Player p && !riders.contains(p)) p.resyncPosition();
            }
        }
        lastPassengers = riders;
        int mapInterval = entity instanceof ItemFrame f ? f.level().game().i(org.domi.furnace.server.config.game.GameKeys.MAP_FRAME_CURSOR_INTERVAL) : 0;   // Paper maps.item-frame-cursor-update-interval
        if (entity instanceof ItemFrame frame && mapInterval > 0 && tickCount % mapInterval == 0) {   // 액자 속 지도: 보는 사람마다 표식·갱신 패킷
            org.domi.furnace.server.map.MapItems.tickFrame(frame, seenBy.keySet(), entity.level().dayTime());
            sendDirtyEntityData();
        }
        if (tickCount % updateInterval == 0 || entity.hasImpulse || entity.entityData().isDirty()) {
            if (entity.isPassenger()) {   // 탄 것은 회전만 보낸다(위치는 클라이언트가 탈것에 맞춘다)
                int yr = angle(entity.yRot()), xr = angle(entity.xRot());
                if (Math.abs(yr - yRotp) >= 1 || Math.abs(xr - xRotp) >= 1) {
                    broadcast(MoveEntity.rot(entity.id(), (byte) yr, (byte) xr, entity.onGround()));
                    yRotp = yr;
                    xRotp = xr;
                }
                baseX = entity.trackingX();
                baseY = entity.trackingY();
                baseZ = entity.trackingZ();
                sendDirtyEntityData();
                wasRiding = true;
                sendHeadRotation();
                entity.hasImpulse = false;
                tickCount++;
                sendHurtMarked();
                return;
            }
            if (entity instanceof AbstractMinecart cart && cart.getBehavior() instanceof NewMinecartBehavior behavior) {
                sendMinecartSteps(behavior);
                sendHeadRotation();
                entity.hasImpulse = false;
                tickCount++;
                sendHurtMarked();
                return;
            }
            teleportDelay++;
            int yr = angle(entity.yRot()), xr = angle(entity.xRot());
            double px = entity.trackingX(), py = entity.trackingY(), pz = entity.trackingZ();
            double ddx = px - baseX, ddy = py - baseY, ddz = pz - baseZ;
            boolean moved = ddx * ddx + ddy * ddy + ddz * ddz >= 7.6293945E-6F;
            Packet pkt = null;
            boolean sendPos = moved || tickCount % 60 == 0;
            boolean sendRot = Math.abs(yr - yRotp) >= 1 || Math.abs(xr - xRotp) >= 1;
            boolean posSent = false, rotSent = false;
            long ex = encode(px) - encode(baseX), ey = encode(py) - encode(baseY), ez = encode(pz) - encode(baseZ);
            boolean overflow = ex < -32768L || ex > 32767L || ey < -32768L || ey > 32767L || ez < -32768L || ez > 32767L;
            if (entity.requiresPrecisePosition || overflow || teleportDelay > 400 || wasRiding || wasOnGround != entity.onGround()) {
                wasOnGround = entity.onGround();
                teleportDelay = 0;
                pkt = new EntityPositionSync(entity.id(), px, py, pz, entity.vx(), entity.vy(), entity.vz(), entity.yRot(), entity.xRot(), entity.onGround());
                posSent = rotSent = true;
            } else if ((!sendPos || !sendRot) && !(entity instanceof AbstractArrow)) {   // 화살은 늘 위치와 회전을 함께
                if (sendPos) {
                    pkt = MoveEntity.pos(entity.id(), (short) ex, (short) ey, (short) ez, entity.onGround());
                    posSent = true;
                } else if (sendRot) {
                    pkt = MoveEntity.rot(entity.id(), (byte) yr, (byte) xr, entity.onGround());
                    rotSent = true;
                }
            } else {
                pkt = MoveEntity.posRot(entity.id(), (short) ex, (short) ey, (short) ez, (byte) yr, (byte) xr, entity.onGround());
                posSent = rotSent = true;
            }
            if (entity.hasImpulse || trackDelta || entity instanceof LivingEntity le && le.isFallFlyingFlag()) {   // 1.21.4: 첫 틱에도
                double vx = entity.vx(), vy = entity.vy(), vz = entity.vz();
                double mx = vx - lastVx, my = vy - lastVy, mz = vz - lastVz;
                double d = mx * mx + my * my + mz * mz;
                if (d > 1.0E-7 || d > 0.0 && vx * vx + vy * vy + vz * vz == 0.0) {
                    lastVx = vx;
                    lastVy = vy;
                    lastVz = vz;
                    broadcast(new SetEntityMotion(entity.id(), vx, vy, vz));
                }
            }
            if (pkt != null) broadcast(pkt);
            sendDirtyEntityData();
            if (posSent) {
                baseX = px;
                baseY = py;
                baseZ = pz;
            }
            if (rotSent) {
                yRotp = yr;
                xRotp = xr;
            }
            wasRiding = false;
            sendHeadRotation();
            entity.hasImpulse = false;
        }
        tickCount++;
        sendHurtMarked();
    }

    /** ServerEntity.handleMinecartPosRot: 새 광산 수레는 이동·속도 패킷 대신 모인 걸음을 보낸다. */
    private void sendMinecartSteps(NewMinecartBehavior behavior) {
        sendDirtyEntityData();
        int yr = angle(entity.yRot()), xr = angle(entity.xRot());
        double px = entity.x(), py = entity.y(), pz = entity.z();
        if (behavior.lerpSteps.isEmpty()) {
            double ddx = px - baseX, ddy = py - baseY, ddz = pz - baseZ;
            boolean moved = ddx * ddx + ddy * ddy + ddz * ddz >= 7.6293945E-6F || tickCount % 60 == 0;
            double mx = entity.vx() - lastVx, my = entity.vy() - lastVy, mz = entity.vz() - lastVz;
            if (moved || Math.abs(yr - yRotp) >= 1 || Math.abs(xr - xRotp) >= 1 || mx * mx + my * my + mz * mz > 1.0E-7) {
                broadcast(new MoveMinecart(entity.id(), List.of(new MoveMinecart.Step(new Vec3(px, py, pz),
                        new Vec3(entity.vx(), entity.vy(), entity.vz()), entity.yRot(), entity.xRot(), 1.0F))));
            }
        } else {
            broadcast(new MoveMinecart(entity.id(), List.copyOf(behavior.lerpSteps)));
            behavior.lerpSteps.clear();
        }
        yRotp = yr;
        xRotp = xr;
        baseX = px;
        baseY = py;
        baseZ = pz;
    }

    private void sendHeadRotation() {
        int yh = angle(entity.yHeadRot());
        if (Math.abs(yh - yHeadRotp) >= 1) {
            broadcast(new RotateHead(entity.id(), (byte) yh));
            yHeadRotp = yh;
        }
    }

    private void sendHurtMarked() {
        if (entity.hurtMarked) {
            entity.hurtMarked = false;
            broadcast(new SetEntityMotion(entity.id(), entity.vx(), entity.vy(), entity.vz()));
        }
    }

    private void sendDirtyEntityData() {
        List<SetEntityData.Item> dirty = entity.entityData().packDirty();
        if (dirty != null) {
            trackedDataValues = entity.entityData().nonDefaultValues();
            broadcast(new SetEntityData(entity.id(), dirty));
        }
        if (entity instanceof LivingEntity le) {
            var changed = le.attributes().takeDirty();
            if (!changed.isEmpty()) broadcast(new org.domi.furnace.server.net.protocol.play.UpdateAttributes(entity.id(), changed));
        }
    }

    /** VecDeltaCodec.encode: Math.round(v * 4096). */
    static long encode(double v) { return Math.round(v * 4096.0); }
}

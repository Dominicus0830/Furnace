package org.domi.furnace.compat.nms;

import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerPlayerConnection;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.domi.furnace.api.internal.Internals;
import org.domi.furnace.compat.CompatInternals;

/**
 * 엔티티 추적 3단계(E3, 2026-12-18): {@code ChunkMap$TrackedEntity.serverEntity} — 껍데기 {@code ServerEntity}(Paper 몸통)의 하위 클래스로
 * 공개 메서드를 덮어 서버 추적기를 비춘다. 두 번째 추적 상태를 두지 않는다.
 * <ul>
 * <li>{@code sendPairingData}: 서버 추적기의 스폰 묶음(몹·물건은 {@code EntityTracker#pairingPackets}, 플레이어는 {@code Region#playerPairing})을
 *     API 패킷을 거쳐 NMS 패킷으로 바꿔 소비자에게 넘긴다.</li>
 * <li>{@code addPairing}·{@code removePairing}: 그 플레이어에게 스폰 묶음·지우기를 보낸다(보는 사람 목록은 그대로 — 바닐라와 같다).</li>
 * <li>{@code sendChanges}: 바뀐 위치·회전·데이터를 지금 보낸다. {@code getPositionBase}·{@code getLastSent*}: 서버 추적기가 마지막으로 보낸 값.</li>
 * </ul>
 * 몹·물건은 그 엔티티를 가진 스레드에서 돈다({@link NmsEntities#call}). 플레이어 대상은 아무 스레드(바꾸기는 서버가 주인 스레드로 넘긴다).
 * 엔티티마다 하나(같은 객체).
 */
public final class NmsServerEntity extends net.minecraft.server.level.ServerEntity {

    /** 엔티티 자신의 칸(값이 엔티티를 붙들고, 엔티티의 해시는 월드에 들어가며 바뀌어 전역 약한 맵에 두면 영영 안 지워진다). */
    private static final String VIEW = "view:serverEntity";

    private final ServerLevel level;
    private final Entity entity;

    private NmsServerEntity(ServerLevel level, Entity entity, Consumer<Packet<?>> broadcast, Set<ServerPlayerConnection> seenBy) {
        super(level, entity, NmsEntityTypeFields.updateInterval(entity.getType()),
                CompatInternals.get().entityTrackDeltas(entity.getType().furnaceKey().toString()), broadcast, (packet, ignored) -> {
                    for (var c : seenBy) {
                        if (c instanceof net.minecraft.server.network.ServerGamePacketListenerImpl l && !ignored.contains(l.player.getUUID())) l.send(packet);
                    }   // Paper TrackedEntity.broadcastIgnorePlayers
                }, seenBy);
        this.level = level;
        this.entity = entity;
    }

    /**
     * 그 엔티티의 ServerEntity(처음이면 만든다). broadcast·seenBy 는 추적 보기의 것. 부모 생성자(Paper 몸통)가 엔티티의 자리·회전·데이터를 읽으므로
     * 처음 만들기는 NMS 엔티티 읽기 규칙을 따른다({@link NmsEntities#call} — 주인 스레드면 바로, 틱 스레드가 아니면 넘겨 기다림). 그 뒤로는 같은 객체.
     */
    public static NmsServerEntity of(ServerLevel level, Entity entity, Consumer<Packet<?>> broadcast, Set<ServerPlayerConnection> seenBy) {
        if (entity.furnacePaperValue(VIEW) instanceof NmsServerEntity s) return s;
        var handle = entity.furnaceHandleOrNull();
        NmsServerEntity made = handle == null || entity instanceof ServerPlayer ? new NmsServerEntity(level, entity, broadcast, seenBy)   // 플레이어 읽기는 아무 스레드
                : NmsEntities.call(level.getWorld().furnaceHandle(), handle, "ChunkMap$TrackedEntity#serverEntity", () -> new NmsServerEntity(level, entity, broadcast, seenBy));
        return entity.furnacePaperValue(VIEW, () -> made);   // 그 사이 다른 스레드가 만들었으면 그것 — 하나만 쓴다
    }

    /** 몹·물건은 엔티티를 가진 스레드에서, 플레이어 대상은 바로(서버가 관찰자·대상 주인 스레드로 넘긴다 — 플레이어 공개 값은 아무 스레드). */
    private <T> T onOwner(String what, java.util.function.Supplier<T> task) {
        var handle = entity.furnaceHandleOrNull();
        if (handle == null) return null;   // 월드 밖 — 추적 표에 없다
        if (entity instanceof ServerPlayer) return task.get();
        return NmsEntities.call(level.getWorld().furnaceHandle(), handle, what, task);
    }

    private void edit(ServerPlayer viewer, int op, String what) {
        var handle = entity.furnaceHandleOrNull();
        if (handle == null) return;
        org.domi.furnace.api.entity.Player v = null;
        if (viewer != null) {
            if (viewer == entity || !(viewer.furnaceHandleOrNull() instanceof org.domi.furnace.api.entity.Player vp)) return;
            v = vp;
        }
        org.domi.furnace.api.entity.Player fv = v;
        onOwner(what, () -> {
            CompatInternals.get().trackerEdit(handle, fv, op);
            return null;
        });
    }

    @Override
    public void sendChanges() { edit(null, Internals.TRACKER_SEND_CHANGES, "ServerEntity#sendChanges"); }

    @Override
    public void removePairing(ServerPlayer player) { edit(player, Internals.TRACKER_REMOVE_PAIRING, "ServerEntity#removePairing"); }

    @Override
    public void addPairing(ServerPlayer player) { edit(player, Internals.TRACKER_ADD_PAIRING, "ServerEntity#addPairing"); }

    @Override
    @SuppressWarnings("unchecked")
    public void sendPairingData(ServerPlayer player, Consumer<Packet<ClientGamePacketListener>> consumer) {
        var handle = entity.furnaceHandleOrNull();
        if (handle == null) return;
        List<org.domi.furnace.api.packet.ClientboundPacket> packets = onOwner("ServerEntity#sendPairingData", () -> CompatInternals.get().trackerPairing(handle));
        if (packets == null) return;
        for (var p : packets) consumer.accept((Packet<ClientGamePacketListener>) PacketDelivery.fromFurnace(p));
    }

    private double[] sent() {
        var handle = entity.furnaceHandleOrNull();
        return handle == null ? null : onOwner("ServerEntity#getLastSent", () -> CompatInternals.get().trackerSentState(handle));
    }

    /** 바닐라: 마지막으로 보낸 자리. 추적하지 않으면 지금 자리. */
    @Override
    public Vec3 getPositionBase() {
        double[] s = sent();
        return s == null ? entity.position() : new Vec3(s[0], s[1], s[2]);
    }

    @Override
    public Vec3 getLastSentMovement() {
        double[] s = sent();
        return s == null ? entity.getDeltaMovement() : new Vec3(s[3], s[4], s[5]);
    }

    @Override
    public float getLastSentXRot() {
        double[] s = sent();
        return s == null ? entity.getXRot() : (float) s[7];
    }

    @Override
    public float getLastSentYRot() {
        double[] s = sent();
        return s == null ? entity.getYRot() : (float) s[6];
    }

    @Override
    public float getLastSentYHeadRot() {
        double[] s = sent();
        return s == null ? entity.getYHeadRot() : (float) s[8];
    }
}

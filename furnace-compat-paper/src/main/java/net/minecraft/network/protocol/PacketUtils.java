package net.minecraft.network.protocol;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.atomic.AtomicLong;
import net.minecraft.network.PacketListener;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.RunningOnDifferentThreadException;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.util.thread.BlockableEventLoop;
import org.domi.furnace.compat.CompatInternals;
import org.domi.furnace.compat.nms.NmsServerFields;

/**
 * 패킷 처리 스레드 도우미(Mojang 이름 shim, 2026-12-23). Paper 와 달리 "그 스레드"가 하나가 아니다: 플레이어의 접속 처리자면 그 플레이어를 지금 가진
 * 지역 스레드가 기준이고, 아니면 받은 실행기의 스레드다. 넘긴 일은 Paper 순서대로 {@code packetProcessing} 에 넣고 처리하고 센 뒤 뺀다.
 */
public class PacketUtils {

    /** 플러그인이 넘겨 처리 중인 패킷의 처리자. 지역이 여럿이라 맨 위가 아니라 넣은 것을 뺀다. */
    public static final ConcurrentLinkedDeque<PacketListener> packetProcessing = new ConcurrentLinkedDeque<>();

    static final AtomicLong totalMainThreadPacketsProcessed = new AtomicLong();

    public PacketUtils() {}

    /** 서버가 처리한 플레이 패킷 + 여기를 거쳐 넘긴 패킷. */
    public static long getTotalProcessedPackets() {
        return CompatInternals.get().playPacketsProcessed() + totalMainThreadPacketsProcessed.get();
    }

    public static List<PacketListener> getCurrentPacketProcessors() { return new ArrayList<>(packetProcessing); }

    public static <T extends PacketListener> void ensureRunningOnSameThread(Packet<T> packet, T listener, ServerLevel world)
            throws RunningOnDifferentThreadException {
        ensureRunningOnSameThread(packet, listener, (BlockableEventLoop<?>) world.getServer());
    }

    public static <T extends PacketListener> void ensureRunningOnSameThread(Packet<T> packet, T listener, BlockableEventLoop<?> executor)
            throws RunningOnDifferentThreadException {
        var player = executor instanceof MinecraftServer && listener instanceof ServerGamePacketListenerImpl l ? l.furnacePlayer() : null;
        if (player != null) {
            if (ownsNow(player)) return;
            player.entityScheduler().execute(() -> process(packet, listener), null, 0);   // 떠났으면 버려진다
        } else {
            if (executor.isSameThread()) return;
            executor.execute(() -> process(packet, listener));   // executeIfPossible 과 같다
        }
        throw RunningOnDifferentThreadException.RUNNING_ON_DIFFERENT_THREAD;
    }

    /** 그 플레이어가 지금 있는 청크를 가진 지역 스레드인가(서버의 플레이어 핸들은 {@code isOwnedByCurrentThread} 를 답하지 않는다). */
    private static boolean ownsNow(org.domi.furnace.api.entity.Player player) {
        var at = player.location();
        return org.domi.furnace.compat.nms.NmsChunks.bridge().ownsChunk(player.world(), at.blockX() >> 4, at.blockZ() >> 4);
    }

    private static final org.slf4j.Logger LOGGER = org.slf4j.LoggerFactory.getLogger(PacketUtils.class);

    private static <T extends PacketListener> void process(Packet<T> packet, T listener) {
        packetProcessing.push(listener);
        try {
            if (listener instanceof ServerGamePacketListenerImpl l && NmsServerFields.processedDisconnect(l)) return;
            if (!listener.isAcceptingMessages()) {
                LOGGER.debug("Ignoring packet due to disconnection: {}", packet);
                return;
            }
            try {
                packet.handle(listener);
            } catch (RunningOnDifferentThreadException moved) {
                // 처리자가 다시 넘겼다
            } catch (Exception e) {
                if (listener.shouldPropagateHandlingExceptions()) throw e;
                LOGGER.error("Failed to handle packet {}, suppressing error", packet, e);
            }
        } finally {
            totalMainThreadPacketsProcessed.getAndIncrement();
            packetProcessing.removeFirstOccurrence(listener);
        }
    }
}

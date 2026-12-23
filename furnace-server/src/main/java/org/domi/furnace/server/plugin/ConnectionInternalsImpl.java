// api.internal.ConnectionInternals 의 서버 쪽 구현(호환 어댑터 전용 다리) — 접속 하나의 네트워크 스레드와 패킷 걸개.
package org.domi.furnace.server.plugin;

import io.netty.channel.Channel;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.RejectedExecutionException;
import org.domi.furnace.api.internal.ConnectionInternals;
import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.ServerboundPacket;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.net.PacketTaps;
import org.domi.furnace.server.plugin.packet.ConnectionTap;
import org.domi.furnace.server.plugin.packet.PacketServiceImpl;

final class ConnectionInternalsImpl implements ConnectionInternals {

    private final PacketServiceImpl packets;
    private final Player player;
    private final Channel channel;

    ConnectionInternalsImpl(PacketServiceImpl packets, Player player) {
        this.packets = packets;
        this.player = player;
        this.channel = player.channel();
    }

    @Override
    public boolean inNetworkThread() { return channel.eventLoop().inEventLoop(); }

    @Override
    public void execute(Runnable task) {
        Objects.requireNonNull(task, "task");
        try {
            channel.eventLoop().execute(() -> PacketTaps.runCollecting(channel, task));
        } catch (RejectedExecutionException closed) {
            // 서버가 꺼져 루프가 끝났다 — 끊긴 접속이라 할 일이 없다
        }
    }

    @Override
    public Object channel() { return channel; }

    @Override
    public void tap(Tap tap) { packets.connectionTap(player, tap == null ? null : new Adapter(tap)); }

    @Override
    public void sendPastTap(ClientboundPacket packet) { player.send(packets.encodePastTap(packet)); }

    @Override
    public void sendBundlePastTap(List<? extends ClientboundPacket> list) { player.sendBundle(packets.encodeBundlePastTap(list)); }

    private record View(ConnectionTap.Item item) implements BundleItem {
        @Override
        public ClientboundPacket packet() { return item.value(); }
    }

    private record Adapter(Tap tap) implements ConnectionTap {
        @Override
        public boolean wantsOutbound(PacketType<?> type) { return tap.wantsOutbound(type); }

        @Override
        public boolean wantsInbound(PacketType<?> type) { return tap.wantsInbound(type); }

        @Override
        public ClientboundPacket outbound(ClientboundPacket packet, byte[] body) { return tap.outbound(packet, body); }

        @Override
        public List<?> outboundBundle(List<Item> items) {
            List<BundleItem> views = new ArrayList<>(items.size());
            for (Item i : items) views.add(new View(i));
            List<?> out = tap.outboundBundle(views);
            if (out == null) return null;
            List<Object> back = new ArrayList<>(out.size());
            for (Object o : out) back.add(o instanceof View v ? v.item() : o);
            return back;
        }

        @Override
        public ServerboundPacket inbound(ServerboundPacket packet) { return tap.inbound(packet); }
    }
}

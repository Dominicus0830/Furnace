package org.domi.furnace.api.internal;

import java.util.List;
import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.ServerboundPacket;

/**
 * <b>호환 어댑터 전용</b>: 접속 하나의 네트워크 스레드와 패킷 길에 닿는 다리. 불안정하다.
 *
 * <p>Paper 플러그인은 접속의 netty 파이프라인에 처리기를 달아 그 플레이어의 모든 패킷을 보고 바꾸고 버린다. 어떤 종류를 볼지는 미리 알 수 없으므로
 * 종류별 구독({@code PacketService.listen})이 아니라 접속 하나에 걸개({@link Tap})를 건다. 걸개가 없는 접속은 아무 비용도 내지 않는다.
 */
public interface ConnectionInternals {

    /** 지금 스레드가 이 접속의 네트워크 스레드인가. */
    boolean inNetworkThread();

    /**
     * 이 접속의 네트워크 스레드 줄 끝에서 돌린다. 작업 안에서 이 플레이어에게 보낸 패킷은 작업이 끝난 자리에서 바로 나간다
     * (줄 끝으로 다시 가면 그 사이 줄 선 패킷보다 늦어진다). 접속이 끝났으면 버린다.
     */
    void execute(Runnable task);

    /** 이 접속의 진짜 채널({@code io.netty.channel.Channel}). 직접 쓰지 말고 {@link Internals#onChannelOpen} 에서 붙여 둔 것을 찾는 데만 쓴다. */
    default Object channel() { throw new UnsupportedOperationException("channel"); }

    /** 걸개를 건다(하나뿐 — 새로 걸면 앞의 것을 갈아 끼운다). null 이면 뗀다. 아무 스레드. */
    void tap(Tap tap);

    /** 걸개를 거치지 않고 보낸다(이미 처리기를 지난 패킷). 패킷 리스너는 그대로 본다. */
    void sendPastTap(ClientboundPacket packet);

    /** {@link #sendPastTap} 과 같고 번들 하나로 보낸다. */
    void sendBundlePastTap(List<? extends ClientboundPacket> packets);

    /** 접속 하나의 패킷 걸개. 모든 메서드는 그 접속의 네트워크 스레드에서 패킷 순서대로 불린다. */
    interface Tap {

        /** 보내는 이 종류를 볼 것인가. 거짓이면 서버는 그 패킷을 풀지 않는다. */
        boolean wantsOutbound(PacketType<?> type);

        /** 받는 이 종류를 볼 것인가. */
        boolean wantsInbound(PacketType<?> type);

        /**
         * 서버가 보내는 패킷 하나(패킷 리스너를 모두 지난 뒤, 바이트가 되기 직전).
         *
         * @return 같은 객체면 손대지 않음, null 이면 버림, 다른 객체면(종류가 달라도 된다) 대신 보낼 것
         */
        ClientboundPacket outbound(ClientboundPacket packet);

        /** {@link #outbound(ClientboundPacket)} 와 같다. body 는 이미 써 둔 본문(id 빼고, 고치지 말 것) — 없으면 null. */
        default ClientboundPacket outbound(ClientboundPacket packet, byte[] body) { return outbound(packet); }

        /**
         * 서버가 보내는 번들 하나. 풀 수 없거나 보지 않는 종류는 {@link BundleItem#packet} 이 null 이다.
         *
         * @return 보낼 순서대로 {@link BundleItem}(손대지 않은 것)이나 {@link ClientboundPacket}(바꾸거나 더한 것). 비었거나 null 이면 번들을 버린다
         */
        List<?> outboundBundle(List<BundleItem> items);

        /**
         * 클라이언트가 보낸 패킷 하나(패킷 리스너보다 먼저, 서버가 처리하기 전).
         *
         * @return 같은 객체면 손대지 않음, null 이면 버림, 다른 객체면 대신 처리할 것
         */
        ServerboundPacket inbound(ServerboundPacket packet);
    }

    /** 번들 안의 패킷 하나. */
    interface BundleItem {

        /** 풀어낸 값. 풀 수 없거나 걸개가 보지 않는 종류면 null. */
        ClientboundPacket packet();
    }
}

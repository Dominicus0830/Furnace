// 설정 단계로 되돌린 연결의 문: 옛 플레이어 객체가 channel.write 로 보내는 play 패킷을 버린다(클라이언트는 이미 설정 단계라 받으면 끊는다).
// 연결 처리기 뒤(파이프라인 끝)에 달아, 처리기 자신의 ctx.write 는 지나가지 않는다. 다시 월드에 들어갈 때 뗀다.
package org.domi.furnace.server.net;

import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelOutboundHandlerAdapter;
import io.netty.channel.ChannelPromise;
import io.netty.util.ReferenceCountUtil;

final class ReconfigurationGate extends ChannelOutboundHandlerAdapter {

    static final String NAME = "reconfigurationGate";

    @Override
    public void write(ChannelHandlerContext ctx, Object msg, ChannelPromise promise) {
        ReferenceCountUtil.release(msg);
        promise.trySuccess();   // 버린 것도 "보냄"으로 친다 — 기다리는 쪽(사유 뒤 닫기)이 멈추지 않게
    }
}

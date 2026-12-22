package io.papermc.paper.network;

import io.netty.channel.Channel;

/** Paper: 새 접속의 채널이 만들어진 뒤(처리기가 다 달린 뒤) 불리는 자리. ViaVersion 등이 바이트 처리기를 끼운다. */
public interface ChannelInitializeListener {

    /** 처리기가 다 달린 채널. Furnace 에서는 그 접속의 가상 채널({@link org.domi.furnace.compat.nms.VirtualChannel})이다. */
    void afterInitChannel(Channel channel);
}

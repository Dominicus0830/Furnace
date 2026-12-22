package org.domi.furnace.api.internal;

import org.domi.furnace.api.entity.Player;

/** 호환 어댑터 전용: 접속 통로의 세 순간({@link Internals#onChannelOpen}). 채널은 {@code io.netty.channel.Channel}. 불안정. */
public interface ChannelHook {

    /** 새 접속의 통로가 만들어졌다 — 그 접속의 네트워크 스레드, 핸드셰이크 바이트가 읽히기 전. */
    void opened(Object channel);

    /** 그 접속의 압축이 켜졌다(압축 처리기가 달린 바로 뒤) — 그 접속의 네트워크 스레드. */
    void compressed(Object channel);

    /** 그 접속의 플레이어가 생겨 게임에 들어가려 한다 — 첫 play 패킷(login)을 보내기 전. 들어가는 일을 하는 스레드(네트워크 또는 전역)에서 부른다. */
    void entering(Object channel, Player player);
}

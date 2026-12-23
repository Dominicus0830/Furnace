// 플러그인이 만든 플레이어(docs/compat/plugin-made-player-2026-12-23.md 4장).
package org.domi.furnace.server.entity;

import java.util.UUID;

/**
 * 플러그인이 NMS 로 만든 플레이어의 서버 쪽 객체 — 월드 밖일 때부터 이 클래스다({@link Player#detached}). 서버가 바깥에서 부르는 입구를
 * 가로채 플러그인 객체의 재정의로 보내는 자리다. 접속자가 되면 틱은 {@link #body 플러그인 객체의 tick()} 이 정한다. 진짜 접속자는 이 클래스가 아니다.
 */
public final class DrivenPlayer extends Player {

    DrivenPlayer(int entityId, UUID uuid, String name) {
        super(entityId, uuid, name, null);
    }

    /** 접속자로 넣는다(placeNewPlayer): 통로를 달고 월드 밖 표시를 뗀다. */
    public void attach(io.netty.channel.Channel channel) { bindChannel(channel); }

    private volatile Runnable body;
    private volatile boolean bodyFailed;

    /** 접속자가 된 뒤 region 틱마다 부를 객체의 {@code tick()}(Paper 처럼 {@code doTick} 은 서버가 부르지 않는다). 접속시키기 전에 건다. */
    public void body(Runnable tick) { body = tick; }

    public Runnable body() { return body; }

    /** 틱이 처음 던졌을 때만 참(콘솔에 한 번만 알린다). */
    public boolean firstBodyFailure() {
        if (bodyFailed) return false;
        bodyFailed = true;
        return true;
    }

    @Override
    PlayerVitals newVitals() { return new DrivenVitals(this); }
}

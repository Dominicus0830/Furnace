// 접속하려는 계정(또는 목록 강제 검사 대상)의 화이트리스트 판정을 정할 때 불린다(Paper ProfileWhitelistVerifyEvent). 접속 처리 스레드일 수 있다.
package org.domi.furnace.api.event.server;

import java.util.UUID;
import org.domi.furnace.api.event.Event;
import org.domi.furnace.api.text.Text;

public final class WhitelistVerifyEvent extends Event {

    private final UUID uuid;
    private final String name;
    private final boolean whitelistEnabled, op;
    private boolean whitelisted;
    private Text kickMessage;

    public WhitelistVerifyEvent(UUID uuid, String name, boolean whitelistEnabled, boolean whitelisted, boolean op, Text kickMessage) {
        this.uuid = uuid;
        this.name = name;
        this.whitelistEnabled = whitelistEnabled;
        this.whitelisted = whitelisted;
        this.op = op;
        this.kickMessage = kickMessage;
    }

    public UUID uuid() { return uuid; }

    public String name() { return name; }

    public boolean isWhitelistEnabled() { return whitelistEnabled; }

    public boolean isOp() { return op; }

    public boolean isWhitelisted() { return whitelisted; }

    public void setWhitelisted(boolean whitelisted) { this.whitelisted = whitelisted; }

    /** 막을 때 보일 글(null 이면 기본 문구). */
    public Text kickMessage() { return kickMessage; }

    public void setKickMessage(Text kickMessage) { this.kickMessage = kickMessage; }
}

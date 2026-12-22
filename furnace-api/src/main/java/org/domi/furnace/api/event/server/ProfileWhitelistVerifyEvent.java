// 접속하려는 사람이 화이트리스트에 걸리는지 서버가 정한 뒤, 그 답을 쓰기 전에 불린다. 화이트리스트가 꺼져 있어도 불린다.
// 처리기는 답과 쫓아낼 때의 문구를 바꿀 수 있다. 접속 연결의 네트워크 스레드에서 불린다(PlayerLoginEvent 와 같다).
package org.domi.furnace.api.event.server;

import org.domi.furnace.api.entity.ProfileData;
import org.domi.furnace.api.event.Event;
import org.domi.furnace.api.text.Text;

public final class ProfileWhitelistVerifyEvent extends Event {

    private final ProfileData profile;
    private final boolean whitelistEnabled;
    private final boolean op;
    private boolean whitelisted;
    private Text kickMessage;

    public ProfileWhitelistVerifyEvent(ProfileData profile, boolean whitelistEnabled, boolean whitelisted, boolean op, Text kickMessage) {
        this.profile = profile;
        this.whitelistEnabled = whitelistEnabled;
        this.whitelisted = whitelisted;
        this.op = op;
        this.kickMessage = kickMessage;
    }

    public ProfileData profile() { return profile; }

    /** 서버의 화이트리스트가 켜져 있는가. */
    public boolean isWhitelistEnabled() { return whitelistEnabled; }

    /** OP 인가(OP 는 목록에 없어도 통과한다). */
    public boolean isOp() { return op; }

    /** 들여보낼 것인가. 처음 값은 서버의 답(화이트리스트가 꺼졌거나, OP 이거나, 목록에 있음)이다. */
    public boolean isWhitelisted() { return whitelisted; }

    public void setWhitelisted(boolean whitelisted) { this.whitelisted = whitelisted; }

    /** 안 들여보낼 때의 문구. null 로 바꾸면 서버의 기본 문구다. */
    public Text kickMessage() { return kickMessage; }

    public void kickMessage(Text kickMessage) { this.kickMessage = kickMessage; }
}

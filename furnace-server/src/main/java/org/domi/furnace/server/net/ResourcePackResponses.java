// 리소스 팩 응답(serverbound resource_pack) 해석 — 바닐라 ServerboundResourcePackPacket.Action.
package org.domi.furnace.server.net;

import org.domi.furnace.server.VanillaPort;

@VanillaPort("net.minecraft.network.protocol.game.ServerboundResourcePackPacket")
public final class ResourcePackResponses {
    private ResourcePackResponses() { }

    /** 바닐라 Action 순서: 0 SUCCESSFULLY_LOADED, 1 DECLINED, 2 FAILED_DOWNLOAD, 3 ACCEPTED. */
    public static final int DECLINED = 1;
    public static final int ACCEPTED = 3;
    public static final int ACTION_COUNT = 4;

    /** Action.isTerminal: ACCEPTED 만 중간 상태다. */
    public static boolean isTerminal(int action) {
        return action != ACCEPTED;
    }

    /** 필수 팩을 거절(DECLINED)하면 쫓아낸다 — 바닐라는 이 상태 하나만 본다(다운로드 실패는 그대로 통과). */
    public static boolean kicksRequired(int action, boolean required) {
        return required && action == DECLINED;
    }
}

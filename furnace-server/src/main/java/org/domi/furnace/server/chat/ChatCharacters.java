// 바닐라 채팅 글자 검사 — ServerGamePacketListenerImpl.isChatMessageIllegal + StringUtil.isAllowedChatCharacter.
package org.domi.furnace.server.chat;

import org.domi.furnace.server.VanillaPort;

@VanillaPort({"net.minecraft.server.network.ServerGamePacketListenerImpl", "net.minecraft.util.StringUtil"})
public final class ChatCharacters {

    private ChatCharacters() {}

    /** 바닐라 StringUtil.isAllowedChatCharacter: 구역 기호(167)·제어 글자(32 미만)·삭제(127)가 아니면 허용. */
    public static boolean isAllowedChatCharacter(char c) {
        return c != 167 && c >= ' ' && c != 127;
    }

    /** 바닐라 isChatMessageIllegal: 허용되지 않는 글자가 하나라도 있으면 참(앞에서부터 첫 글자에서 멈춘다). */
    public static boolean isChatMessageIllegal(String s) {
        for (int i = 0; i < s.length(); i++) {
            if (!isAllowedChatCharacter(s.charAt(i))) return true;
        }
        return false;
    }
}

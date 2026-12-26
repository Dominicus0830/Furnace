package net.minecraft.network.chat;

/**
 * 채팅 글 도우미(Mojang 이름 shim) — 지금은 {@code fromMessage} 만 있다. 나머지 멤버는 없다(없는 멤버 — 호출 위치에서 실패).
 */
class ComponentUtils {

    private ComponentUtils() {}

    /** 바닐라 fromMessage: Brigadier 메시지를 글로. 이미 글이면 그대로, 아니면 글자 그대로의 글로. */
    public static Component fromMessage(com.mojang.brigadier.Message message) { return message instanceof Component c ? c : Component.literal(message.getString()); }
}

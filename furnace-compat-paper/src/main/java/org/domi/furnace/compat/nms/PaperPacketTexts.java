package org.domi.furnace.compat.nms;

import net.minecraft.network.chat.Component;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.compat.paper.AdventureBridge;
import org.domi.furnace.compat.paper.BungeeChat;

/** Paper 가 글 패킷에 더한 칸(Adventure 글, Bungee 글)을 바닐라 글보다 먼저 쓰는 규칙. Paper 의 {@code write} 와 같은 차례다. */
public final class PaperPacketTexts {

    private PaperPacketTexts() {}

    public static Text text(Component vanilla, net.kyori.adventure.text.Component adventure, net.md_5.bungee.api.chat.BaseComponent[] components) {
        if (adventure != null) return AdventureBridge.text(adventure);
        if (components != null) return BungeeChat.toText(components);
        return Component.furnace(vanilla);
    }
}

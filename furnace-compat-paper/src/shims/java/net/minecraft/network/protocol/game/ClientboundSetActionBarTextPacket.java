package net.minecraft.network.protocol.game;

import net.minecraft.network.chat.Component;
import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.compat.nms.NmsPacket;
import org.domi.furnace.compat.nms.PaperPacketTexts;

/** 액션 바 글(Mojang 이름, H7c). 공개 필드 둘은 Paper 가 더한 것이다 — 있으면 {@code text} 대신 나간다. */
class ClientboundSetActionBarTextPacket implements NmsPacket {

    private final Component text;
    public net.kyori.adventure.text.Component adventure$text;
    public net.md_5.bungee.api.chat.BaseComponent[] components;

    public ClientboundSetActionBarTextPacket(Component text) { this.text = text; }

    public Component getText() { return text; }

    @Override
    public void write(net.minecraft.network.FriendlyByteBuf buf) { org.domi.furnace.compat.nms.NmsPacketBody.writeBody("game/clientbound/set_action_bar_text", this, buf); }

    @Override
    public ClientboundPacket toFurnace() {
        return new org.domi.furnace.api.packet.clientbound.ClientboundSetActionBarTextPacket(PaperPacketTexts.text(text, adventure$text, components));
    }
}

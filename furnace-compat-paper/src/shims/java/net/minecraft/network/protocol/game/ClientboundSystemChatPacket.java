package net.minecraft.network.protocol.game;

import net.minecraft.network.chat.Component;
import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.compat.nms.NmsPacket;

/** 시스템 채팅(Mojang 이름, H7c). overlay=true 면 액션 바에 뜬다. Paper 처럼 글은 Adventure 글이나 JSON 문자열 가운데 하나다. */
record ClientboundSystemChatPacket implements NmsPacket {

    public ClientboundSystemChatPacket {
        if (adventure$content == null && content == null) {
            throw new IllegalArgumentException("Component adventure$content and String (json) content cannot both be null");
        }
    }

    public ClientboundSystemChatPacket(Component content, boolean overlay) { this(null, Component.Serializer.toJson(content), overlay); }

    public ClientboundSystemChatPacket(net.kyori.adventure.text.Component content, boolean overlay) { this(content, null, overlay); }

    public ClientboundSystemChatPacket(net.md_5.bungee.api.chat.BaseComponent[] content, boolean overlay) {
        this(null, content.length == 1 ? net.md_5.bungee.chat.ComponentSerializer.toString(content[0]) : net.md_5.bungee.chat.ComponentSerializer.toString(content), overlay);
    }

    public ClientboundSystemChatPacket(net.minecraft.network.FriendlyByteBuf buf) { this(null, Component.Serializer.toJson(buf.readComponent()), buf.readBoolean()); }

    /** Paper 처럼 JSON 문자열은 그대로 쓴다. */
    @Override
    public void write(net.minecraft.network.FriendlyByteBuf buf) {
        if (adventure$content != null) {
            org.domi.furnace.compat.nms.NmsPacketBody.writeBody("game/clientbound/system_chat", this, buf);
            return;
        }
        buf.writeUtf(content, 262144);
        buf.writeBoolean(overlay);
    }

    @Override
    public boolean isSkippable() { return true; }

    @Override
    public ClientboundPacket toFurnace() {
        Text text = adventure$content != null ? org.domi.furnace.compat.paper.AdventureBridge.text(adventure$content)
                : Component.furnace(Component.Serializer.fromJson(content));
        return new org.domi.furnace.api.packet.clientbound.ClientboundSystemChatPacket(text, overlay);
    }
}

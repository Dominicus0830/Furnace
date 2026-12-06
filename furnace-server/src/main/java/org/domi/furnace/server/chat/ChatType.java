// 바닐라 ChatType(1.21.1 기본 데이터팩) — 장식 번역 키·매개변수·스타일, 그리고 Bound(타입 + 보낸이 이름 + 대상 이름).
package org.domi.furnace.server.chat;

import io.netty.buffer.ByteBuf;
import org.domi.furnace.server.net.io.Types;
import org.domi.furnace.server.net.io.nbt.NbtWriter;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.VanillaPort;

@VanillaPort("net.minecraft.network.chat.ChatType")
public enum ChatType {
    CHAT("chat", "chat.type.text", Param.SENDER_CONTENT, false),
    SAY_COMMAND("say_command", "chat.type.announcement", Param.SENDER_CONTENT, false),
    MSG_COMMAND_INCOMING("msg_command_incoming", "commands.message.display.incoming", Param.SENDER_CONTENT, true),
    MSG_COMMAND_OUTGOING("msg_command_outgoing", "commands.message.display.outgoing", Param.TARGET_CONTENT, true),
    TEAM_MSG_COMMAND_INCOMING("team_msg_command_incoming", "chat.type.team.text", Param.TARGET_SENDER_CONTENT, false),
    TEAM_MSG_COMMAND_OUTGOING("team_msg_command_outgoing", "chat.type.team.sent", Param.TARGET_SENDER_CONTENT, false),
    EMOTE_COMMAND("emote_command", "chat.type.emote", Param.SENDER_CONTENT, false),
    /** Paper 내장 데이터 팩의 paper:raw — 내용만("%s"). 플러그인 채팅 렌더러가 만든 줄을 서명 채팅으로 보낼 때(Paper ChatProcessor.PAPER_RAW). */
    PAPER_RAW("paper:raw", "%s", Param.CONTENT, false);

    enum Param { SENDER_CONTENT, TARGET_CONTENT, TARGET_SENDER_CONTENT, CONTENT }

    private final String id;
    private final String translationKey;
    private final Param params;
    private final boolean grayItalic;   // incomingDirectMessage·outgoingDirectMessage 장식 스타일

    ChatType(String id, String translationKey, Param params, boolean grayItalic) {
        this.id = id.indexOf(':') < 0 ? "minecraft:" + id : id;
        this.translationKey = translationKey;
        this.params = params;
        this.grayItalic = grayItalic;
    }

    /** 레지스트리 키("minecraft:chat"). */
    public String key() { return id; }

    /** 레지스트리 동기화 순서상의 번호(클라가 RegistryData 로 받은 순서), 지금 레지스트리에 없으면 -1. */
    public int registryIndex() { return RegistrySet.current().indexOf("minecraft:chat_type", id); }

    /** 지금 동기화 레지스트리에 있는가(paper:raw 는 Paper 내장 팩이 켜졌을 때만). */
    public boolean registered() { return registryIndex() >= 0; }

    /** 레지스트리 키("minecraft:chat", 이름공간 없으면 minecraft)로 찾기. 없으면 null. */
    public static ChatType byKey(String key) {
        String k = key.indexOf(':') < 0 ? "minecraft:" + key : key;
        for (ChatType t : values()) if (k.equals(t.id)) return t;
        return null;
    }

    public Bound bind(Text name) { return new Bound(this, name, null); }

    public record Bound(ChatType type, Text name, Text targetName) {
        public Bound withTargetName(Text target) { return new Bound(type, name, target); }

        /** ChatTypeDecoration.decorate — 서버 로그·콘솔 표시용 완성 문장. */
        public Text decorate(Text content) {
            Text target = targetName != null ? targetName : Text.empty();
            Object[] args = switch (type.params) {
                case SENDER_CONTENT -> new Object[]{name, content};
                case TARGET_CONTENT -> new Object[]{target, content};
                case TARGET_SENDER_CONTENT -> new Object[]{target, name, content};
                case CONTENT -> new Object[]{content};
            };
            Text t = Text.translatable(type.translationKey, args);
            if (type.grayItalic) t.color(org.domi.furnace.api.text.NamedTextColor.GRAY).decoration(org.domi.furnace.api.text.TextDecoration.ITALIC, true);
            return t;
        }

        /** 네트워크 형식: holder(레지스트리 참조 = id+1), 이름, 대상(선택). */
        public void write(ByteBuf buf) {
            Types.writeVarInt(buf, type.registryIndex() + 1);
            buf.writeBytes(name.networkNbt());
            buf.writeBoolean(targetName != null);
            if (targetName != null) buf.writeBytes(targetName.networkNbt());
        }
    }
}

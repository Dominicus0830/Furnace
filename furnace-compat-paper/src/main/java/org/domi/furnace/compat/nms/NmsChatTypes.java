package org.domi.furnace.compat.nms;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.chat.ChatType;
import net.minecraft.network.chat.ChatTypeDecoration;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;

/**
 * 채팅 종류 정의 JSON → {@link ChatType}(2026-12-23). Paper 의 DIRECT_CODEC 은 글 꾸밈 코덱(Style.Serializer.CODEC)이 막혀 있어 만들어지지 않는다 —
 * 칸이 몇 개뿐이라 손으로 읽는다({@link NmsJukeboxSongs} 와 같은 까닭). {@code ChatType.bind} 가 이 레지스트리에서 종류를 찾는다.
 */
final class NmsChatTypes {
    private NmsChatTypes() {}

    static ChatType read(JsonObject o) { return new ChatType(decoration(o.getAsJsonObject("chat")), decoration(o.getAsJsonObject("narration"))); }

    private static ChatTypeDecoration decoration(JsonObject o) {
        List<ChatTypeDecoration.Parameter> parameters = new ArrayList<>();
        for (JsonElement p : o.getAsJsonArray("parameters")) parameters.add(ChatTypeDecoration.Parameter.valueOf(p.getAsString().toUpperCase(Locale.ROOT)));
        return new ChatTypeDecoration(o.get("translation_key").getAsString(), List.copyOf(parameters), style(o.get("style")));
    }

    /** 꾸밈만 든 JSON 은 빈 글에 얹어 글 읽기로 읽는다. */
    private static Style style(JsonElement e) {
        if (e == null || e.getAsJsonObject().isEmpty()) return Style.EMPTY;
        JsonObject text = e.getAsJsonObject().deepCopy();
        text.addProperty("text", "");
        return Component.Serializer.fromJson(text.toString(), RegistryAccess.SERVER).getStyle();
    }

    /** 바닐라 데이터 없이 띄운 서버(시험)의 기본 종류 정의 — 서버의 ChatType 이 아는 것과 같다. 모르는 이름이면 empty. */
    static Optional<String> builtIn(String id) {
        return Optional.ofNullable(switch (id) {
            case "minecraft:chat" -> json("chat.type.text", "'sender','content'", false);
            case "minecraft:say_command" -> json("chat.type.announcement", "'sender','content'", false);
            case "minecraft:msg_command_incoming" -> json("commands.message.display.incoming", "'sender','content'", true);
            case "minecraft:msg_command_outgoing" -> json("commands.message.display.outgoing", "'target','content'", true);
            case "minecraft:team_msg_command_incoming" -> json("chat.type.team.text", "'target','sender','content'", false);
            case "minecraft:team_msg_command_outgoing" -> json("chat.type.team.sent", "'target','sender','content'", false);
            case "minecraft:emote_command" -> json("chat.type.emote", "'sender','content'", false);
            case "paper:raw" -> json("%s", "'content'", false);
            default -> null;
        });
    }

    private static String json(String key, String parameters, boolean whisper) {
        String chat = "{'translation_key':'" + key + "','parameters':[" + parameters + "]" + (whisper ? ",'style':{'color':'gray','italic':true}" : "") + "}";
        String narration = switch (key) {
            case "chat.type.emote", "%s" -> chat;   // 읽어 주는 문장도 같다
            default -> "{'translation_key':'chat.type.text.narrate','parameters':['sender','content']}";
        };
        return ("{'chat':" + chat + ",'narration':" + narration + "}").replace('\'', '"');
    }
}

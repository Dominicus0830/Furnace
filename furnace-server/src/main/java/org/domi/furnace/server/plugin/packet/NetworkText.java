// 네트워크 텍스트 ↔ Text. 1.20.1 은 글자를 JSON 문자열(262144자까지)로 보낸다.
package org.domi.furnace.server.plugin.packet;

import io.netty.buffer.ByteBuf;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.api.text.serializer.JsonTextSerializer;
import org.domi.furnace.server.net.io.Types;

final class NetworkText {

    /** 바닐라 FriendlyByteBuf.MAX_COMPONENT_STRING_LENGTH. */
    private static final int MAX = 262144;

    private NetworkText() {}

    static void write(ByteBuf buf, Text text) { Types.writeText(buf, text); }

    static Text read(ByteBuf buf) { return JsonTextSerializer.json().deserialize(Types.readString(buf, MAX)); }
}

package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Modifier;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Paper 1.20.1 에서 public 인 패킷 필드: 플러그인이 접근자 없이 바로 읽는다(TAB 은 탭 목록 패킷의 header 를 읽다가 errors.log 를 남겼다). */
class PacketPublicFieldsTest {

    @Test
    void fieldsThatPaperMakesPublicArePublic() throws Exception {
        String p = "net.minecraft.network.protocol.";
        for (var e : List.of(
                List.of("game.ClientboundBlockUpdatePacket", "blockState"),
                List.of("game.ClientboundSetDefaultSpawnPositionPacket", "pos"),
                List.of("game.ClientboundTabListPacket", "header", "footer"),
                List.of("game.ServerboundCustomPayloadPacket", "identifier", "data"),
                List.of("game.ServerboundResourcePackPacket", "action"),
                List.of("handshake.ClientIntentionPacket", "hostName", "port"))) {
            Class<?> c = Class.forName(p + e.get(0));
            for (String field : e.subList(1, e.size())) {
                assertTrue(Modifier.isPublic(c.getDeclaredField(field).getModifiers()), e.get(0) + "#" + field);
            }
        }
    }
}

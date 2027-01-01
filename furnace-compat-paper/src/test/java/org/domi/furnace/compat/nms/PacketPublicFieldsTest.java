package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Modifier;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Paper 1.21.1 에서 public 인 패킷 필드: 플러그인이 접근자 없이 바로 읽는다(record 인 탭 목록 패킷은 자바에서 필드를 열 수 없어 뺀다). */
class PacketPublicFieldsTest {

    @Test
    void fieldsThatPaperMakesPublicArePublic() throws Exception {
        String p = "net.minecraft.network.protocol.";
        for (var e : List.of(
                List.of("game.ClientboundBlockUpdatePacket", "blockState"),
                List.of("game.ClientboundSetDefaultSpawnPositionPacket", "pos"))) {
            Class<?> c = Class.forName(p + e.get(0));
            for (String field : e.subList(1, e.size())) {
                assertTrue(Modifier.isPublic(c.getDeclaredField(field).getModifiers()), e.get(0) + "#" + field);
            }
        }
    }
}

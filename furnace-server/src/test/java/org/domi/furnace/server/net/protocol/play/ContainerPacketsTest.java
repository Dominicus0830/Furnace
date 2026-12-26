// OpenScreen·ContainerSetContent·ContainerClose 바이트 인코딩 검증(M4c-3 슬라이스 B)
package org.domi.furnace.server.net.protocol.play;

import static org.junit.jupiter.api.Assertions.*;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.net.io.Types;
import org.domi.furnace.server.net.protocol.PacketIds;
import org.junit.jupiter.api.Test;

class ContainerPacketsTest {

    @Test
    void openScreen_id_and_wireLayout() {
        assertEquals(PacketIds.PLAY_CLIENTBOUND_OPEN_SCREEN, OpenScreen.ID);
        org.domi.furnace.api.text.Text title = org.domi.furnace.api.text.Text.translatable("container.chest");
        OpenScreen p = new OpenScreen(3, 2, title);
        ByteBuf buf = Unpooled.buffer();
        p.write(buf);
        assertEquals(3, Types.readVarInt(buf));   // containerId
        assertEquals(2, Types.readVarInt(buf));   // menuTypeId(GENERIC_9x3)
        assertEquals("{\"translate\":\"container.chest\"}", Types.readString(buf, 262144));   // 제목은 JSON 글
        assertFalse(buf.isReadable());
        buf.release();
    }

    @Test
    void containerSetContent_id_and_emptyItems() {
        assertEquals(PacketIds.PLAY_CLIENTBOUND_CONTAINER_SET_CONTENT, ContainerSetContent.ID);
        ContainerSetContent p = new ContainerSetContent(3, 0,
                new ItemStack[]{ItemStack.EMPTY, ItemStack.EMPTY}, ItemStack.EMPTY);
        ByteBuf buf = Unpooled.buffer();
        p.write(buf);
        assertEquals(3, Types.readVarInt(buf));   // containerId
        assertEquals(0, Types.readVarInt(buf));   // stateId
        assertEquals(2, Types.readVarInt(buf));   // items.length
        assertFalse(buf.readBoolean());   // slot0 empty
        assertFalse(buf.readBoolean());   // slot1 empty
        assertFalse(buf.readBoolean());   // carried empty
        assertFalse(buf.isReadable());
        buf.release();
    }

    @Test
    void containerSetContent_writesStacksLikeVanilla() {
        ItemStack plain = new ItemStack(5, 16);
        ItemStack tagged = new ItemStack(7, 1).edit(t -> t.putInt("CustomModelData", 7));
        ContainerSetContent p = new ContainerSetContent(1, 0, new ItemStack[]{plain, tagged}, ItemStack.EMPTY);
        ByteBuf buf = Unpooled.buffer();
        p.write(buf);
        // 창 1, 상태 0, 칸 2 | 있음·번호 5·개수 16·태그 없음(END) | 있음·번호 7·개수 1·{CustomModelData:7} | 커서 비어 있음
        assertEquals("010002" + "01051000" + "0107010a0000" + "03000f437573746f6d4d6f64656c44617461" + "00000007" + "00" + "00",
                io.netty.buffer.ByteBufUtil.hexDump(buf));
        buf.release();
    }

    @Test
    void containerClose_id_and_wireLayout() {
        assertEquals(PacketIds.PLAY_CLIENTBOUND_CONTAINER_CLOSE, ContainerClose.ID);
        ContainerClose p = new ContainerClose(4);
        ByteBuf buf = Unpooled.buffer();
        p.write(buf);
        assertEquals(4, Types.readVarInt(buf));
        assertFalse(buf.isReadable());
        buf.release();
    }

    private static String readAscii(ByteBuf buf, int len) {
        byte[] bytes = new byte[len];
        buf.readBytes(bytes);
        return new String(bytes, java.nio.charset.StandardCharsets.UTF_8);
    }
}

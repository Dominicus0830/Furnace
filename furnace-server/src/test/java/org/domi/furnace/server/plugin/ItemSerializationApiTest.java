// 공개 API 아이템 저장 꼴(ItemStack#toNbt·toBytes·toJson): 왕복, DataVersion, Paper 바이트 꼴, 옛 판 고침, 새 판 거절.
package org.domi.furnace.server.plugin;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Map;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.api.item.ItemComponents;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.item.ItemSupport;
import org.domi.furnace.api.nbt.NbtCompound;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.server.data.TagRegistries;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.net.io.nbt.NbtIo;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class ItemSerializationApiTest {

    @BeforeAll
    static void install() {
        ItemContext.install(new TagRegistries(RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
        ItemSupport.install(ItemSupportImpl.INSTANCE);
    }

    private static ItemStack named() {
        return new ItemStack("minecraft:diamond_sword", 1).with(ItemComponents.CUSTOM_NAME, Text.text("검")).with(ItemComponents.DAMAGE, 7);
    }

    @Test
    void nbtRoundTripCarriesDataVersion() {
        NbtCompound tag = named().toNbt();
        assertEquals("minecraft:diamond_sword", tag.getString("id"));
        assertEquals(GameVersion.DATA_VERSION, tag.getInt("DataVersion"));
        assertEquals(named(), ItemStack.fromNbt(tag));
    }

    @Test
    void bytesArePaperGzipNbt() throws Exception {
        ItemStack s = named().withAmount(5);
        byte[] b = s.toBytes();
        assertEquals((byte) 0x1f, b[0], "gzip");
        var raw = NbtIo.readGzip(new java.io.ByteArrayInputStream(b));
        assertEquals(5, raw.getInt("count"));
        assertEquals(GameVersion.DATA_VERSION, raw.getInt("DataVersion"));
        assertEquals(s, ItemStack.fromBytes(b));
    }

    @Test
    void jsonRoundTrip() {
        Map<String, Object> json = named().toJson();
        assertEquals(GameVersion.DATA_VERSION, json.get("DataVersion"));
        assertEquals("minecraft:diamond_sword", json.get("id"));
        assertEquals(named(), ItemStack.fromJson(json));
    }

    @Test
    void oldVersionIsFixedAndNewerIsRefused() {
        // 1.20.4(3700) 꼴 {id, Count, tag}: 데이터 픽서가 1.21.1 꼴로 바꾼다.
        NbtCompound tag = new NbtCompound().putString("id", "minecraft:stone").putByte("Count", (byte) 3).putInt("DataVersion", 3700);
        assertEquals(new ItemStack("minecraft:stone", 3), ItemStack.fromNbt(tag));
        NbtCompound newer = named().toNbt().putInt("DataVersion", GameVersion.DATA_VERSION + 1);
        assertThrows(IllegalArgumentException.class, () -> ItemStack.fromNbt(newer));
        assertThrows(IllegalArgumentException.class, () -> ItemStack.EMPTY.toNbt());
        assertThrows(IllegalArgumentException.class, () -> ItemStack.fromBytes(new byte[] {1, 2, 3}));
    }
}

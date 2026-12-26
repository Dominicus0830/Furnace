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
        assertEquals(5, raw.getByte("Count"));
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
        // 1.19.4(3337): 1.20 에서 도자기 조각 이름이 바뀌었다(pottery_shard_archer → archer_pottery_shard → archer_pottery_sherd).
        NbtCompound tag = new NbtCompound().putString("id", "minecraft:pottery_shard_archer").putByte("Count", (byte) 3).putInt("DataVersion", 3337);
        assertEquals(new ItemStack("minecraft:archer_pottery_sherd", 3), ItemStack.fromNbt(tag));
        NbtCompound newer = named().toNbt().putInt("DataVersion", GameVersion.DATA_VERSION + 1);
        assertThrows(IllegalArgumentException.class, () -> ItemStack.fromNbt(newer));
        assertThrows(IllegalArgumentException.class, () -> ItemStack.EMPTY.toNbt());
        assertThrows(IllegalArgumentException.class, () -> ItemStack.fromBytes(new byte[] {1, 2, 3}));
    }
}

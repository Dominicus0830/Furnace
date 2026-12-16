// 늦은 꼬리(시작 뒤 플러그인이 붙인 바이옴): 번호·살아 있는 목록·전송 데이터·파생 세트 공유·닫힘
package org.domi.furnace.server.net.registry;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Map;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.junit.jupiter.api.Test;

class RegistrySetLateTailTest {

    private static final String BIOME = "minecraft:worldgen/biome";

    private static RegistrySet load() { return RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt"); }

    @Test
    void appendLate_takesNextIndex_andHeldListSeesIt() {
        RegistrySet set = load();
        List<String> held = set.entries(BIOME);
        int before = held.size();
        NbtCompound body = new NbtCompound();
        body.putFloat("temperature", 0.5f);
        int id = set.appendLate(BIOME, "terra:test/a", body);
        assertEquals(before, id);
        assertEquals(before + 1, held.size());
        assertEquals("terra:test/a", held.get(id));
        assertEquals(id, set.indexOf(BIOME, "terra:test/a"));
        assertEquals(id, held.indexOf("terra:test/a"));
        assertSame(body, set.data(BIOME, "terra:test/a"));
        assertTrue(set.hasData(BIOME));
    }

    @Test
    void derivedSets_shareTail_andWithDoesNotDuplicate() {
        RegistrySet root = load();
        RegistrySet derived = root.with("minecraft:dimension_type", root.entries("minecraft:dimension_type"), Map.of());
        int id = derived.appendLate(BIOME, "terra:test/b", new NbtCompound());
        assertEquals(id, root.indexOf(BIOME, "terra:test/b"));
        // 데이터 팩 다시 읽기처럼 앞 세트 목록(꼬리 포함)으로 바이옴 레지스트리를 다시 만들어도 꼬리는 한 번만
        RegistrySet again = root.with(BIOME, root.entries(BIOME), Map.of());
        assertEquals(root.entries(BIOME), again.entries(BIOME));
        assertEquals(id, again.indexOf(BIOME, "terra:test/b"));
        assertThrows(IllegalArgumentException.class, () -> root.appendLate(BIOME, "terra:test/b", null));
        assertThrows(IllegalArgumentException.class, () -> root.appendLate(BIOME, "minecraft:plains", null));
    }

    @Test
    void closedTail_rejectsLikeFrozenRegistry_andOtherRegistriesRejected() {
        RegistrySet set = load();
        assertThrows(IllegalArgumentException.class, () -> set.appendLate("minecraft:dimension_type", "x:y", null));
        set.lateTail().close();
        IllegalStateException e = assertThrows(IllegalStateException.class, () -> set.appendLate(BIOME, "terra:test/c", null));
        assertTrue(e.getMessage().startsWith("Registry is already frozen"), e.getMessage());
    }
}

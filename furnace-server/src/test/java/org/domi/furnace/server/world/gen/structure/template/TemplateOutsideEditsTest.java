// 저장소의 템플릿을 밖(플러그인의 NMS 객체)에서 고치는 길: 읽기 직전에 들이기·객체는 그대로 두고 내용만 바꾸기·내용 번호·작성자 처음 값.
package org.domi.furnace.server.world.gen.structure.template;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.data.ResourceId;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtIo;
import org.domi.furnace.server.net.io.nbt.NbtList;
import org.domi.furnace.server.world.BlockRegistry;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TemplateOutsideEditsTest {

    private static final BlockRegistry REG = BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt");
    private static final ResourceId ID = ResourceId.parse("mypack:hut");

    @TempDir Path tmp;

    /** sx×1×1 템플릿 NBT, 첫 칸에 블록 하나. */
    private static NbtCompound template(String block, int sx) {
        NbtCompound root = new NbtCompound();
        NbtList size = new NbtList(NbtIo.TAG_INT);
        size.add(sx);
        size.add(1);
        size.add(1);
        root.putList("size", size);
        NbtList palette = new NbtList(NbtIo.TAG_COMPOUND);
        NbtCompound entry = new NbtCompound();
        entry.putString("Name", block);
        palette.add(entry);
        root.putList("palette", palette);
        NbtList blocks = new NbtList(NbtIo.TAG_COMPOUND);
        NbtCompound b = new NbtCompound();
        NbtList pos = new NbtList(NbtIo.TAG_INT);
        for (int i = 0; i < 3; i++) pos.add(0);
        b.putList("pos", pos);
        b.putInt("state", 0);
        blocks.add(b);
        root.putList("blocks", blocks);
        root.putList("entities", new NbtList(NbtIo.TAG_COMPOUND));
        root.putInt("DataVersion", org.domi.furnace.api.GameVersion.DATA_VERSION);
        return root;
    }

    private TemplateManager mgr() { return new TemplateManager(tmp.resolve("generated"), REG); }

    private static int first(StructureTemplate t) { return t.palettes().get(0).get(0).state(); }

    @Test
    void everyReadSettlesOutsideEditsFirst() {
        TemplateManager m = mgr();
        StructureTemplate mine = m.readDetached(template("minecraft:stone", 1));
        m.putEntry(ID, Optional.of(mine));
        List<ResourceId> asked = new ArrayList<>();
        m.outside(id -> {
            asked.add(id);
            if (first(mine) == REG.stateIdOrAir("minecraft:stone")) mine.rewrite(m.readDetached(template("minecraft:dirt", 2)));
        });
        assertTrue(m.rawEntry(ID).isPresent());
        assertEquals(List.of(), asked, "rawEntry 는 부르지 않는다");
        StructureTemplate got = m.get(ID).orElseThrow();
        assertSame(mine, got, "객체는 그대로");
        assertEquals(REG.stateIdOrAir("minecraft:dirt"), first(got));
        assertEquals(2, got.sizeX);
        assertEquals(List.of(ID), asked);
        m.entry(ID);
        m.loaded();
        assertTrue(m.save(ID));
        assertEquals(java.util.Arrays.asList(ID, null, ID), asked.subList(1, asked.size()), "모두 읽을 때는 null");
        m.settle("Not A Name");
        assertEquals(4, asked.size(), "올바르지 않은 이름은 부르지 않는다");
        assertEquals(REG.stateIdOrAir("minecraft:dirt"), first(mgr().get(ID).orElseThrow()), "저장한 파일에도 고친 내용");
    }

    @Test
    void versionChangesWithContentAuthorAndValues() {
        TemplateManager m = mgr();
        StructureTemplate t = m.readDetached(template("minecraft:stone", 1));
        assertEquals("?", t.author(), "바닐라 처음 값");
        long v = t.version();
        assertEquals(v, t.version());
        t.author("Someone");
        long v2 = t.version();
        assertNotEquals(v, v2);
        synchronized (t.bukkitValues()) { t.bukkitValues().putInt("a:b", 1); }
        long v3 = t.version();
        assertNotEquals(v2, v3);
        t.rewrite(m.readDetached(template("minecraft:stone", 1)));
        assertNotEquals(v3, t.version());
        assertTrue(t.bukkitValues().tags().isEmpty(), "영속 데이터도 바뀐다");
        assertEquals("Someone", t.author(), "작성자는 그대로");
    }

    @Test
    void putEntryIfAbsentKeepsRememberedMissing() {
        TemplateManager m = mgr();
        assertTrue(m.get(ID).isEmpty());
        assertEquals(Optional.empty(), m.putEntryIfAbsent(ID, Optional.of(m.readDetached(template("minecraft:stone", 1)))));
        assertTrue(m.entry(ID).isEmpty(), "없음을 기억한 이름은 남는다");
        assertTrue(m.names().contains(ID));
        m.removeEntry(ID);
        assertNull(m.putEntryIfAbsent(ID, Optional.of(m.readDetached(template("minecraft:stone", 1)))));
        assertTrue(m.entry(ID).isPresent());
    }
}

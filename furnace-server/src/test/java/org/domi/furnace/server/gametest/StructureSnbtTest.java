package org.domi.furnace.server.gametest;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtIo;
import org.domi.furnace.server.net.io.nbt.NbtList;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class StructureSnbtTest {

    @TempDir Path dir;

    private static NbtList list(int type, Object... values) {
        NbtList l = new NbtList((byte) type);
        for (Object v : values) l.items().add(v);
        return l;
    }

    private static NbtCompound compound(Object... kv) {
        NbtCompound c = new NbtCompound();
        for (int i = 0; i < kv.length; i += 2) c.tags().put((String) kv[i], kv[i + 1]);
        return c;
    }

    @Test
    void writesPackedStructureLikeVanillaPrinter() throws Exception {
        NbtCompound root = compound(
                "size", list(3, 2, 1, 1),
                "entities", list(10),
                "blocks", list(10,
                        compound("pos", list(3, 1, 0, 0), "state", 1),
                        compound("pos", list(3, 0, 0, 0), "state", 0)),
                "palette", list(10,
                        compound("Name", "minecraft:stone"),
                        compound("Name", "minecraft:oak_log", "Properties", compound("axis", "y"))),
                "DataVersion", 4440);
        Path nbt = dir.resolve("a.nbt");
        try (OutputStream out = Files.newOutputStream(nbt)) {
            NbtIo.writeGzip(out, root, "");
        }
        Path snbt = StructureSnbt.convert(nbt, "x/a", dir.resolve("out"));
        assertEquals(dir.resolve("out/x/a.snbt"), snbt);
        assertEquals("""
                {
                    DataVersion: 4440,
                    size: [2, 1, 1],
                    data: [
                        {pos: [0, 0, 0], state: "minecraft:stone"},
                        {pos: [1, 0, 0], state: "minecraft:oak_log{axis:y}"}
                    ],
                    entities: [],
                    palette: [
                        "minecraft:stone",
                        "minecraft:oak_log{axis:y}"
                    ]
                }
                """, Files.readString(snbt));
    }
}

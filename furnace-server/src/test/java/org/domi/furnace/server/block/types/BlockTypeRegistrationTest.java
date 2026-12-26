package org.domi.furnace.server.block.types;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.TreeSet;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.data.BuiltinResources;
import org.junit.jupiter.api.Test;

/** 블록 표의 종류마다 동작이 등록돼 있다(판을 올리며 종류 이름이 바뀌면 그 블록이 조용히 동작을 잃는다 — 1.21.4 잎). */
class BlockTypeRegistrationTest {

    @Test
    void everyBlockTypeInTheTableHasBehavior() throws Exception {
        var missing = new TreeSet<String>();
        try (var in = BuiltinResources.stream("blocks/definitions_" + GameVersion.RESOURCE_TAG + ".txt");
             var r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            for (String line; (line = r.readLine()) != null; ) {
                if (line.isBlank() || line.startsWith("#")) continue;
                String type = line.split(" ")[1];
                if (!org.domi.furnace.server.block.BlockBehaviors.isRegistered(type)) missing.add(type);
            }
        }
        assertEquals(new TreeSet<String>(), missing);
    }
}

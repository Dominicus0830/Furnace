package org.domi.furnace.server.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.google.gson.JsonSyntaxException;
import java.io.StringReader;
import org.junit.jupiter.api.Test;

class StrictJsonTest {

    @Test
    void acceptsPlainJson() {
        assertEquals(1, StrictJson.parse(new StringReader("{\"a\": [1, true, null]}\n")).getAsJsonObject().size());
    }

    @Test
    void rejectsLenientForms() {
        for (String bad : new String[] {"{a: 1}", "{'a': 1}", "{\"a\": NaN}", "{\"a\": 1} x", "// 주석\n{}", "{\"a\": 1,}", "{\"a\": TRUE}"})
            assertThrows(JsonSyntaxException.class, () -> StrictJson.parse(new StringReader(bad)), bad);
    }
}

package org.domi.furnace.server.command;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.domi.furnace.api.BuildVersion;
import org.domi.furnace.server.command.builtin.UpdateCheck;
import org.junit.jupiter.api.Test;

class UpdateCheckTest {

    private static final String JSON = "[{\"tag_name\": \"1.21.1-ember.9\"},{\"tag_name\":\"1.21.1-305\"},"
            + "{\"tag_name\":\"1.21.1-smelt.140\"},{\"tag_name\":\"1.21.2-ember.400\"},{\"tag_name\":\"1.21.1\"}]";

    @Test
    void newestByBuildNumberOfSameMinecraftVersion() {
        BuildVersion running = BuildVersion.parse("1.21.1-ember.12").orElseThrow();
        assertEquals(305, UpdateCheck.newest(JSON, running).orElseThrow().number());
    }

    @Test
    void nothingWhenUpToDate() {
        assertTrue(UpdateCheck.newest(JSON, BuildVersion.parse("1.21.1-305").orElseThrow()).isEmpty());
    }
}

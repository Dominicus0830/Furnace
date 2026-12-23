package org.domi.furnace.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class BuildVersionTest {

    @Test
    void parsesEveryStage() {
        assertEquals(new BuildVersion("1.21.1", BuildVersion.Stage.EMBER, 12, true), BuildVersion.parse("1.21.1-ember.12").orElseThrow());
        assertEquals(new BuildVersion("1.21.1", BuildVersion.Stage.SMELT, 140, true), BuildVersion.parse("1.21.1-smelt.140").orElseThrow());
        assertEquals(new BuildVersion("26.1", BuildVersion.Stage.STABLE, 305, true), BuildVersion.parse("26.1-305").orElseThrow());
        assertEquals(new BuildVersion("1.21.1", BuildVersion.Stage.EMBER, 12, false),
                BuildVersion.parse("1.21.1-ember.12+3.gabc1234-dirty").orElseThrow());
    }

    @Test
    void rejectsOtherNames() {
        for (String s : new String[] {null, "dev", "1.21.1", "1.21.1-DEV-abc1234", "1.21.1-ember", "1.21.1-ember.0",
                "1.21.1-12-ember", "1.21.1-0.1.0", "1.21.1-SNAPSHOT"}) {
            assertTrue(BuildVersion.parse(s).isEmpty(), String.valueOf(s));
        }
    }
}

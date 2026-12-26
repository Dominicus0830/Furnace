package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import org.bukkit.MusicInstrument;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.junit.jupiter.api.Test;

/** 악기·음반 곡·피해 유형 레지스트리 키(바닐라 1.21.1 목록). */
class InstrumentJukeboxRegistryTest {

    @Test
    void vanillaLists() {
        assertEquals(8, Registry.INSTRUMENT.stream().count());
    }
}

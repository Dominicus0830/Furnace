package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import io.papermc.paper.registry.RegistryKey;
import org.bukkit.JukeboxSong;
import org.bukkit.MusicInstrument;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.junit.jupiter.api.Test;

/** 악기·음반 곡·피해 유형 레지스트리 키(바닐라 1.21.1 목록). */
class InstrumentJukeboxRegistryTest {

    @Test
    void vanillaLists() {
        assertEquals(8, Registry.INSTRUMENT.stream().count());
        assertEquals(19, Registry.JUKEBOX_SONG.stream().count());
        assertEquals(NamespacedKey.minecraft("ponder_goat_horn"), MusicInstrument.PONDER_GOAT_HORN.getKey());
        assertEquals("instrument.minecraft.dream_goat_horn", MusicInstrument.DREAM_GOAT_HORN.translationKey());
        assertEquals(NamespacedKey.minecraft("13"), JukeboxSong.THIRTEEN.getKey());
        assertEquals("jukebox_song.minecraft.creator_music_box", JukeboxSong.CREATOR_MUSIC_BOX.getTranslationKey());
        assertSame(MusicInstrument.SEEK_GOAT_HORN, Registry.INSTRUMENT.get(NamespacedKey.minecraft("seek_goat_horn")));
    }

    @Test
    void registryKeysResolve() {
        assertEquals("minecraft:instrument", RegistryKey.INSTRUMENT.key().asString());
        assertEquals("minecraft:jukebox_song", RegistryKey.JUKEBOX_SONG.key().asString());
        assertEquals("minecraft:damage_type", RegistryKey.DAMAGE_TYPE.key().asString());
    }
}

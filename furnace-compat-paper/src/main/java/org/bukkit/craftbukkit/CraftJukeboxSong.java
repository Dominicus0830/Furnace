package org.bukkit.craftbukkit;

import org.bukkit.JukeboxSong;
import org.bukkit.NamespacedKey;

/** Paper CraftJukeboxSong: 바닐라 jukebox_song 하나(번역 키 jukebox_song.<네임스페이스>.<경로>). 손잡이는 레지스트리 키 문자열. */
public class CraftJukeboxSong implements JukeboxSong, org.bukkit.craftbukkit.util.Handleable<String> {

    private final NamespacedKey key;

    public CraftJukeboxSong(NamespacedKey key) { this.key = key; }

    public static CraftJukeboxSong of(NamespacedKey key) { return new CraftJukeboxSong(key); }

    @Override public NamespacedKey getKey() { return key; }

    @Override public String getHandle() { return key.toString(); }

    @Override public String getTranslationKey() { return translationKey(); }

    public String translationKey() { return "jukebox_song." + key.getNamespace() + "." + key.getKey(); }

    @Override public boolean equals(Object o) { return o instanceof CraftJukeboxSong c && c.key.equals(key); }

    @Override public int hashCode() { return key.hashCode(); }

    @Override public String toString() { return "CraftJukeboxSong{key=" + key + "}"; }
}

package org.bukkit.craftbukkit;

import org.bukkit.MusicInstrument;
import org.bukkit.NamespacedKey;

/** Paper CraftMusicInstrument: 바닐라 instrument(염소 뿔) 하나. 손잡이는 레지스트리 키 문자열. */
public class CraftMusicInstrument extends MusicInstrument implements org.bukkit.craftbukkit.util.Handleable<String> {

    private final NamespacedKey key;

    public CraftMusicInstrument(NamespacedKey key) { this.key = key; }

    public static CraftMusicInstrument of(NamespacedKey key) { return new CraftMusicInstrument(key); }

    @Override public NamespacedKey getKey() { return key; }

    @Override public String getHandle() { return key.toString(); }

    @Override public boolean equals(Object o) { return o instanceof CraftMusicInstrument c && c.key.equals(key); }

    @Override public int hashCode() { return key.hashCode(); }

    @Override public String toString() { return "CraftMusicInstrument{key=" + key + "}"; }
}

package org.bukkit.craftbukkit;

import org.bukkit.JukeboxSong;
import org.bukkit.NamespacedKey;

/** Paper CraftJukeboxSong: 바닐라 jukebox_song 하나(번역 키 jukebox_song.<네임스페이스>.<경로>). 서버 값은 레지스트리 연결 전이라 null 일 수 있다. */
public class CraftJukeboxSong implements JukeboxSong, org.bukkit.craftbukkit.util.Handleable<net.minecraft.world.item.JukeboxSong> {

    private final NamespacedKey key;
    private final net.minecraft.world.item.JukeboxSong handle;

    public CraftJukeboxSong(NamespacedKey key, net.minecraft.world.item.JukeboxSong handle) {
        this.key = key;
        this.handle = handle;
    }

    @Override public net.minecraft.world.item.JukeboxSong getHandle() {
        if (handle == null) throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("CraftJukeboxSong#getHandle", "not linked to the server registry value yet");
        return handle;
    }

    @Override public NamespacedKey getKey() { return key; }

    @Override public String getTranslationKey() { return "jukebox_song." + key.getNamespace() + "." + key.getKey(); }

    @Override public boolean equals(Object o) { return o instanceof CraftJukeboxSong c && c.key.equals(key); }

    @Override public int hashCode() { return key.hashCode(); }

    @Override public String toString() { return "CraftJukeboxSong{key=" + key + "}"; }
}

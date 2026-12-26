package org.bukkit.craftbukkit;

import org.bukkit.MusicInstrument;
import org.bukkit.NamespacedKey;

/** Paper CraftMusicInstrument: 바닐라 instrument(염소 뿔) 하나. 서버 값은 레지스트리 연결 전이라 null 일 수 있다. */
public class CraftMusicInstrument extends MusicInstrument implements io.papermc.paper.util.Holderable<net.minecraft.world.item.Instrument> {

    private final NamespacedKey key;
    private final net.minecraft.world.item.Instrument handle;

    public CraftMusicInstrument(NamespacedKey key, net.minecraft.world.item.Instrument handle) {
        this.key = key;
        this.handle = handle;
    }

    @Override public net.minecraft.world.item.Instrument getHandle() {
        if (handle == null) throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("CraftMusicInstrument#getHandle", "not linked to the server registry value yet");
        return handle;
    }

    @Override public net.minecraft.core.Holder<net.minecraft.world.item.Instrument> getHolder() { return net.minecraft.core.Holder.direct(getHandle()); }

    @Override public NamespacedKey getKey() { return key; }

    @Override public boolean equals(Object o) { return o instanceof CraftMusicInstrument c && c.key.equals(key); }

    @Override public int hashCode() { return key.hashCode(); }

    @Override public String toString() { return "CraftMusicInstrument{key=" + key + "}"; }
}

package org.bukkit.craftbukkit.util;

import org.bukkit.util.CachedServerIcon;

/** Paper CraftIconCache — PNG 바이트를 들고 있다가 data URI 로 준다. */
public class CraftIconCache implements CachedServerIcon {

    public final byte[] value;

    public CraftIconCache(byte[] value) { this.value = value; }

    @Override
    public String getData() { return value == null ? null : "data:image/png;base64," + java.util.Base64.getEncoder().encodeToString(value); }

    @Override
    public boolean isEmpty() { return value == null; }
}

package org.bukkit.util;

/** 서버 목록에 보일 아이콘(64x64 PNG). {@link org.bukkit.Server#loadServerIcon} 로 만든다. */
public interface CachedServerIcon {

    /** "data:image/png;base64,…" 로 부호화한 PNG(비었으면 null). */
    String getData();

    /** 비어 있는 아이콘인가. */
    default boolean isEmpty() { return getData() == null; }
}

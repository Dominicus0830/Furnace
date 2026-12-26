package org.domi.furnace.compat.paper;

import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

/** 책 제목·지은이의 § 글 변환. Adventure 는 쓰는 플러그인이 있을 때만 있으므로 CraftMetaBook 을 올릴 때가 아니라 처음 쓸 때 만든다. */
public final class BookLegacyText {

    /** 16색으로 낮추는 변환(제목·지은이는 JSON 이 아니라 § 글이다). */
    public static final LegacyComponentSerializer DOWNSAMPLING = LegacyComponentSerializer.builder().character('§').build();

    private BookLegacyText() {}
}

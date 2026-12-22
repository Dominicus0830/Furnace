package org.bukkit.inventory.meta;

import java.util.List;
import org.jetbrains.annotations.NotNull;

/** 책과 깃펜(WRITABLE_BOOK)의 메타(Paper 1.21.1 WritableBookMeta) — 쪽은 최대 100쪽, 쪽마다 1024자. */
public interface WritableBookMeta extends ItemMeta {

    /** 쪽이 있는가. */
    boolean hasPages();

    /** 쪽 글(1부터). 없는 쪽이면 IllegalArgumentException. */
    @NotNull
    String getPage(int page);

    /** 쪽 글을 바꾼다(1부터, 1024자로 자른다). 없는 쪽이면 IllegalArgumentException. */
    void setPage(int page, @NotNull String data);

    @NotNull
    List<String> getPages();

    void setPages(@NotNull List<String> pages);

    void setPages(@NotNull String... pages);

    void addPage(@NotNull String... pages);

    int getPageCount();

    @NotNull
    @Override
    WritableBookMeta clone();
}

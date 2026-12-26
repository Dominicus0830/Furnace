package org.bukkit.inventory.meta;

import org.bukkit.Material;

import java.util.List;
import net.kyori.adventure.inventory.Book;
import net.kyori.adventure.text.Component;
import net.md_5.bungee.api.chat.BaseComponent;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** 책(WRITABLE_BOOK·WRITTEN_BOOK)의 메타(Paper 1.21.1 BookMeta). 책과 깃펜의 메타도 이 모양이지만 제목·저자·세대는 없다. */
public interface BookMeta extends WritableBookMeta, Book {

    /** 서명한 책의 세대(원본 → 사본 → 사본의 사본 → 낡음). */
    enum Generation {
        ORIGINAL,
        COPY_OF_ORIGINAL,
        COPY_OF_COPY,
        TATTERED
    }

    boolean hasTitle();

    @Nullable
    String getTitle();

    /** 제목을 정한다(32자 넘으면 false 로 거절). null 이면 지운다. */
    boolean setTitle(@Nullable String title);

    boolean hasAuthor();

    @Nullable
    String getAuthor();

    void setAuthor(@Nullable String author);

    boolean hasGeneration();

    @Nullable
    Generation getGeneration();

    /** null 이면 원본. */
    void setGeneration(@Nullable Generation generation);

    @NotNull
    @Override
    BookMeta clone();

    @NotNull
    @Override
    String getPage(int page);

    @Override
    void setPage(int page, @NotNull String data);

    @NotNull
    @Override
    List<String> getPages();

    @Override
    void setPages(@NotNull List<String> pages);

    @Override
    void setPages(@NotNull String... pages);

    @Override
    void addPage(@NotNull String... pages);

    @NotNull
    @Override
    Component title();

    @NotNull
    @Override
    BookMeta title(@Nullable Component title);

    @NotNull
    @Override
    Component author();

    @NotNull
    @Override
    BookMeta author(@Nullable Component author);

    @NotNull
    Component page(int page);

    void page(int page, @NotNull Component data);

    void addPages(@NotNull Component... pages);

    @NotNull
    BookMetaBuilder toBuilder();

    /** 책 메타를 만드는 틀(Paper). */
    interface BookMetaBuilder extends Book.Builder {

        @NotNull
        @Override
        BookMetaBuilder title(@Nullable Component title);

        @NotNull
        @Override
        BookMetaBuilder author(@Nullable Component author);

        @NotNull
        @Override
        BookMetaBuilder addPage(@NotNull Component page);

        @NotNull
        @Override
        BookMetaBuilder pages(@NotNull Component... pages);

        @NotNull
        @Override
        BookMetaBuilder pages(@NotNull java.util.Collection<Component> pages);

        @NotNull
        @Override
        BookMeta build();
    }

    @NotNull
    Spigot spigot();

    /** BungeeCord 채팅 컴포넌트로 쪽을 다루는 Spigot 확장(구현이 덮어쓴다). */
    class Spigot {

        /** 쪽의 컴포넌트. */
        public BaseComponent[] getPage(int page) { throw new UnsupportedOperationException("Not supported yet."); }

        public void setPage(int page, BaseComponent... data) { throw new UnsupportedOperationException("Not supported yet."); }

        public List<BaseComponent[]> getPages() { throw new UnsupportedOperationException("Not supported yet."); }

        public void setPages(List<BaseComponent[]> pages) { throw new UnsupportedOperationException("Not supported yet."); }

        public void setPages(BaseComponent[]... pages) { throw new UnsupportedOperationException("Not supported yet."); }

        public void addPage(BaseComponent[]... pages) { throw new UnsupportedOperationException("Not supported yet."); }
    }

    /**
     * Checks for the existence of pages in the book.
     *
     * @return true if the book has pages
     */
    boolean hasPages();

    /**
     * Gets the number of pages in the book.
     *
     * @return the number of pages in the book
     */
    int getPageCount();
}

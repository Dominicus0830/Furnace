package org.bukkit.inventory.meta;

import java.util.List;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Represents a book ({@link Material#WRITABLE_BOOK} or {@link Material#WRITTEN_BOOK}) that can have a title, an author, and pages.
 */
public interface BookMeta extends ItemMeta {

    /** Represents the generation (or level of copying) of a written book. */
    enum Generation {
        ORIGINAL,
        COPY_OF_ORIGINAL,
        COPY_OF_COPY,
        TATTERED
    }

    boolean hasTitle();

    @Nullable
    String getTitle();

    /** Sets the title; returns false when it is longer than 32 characters (null clears it). */
    boolean setTitle(@Nullable String title);

    @Nullable
    Component title();

    @NotNull
    BookMeta title(@Nullable Component title);

    boolean hasAuthor();

    @Nullable
    String getAuthor();

    void setAuthor(@Nullable String author);

    @Nullable
    Component author();

    @NotNull
    BookMeta author(@Nullable Component author);

    boolean hasGeneration();

    @Nullable
    Generation getGeneration();

    void setGeneration(@Nullable Generation generation);

    boolean hasPages();

    @NotNull
    String getPage(int page);

    void setPage(int page, @NotNull String data);

    @NotNull
    List<String> getPages();

    void setPages(@NotNull List<String> pages);

    void setPages(@NotNull String... pages);

    void addPage(@NotNull String... pages);

    int getPageCount();

    @NotNull
    Component page(int page);

    void page(int page, @NotNull Component data);

    @NotNull
    List<Component> pages();

    @NotNull
    BookMeta pages(@NotNull List<Component> pages);

    @NotNull
    BookMeta pages(@NotNull Component... pages);

    @NotNull
    BookMeta addPages(@NotNull Component... pages);

    @NotNull
    @Override
    BookMeta clone();
}

package org.bukkit.inventory.meta;

import java.util.List;
import org.bukkit.NamespacedKey;
import org.jetbrains.annotations.NotNull;

/** 지식 책(KNOWLEDGE_BOOK)의 메타(Paper 1.21.1 KnowledgeBookMeta) — 읽으면 풀리는 조리법 목록. */
public interface KnowledgeBookMeta extends ItemMeta {

    boolean hasRecipes();

    @NotNull
    List<NamespacedKey> getRecipes();

    void setRecipes(@NotNull List<NamespacedKey> recipes);

    void addRecipe(@NotNull NamespacedKey... recipes);

    @NotNull
    @Override
    KnowledgeBookMeta clone();
}

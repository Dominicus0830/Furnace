package org.bukkit.craftbukkit.inventory;

import com.google.common.collect.ImmutableMap;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.serialization.DelegateDeserialization;
import org.bukkit.craftbukkit.util.CraftNamespacedKey;
import org.bukkit.inventory.meta.KnowledgeBookMeta;

/** 지식의 책: 가르치는 조합법(Recipes). */
@DelegateDeserialization(CraftMetaItem.SerializableMeta.class)
public class CraftMetaKnowledgeBook extends CraftMetaItem implements KnowledgeBookMeta {

    static final ItemMetaKey BOOK_RECIPES = new ItemMetaKey("Recipes");
    static final int MAX_RECIPES = Short.MAX_VALUE;

    protected List<NamespacedKey> recipes = new ArrayList<>();

    CraftMetaKnowledgeBook(CraftMetaItem meta) {
        super(meta);
        if (meta instanceof CraftMetaKnowledgeBook other) recipes.addAll(other.recipes);
    }

    CraftMetaKnowledgeBook(CompoundTag tag) {
        super(tag);
        ListTag list = tag.getList(BOOK_RECIPES.NBT, Tag.TAG_STRING);
        for (int i = 0; i < list.size(); i++) addRecipe(CraftNamespacedKey.fromString(list.getString(i)));
    }

    CraftMetaKnowledgeBook(Map<String, Object> map) {
        super(map);
        Iterable<?> from = SerializableMeta.getObject(Iterable.class, map, BOOK_RECIPES.BUKKIT, true);
        if (from == null) return;
        for (Object o : from) if (o instanceof String s) addRecipe(CraftNamespacedKey.fromString(s));
    }

    @Override
    void applyToItem(CompoundTag itemData) {
        super.applyToItem(itemData);
        if (!hasRecipes()) return;
        ListTag list = new ListTag();
        for (NamespacedKey recipe : recipes) list.add(StringTag.valueOf(recipe.toString()));
        itemData.put(BOOK_RECIPES.NBT, list);
    }

    @Override
    boolean isEmpty() { return super.isEmpty() && isBookEmpty(); }

    boolean isBookEmpty() { return !hasRecipes(); }

    @Override
    boolean applicableTo(Material type) { return type == Material.KNOWLEDGE_BOOK; }

    @Override
    public boolean hasRecipes() { return !recipes.isEmpty(); }

    @Override
    public void addRecipe(NamespacedKey... recipes) {
        for (NamespacedKey recipe : recipes) {
            if (recipe == null) continue;
            if (this.recipes.size() >= MAX_RECIPES) return;
            this.recipes.add(recipe);
        }
    }

    @Override
    public List<NamespacedKey> getRecipes() { return Collections.unmodifiableList(recipes); }

    @Override
    public void setRecipes(List<NamespacedKey> recipes) {
        this.recipes.clear();
        for (NamespacedKey recipe : recipes) addRecipe(recipe);
    }

    @Override
    public CraftMetaKnowledgeBook clone() {
        CraftMetaKnowledgeBook c = (CraftMetaKnowledgeBook) super.clone();
        c.recipes = new ArrayList<>(recipes);
        return c;
    }

    @Override
    int applyHash() {
        int hash = super.applyHash();
        return hasRecipes() ? CraftMetaKnowledgeBook.class.hashCode() ^ (61 * hash + 17 * recipes.hashCode()) : hash;
    }

    @Override
    boolean equalsCommon(CraftMetaItem meta) {
        return super.equalsCommon(meta) && (!(meta instanceof CraftMetaKnowledgeBook that) || recipes.equals(that.recipes));
    }

    @Override
    boolean notUncommon(CraftMetaItem meta) { return super.notUncommon(meta) && (meta instanceof CraftMetaKnowledgeBook || isBookEmpty()); }

    @Override
    ImmutableMap.Builder<String, Object> serialize(ImmutableMap.Builder<String, Object> builder) {
        super.serialize(builder);
        if (hasRecipes()) {
            List<String> names = new ArrayList<>(recipes.size());
            for (NamespacedKey recipe : recipes) names.add(recipe.toString());
            builder.put(BOOK_RECIPES.BUKKIT, names);
        }
        return builder;
    }
}

// Bukkit 지식 책(KNOWLEDGE_BOOK)의 메타 — Paper 1.21.1 CraftMetaKnowledgeBook. 풀리는 조리법 목록은 minecraft:recipes 컴포넌트에 둔다.
package org.bukkit.craftbukkit.inventory;

import com.google.common.collect.ImmutableList;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.serialization.DelegateDeserialization;
import org.bukkit.craftbukkit.util.CraftNamespacedKey;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.meta.KnowledgeBookMeta;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.nbt.NbtList;
import org.domi.furnace.api.nbt.Snbt;
import org.domi.furnace.compat.paper.ItemPdc;
import org.domi.furnace.compat.paper.MetaKind;

@DelegateDeserialization(SerializableMeta.class)
public class CraftMetaKnowledgeBook extends CraftMetaItem implements KnowledgeBookMeta {

    static final int MAX_RECIPES = Short.MAX_VALUE;

    CraftMetaKnowledgeBook(ItemStack work, EnumSet<ItemFlag> flags, ItemPdc pdc) { super(work, flags, pdc); }

    @Override
    MetaKind kind() { return MetaKind.KNOWLEDGE_BOOK; }

    private List<NamespacedKey> recipes() {
        List<NamespacedKey> out = new ArrayList<>();
        String raw = work.components().get(CraftMetaBook.RECIPES);
        if (raw != null && Snbt.parse(raw) instanceof NbtList l) {
            for (int i = 0; i < l.size(); i++) out.add(CraftNamespacedKey.fromString(l.getString(i)));
        }
        return out;
    }

    private void store(List<NamespacedKey> recipes) {
        if (recipes.isEmpty()) {
            clearComponent(CraftMetaBook.RECIPES);
            return;
        }
        NbtList l = new NbtList();
        for (NamespacedKey k : recipes) l.add(k.toString());
        setComponent(CraftMetaBook.RECIPES, Snbt.write(l));
    }

    @Override
    public boolean hasRecipes() { return !recipes().isEmpty(); }

    @Override
    public void addRecipe(NamespacedKey... recipes) {
        List<NamespacedKey> list = recipes();
        for (NamespacedKey recipe : recipes) {
            if (recipe != null && list.size() < MAX_RECIPES) list.add(recipe);
        }
        store(list);
    }

    @Override
    public List<NamespacedKey> getRecipes() { return Collections.unmodifiableList(recipes()); }

    @Override
    public void setRecipes(List<NamespacedKey> recipes) {
        store(new ArrayList<>());
        addRecipe(recipes.toArray(new NamespacedKey[0]));
    }

    @Override
    public CraftMetaKnowledgeBook clone() { return (CraftMetaKnowledgeBook) super.clone(); }

    @Override
    void serializeKind(Map<String, Object> out) {
        if (!hasRecipes()) return;
        List<String> keys = new ArrayList<>();
        for (NamespacedKey k : recipes()) keys.add(k.toString());
        out.put("Recipes", ImmutableList.copyOf(keys));
    }

    @Override
    void deserializeKind(Map<String, Object> map) {
        Object raw = map.get("Recipes");
        if (!(raw instanceof Iterable<?> it)) return;
        List<NamespacedKey> list = new ArrayList<>();
        for (Object o : it) {
            if (o instanceof String s) list.add(CraftNamespacedKey.fromString(s));
        }
        store(new ArrayList<>());
        addRecipe(list.toArray(new NamespacedKey[0]));
    }
}

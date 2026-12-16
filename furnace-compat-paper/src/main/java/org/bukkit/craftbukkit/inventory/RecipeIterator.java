package org.bukkit.craftbukkit.inventory;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.NoSuchElementException;
import org.bukkit.inventory.Recipe;

/** Server.recipeIterator(): 서버에 올라 있는 모든 레시피(Paper 와 같은 이름). remove() 는 그 레시피를 내린다. */
public class RecipeIterator implements Iterator<Recipe> {
    private final org.domi.furnace.api.recipe.RecipeRegistry registry = org.domi.furnace.compat.paper.Compat.furnace().recipes();
    private final Iterator<String> keys = new ArrayList<>(registry.keys()).iterator();
    private Recipe nextRecipe;
    private String nextKey;
    private String currentKey;

    public RecipeIterator() {}

    private void advance() {
        while (nextRecipe == null && keys.hasNext()) {
            String key = keys.next();
            var recipe = registry.get(key);
            if (recipe.isEmpty()) continue;
            nextRecipe = org.domi.furnace.compat.paper.CompatRecipes.toBukkit(key, recipe.get());
            nextKey = key;
        }
    }

    @Override
    public boolean hasNext() {
        advance();
        return nextRecipe != null;
    }

    @Override
    public Recipe next() {
        advance();
        if (nextRecipe == null) throw new NoSuchElementException();
        Recipe out = nextRecipe;
        currentKey = nextKey;
        nextRecipe = null;
        nextKey = null;
        return out;
    }

    @Override
    public void remove() {
        if (currentKey == null) throw new IllegalStateException();
        registry.remove(currentKey);
        currentKey = null;
    }
}

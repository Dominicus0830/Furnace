package org.bukkit.craftbukkit.inventory;

/** Bukkit 레시피를 서버 레시피 표에 올릴 수 있는 Craft 레시피(Paper 와 같은 이름). */
public interface CraftRecipe extends org.bukkit.inventory.Recipe {

    /** 서버 레시피 표에 올린다(소유 플러그인 없이 남는다). 같은 키가 이미 있으면 IllegalStateException("Duplicate recipe ignored with ID …"). */
    void addToCraftingManager();
}

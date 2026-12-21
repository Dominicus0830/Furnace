// 공개 API BrewingRecipes: 플러그인 몫을 이름으로 나눠 PotionBrewing 플러그인 레시피(Paper addPotionMix 와 같은 자리)에 건다.
package org.domi.furnace.server.plugin;

import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.recipe.BrewingMix;
import org.domi.furnace.api.recipe.BrewingRecipes;
import org.domi.furnace.server.item.PotionBrewing;

final class BrewingRecipesImpl implements BrewingRecipes {
    /** 이 API 로 건 키(플러그인이 꺼질 때 그 몫만 지운다). */
    private final Set<String> keys = ConcurrentHashMap.newKeySet();

    @Override
    public void register(FurnacePlugin plugin, String name, BrewingMix mix) {
        Objects.requireNonNull(mix, "mix");
        String key = key(plugin, name);
        var result = ApiConvert.item(mix.result());
        PotionBrewing.addCustomMix(key, result, s -> mix.input().test(ChunkInternalsImpl.apiItem(s)), s -> mix.ingredient().test(ChunkInternalsImpl.apiItem(s)));
        keys.add(key);
    }

    @Override
    public boolean unregister(FurnacePlugin plugin, String name) {
        String key = key(plugin, name);
        keys.remove(key);
        return PotionBrewing.removeCustomMix(key);
    }

    void removeAll(FurnacePlugin plugin) {
        String prefix = plugin.description().namespace() + ":";
        for (String k : keys) {
            if (k.startsWith(prefix) && keys.remove(k)) PotionBrewing.removeCustomMix(k);
        }
    }

    private static String key(FurnacePlugin plugin, String name) {
        Objects.requireNonNull(plugin, "plugin");
        if (name == null || name.isBlank() || name.indexOf(':') >= 0) throw new IllegalArgumentException("bad recipe name: " + name);
        return plugin.description().namespace() + ":" + name;
    }
}

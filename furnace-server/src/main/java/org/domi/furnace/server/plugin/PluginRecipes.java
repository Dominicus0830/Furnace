// 플러그인이 보는 레시피 레지스트리 — 서버 RecipeManager 위에 플러그인 소유권·제거 기록을 얹는다.
// 플러그인 레시피와 "내린 데이터 팩 레시피"는 /reload 로 매니저가 새로 만들어져도 reapply 로 다시 입힌다.
package org.domi.furnace.server.plugin;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.recipe.RecipeRegistry;
import org.domi.furnace.server.data.ResourceId;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.net.protocol.play.RecipeBookUpdate;
import org.domi.furnace.server.net.protocol.play.UpdateRecipes;
import org.domi.furnace.server.recipe.ApiRecipes;
import org.domi.furnace.server.recipe.Recipe;
import org.domi.furnace.server.recipe.RecipeManager;
import org.domi.furnace.server.i18n.Lang;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class PluginRecipes implements RecipeRegistry {

    private static final Logger log = LoggerFactory.getLogger("Furnace");

    private record Entry(FurnacePlugin owner, Recipe recipe) {}

    private final PluginHost host;
    /** 올라 있는 플러그인 레시피(등록 순). */
    private final Map<ResourceId, Entry> plugin = new LinkedHashMap<>();
    /** remove 로 내린 데이터 팩 레시피(되돌리기용 원본). */
    private final Map<ResourceId, Recipe> removed = new LinkedHashMap<>();

    /** 만들어 둔 API 모양(서버·API 레시피 모두 불변) — 플러그인이 레시피를 통째로 훑을 때마다 천여 개를 새로 만들지 않게. 매니저가 바뀌면 버린다. */
    private record Made(RecipeManager manager, Map<Same, org.domi.furnace.api.recipe.Recipe> byRecipe) {}

    /** 같은 객체인가로 견주는 열쇠. */
    private record Same(Recipe recipe) {
        @Override public boolean equals(Object o) { return o instanceof Same s && s.recipe == recipe; }

        @Override public int hashCode() { return System.identityHashCode(recipe); }
    }

    private volatile Made made;

    PluginRecipes(PluginHost host) { this.host = host; }

    private RecipeManager manager() {
        RecipeManager rm = host.core().recipes();
        if (rm == null) throw new IllegalStateException("there is no recipe data (the server started without data packs)");
        return rm;
    }

    @Override
    public java.util.OptionalInt cookingTime(org.domi.furnace.api.recipe.Recipe.CookingKind kind, org.domi.furnace.api.item.ItemStack input) {
        java.util.Objects.requireNonNull(kind, "kind");
        RecipeManager rm = host.core().recipes();
        if (rm == null || input == null || input.isEmpty()) return java.util.OptionalInt.empty();
        var e = rm.findCooking(kind.type(), toServer().apply(input));
        return e == null ? java.util.OptionalInt.empty() : java.util.OptionalInt.of(e.recipe().cookingTime());
    }

    private ApiRecipes.ToServer toServer() {
        var items = host.core().world().itemRegistry();
        return new ApiRecipes.ToServer() {
            @Override public org.domi.furnace.server.entity.ItemStack apply(org.domi.furnace.api.item.ItemStack s) {
                return org.domi.furnace.server.plugin.ApiConvert.item(s, items);
            }

            @Override public org.domi.furnace.api.item.ItemStack back(org.domi.furnace.server.entity.ItemStack s) {
                return org.domi.furnace.server.plugin.ApiConvert.item(s, items);
            }
        };
    }

    private ApiRecipes.ToApi toApi() {
        var items = host.core().world().itemRegistry();
        return s -> org.domi.furnace.server.plugin.ApiConvert.item(s, items);
    }

    private static ResourceId key(String key) {
        java.util.Objects.requireNonNull(key, "key");
        ResourceId id = key.indexOf(':') > 0 ? ResourceId.tryParse(key) : null;
        if (id == null) throw new IllegalArgumentException("a recipe key must be lowercase 'namespace:name': " + key);
        return id;
    }

    @Override
    public void register(FurnacePlugin owner, String key, org.domi.furnace.api.recipe.Recipe recipe) {
        java.util.Objects.requireNonNull(owner, "owner");
        add(owner, key, recipe);
    }

    @Override
    public void registerPermanent(String key, org.domi.furnace.api.recipe.Recipe recipe) { add(null, key, recipe); }

    private synchronized void add(FurnacePlugin owner, String key, org.domi.furnace.api.recipe.Recipe recipe) {
        java.util.Objects.requireNonNull(recipe, "recipe");
        ResourceId id = key(key);
        RecipeManager rm = manager();
        if (rm.recipe(id) != null) throw new IllegalArgumentException("recipe key already exists: " + key + " (remove it first to replace it)");
        Recipe converted = ApiRecipes.toServer(recipe, rm.context(), toServer());
        rm.change(Map.of(id, converted), List.of());
        plugin.put(id, new Entry(owner, converted));
        broadcast(rm, List.of());
    }

    @Override
    public synchronized boolean remove(String key) {
        ResourceId id = key(key);
        RecipeManager rm = host.core().recipes();
        if (rm == null) return false;
        Entry mine = plugin.remove(id);
        if (mine == null) {
            Recipe original = rm.recipe(id);
            if (original == null) return false;
            removed.put(id, original);
        }
        List<ResourceId> gone = rm.change(Map.of(), List.of(id));
        broadcast(rm, gone);
        return !gone.isEmpty();
    }

    @Override
    public synchronized void clear() {
        RecipeManager rm = manager();
        List<ResourceId> all = new ArrayList<>(rm.ids());
        if (all.isEmpty()) return;
        for (ResourceId id : all) {
            Entry mine = plugin.remove(id);
            if (mine == null) {
                Recipe original = rm.recipe(id);
                if (original != null) removed.put(id, original);
            }
        }
        broadcast(rm, rm.change(Map.of(), all));
    }

    @Override
    public synchronized void resend() { broadcast(manager(), List.of()); }

    @Override
    public synchronized void reset() {
        RecipeManager rm = manager();
        List<ResourceId> mine = new ArrayList<>(plugin.keySet());
        plugin.clear();
        Map<ResourceId, Recipe> back = new LinkedHashMap<>(removed);
        removed.clear();
        List<ResourceId> gone = mine.isEmpty() ? List.of() : rm.change(Map.of(), mine);
        if (!back.isEmpty()) rm.change(back, List.of());
        broadcast(rm, gone);
    }

    @Override
    public Optional<CraftMatch> findCrafting(List<org.domi.furnace.api.item.ItemStack> grid) {
        java.util.Objects.requireNonNull(grid, "grid");
        if (grid.size() > 9) throw new IllegalArgumentException("a crafting matrix has at most 9 slots: " + grid.size());
        RecipeManager rm = host.core().recipes();
        if (rm == null) return Optional.empty();
        var conv = toServer();
        List<org.domi.furnace.server.entity.ItemStack> cells = new ArrayList<>(9);
        for (int i = 0; i < 9; i++) {
            var a = i < grid.size() ? grid.get(i) : null;
            cells.add(a == null || a.isEmpty() ? org.domi.furnace.server.entity.ItemStack.EMPTY : conv.apply(a));
        }
        var pos = org.domi.furnace.server.recipe.CraftingInput.positioned(3, 3, cells);
        var entry = rm.findCrafting(pos.input(), null);
        if (entry == null) return Optional.empty();
        var ctx = rm.context();
        var out = toApi();
        var result = entry.recipe().assemble(pos.input(), ctx);
        var rest = entry.recipe().remainingItems(pos.input(), ctx);
        // 바닐라처럼 맞춘 입력(빈 줄·열을 자른 것)의 칸 순서 그대로 둔다 — Paper craftItemResult 가 이 목록을 칸 번호로 그대로 쓴다
        List<org.domi.furnace.api.item.ItemStack> remaining = new ArrayList<>(rest.size());
        for (var r : rest) remaining.add(r == null || r.isEmpty() ? org.domi.furnace.api.item.ItemStack.EMPTY : out.apply(r));
        return Optional.of(new CraftMatch(entry.id().toString(), ApiRecipes.toApi(entry.recipe(), ctx, out), result.isEmpty()
                ? org.domi.furnace.api.item.ItemStack.EMPTY : out.apply(result), List.copyOf(remaining)));
    }

    @Override
    public synchronized boolean restore(String key) {
        ResourceId id = key(key);
        RecipeManager rm = host.core().recipes();
        Recipe original = removed.get(id);
        if (rm == null || original == null || rm.recipe(id) != null) return false;
        removed.remove(id);
        rm.change(Map.of(id, original), List.of());
        broadcast(rm, List.of());
        return true;
    }

    @Override
    public Optional<org.domi.furnace.api.recipe.Recipe> get(String key) {
        RecipeManager rm = host.core().recipes();
        ResourceId id = ResourceId.tryParse(key);
        if (rm == null || id == null) return Optional.empty();
        Recipe r = rm.recipe(id);
        if (r == null) return Optional.empty();
        Made made = this.made;
        if (made == null || made.manager != rm) this.made = made = new Made(rm, new java.util.concurrent.ConcurrentHashMap<>());
        return Optional.of(made.byRecipe.computeIfAbsent(new Same(r), k -> ApiRecipes.toApi(r, rm.context(), toApi())));
    }

    @Override
    public Collection<String> keys() {
        RecipeManager rm = host.core().recipes();
        if (rm == null) return List.of();
        List<String> out = new ArrayList<>(rm.size());
        for (ResourceId id : rm.ids()) out.add(id.toString());
        return java.util.Collections.unmodifiableList(out);
    }

    @Override
    public synchronized Collection<String> keys(FurnacePlugin owner) {
        List<String> out = new ArrayList<>();
        for (var e : plugin.entrySet()) if (e.getValue().owner() == owner) out.add(e.getKey().toString());
        return out;
    }

    @Override
    public synchronized boolean isPluginRecipe(String key) {
        ResourceId id = ResourceId.tryParse(key);
        return id != null && plugin.containsKey(id);
    }

    /** 플러그인이 꺼질 때 — 그 플러그인의 레시피를 모두 내린다(한 번에, 방송 한 번). */
    synchronized void removeAll(FurnacePlugin owner) {
        RecipeManager rm = host.core().recipes();
        List<ResourceId> mine = new ArrayList<>();
        for (var e : plugin.entrySet()) if (e.getValue().owner() == owner) mine.add(e.getKey());
        if (mine.isEmpty()) return;
        for (ResourceId id : mine) plugin.remove(id);
        if (rm == null) return;
        broadcast(rm, rm.change(Map.of(), mine));
    }

    /**
     * /reload 로 매니저가 새로 만들어졌을 때(데이터 팩 레시피만 든 상태) 플러그인 레시피와 제거 기록을 다시 입힌다. 패킷은 보내지 않는다 —
     * 호출한 쪽(리로드 리스너)이 레시피 목록을 보낸다. 레시피 북에서 내려간 레시피는 잊게 한다.
     */
    public synchronized void reapply(RecipeManager fresh) {
        // 제거 기록: 새 데이터 팩에 아직 있는 것만 유지하고 원본을 새 객체로 바꾼다
        Set<ResourceId> drop = new LinkedHashSet<>();
        for (var it = removed.entrySet().iterator(); it.hasNext(); ) {
            var e = it.next();
            Recipe now = fresh.recipe(e.getKey());
            if (now == null) it.remove();
            else {
                e.setValue(now);
                drop.add(e.getKey());
            }
        }
        Map<ResourceId, Recipe> add = new LinkedHashMap<>();
        for (var it = plugin.entrySet().iterator(); it.hasNext(); ) {
            var e = it.next();
            if (fresh.recipe(e.getKey()) != null && !drop.contains(e.getKey())) {
                log.warn(Lang.t("recipes.removed", e.getKey()));
                it.remove();
                continue;
            }
            add.put(e.getKey(), e.getValue().recipe());
        }
        if (add.isEmpty() && drop.isEmpty()) return;
        fresh.change(add, drop);
        if (drop.isEmpty()) return;
        List<ResourceId> gone = new ArrayList<>(drop);
        for (Player p : host.core().players()) forget(p, gone);
    }

    private static void forget(Player p, List<ResourceId> ids) {
        List<ResourceId> removedFromBook = p.recipeBook().removeRecipes(ids);
        if (!removedFromBook.isEmpty()) p.send(p.recipeBook().packet(RecipeBookUpdate.REMOVE, removedFromBook));
    }

    /** 바뀐 레시피 목록을 접속자 모두에게 다시 보내고, 내려간 레시피는 레시피 북에서 잊게 한다. */
    private void broadcast(RecipeManager rm, List<ResourceId> gone) {
        var packet = new UpdateRecipes(rm.networkBody());
        for (Player p : host.core().players()) {
            if (!gone.isEmpty()) forget(p, gone);
            p.send(packet);
        }
    }
}

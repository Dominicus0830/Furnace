// 레시피 매니저(바닐라 RecipeManager) — 데이터 팩 recipe/ 를 읽는다. 순서는 바닐라와 같다:
// 1.21.3 부터 레시피 표의 순서는 파일 id 순(TreeMap: 경로, 이름공간)이다. 첫 일치·석재 절단기 버튼·레시피 표시 번호가 이 순서를 따른다.
// update_recipes 본문과 표시 정보는 표를 만들 때 한 번만 만든다.
package org.domi.furnace.server.recipe;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.data.ResourceId;
import org.domi.furnace.server.data.ResourceManager;
import org.domi.furnace.server.net.io.Types;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@VanillaPort("net.minecraft.world.item.crafting.RecipeManager")
public final class RecipeManager {

    private static final Logger log = LoggerFactory.getLogger("Furnace");

    /** 바닐라 RECIPE_SERIALIZER 레지스트리 순서. */
    static final List<String> SERIALIZERS = List.of(
        "minecraft:crafting_shaped", "minecraft:crafting_shapeless", "minecraft:crafting_special_armordye",
        "minecraft:crafting_special_bookcloning", "minecraft:crafting_special_mapcloning", "minecraft:crafting_special_mapextending",
        "minecraft:crafting_special_firework_rocket", "minecraft:crafting_special_firework_star",
        "minecraft:crafting_special_firework_star_fade", "minecraft:crafting_special_tippedarrow",
        "minecraft:crafting_special_bannerduplicate", "minecraft:crafting_special_shielddecoration",
        "minecraft:crafting_transmute", "minecraft:crafting_special_repairitem", "minecraft:smelting", "minecraft:blasting", "minecraft:smoking",
        "minecraft:campfire_cooking", "minecraft:stonecutting", "minecraft:smithing_transform", "minecraft:smithing_trim",
        "minecraft:crafting_decorated_pot");

    public static int serializerIndex(String type) {
        int i = SERIALIZERS.indexOf(type);
        if (i < 0) throw new IllegalArgumentException("Unknown recipe serializer " + type);
        return i;
    }

    /** 직렬화기 → 레시피 타입(바닐라 RecipeType). */
    static String recipeType(String serializer) {
        if (serializer.startsWith("minecraft:crafting_")) return "minecraft:crafting";
        if (serializer.startsWith("minecraft:smithing_")) return "minecraft:smithing";
        return serializer; // smelting·blasting·smoking·campfire_cooking·stonecutting
    }

    /** 레시피 하나(id + 레시피) — 제작대와 조합법 책 놓기가 쓴다. */
    public record CraftingEntry(ResourceId id, Recipe recipe) {
        public boolean isSpecial() { return recipe.isSpecial(); }
    }

    /** 한 시점의 레시피 표와 거기서 만든 색인·네트워크 본문. 바꿀 때마다 새로 만들어 통째로 바꿔 끼운다(읽는 쪽은 락이 없다). */
    private static final class State {
        final Map<ResourceId, Recipe> byName;
        private volatile byte[] networkBody;
        private volatile Displays displays;
        private final RecipeContext ctx;
        final List<CraftingEntry> crafting;
        final List<StonecuttingEntry> stonecutting;
        final List<SmithingEntry> smithing;
        final Map<String, List<CookingEntry>> cooking;

        /** 데이터 팩 파일에서 읽은 레시피의 원문(플러그인이 더하거나 바꾼 id 는 없다). */
        final Map<ResourceId, JsonObject> json;
        private volatile org.domi.furnace.server.data.JsonSources sourceView;

        State(Map<ResourceId, Recipe> byName, RecipeContext ctx, Map<ResourceId, JsonObject> json) {
            this.byName = byName;
            this.json = json;
            // 바닐라 byType(CRAFTING) — 레시피 맵 순서 그대로(getRecipeFor 가 첫 일치를 고르므로 순서가 결과를 정한다)
            List<CraftingEntry> c = new ArrayList<>();
            for (var e : byName.entrySet()) if (e.getValue().isCrafting()) c.add(new CraftingEntry(e.getKey(), e.getValue()));
            this.crafting = List.copyOf(c);
            List<StonecuttingEntry> sc = new ArrayList<>();
            for (var e : byName.entrySet()) if (e.getValue() instanceof Recipe.Stonecutting r) sc.add(new StonecuttingEntry(e.getKey(), r));
            this.stonecutting = List.copyOf(sc);
            List<SmithingEntry> sm = new ArrayList<>();
            for (var e : byName.entrySet()) if (e.getValue() instanceof Recipe.Smithing r) sm.add(new SmithingEntry(e.getKey(), r));
            this.smithing = List.copyOf(sm);
            Map<String, List<CookingEntry>> ck = new HashMap<>();
            for (var e : byName.entrySet()) if (e.getValue() instanceof Recipe.Cooking r) ck.computeIfAbsent(r.type(), k -> new ArrayList<>()).add(new CookingEntry(e.getKey(), r));
            this.cooking = ck;
            this.ctx = ctx;
        }

        /** 바닐라 finalizeRecipeLoading 의 표시 목록(unpackRecipeInfo): 레시피 순서대로 번호를 매긴다. 처음 쓸 때 만든다. */
        Displays displays() {
            Displays d = displays;
            if (d != null) return d;
            synchronized (this) {
                if ((d = displays) != null) return d;
                List<RecipeDisplays.Entry> all = new ArrayList<>();
                Map<ResourceId, Integer> byRecipe = new HashMap<>();
                Map<String, Integer> groups = new HashMap<>();
                for (var e : byName.entrySet()) {
                    Recipe r = e.getValue();
                    String group = r.group();
                    int g = group.isEmpty() ? -1 : groups.computeIfAbsent(group, k -> groups.size());
                    RecipeDisplay display = RecipeDisplays.display(r, ctx);
                    if (display == null) continue;
                    byRecipe.put(e.getKey(), all.size());
                    all.add(new RecipeDisplays.Entry(all.size(), e.getKey(), display, g, RecipeDisplays.category(r),
                            r.isSpecial() ? null : RecipeDisplays.requirements(r, ctx), r.showNotification()));
                }
                return displays = new Displays(List.copyOf(all), byRecipe);
            }
        }

        /** update_recipes 본문: 칸이 받는 재료 묶음 표(RecipePropertySet) + 석재 절단기 목록(재료, 결과 표시). */
        byte[] networkBody() {
            byte[] body = networkBody;
            if (body != null) return body;
            Map<String, java.util.TreeSet<Integer>> sets = new LinkedHashMap<>();
            for (String key : PROPERTY_SETS) sets.put(key, new java.util.TreeSet<>());
            for (SmithingEntry e : smithing) {
                if (RecipeDisplays.impossible(e.recipe(), ctx)) continue;
                addItems(sets.get("minecraft:smithing_template"), e.recipe().template());
                addItems(sets.get("minecraft:smithing_base"), e.recipe().base());
                addItems(sets.get("minecraft:smithing_addition"), e.recipe().addition());
            }
            String[][] cooked = {{"minecraft:smelting", "minecraft:furnace_input"}, {"minecraft:blasting", "minecraft:blast_furnace_input"},
                    {"minecraft:smoking", "minecraft:smoker_input"}, {"minecraft:campfire_cooking", "minecraft:campfire_input"}};
            for (String[] c : cooked) {
                for (CookingEntry e : cooking.getOrDefault(c[0], List.of())) {
                    if (!RecipeDisplays.impossible(e.recipe(), ctx)) addItems(sets.get(c[1]), e.recipe().ingredient());
                }
            }
            ByteBuf buf = Unpooled.buffer();
            Types.writeVarInt(buf, sets.size());
            for (var e : sets.entrySet()) {
                Types.writeString(buf, e.getKey());
                Types.writeVarInt(buf, e.getValue().size());
                for (int id : e.getValue()) Types.writeVarInt(buf, id);
            }
            List<StonecuttingEntry> cuts = stonecutting.stream().filter(e -> !RecipeDisplays.impossible(e.recipe(), ctx)).toList();
            Types.writeVarInt(buf, cuts.size());
            for (StonecuttingEntry e : cuts) {
                e.recipe().ingredient().writeContents(buf, ctx);
                new SlotDisplay.Stack(e.recipe().result().stack(ctx)).write(buf);
            }
            body = new byte[buf.readableBytes()];
            buf.readBytes(body);
            buf.release();
            return networkBody = body;
        }

        private void addItems(java.util.Set<Integer> set, Ingredient i) {
            if (i.isEmpty()) return;
            for (int id : i.itemIds(ctx)) set.add(id);
        }
    }

    private record Displays(List<RecipeDisplays.Entry> all, Map<ResourceId, Integer> byRecipe) { }

    /** 바닐라 RecipePropertySet 7종(클라이언트가 칸에 놓을 수 있는 아이템을 안다). */
    private static final List<String> PROPERTY_SETS = List.of("minecraft:smithing_base", "minecraft:smithing_template",
            "minecraft:smithing_addition", "minecraft:furnace_input", "minecraft:blast_furnace_input", "minecraft:smoker_input",
            "minecraft:campfire_input");

    private volatile State state;
    private final RecipeContext ctx;

    /**
     * 지금 표의 원문 한 벌(NMS RecipeManager 다리가 Paper 코덱으로 다시 읽는다): 표 순서의 id 전부와, 데이터 팩 파일에서 읽은 레시피의 원문.
     * 표가 바뀌기 전까지 같은 객체.
     */
    public org.domi.furnace.server.data.JsonSources sources() {
        State st = state;
        var v = st.sourceView;
        if (v == null) {
            synchronized (st) {
                if ((v = st.sourceView) == null) {
                    List<String> order = new ArrayList<>(st.byName.size());
                    for (ResourceId id : st.byName.keySet()) order.add(id.toString());
                    Map<String, String> json = new LinkedHashMap<>();
                    for (var e : st.json.entrySet()) json.put(e.getKey().toString(), e.getValue().toString());
                    int fromPacks = 0;   // 앞에서부터 원문이 있는(데이터 팩에서 읽은) 레시피 수
                    while (fromPacks < order.size() && json.containsKey(order.get(fromPacks))) fromPacks++;
                    st.sourceView = v = new org.domi.furnace.server.data.JsonSources(List.copyOf(order), fromPacks,
                            java.util.Collections.unmodifiableMap(json));
                }
            }
        }
        return v;
    }

    public record CookingEntry(ResourceId id, Recipe.Cooking recipe) { }
    private final Recipe.TrimData trims;

    public record SmithingEntry(ResourceId id, Recipe.Smithing recipe) { }

    public record StonecuttingEntry(ResourceId id, Recipe.Stonecutting recipe) { }

    private RecipeManager(Map<ResourceId, Recipe> byName, RecipeContext ctx, Recipe.TrimData trims, Map<ResourceId, JsonObject> json) {
        this.trims = trims;
        this.ctx = ctx;
        this.state = new State(byName, ctx, json);
    }

    /**
     * 레시피를 한 번에 바꾼다(플러그인 등록·제거). remove 를 먼저 적용하고 add 를 맵 끝에 붙인다(제작은 맵 순서의 첫 일치라 데이터 팩 레시피가 먼저 맞는다).
     * 새 표를 다 만든 뒤 한 번에 바꿔 끼우므로 읽는 쪽은 옛 표나 새 표 중 하나만 본다. 모든 스레드에서 불러도 된다.
     * @return 실제로 지운 id
     */
    public synchronized List<ResourceId> change(Map<ResourceId, Recipe> add, java.util.Collection<ResourceId> remove) {
        Map<ResourceId, Recipe> next = new LinkedHashMap<>(state.byName);
        List<ResourceId> removed = new ArrayList<>();
        for (ResourceId id : remove) if (next.remove(id) != null) removed.add(id);
        next.putAll(add);
        Map<ResourceId, JsonObject> json = new HashMap<>(state.json);
        json.keySet().removeAll(removed);
        json.keySet().removeAll(add.keySet());
        state = new State(next, ctx, json);
        return removed;
    }

    public static RecipeManager load(ResourceManager rm, RecipeContext ctx) {
        // 바닐라 RecipeManager.prepare: SortedMap(파일 id 순)
        Map<ResourceId, JsonObject> prepared = new java.util.TreeMap<>();
        String prefix = "recipe/";
        for (var e : rm.listResources("recipe", id -> id.path().endsWith(".json")).entrySet()) {
            ResourceId file = e.getKey();
            ResourceId id = file.withPath(file.path().substring(prefix.length(), file.path().length() - ".json".length()));
            try (InputStream in = e.getValue().open().get()) {
                prepared.put(id, JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject());
            } catch (Exception ex) {
                log.error("Couldn't parse data file {} from {}", id, file, ex);
            }
        }
        Map<ResourceId, Recipe> byName = new LinkedHashMap<>();
        Map<ResourceId, JsonObject> json = new HashMap<>();
        for (var e : prepared.entrySet()) {
            try {
                byName.put(e.getKey(), Recipe.parse(e.getValue(), ctx));
                json.put(e.getKey(), e.getValue());
            } catch (RuntimeException ex) {
                log.error("Parsing error loading recipe {}", e.getKey(), ex);
            }
        }
        for (var e : byName.entrySet()) {
            if (RecipeDisplays.impossible(e.getValue(), ctx)) log.warn("Recipe {} can't be placed due to empty ingredients and will be ignored", e.getKey());
        }
        log.info("Loaded {} recipes", byName.size());
        return new RecipeManager(byName, ctx, loadTrims(rm), json);
    }

    /** 데이터 팩의 trim_material(ingredient)·trim_pattern(template_item)을 읽는다. */
    private static Recipe.TrimData loadTrims(ResourceManager rm) {
        Map<ResourceId, ResourceId> materials = new HashMap<>(), patterns = new HashMap<>();
        for (var e : rm.listResources("trim_material", id -> id.path().endsWith(".json")).entrySet()) {
            try (InputStream in = e.getValue().open().get()) {
                JsonObject o = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
                materials.put(ResourceId.parse(o.get("ingredient").getAsString()), trimId(e.getKey(), "trim_material"));
            } catch (Exception ex) {
                log.error("Couldn't parse trim material {}", e.getKey(), ex);
            }
        }
        for (var e : rm.listResources("trim_pattern", id -> id.path().endsWith(".json")).entrySet()) {
            try (InputStream in = e.getValue().open().get()) {
                JsonObject o = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
                patterns.put(ResourceId.parse(o.get("template_item").getAsString()), trimId(e.getKey(), "trim_pattern"));
            } catch (Exception ex) {
                log.error("Couldn't parse trim pattern {}", e.getKey(), ex);
            }
        }
        return new Recipe.TrimData(materials, patterns);
    }

    private static ResourceId trimId(ResourceId file, String dir) {
        return file.withPath(file.path().substring(dir.length() + 1, file.path().length() - ".json".length()));
    }

    /** 바닐라 getRecipesFor(SMITHING, input): 맞는 레시피를 레시피 표 순서로(첫째가 쓰인다). */
    public List<SmithingEntry> findSmithing(org.domi.furnace.server.entity.ItemStack t, org.domi.furnace.server.entity.ItemStack b,
            org.domi.furnace.server.entity.ItemStack a) {
        List<SmithingEntry> out = new ArrayList<>();
        for (SmithingEntry e : state.smithing) if (e.recipe().matches(t, b, a, ctx)) out.add(e);
        return out;
    }

    /** 칸 확인용(Menu 의 mayPlace): 그 칸에 놓을 수 있는 레시피가 하나라도 있는가. slot 0 거푸집, 1 밑감, 2 재료. */
    public boolean smithingAccepts(int slot, org.domi.furnace.server.entity.ItemStack s) {
        for (SmithingEntry e : state.smithing) {
            if (slot == 0 ? e.recipe().isTemplate(s, ctx) : slot == 1 ? e.recipe().isBase(s, ctx) : e.recipe().isAddition(s, ctx)) return true;
        }
        return false;
    }

    /** 바닐라 getRecipeFor(SMELTING/BLASTING/SMOKING, input): 레시피 맵 순서의 첫 일치. type = minecraft:smelting 등. */
    public CookingEntry findCooking(String type, org.domi.furnace.server.entity.ItemStack input) {
        if (input.isEmpty()) return null;
        for (CookingEntry e : state.cooking.getOrDefault(type, List.of())) if (e.recipe().ingredient().test(input, ctx)) return e;
        return null;
    }

    public List<SmithingEntry> smithingRecipes() { return state.smithing; }

    public Recipe.TrimData trims() { return trims; }

    public Recipe recipe(ResourceId id) { return state.byName.get(id); }

    public Collection<ResourceId> ids() { return state.byName.keySet(); }

    public int size() { return state.byName.size(); }

    public RecipeContext context() { return ctx; }

    /** 제작대 레시피 id → 항목(없거나 제작대 레시피가 아니면 null). */
    public CraftingEntry craftingEntry(ResourceId id) {
        Recipe r = state.byName.get(id);
        return r != null && r.isCrafting() ? new CraftingEntry(id, r) : null;
    }

    /**
     * 바닐라 getRecipeFor(CRAFTING, input, level, lastRecipe): 빈 입력이면 없음, 지난 레시피가 아직 맞으면 그것, 아니면 순서대로 첫 일치.
     */
    public CraftingEntry findCrafting(CraftingInput input, CraftingEntry last) {
        if (input.isEmpty()) return null;
        State st = state;
        // 지난 레시피는 아직 표에 있을 때만(플러그인이 내렸거나 바꿨으면 다시 찾는다)
        if (last != null && st.byName.get(last.id()) == last.recipe() && last.recipe().matches(input, ctx)) return last;
        for (CraftingEntry e : st.crafting) if (e.recipe().matches(input, ctx)) return e;
        return null;
    }

    /** 이 이름의 석재 절단 레시피(없으면 null). */
    public StonecuttingEntry stonecutting(String id) {
        for (StonecuttingEntry e : state.stonecutting) if (e.id().toString().equals(id)) return e;
        return null;
    }

    /** 바닐라 stonecutterRecipes().selectByInput: 재료가 맞는 레시피를 레시피 표 순서로 — 클라이언트 버튼 번호와 같아야 한다. */
    public List<StonecuttingEntry> findStonecutting(org.domi.furnace.server.entity.ItemStack input) {
        List<StonecuttingEntry> out = new ArrayList<>();
        for (StonecuttingEntry e : state.stonecutting) if (e.recipe().ingredient().test(input, ctx)) out.add(e);
        return out;
    }

    /**
     * Item.getDescriptionId: 블록 아이템은 block.<ns>.<path>, 그 밖은 item.<ns>.<path>. 블록과 이름이 같은데 블록 키가 아닌 것은 밀(그냥 Item)과
     * 네더 사마귀(ItemNameBlockItem) 둘뿐이다(1.21.1 jar 의 Items 등록 대조 — 호환 계층 Item#getDescriptionId 와 같은 규칙).
     */
    public static String descriptionId(ResourceId item) {
        String key = item.toString();
        boolean block = org.domi.furnace.server.item.ItemContext.installed()
                && !key.equals("minecraft:wheat") && !key.equals("minecraft:nether_wart")
                && org.domi.furnace.server.item.ItemContext.id("minecraft:block", key) != null;
        return (block ? "block." : "item.") + item.namespace() + "." + item.path().replace('/', '.');
    }

    /** 바닐라 getRemainingItemsFor(CRAFTING, input): 일치하는 레시피의 남는 아이템, 없으면 입력 그대로. */
    public List<org.domi.furnace.server.entity.ItemStack> remainingItems(CraftingInput input) {
        CraftingEntry e = findCrafting(input, null);
        if (e != null) return e.recipe().remainingItems(input, ctx);
        return new ArrayList<>(input.items());
    }

    /** update_recipes 본문(재료 묶음 표 + 석재 절단기 목록). */
    public byte[] networkBody() { return state.networkBody(); }

    /** 표시 전체(번호 순). */
    public List<RecipeDisplays.Entry> displays() { return state.displays().all(); }

    /** 번호의 표시(범위 밖이면 null). */
    public RecipeDisplays.Entry display(int id) {
        List<RecipeDisplays.Entry> all = state.displays().all();
        return id >= 0 && id < all.size() ? all.get(id) : null;
    }

    /** 이 레시피의 표시(특수 제작처럼 없으면 null). */
    public RecipeDisplays.Entry displayOf(ResourceId recipe) {
        Displays d = state.displays();
        Integer n = d.byRecipe().get(recipe);
        return n == null ? null : d.all().get(n);
    }
}

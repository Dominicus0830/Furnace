package org.domi.furnace.compat.nms;

import com.google.common.collect.ForwardingMap;
import com.google.common.collect.ForwardingMultimap;
import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.LinkedHashMultimap;
import com.google.common.collect.Maps;
import com.google.common.collect.Multimap;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.invoke.VarHandle;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import net.minecraft.core.NonNullList;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import org.bukkit.NamespacedKey;
import org.bukkit.craftbukkit.inventory.CraftItemStack;
import org.bukkit.craftbukkit.inventory.CraftRecipe;
import org.bukkit.inventory.RecipeChoice;
import org.domi.furnace.api.internal.Internals;
import org.domi.furnace.compat.CompatInternals;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.compat.paper.CompatRecipes;

/**
 * 서버 레시피 표를 비추는 Paper {@code RecipeManager}(2026-12-20, {@code MinecraftServer.resources} 다리).
 * <p>읽기: 공개 칸 {@code byType}·{@code byName} 은 서버 표가 바뀔 때마다 다시 만드는 한 벌을 가리키는 보기라, Paper 몸통(getRecipeFor·byKey·
 * getRecipes 등)과 칸을 바로 읽는 플러그인이 모두 지금 서버 레시피를 본다. 한 벌은 Paper 가 만드는 것과 같다 — 데이터 팩 레시피는 서버가 받아들인
 * 원문 JSON 을 Paper {@code Recipe.CODEC} 으로 읽어 {@code apply} 처럼(ImmutableMultimap → LinkedHashMultimap, HashMap), 플러그인이 API 로 더한
 * 레시피는 그 뒤에 더한 차례로 {@code addRecipe} 처럼 붙이고, 값은 Paper {@code Craft*Recipe.addToCraftingManager} 와 같은 생성자로 만든다.
 * <p>쓰기: {@code addRecipe}·{@code removeRecipe}·{@code clearRecipes}·{@code replaceRecipes} 는 서버 레시피 표로 간다(Bukkit addRecipe·removeRecipe·
 * clearRecipes 와 같은 길). NMS 레시피는 Paper {@code toBukkitRecipe} 로 Bukkit 레시피가 된 뒤 올라간다.
 */
public final class NmsRecipeManager extends RecipeManager {

    private static final org.slf4j.Logger LOGGER = org.slf4j.LoggerFactory.getLogger(RecipeManager.class);

    /** 서버 표 한 벌(서버 원문 객체가 같으면 같은 벌). */
    private record Snapshot(Internals.DataSources sources, Multimap<Object, RecipeHolder<?>> byType, Map<ResourceLocation, RecipeHolder<?>> byName) {}

    private volatile Snapshot snapshot;

    public NmsRecipeManager() {
        super(net.minecraft.core.RegistryAccess.SERVER);
        Fields.BY_TYPE.set(this, new LiveByType());
        Fields.BY_NAME.set(this, new LiveByName());
    }

    private Snapshot snapshot() {
        Internals.DataSources src = CompatInternals.get().recipeSources();
        Snapshot s = snapshot;
        if (s != null && s.sources() == src) return s;
        synchronized (this) {
            s = snapshot;
            if (s != null && s.sources() == src) return s;
            snapshot = s = Lib.build(src);
            return s;
        }
    }

    /** DFU 를 만지는 몸통 — DFU 가 붙은 뒤에만 링크된다(CompatLinkTest). */
    static final class Lib {

        private Lib() {}

        /** Paper apply(데이터 팩 레시피) 뒤 addRecipe(플러그인 레시피, 더한 차례) 와 같은 모양으로 만든다. */
        static Snapshot build(Internals.DataSources src) {
            if (src == null) return new Snapshot(null, LinkedHashMultimap.create(), Maps.newHashMap());
            var ops = net.minecraft.resources.RegistryOps.create(NmsDataDrivenRegistries.Lib.jsonOps(), net.minecraft.core.RegistryAccess.SERVER);
            com.mojang.serialization.Codec<Recipe<?>> codec = codec();
            ImmutableMultimap.Builder<Object, RecipeHolder<?>> types = ImmutableMultimap.builder();
            ImmutableMap.Builder<ResourceLocation, RecipeHolder<?>> names = ImmutableMap.builder();
            List<RecipeHolder<?>> added = new ArrayList<>();
            for (String id : src.order()) {
                String json = src.json().get(id);
                ResourceLocation key = ResourceLocation.parse(id);
                if (json != null) {
                    try {
                        Recipe<?> recipe = codec.parse(ops, com.google.gson.JsonParser.parseString(json)).getOrThrow(com.google.gson.JsonParseException::new);
                        RecipeHolder<?> h = new RecipeHolder<>(key, recipe);
                        types.put(Calls.type(recipe), h);
                        names.put(key, h);
                    } catch (IllegalArgumentException | com.google.gson.JsonParseException e) {
                        LOGGER.error("Parsing error loading recipe {}", key, e);   // Paper apply 와 같은 문구
                    }
                } else {
                    var api = Compat.furnace().recipes().get(id);
                    if (api.isEmpty()) continue;
                    Recipe<?> recipe = fromApi(id, api.get());
                    if (recipe != null) added.add(new RecipeHolder<>(key, recipe));
                }
            }
            Multimap<Object, RecipeHolder<?>> byType = LinkedHashMultimap.create(types.build());
            Map<ResourceLocation, RecipeHolder<?>> byName = Maps.newHashMap(names.build());
            for (RecipeHolder<?> h : added) {
                if (byName.containsKey(h.id())) continue;
                byType.put(Calls.type(h.value()), h);
                byName.put(h.id(), h);
            }
            return new Snapshot(src, byType, byName);
        }

        @SuppressWarnings("unchecked")
        private static com.mojang.serialization.Codec<Recipe<?>> codec() {
            try {
                return (com.mojang.serialization.Codec<Recipe<?>>) Recipe.class.getField("CODEC").get(null);
            } catch (ReflectiveOperationException e) {
                throw new UnsupportedNmsCall("RecipeManager", "the full shell Recipe is not loaded");
            }
        }
    }

    /** 플러그인이 API 로 더한 레시피 → NMS 레시피(Paper Craft*Recipe.addToCraftingManager 의 생성과 같다). 특수 레시피는 null(플러그인은 더할 수 없다). */
    static Recipe<?> fromApi(String id, org.domi.furnace.api.recipe.Recipe api) {
        org.bukkit.inventory.Recipe b = CompatRecipes.toBukkit(id, api);
        return switch (b) {
            case org.bukkit.craftbukkit.inventory.CraftShapedRecipe s -> {
                Map<Character, RecipeChoice> ingred = s.getChoiceMap();
                String[] shape = replaceUndefinedIngredientsWithEmpty(s.getShape(), ingred);
                ingred.values().removeIf(Objects::isNull);
                Map<Character, Ingredient> data = Maps.transformValues(ingred, c -> s.toNMS(c, false));
                yield new net.minecraft.world.item.crafting.ShapedRecipe(s.getGroup(), CraftRecipe.getCategory(s.getCategory()),
                        net.minecraft.world.item.crafting.ShapedRecipePattern.of(data, shape), CraftItemStack.asNMSCopy(s.getResult()));
            }
            case org.bukkit.craftbukkit.inventory.CraftShapelessRecipe s -> {
                List<RecipeChoice> list = s.getChoiceList();
                NonNullList<Ingredient> data = NonNullList.withSize(list.size(), Ingredient.EMPTY);
                for (int i = 0; i < list.size(); i++) data.set(i, s.toNMS(list.get(i), true));
                yield new net.minecraft.world.item.crafting.ShapelessRecipe(s.getGroup(), CraftRecipe.getCategory(s.getCategory()),
                        CraftItemStack.asNMSCopy(s.getResult()), data);
            }
            case org.bukkit.craftbukkit.inventory.CraftFurnaceRecipe c -> new net.minecraft.world.item.crafting.SmeltingRecipe(c.getGroup(),
                    CraftRecipe.getCategory(c.getCategory()), c.toNMS(c.getInputChoice(), true), CraftItemStack.asNMSCopy(c.getResult()),
                    c.getExperience(), c.getCookingTime());
            case org.bukkit.craftbukkit.inventory.CraftBlastingRecipe c -> new net.minecraft.world.item.crafting.BlastingRecipe(c.getGroup(),
                    CraftRecipe.getCategory(c.getCategory()), c.toNMS(c.getInputChoice(), true), CraftItemStack.asNMSCopy(c.getResult()),
                    c.getExperience(), c.getCookingTime());
            case org.bukkit.craftbukkit.inventory.CraftSmokingRecipe c -> new net.minecraft.world.item.crafting.SmokingRecipe(c.getGroup(),
                    CraftRecipe.getCategory(c.getCategory()), c.toNMS(c.getInputChoice(), true), CraftItemStack.asNMSCopy(c.getResult()),
                    c.getExperience(), c.getCookingTime());
            case org.bukkit.craftbukkit.inventory.CraftCampfireRecipe c -> new net.minecraft.world.item.crafting.CampfireCookingRecipe(c.getGroup(),
                    CraftRecipe.getCategory(c.getCategory()), c.toNMS(c.getInputChoice(), true), CraftItemStack.asNMSCopy(c.getResult()),
                    c.getExperience(), c.getCookingTime());
            case org.bukkit.craftbukkit.inventory.CraftStonecuttingRecipe c -> new net.minecraft.world.item.crafting.StonecutterRecipe(c.getGroup(),
                    c.toNMS(c.getInputChoice(), true), CraftItemStack.asNMSCopy(c.getResult()));
            case org.bukkit.craftbukkit.inventory.CraftSmithingTransformRecipe c -> new net.minecraft.world.item.crafting.SmithingTransformRecipe(
                    c.toNMS(c.getTemplate(), false), c.toNMS(c.getBase(), false), c.toNMS(c.getAddition(), false),
                    CraftItemStack.asNMSCopy(c.getResult()), c.willCopyDataComponents());
            case org.bukkit.craftbukkit.inventory.CraftSmithingTrimRecipe c -> new net.minecraft.world.item.crafting.SmithingTrimRecipe(
                    c.toNMS(c.getTemplate(), false), c.toNMS(c.getBase(), false), c.toNMS(c.getAddition(), false), c.willCopyDataComponents());
            case null, default -> null;
        };
    }

    /** 서버 표에 있는 Bukkit 레시피의 NMS 꼴(서버 레시피 관리자가 주는 것과 같은 객체). 없으면 null. */
    static RecipeHolder<?> ofBukkit(org.bukkit.inventory.Recipe recipe) {
        if (!(recipe instanceof org.bukkit.Keyed k)) return null;
        Object manager = NmsMenuCalls.call(net.minecraft.server.MinecraftServer.getServer(), "getRecipeManager");
        return manager instanceof NmsRecipeManager m ? m.snapshot().byName().get(ResourceLocation.parse(k.getKey().toString())) : null;
    }

    /** NMS 레시피의 Bukkit 꼴(Paper Recipe.toBukkitRecipe). null 이면 null. */
    public static org.bukkit.inventory.Recipe toBukkitOrNull(RecipeHolder<?> holder) {
        return holder == null ? null : Calls.toBukkitRecipe(holder.value(), org.bukkit.craftbukkit.util.CraftNamespacedKey.fromMinecraft(holder.id()));
    }

    /** Paper CraftShapedRecipe.replaceUndefinedIngredientsWithEmpty: 재료가 없는 글자는 빈칸. */
    private static String[] replaceUndefinedIngredientsWithEmpty(String[] shape, Map<Character, RecipeChoice> ingredients) {
        for (int i = 0; i < shape.length; i++) {
            String row = shape[i];
            StringBuilder out = new StringBuilder(row.length());
            for (char c : row.toCharArray()) out.append(ingredients.get(c) == null ? ' ' : c);
            shape[i] = out.toString();
        }
        return shape;
    }

    // ---- 쓰기: 서버 레시피 표로 ----

    /** Paper addRecipe: 주 스레드 검사·같은 id 거절은 그대로, 올리기는 서버 표로(Bukkit addRecipe 와 같은 길). */
    @Override
    public void addRecipe(RecipeHolder<?> holder) {
        org.spigotmc.AsyncCatcher.catchOp("Recipe Add");
        if (snapshot().byName().containsKey(holder.id())) {
            throw new IllegalStateException("Duplicate recipe ignored with ID " + holder.id());
        }
        CompatRecipes.add(toBukkit(holder));
    }

    /** Paper removeRecipe: 있으면 지우고 true(서버 표에서). */
    @Override
    public boolean removeRecipe(ResourceLocation id) { return Compat.furnace().recipes().remove(id.toString()); }

    /** Paper clearRecipes: 모든 레시피를 지운다(서버 표 — Bukkit clearRecipes 와 같다). */
    @Override
    public void clearRecipes() { Compat.furnace().recipes().clear(); }

    /** Paper replaceRecipes: 표를 이 레시피들로 바꾼다. 서버에 올릴 수 없는 것이 하나라도 있으면 아무것도 바꾸지 않는다. */
    @Override
    public void replaceRecipes(Iterable<RecipeHolder<?>> recipes) {
        List<org.bukkit.inventory.Recipe> converted = new ArrayList<>();
        for (RecipeHolder<?> h : recipes) converted.add(toBukkit(h));
        Compat.furnace().recipes().clear();
        for (org.bukkit.inventory.Recipe r : converted) CompatRecipes.add(r);
    }

    /** NMS 레시피 → Bukkit 레시피(Paper RecipeHolder.toBukkitRecipe). 특수 레시피·플러그인 자체 NMS 레시피 종류는 서버에 올릴 수 없다. */
    private static org.bukkit.inventory.Recipe toBukkit(RecipeHolder<?> holder) {
        org.bukkit.inventory.Recipe b = Calls.toBukkitRecipe(holder.value(), org.bukkit.craftbukkit.util.CraftNamespacedKey.fromMinecraft(holder.id()));
        boolean registrable;
        try {
            registrable = b != null && CompatRecipes.toApi(b) != null;
        } catch (UnsupportedOperationException complex) {   // 특수 레시피(Paper: Cannot add custom complex recipe)
            registrable = false;
        }
        if (!registrable) {
            throw new UnsupportedNmsCall("RecipeManager.addRecipe " + holder.id(),
                    "only recipe kinds the Bukkit API can register reach the server recipe table (" + holder.value().getClass().getName() + ")");
        }
        return b;
    }

    // ---- 칸 보기 ----

    /** {@code byType} 칸: 지금 서버 표 한 벌의 종류별 목록. */
    private final class LiveByType extends ForwardingMultimap<Object, RecipeHolder<?>> {
        @Override protected Multimap<Object, RecipeHolder<?>> delegate() { return snapshot().byType(); }
    }

    /** {@code byName} 칸: 지금 서버 표 한 벌의 id 표. */
    private final class LiveByName extends ForwardingMap<ResourceLocation, RecipeHolder<?>> {
        @Override protected Map<ResourceLocation, RecipeHolder<?>> delegate() { return snapshot().byName(); }
    }

    /**
     * 껍데기(Paper) 공개 칸 — 이 클래스가 RecipeManager 를 상속하므로 틀에 칸을 적을 수 없어(감싸개 검사) 이름으로 닿는다.
     * 축소 빌드에는 칸이 없으므로 처음 만들 때 찾는다.
     */
    private static final class Fields {
        static final VarHandle BY_TYPE = field("byType", Multimap.class);
        static final VarHandle BY_NAME = field("byName", Map.class);

        private static VarHandle field(String name, Class<?> type) {
            try {
                return MethodHandles.publicLookup().findVarHandle(RecipeManager.class, name, type);
            } catch (ReflectiveOperationException e) {
                throw new UnsupportedNmsCall("RecipeManager." + name, "the full shell RecipeManager is not loaded");
            }
        }
    }

    /** NMS 제작 격자가 기억하는 지금 레시피(Paper CraftingContainer#getCurrentRecipe)의 Bukkit 꼴. 없거나 전체 껍데기가 없는 축소 빌드면 null. */
    static org.bukkit.inventory.Recipe currentRecipe(net.minecraft.world.Container matrix) {
        try {
            Object holder = Class.forName("net.minecraft.world.inventory.CraftingContainer", false, Recipe.class.getClassLoader()).getMethod("getCurrentRecipe").invoke(matrix);
            return holder instanceof RecipeHolder<?> h
                    ? Calls.toBukkitRecipe(h.value(), org.bukkit.craftbukkit.util.CraftNamespacedKey.fromMinecraft(h.id())) : null;
        } catch (NoSuchMethodException thinBuild) {
            return null;
        } catch (ReflectiveOperationException e) {
            throw Calls.sneaky(e.getCause() == null ? e : e.getCause());
        }
    }

    /** 껍데기(Paper) Recipe 의 메서드·코덱 — 얇은 손 Recipe 인터페이스에 없는 것이라 이름으로 닿는다. */
    private static final class Calls {
        private static final MethodHandle GET_TYPE;
        private static final MethodHandle TO_BUKKIT;

        static {
            try {
                ClassLoader cl = Recipe.class.getClassLoader();
                Class<?> type = Class.forName("net.minecraft.world.item.crafting.RecipeType", false, cl);
                var l = MethodHandles.publicLookup();
                GET_TYPE = l.findVirtual(Recipe.class, "getType", MethodType.methodType(type)).asType(MethodType.methodType(Object.class, Recipe.class));
                TO_BUKKIT = l.findVirtual(Recipe.class, "toBukkitRecipe", MethodType.methodType(org.bukkit.inventory.Recipe.class, NamespacedKey.class));
            } catch (ReflectiveOperationException e) {
                throw new UnsupportedNmsCall("RecipeManager", "the full shell Recipe is not loaded");
            }
        }

        static Object type(Recipe<?> r) {
            try {
                return GET_TYPE.invokeExact(r);
            } catch (Throwable t) {
                throw sneaky(t);
            }
        }

        static org.bukkit.inventory.Recipe toBukkitRecipe(Recipe<?> r, NamespacedKey key) {
            try {
                return (org.bukkit.inventory.Recipe) TO_BUKKIT.invoke(r, key);
            } catch (Throwable t) {
                throw sneaky(t);
            }
        }

        private static RuntimeException sneaky(Throwable t) {
            if (t instanceof RuntimeException re) return re;
            if (t instanceof Error err) throw err;
            return new IllegalStateException(t);
        }
    }
}

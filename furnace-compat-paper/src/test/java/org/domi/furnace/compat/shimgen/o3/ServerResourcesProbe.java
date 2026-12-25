package org.domi.furnace.compat.shimgen.o3;

import java.io.InputStream;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.ServerAdvancementManager;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.server.packs.metadata.MetadataSectionSerializer;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapedRecipe;
import org.domi.furnace.api.Furnace;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.nms.gen.FieldRedirects;
import org.domi.furnace.test.FurnaceTestServer;

/**
 * MinecraftServer.resources 다리(2026-12-20) — 전체 껍데기 로더에서({@link ServerResourcesShellTest}). 바닐라 데이터 팩을 읽은 서버에서:
 * <ul>
 *   <li>리다이렉트 칸과 Paper getRecipeManager·getAdvancements·getResourceManager 몸통이 같은 묶음을 준다.</li>
 *   <li>레시피 관리자는 서버 레시피 표 전부(데이터 팩 + 플러그인이 더한 것)를 Paper 레시피 객체로 보이고, 플러그인이 더하고 빼면 바로 따라간다
 *       (정확한 재료 표시까지). NMS 로 더하고 빼면 서버 표가 바뀐다.</li>
 *   <li>발전 과제 관리자는 서버 과제 전부를 트리와 함께 보이고, 플러그인이 더한 과제도 부모 아래 들어간다.</li>
 *   <li>자원 관리자는 서버 데이터 팩 파일을 같은 바이트로 연다.</li>
 * </ul>
 */
public final class ServerResourcesProbe {
    private ServerResourcesProbe() {}

    static FurnaceTestServer server;

    static void check(List<String> out, String what, Object expected, Object actual) {
        if (!Objects.equals(expected, actual)) out.add(what + ": expected <" + expected + "> but was <" + actual + ">");
    }

    static Object call(Object target, String name, MethodType type, Object... args) throws Throwable {
        var h = MethodHandles.publicLookup().findVirtual(target.getClass(), name, type);
        Object[] all = new Object[args.length + 1];
        all[0] = target;
        System.arraycopy(args, 0, all, 1, args.length);
        return h.invokeWithArguments(all);
    }

    @SuppressWarnings("unchecked")
    static Optional<RecipeHolder<?>> byKey(RecipeManager rm, String id) throws Throwable {
        return (Optional<RecipeHolder<?>>) MethodHandles.publicLookup().findVirtual(RecipeManager.class, "byKey",
                MethodType.methodType(Optional.class, net.minecraft.resources.ResourceKey.class)).invoke(rm, recipeKey(id));
    }

    @SuppressWarnings("unchecked")
    /** 연 팩의 파일 읽기(PackResources) — 서버 팩 읽기와 같은 바이트, 경로 검사, pack.mcmeta 조각. */
    static void packFiles(List<String> out, PackRepository repo, String planks) throws Exception {
        ResourceLocation id = ResourceLocation.parse("minecraft:recipe/oak_planks.json");
        try (PackResources pack = repo.getPack("vanilla").open()) {
            try (InputStream in = pack.getResource(PackType.SERVER_DATA, id).get()) {
                check(out, "pack bytes", planks, new String(in.readAllBytes(), StandardCharsets.UTF_8));
            }
            check(out, "pack missing", null, pack.getResource(PackType.SERVER_DATA, ResourceLocation.parse("minecraft:recipe/none.json")));
            check(out, "pack path escape", null, pack.getResource(PackType.SERVER_DATA, ResourceLocation.parse("minecraft:../minecraft/recipe/oak_planks.json")));
            check(out, "pack client side", true, pack.getNamespaces(PackType.CLIENT_RESOURCES).isEmpty());
            check(out, "pack namespaces", true, pack.getNamespaces(PackType.SERVER_DATA).contains("minecraft"));
            List<String> listed = new ArrayList<>();
            pack.listResources(PackType.SERVER_DATA, "minecraft", "recipe", (rid, open) -> listed.add(rid.toString()));
            check(out, "pack list", true, listed.contains(id.toString()));
            String bad;
            try {
                pack.getRootResource("..", "x");
                bad = "no exception";
            } catch (IllegalArgumentException e) {
                bad = "refused";
            }
            check(out, "pack root escape", "refused", bad);
        }
        MetadataSectionSerializer<String> format = new MetadataSectionSerializer<>() {
            @Override
            public String getMetadataSectionName() { return "pack"; }

            @Override
            public String fromJson(com.google.gson.JsonObject json) { return json.get("pack_format").getAsString(); }
        };
        try (PackResources paper = repo.getPack("paper").open()) {
            check(out, "pack metadata", "41", paper.getMetadataSection(format));
        }
    }

    public static List<String> run() {
        List<String> out = new ArrayList<>();
        try {
            server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
            Bukkit.setServer(CraftServer.INSTANCE);
            Path vanilla = Path.of("../tools/vanilla-data/server-" + org.domi.furnace.api.GameVersion.MINECRAFT);
            if (!Files.isDirectory(vanilla.resolve("data/minecraft/recipe"))) throw new IllegalStateException("vanilla data missing: " + vanilla.toAbsolutePath());
            var tmp = Files.createTempDirectory("resources-probe");
            var ld = org.domi.furnace.server.world.storage.LevelData.create("world", 1234L, true, false, org.domi.furnace.server.world.GameMode.SURVIVAL, false,
                    org.domi.furnace.server.world.Difficulty.EASY, List.of("vanilla"), List.of());
            var packs = org.domi.furnace.server.data.DataPackManager.start(vanilla, tmp, ld,
                    org.domi.furnace.server.net.registry.RegistrySet.load("registries/" + org.domi.furnace.api.GameVersion.RESOURCE_TAG + ".txt"), true, List.of("vanilla"), List.of());
            server.internals().dataPacks(packs);

            MinecraftServer ms = MinecraftServer.getServer();
            MinecraftServer.ReloadableResources res = FieldRedirects.get$MinecraftServer$resources(ms);
            check(out, "same resources", true, res == FieldRedirects.get$MinecraftServer$resources(ms));
            var lookup = MethodHandles.publicLookup();
            RecipeManager rm = (RecipeManager) lookup.findVirtual(MinecraftServer.class, "getRecipeManager", MethodType.methodType(RecipeManager.class)).invoke(ms);
            ServerAdvancementManager am = (ServerAdvancementManager) lookup.findVirtual(MinecraftServer.class, "getAdvancements",
                    MethodType.methodType(ServerAdvancementManager.class)).invoke(ms);
            ResourceManager rsm = (ResourceManager) lookup.findVirtual(MinecraftServer.class, "getResourceManager", MethodType.methodType(ResourceManager.class)).invoke(ms);
            check(out, "recipe manager in managers", true, rm == res.managers().getRecipeManager());
            check(out, "advancement manager in managers", true, am == res.managers().getAdvancements());
            check(out, "resource manager", true, rsm == res.resourceManager());

            // 레시피: 서버 표 전부
            var recipes = Furnace.server().recipes();
            Collection<RecipeHolder<?>> all = (Collection<RecipeHolder<?>>) call(rm, "getRecipes", MethodType.methodType(Collection.class));
            check(out, "recipe count", recipes.keys().size(), all.size());
            var planks = byKey(rm, "minecraft:oak_planks");
            check(out, "oak_planks present", true, planks.isPresent());
            check(out, "oak_planks kind", "ShapelessRecipe", planks.map(h -> h.value().getClass().getSimpleName()).orElse(null));
            check(out, "armor dye kind", "ArmorDyeRecipe", byKey(rm, "minecraft:armor_dye").map(h -> h.value().getClass().getSimpleName()).orElse(null));

            // Bukkit 으로 더한 레시피(정확한 재료) → NMS 에 바로 보임
            NamespacedKey key = new NamespacedKey("probe", "exact");
            ItemStack named = new ItemStack(Material.PAPER);
            var meta = named.getItemMeta();
            meta.setDisplayName("ticket");
            named.setItemMeta(meta);
            ShapedRecipe shaped = new ShapedRecipe(key, new ItemStack(Material.DIAMOND, 2));
            shaped.shape("ab");
            shaped.setIngredient('a', new RecipeChoice.ExactChoice(named));
            shaped.setIngredient('b', Material.STICK);
            check(out, "bukkit add", true, Bukkit.addRecipe(shaped));
            var exact = byKey(rm, "probe:exact");
            check(out, "plugin recipe visible", true, exact.isPresent());
            if (exact.isPresent()) {
                check(out, "plugin recipe kind", "ShapedRecipe", exact.get().value().getClass().getSimpleName());
                List<Ingredient> ings = exact.get().value().placementInfo().ingredients();
                check(out, "exact ingredient", true, ings.get(0).isExact());
                check(out, "material ingredient", false, ings.get(1).isExact());
                check(out, "recipe count after add", all.size() + 1,
                        ((Collection<?>) call(rm, "getRecipes", MethodType.methodType(Collection.class))).size());
                // NMS 로 같은 값을 다른 id 로 더하면 서버 표에 올라간다(Bukkit 에서 보임, 정확한 재료 유지)
                RecipeHolder<?> copy = new RecipeHolder<>(recipeKey("probe:copy"), exact.get().value());
                server.onGlobal(() -> { rm.addRecipe(copy); return null; });
                var back = Bukkit.getRecipe(new NamespacedKey("probe", "copy"));
                check(out, "nms add reaches server", true, back instanceof ShapedRecipe);
                if (back instanceof ShapedRecipe s) check(out, "nms add keeps exact", true, s.getChoiceMap().get('A') instanceof RecipeChoice.ExactChoice);   // Paper toBukkitRecipe 는 글자를 A 부터 매긴다
                String dup = server.onGlobal(() -> {
                    try {
                        rm.addRecipe(copy);
                        return "no exception";
                    } catch (IllegalStateException e) {
                        return e.getMessage();
                    }
                });
                check(out, "duplicate add", "Duplicate recipe ignored with ID ResourceKey[minecraft:recipe / probe:copy]", dup);
            }
            check(out, "nms remove", true, rm.removeRecipe(recipeKey("probe:exact")));
            check(out, "removed from server", null, Bukkit.getRecipe(key));
            check(out, "removed from view", false, byKey(rm, "probe:exact").isPresent());
            check(out, "nms remove again", false, rm.removeRecipe(recipeKey("probe:exact")));

            // 발전 과제
            check(out, "advancement count", Furnace.server().advancements().keys().size(), am.getAllAdvancements().size());
            AdvancementHolder root = am.get(ResourceLocation.parse("minecraft:story/root"));
            check(out, "story root", true, root != null);
            var tree = am.tree();
            check(out, "tree node", true, tree.get(ResourceLocation.parse("minecraft:story/mine_stone")) != null);
            check(out, "tree parent", "minecraft:story/root",
                    String.valueOf(tree.get(ResourceLocation.parse("minecraft:story/mine_stone")).parent().holder().id()));
            NamespacedKey advKey = new NamespacedKey("probe", "child");
            Bukkit.getUnsafe().loadAdvancement(advKey, "{\"parent\":\"minecraft:story/root\",\"criteria\":{\"x\":{\"trigger\":\"minecraft:impossible\"}},"
                    + "\"display\":{\"icon\":{\"id\":\"minecraft:paper\"},\"title\":\"Probe\",\"description\":\"d\"}}");
            AdvancementHolder child = am.get(ResourceLocation.parse("probe:child"));
            check(out, "plugin advancement visible", true, child != null);
            var childNode = am.tree().get(ResourceLocation.parse("probe:child"));
            check(out, "plugin advancement in tree", "minecraft:story/root", childNode == null ? null : String.valueOf(childNode.parent().holder().id()));
            check(out, "advancements field live", true, ((Map<ResourceLocation, AdvancementHolder>) lookup.findGetter(ServerAdvancementManager.class, "advancements", Map.class)
                    .invoke(am)).containsKey(ResourceLocation.parse("probe:child")));

            // 자원
            Optional<Resource> file = rsm.getResource(ResourceLocation.parse("minecraft:recipe/oak_planks.json"));
            check(out, "resource present", true, file.isPresent());
            if (file.isPresent()) {
                String text;
                try (InputStream in = file.get().open()) {
                    text = new String(in.readAllBytes(), StandardCharsets.UTF_8);
                }
                check(out, "resource bytes", Files.readString(vanilla.resolve("data/minecraft/recipe/oak_planks.json")), text);
                check(out, "resource pack", "vanilla", file.get().sourcePackId());
            }
            check(out, "list recipes", true, rsm.listResources("recipe", p -> p.getPath().endsWith(".json")).size() >= all.size());
            check(out, "namespaces", true, rsm.getNamespaces().contains("minecraft"));
            packFiles(out, (PackRepository) lookup.findVirtual(MinecraftServer.class, "getPackRepository", MethodType.methodType(PackRepository.class)).invoke(ms),
                    Files.readString(vanilla.resolve("data/minecraft/recipe/oak_planks.json")));
            server.close();
        } catch (Throwable t) {
            var sw = new java.io.StringWriter();
            t.printStackTrace(new java.io.PrintWriter(sw));
            out.add(sw.toString().lines().limit(40).reduce("", (a, b) -> a + "\n" + b));
        }
        return out;
    }

    private static net.minecraft.resources.ResourceKey<net.minecraft.world.item.crafting.Recipe<?>> recipeKey(String id) {
        return net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.RECIPE, ResourceLocation.parse(id));
    }
}

package org.domi.furnace.compat.shimgen.o3;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.domi.furnace.compat.nms.NmsBlockEntityMisc;
import org.domi.furnace.compat.nms.NmsFurnaceData;
import org.domi.furnace.compat.nms.NmsRecipesUsed;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.test.FurnaceTestServer;

/**
 * 블록 엔티티 안쪽 상태(2026-12-22) — 전체 껍데기 쪽. {@link BlockEntityStateShellTest} 가 전체 껍데기 로더에 올려 부른다. 월드에 놓은 블록마다
 * Paper 몸통의 loadAdditional 로 저장물을 싣고(필드 대입이 서버로 간다) 서버가 저장한 꼴을 보고, 거꾸로 Paper 몸통의 saveAdditional(필드 읽기)이 서버 값을 내는지 본다.
 * 같은 일을 월드 밖 블록 엔티티로도 한다.
 */
public final class ShimBlockEntityStateProbe {
    private ShimBlockEntityStateProbe() {}

    static void check(List<String> out, String what, Object expected, Object actual) { ShimBlockComponentsProbe.check(out, what, expected, actual); }

    static Object call(Object self, String name, Object... args) throws Exception { return ShimBlockComponentsProbe.call(self, name, args); }

    private static final BlockPos POS = new BlockPos(3, 120, 3);

    interface Part {
        void run() throws Exception;
    }

    static void part(List<String> out, String name, Part p) {
        try {
            p.run();
        } catch (Exception | LinkageError e) {
            java.io.StringWriter w = new java.io.StringWriter();
            e.printStackTrace(new java.io.PrintWriter(w));
            out.add(name + " threw " + w.toString().lines().limit(9).toList());
        }
    }

    public static List<String> run() throws Exception {
        FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        List<String> out = new ArrayList<>();
        try {
            Bukkit.setServer(CraftServer.INSTANCE);
            World w = Bukkit.getWorlds().get(0);
            server.loadChunk(0, 0);
            server.onRegion(new org.domi.furnace.api.world.BlockPos(3, 120, 3), () -> {
                part(out, "load and save", () -> loadAndSave(out, w));
                part(out, "furnace", () -> furnace(out, w));
                part(out, "campfire", () -> campfire(out, w));
                part(out, "single items", () -> singleItems(out, w));
                part(out, "objects", () -> objects(out, w));
                part(out, "plugin constructors", () -> constructors(out, w));
                for (Object[] p : ShimBlockEntityPartsProbe.parts(out, w)) part(out, (String) p[0], (Part) p[1]);
                return null;
            });
            server.tick(1);
        } finally {
            server.close();
        }
        return out;
    }

    /** 플러그인의 하위 화로(바닐라 4인자 생성자) — 종류는 화로, 레시피는 용광로. */
    static final class PluginFurnace extends AbstractFurnaceBlockEntity {
        @SuppressWarnings({"unchecked", "rawtypes"})
        PluginFurnace(BlockState state, RecipeType recipes) { super(BlockEntityType.FURNACE, POS, state, recipes); }

        @Override
        public boolean stillValid(net.minecraft.world.entity.player.Player player) { return true; }

        @Override
        public void fillStackedContents(net.minecraft.world.entity.player.StackedItemContents contents) {}
    }

    /**
     * 플러그인이 new 로 만드는 화로·셜커 상자(2026-12-23). 기댓값은 같은 객체를 Paper 1.21.1 서버 jar(빌드 133)에서 만들어 찍은 값이다
     * (docs/compat/block-entity-constructors-2026-12-23.md).
     */
    static void constructors(List<String> out, World w) throws Exception {
        ServerLevel level = ((CraftWorld) w).getHandle();
        Object asked = RecipeType.class.getField("BLASTING").get(null);
        RecipeType<?> blasting = (RecipeType<?>) asked;
        BlockEntity f = new PluginFurnace(Blocks.FURNACE.defaultBlockState(), blasting);
        check(out, "furnace recipe type", blasting, NmsBlockEntityMisc.furnaceRecipes(f));
        check(out, "furnace check exists", true, NmsBlockEntityMisc.furnaceCheck(f) != null);
        check(out, "furnace ints", "0 0 0 0", ints(f));
        check(out, "furnace slots", "3 true", slots(f, "getItems"));
        check(out, "furnace used", 0, NmsRecipesUsed.of(f).size());
        check(out, "furnace fresh save", nbt("{lit_time_remaining:0s,cooking_time_spent:0s,cooking_total_time:0s,lit_total_time:0s,Items:[],RecipesUsed:{}}"), serverSave(f, level));
        String cooked = "{lit_time_remaining:100s,cooking_time_spent:30s,cooking_total_time:200s,lit_total_time:0s,Items:[{Slot:0b,count:3,id:\"minecraft:sand\"}],"
                + "\"Paper.CookSpeedMultiplier\":2.0d,RecipesUsed:{\"minecraft:glass\":2}}";
        f.loadWithComponents(nbt(cooked), level.registryAccess());
        check(out, "furnace loaded ints", "100 0 30 200", ints(f));
        check(out, "furnace loaded used", 2, NmsRecipesUsed.of(f).getInt(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.RECIPE, ResourceLocation.parse("minecraft:glass"))));
        check(out, "furnace loaded save", nbt(cooked), serverSave(f, level));
        check(out, "furnace keeps recipe type", blasting, NmsBlockEntityMisc.furnaceRecipes(f));

        BlockEntity red = new ShulkerBoxBlockEntity(DyeColor.RED, POS, Blocks.SHULKER_BOX.defaultBlockState());
        check(out, "given color", DyeColor.RED, call(red, "getColor"));
        check(out, "no color on a red block", null, call(new ShulkerBoxBlockEntity((DyeColor) null, POS, Blocks.RED_SHULKER_BOX.defaultBlockState()), "getColor"));
        check(out, "color from block", DyeColor.LIGHT_BLUE, call(new ShulkerBoxBlockEntity(POS, Blocks.LIGHT_BLUE_SHULKER_BOX.defaultBlockState()), "getColor"));
        check(out, "shulker slots", "27 true", slots(red, "getItems"));
        check(out, "shulker lid", "true 0.0", call(red, "isClosed") + " " + call(red, "getProgress", 1.0F));
        check(out, "shulker fresh save", nbt("{}"), serverSave(red, level));
        String full = "{Items:[{Slot:4b,count:3,id:\"minecraft:apple\"}]}";
        red.loadWithComponents(nbt(full), level.registryAccess());
        check(out, "shulker loaded save", nbt(full), serverSave(red, level));
        check(out, "color after load", DyeColor.RED, call(red, "getColor"));
    }

    private static String ints(BlockEntity f) {
        var d = NmsFurnaceData.dataAccess(f);
        return d.get(0) + " " + d.get(1) + " " + d.get(2) + " " + d.get(3);
    }

    private static String slots(BlockEntity be, String getter) throws Exception {
        List<?> l = (List<?>) call(be, getter);
        return l.size() + " " + l.stream().allMatch(i -> ((ItemStack) i).isEmpty());
    }

    static BlockEntity place(World w, Material m) {
        w.getBlockAt(3, 120, 3).setType(Material.AIR);
        w.getBlockAt(3, 120, 3).setType(m);
        return ((CraftWorld) w).getHandle().getBlockEntity(POS);
    }

    static CompoundTag nbt(String snbt) throws Exception { return TagParser.parseCompoundFully(snbt); }

    static CompoundTag serverSave(BlockEntity be, ServerLevel level) { return be.saveWithoutMetadata(level.registryAccess()); }

    /** 종류마다 저장물 하나: Paper loadAdditional → 서버 저장, 서버 → Paper saveAdditional. 월드 안과 밖 모두. */
    static void loadAndSave(List<String> out, World w) throws Exception {
        ServerLevel level = ((CraftWorld) w).getHandle();
        String stack = "{id:\"minecraft:apple\",count:3}";
        Object[][] rows = {
                {Material.JIGSAW, "{name:\"a:b\",target:\"c:d\",pool:\"e:f\",joint:\"aligned\",final_state:\"minecraft:stone\",placement_priority:2,selection_priority:3}"},
                {Material.END_GATEWAY, "{Age:77L,exit_portal:[I;1,70,-5],ExactTeleport:1b}"},
                {Material.CHEST, "{Items:[{Slot:4b,id:\"minecraft:apple\",count:3}]}"},
                {Material.CHEST, "{LootTable:\"minecraft:chests/simple_dungeon\",LootTableSeed:55L}"},
                {Material.CHEST, "{lock:{items:\"minecraft:tripwire_hook\",count:{min:2},components:{\"minecraft:custom_name\":'\"Key\"'}}}"},
                {Material.BEACON, "{lock:{items:\"minecraft:diamond_sword\"}}"},
                {Material.BARREL, "{Items:[{Slot:0b,id:\"minecraft:apple\",count:3}]}"},
                {Material.HOPPER, "{Items:[{Slot:4b,id:\"minecraft:apple\",count:3}],TransferCooldown:5}"},
                {Material.SUSPICIOUS_SAND, "{item:" + stack + "}"},
                {Material.SUSPICIOUS_SAND, "{LootTable:\"minecraft:archaeology/desert_well\",LootTableSeed:9L}"},
                {Material.DECORATED_POT, "{sherds:[\"minecraft:brick\",\"minecraft:angler_pottery_sherd\",\"minecraft:brick\",\"minecraft:arms_up_pottery_sherd\"],item:" + stack + "}"},
                {Material.DECORATED_POT, "{LootTable:\"minecraft:pots/trial_chambers/corridor\",LootTableSeed:7L}"},
                {Material.CAMPFIRE, "{Items:[{Slot:1b,id:\"minecraft:potato\",count:1}],CookingTimes:[I;1,2,3,4],CookingTotalTimes:[I;100,200,300,400]}"},
                {Material.FURNACE, "{lit_time_remaining:5s,cooking_time_spent:6s,cooking_total_time:200s,lit_total_time:0s,RecipesUsed:{\"a:one\":2,\"a:two\":3}}"},
                {Material.PLAYER_HEAD, "{profile:{name:\"no!such\"},note_block_sound:\"a:b\"}"},   // 진짜 이름이면 인터넷이 되는 기계에서 조회 결과로 바뀐다
                {Material.BREWING_STAND, "{BrewTime:20s,Fuel:3b,Items:[{Slot:3b,id:\"minecraft:nether_wart\",count:2}]}"},
                {Material.VAULT, "{config:{loot_table:\"a:b\",activation_range:2.0d,key_item:" + stack + "},server_data:{rewarded_players:[[I;1,2,3,4]],state_updating_resumes_at:9L,"
                        + "items_to_eject:[" + stack + "]},shared_data:{display_item:" + stack + ",connected_players:[[I;5,6,7,8]],connected_particles_range:3.0d}}"},
                {Material.SCULK_SENSOR, "{last_vibration_frequency:3,listener:{event:{game_event:\"minecraft:step\",distance:2.0f,pos:[1.0d,2.0d,3.0d]},"
                        + "selector:{event:{game_event:\"minecraft:swim\",distance:1.0f,pos:[1.0d,2.0d,3.0d]},tick:12L},event_delay:2}}"},
                {Material.SCULK_SHRIEKER, "{warning_level:2,listener:{selector:{tick:-1L},event_delay:0}}"},
        };
        for (Object[] r : rows) {
            Material m = (Material) r[0];
            CompoundTag want = nbt((String) r[1]);
            BlockEntity in = place(w, m);
            BlockEntity loose = ((net.minecraft.world.level.block.EntityBlock) in.getBlockState().getBlock()).newBlockEntity(POS, in.getBlockState());
            for (BlockEntity be : new BlockEntity[] {in, loose}) {
                String what = m + (be == loose ? " (outside the world)" : "") + " " + r[1];
                part(out, what, () -> {
                    call(be, "loadAdditional", want.copy(), level.registryAccess());
                    CompoundTag saved = serverSave(be, level), paper = new CompoundTag();
                    call(be, "saveAdditional", paper, level.registryAccess());
                    for (String k : want.keySet()) {
                        check(out, what + " server " + k, want.get(k), saved.get(k));
                        check(out, what + " paper " + k, want.get(k), paper.get(k));
                    }
                });
            }
        }
    }

    static void furnace(List<String> out, World w) throws Exception {
        ServerLevel level = ((CraftWorld) w).getHandle();
        BlockEntity be = place(w, Material.FURNACE);
        var used = org.domi.furnace.compat.nms.NmsRecipesUsed.of(be);
        FurnaceRecipes.check(out, be, used);
        check(out, "server recipe counts", nbt("{\"a:x\":4,\"a:z\":9}"), serverSave(be, level).get("RecipesUsed"));
        check(out, "blast furnace recipes", "blasting",
                org.domi.furnace.compat.nms.NmsBlockEntityMisc.furnaceRecipes(place(w, Material.BLAST_FURNACE)).toString());
    }

    private static net.minecraft.resources.ResourceKey<?> recipe(String id) {
        return net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.RECIPE, ResourceLocation.parse(id));
    }

    /** fastutil 을 만지는 부분. */
    static final class FurnaceRecipes {
        @SuppressWarnings("unchecked")
        static void check(List<String> out, BlockEntity be, Object view) {
            var m = (it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap<net.minecraft.resources.ResourceKey<?>>) view;
            var x = recipe("a:x");
            var y = recipe("a:y");
            var z = recipe("a:z");
            ShimBlockEntityStateProbe.check(out, "same recipe map", true, m == org.domi.furnace.compat.nms.NmsRecipesUsed.of(be));
            ShimBlockEntityStateProbe.check(out, "addTo returns old", 0, m.addTo(x, 1));
            m.addTo(x, 2);
            m.put(y, 5);
            m.put(z, 7);
            ShimBlockEntityStateProbe.check(out, "recipe count", 3, m.getInt(x));
            for (var it = m.reference2IntEntrySet().iterator(); it.hasNext(); ) {
                var e = it.next();
                if (e.getKey().equals(y)) it.remove();
                else if (e.getKey().equals(z)) e.setValue(9);
            }
            m.merge(x, 1, Integer::sum);
            ShimBlockEntityStateProbe.check(out, "recipe keys", java.util.Set.of(x, z), new java.util.HashSet<>(m.keySet()));
            ShimBlockEntityStateProbe.check(out, "recipe map equals", java.util.Map.of(x, 4, z, 9), new java.util.HashMap<>(m));
        }
    }

    static void campfire(List<String> out, World w) throws Exception {
        ServerLevel level = ((CraftWorld) w).getHandle();
        BlockEntity be = place(w, Material.CAMPFIRE);
        @SuppressWarnings("unchecked") NonNullList<ItemStack> items = (NonNullList<ItemStack>) call(be, "getItems");
        check(out, "campfire slots", 4, items.size());
        // 이 시험은 아이템 코덱이 레지스트리를 처음 채운다(loadAndSave): 그 도중 초기화된 Items 상수가 공기로 굳으면 안 된다
        check(out, "item constant set while the registry was filling", "minecraft:potato", Items.POTATO.toString());
        items.set(2, new ItemStack(Items.POTATO));
        org.domi.furnace.compat.nms.NmsCampfires.time(be)[2] = 321;   // 주인 스레드: 서버 배열 그대로
        org.domi.furnace.compat.nms.NmsCampfires.stop(be)[2] = true;
        CompoundTag saved = serverSave(be, level);
        check(out, "campfire item", "minecraft:potato", saved.getListOrEmpty("Items").getCompoundOrEmpty(0).getStringOr("id", ""));
        check(out, "campfire time", 321, saved.getIntArray("CookingTotalTimes").orElseThrow()[2]);
        var state = (org.bukkit.block.Campfire) w.getBlockAt(3, 120, 3).getState();
        check(out, "bukkit sees the stopped slot", true, state.isCookingDisabled(2));
        check(out, "bukkit campfire time", 321, state.getCookTimeTotal(2));
        check(out, "same server array", true, org.domi.furnace.compat.nms.NmsCampfires.time(be) == org.domi.furnace.compat.nms.NmsCampfires.time(be));

        BlockEntity loose = new net.minecraft.world.level.block.entity.CampfireBlockEntity(POS, be.getBlockState());
        org.domi.furnace.compat.nms.NmsCampfires.progress(loose)[1] = 44;
        check(out, "loose campfire keeps its array in the saved form", 44, serverSave(loose, level).getIntArray("CookingTimes").orElseThrow()[1]);
    }

    static void singleItems(List<String> out, World w) throws Exception {
        ServerLevel level = ((CraftWorld) w).getHandle();
        BlockEntity sand = place(w, Material.SUSPICIOUS_SAND);
        ItemStack apple = new ItemStack(Items.APPLE);
        apple.setCount(3);
        org.domi.furnace.compat.nms.NmsBlockEntityItems.brushable(sand, apple);
        apple.shrink(1);   // 넣은 객체가 칸에 묶인다
        check(out, "assigned stack stays linked", 2, serverSave(sand, level).getCompoundOrEmpty("item").getIntOr("count", 0));
        ((ItemStack) call(sand, "getItem")).setCount(5);
        check(out, "read stack writes through", 5, serverSave(sand, level).getCompoundOrEmpty("item").getIntOr("count", 0));

        BlockEntity chest = place(w, Material.CHEST);
        NonNullList<ItemStack> list = NonNullList.withSize(27, ItemStack.EMPTY);
        ItemStack bread = new ItemStack(Items.BREAD);
        list.set(26, bread);
        call(chest, "setItems", list);
        bread.setCount(9);
        check(out, "whole list", 9, ((org.bukkit.block.Chest) w.getBlockAt(3, 120, 3).getState()).getBlockInventory().getItem(26).getAmount());
        try {
            call(chest, "setItems", NonNullList.withSize(5, ItemStack.EMPTY));
            out.add("a list of another size must be refused");
        } catch (org.domi.furnace.compat.nms.UnsupportedNmsCall expected) {
            // 서버 칸 수는 고정
        }

        BlockEntity juke = place(w, Material.JUKEBOX);
        org.domi.furnace.compat.nms.NmsBlockEntityItems.jukebox(juke, new ItemStack(Items.MUSIC_DISC_13));
        check(out, "record without playing", "minecraft:jukebox[has_record=false]", w.getBlockAt(3, 120, 3).getBlockData().getAsString());
        check(out, "record item", "minecraft:music_disc_13", serverSave(juke, level).getCompoundOrEmpty("RecordItem").getStringOr("id", ""));
    }

    static void objects(List<String> out, World w) throws Exception {
        ServerLevel level = ((CraftWorld) w).getHandle();
        BlockEntity head = place(w, Material.PLAYER_HEAD);
        check(out, "no owner", null, call(head, "getOwnerProfile"));
        var profile = net.minecraft.world.item.component.ResolvableProfile.createResolved(new com.mojang.authlib.GameProfile(new java.util.UUID(1, 2), "Steve"));
        org.domi.furnace.compat.nms.NmsHeadsAndBanners.owner(head, profile);
        check(out, "same owner object", true, call(head, "getOwnerProfile") == profile);
        check(out, "saved owner", "Steve", serverSave(head, level).getCompoundOrEmpty("profile").getStringOr("name", ""));

        BlockEntity banner = place(w, Material.RED_BANNER);
        check(out, "banner base", net.minecraft.world.item.DyeColor.RED, call(banner, "getBaseColor"));
        check(out, "no patterns", true, call(banner, "getPatterns") == call(banner, "getPatterns"));
        BlockEntity bed = place(w, Material.BLUE_BED);
        check(out, "bed color", net.minecraft.world.item.DyeColor.BLUE, call(bed, "getColor"));

        BlockEntity beacon = place(w, Material.BEACON);
        var speed = net.minecraft.core.registries.BuiltInRegistries.MOB_EFFECT.get(ResourceLocation.parse("speed")).orElseThrow();
        org.domi.furnace.compat.nms.NmsBlockEntityMisc.primary(beacon, speed);
        check(out, "beacon effect", "minecraft:speed", serverSave(beacon, level).getString("primary_effect"));
        check(out, "beacon effect holder", speed, org.domi.furnace.compat.nms.NmsBlockEntityMisc.primary(beacon));

        BlockEntity pot = place(w, Material.DECORATED_POT);
        check(out, "pot not wobbled", null, org.domi.furnace.compat.nms.NmsBlockEntityMisc.wobbleStyle(pot));
        check(out, "pot event", true, call(pot, "triggerEvent", 1, 1));
        check(out, "pot wobble", "NEGATIVE", String.valueOf(org.domi.furnace.compat.nms.NmsBlockEntityMisc.wobbleStyle(pot)));

        BlockEntity structure = place(w, Material.STRUCTURE_BLOCK);
        call(structure, "setMirror", net.minecraft.world.level.block.Mirror.FRONT_BACK);
        check(out, "structure mirror", "FRONT_BACK", serverSave(structure, level).getString("mirror"));

        BlockEntity conduit = place(w, Material.CONDUIT);
        List<BlockPos> blocks = org.domi.furnace.compat.nms.NmsBlockEntityMisc.effectBlocks(conduit);
        blocks.add(new BlockPos(1, 2, 3));
        blocks.add(new BlockPos(4, 5, 6));
        blocks.remove(new BlockPos(1, 2, 3));
        check(out, "conduit frame", List.of(new BlockPos(4, 5, 6)), blocks);

        // 월드 밖에서 붙인 영속 데이터·이름은 저장 꼴에
        BlockEntity table = new net.minecraft.world.level.block.entity.EnchantingTableBlockEntity(POS, net.minecraft.world.level.block.Blocks.ENCHANTING_TABLE.defaultBlockState());
        call(table, "setCustomName", net.minecraft.network.chat.Component.literal("책상"));
        check(out, "table name", "책상", ((net.minecraft.network.chat.Component) call(table, "getCustomName")).getString());
    }
}

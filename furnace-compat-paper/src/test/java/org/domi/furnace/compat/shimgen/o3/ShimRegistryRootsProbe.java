package org.domi.furnace.compat.shimgen.o3;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.block.CraftBlockType;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.craftbukkit.inventory.CraftItemType;
import org.bukkit.craftbukkit.persistence.CraftPersistentDataContainer;
import org.bukkit.craftbukkit.persistence.CraftPersistentDataTypeRegistry;
import org.bukkit.craftbukkit.persistence.DirtyCraftPersistentDataContainer;
import org.bukkit.inventory.InventoryView;
import org.bukkit.persistence.PersistentDataType;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.test.FurnaceTestServer;

/**
 * 등록표와 그 옆 뿌리들(2026-12-22) — 전체 껍데기 쪽. {@link RegistryRootsShellTest} 가 전체 껍데기 로더에 올려 부른다. 플러그인이 만든
 * MappedRegistry·StructureTemplate·GrindstoneMenu 는 Paper 몸통이라 반사로 만들고 부른다. 기대값은 바닐라 1.21.1 규칙이다.
 */
public final class ShimRegistryRootsProbe {
    private ShimRegistryRootsProbe() {}

    static void check(List<String> out, String what, Object expected, Object actual) { ShimBlockComponentsProbe.check(out, what, expected, actual); }

    static Object call(Object self, String name, Object... args) throws Exception { return ShimBlockComponentsProbe.call(self, name, args); }

    public static List<String> run() throws Exception {
        FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        List<String> out = new ArrayList<>();
        try {
            Bukkit.setServer(CraftServer.INSTANCE);
            var tp = server.join("RootsProbe");
            server.awaitPlayersTicking();   // 플레이어가 region 에 붙어야 손 칸 쓰기가 그 자리에서 된다(부하에서 세 틱으로 모자랄 수 있다)
            CraftPlayer p = (CraftPlayer) Compat.player(tp.player());
            World w = Bukkit.getWorlds().get(0);
            server.loadChunk(0, 0);
            ShimBlockEntityStateProbe.part(out, "plugin registry", () -> pluginRegistry(out));
            ShimBlockEntityStateProbe.part(out, "block items", () -> blockItems(out));
            ShimBlockEntityStateProbe.part(out, "values", () -> values(out));
            ShimBlockEntityStateProbe.part(out, "persistent data", () -> persistentData(out));
            server.onRegion(new org.domi.furnace.api.world.BlockPos(3, 120, 3), () -> {
                ShimBlockEntityStateProbe.part(out, "template", () -> template(out, w));
                return null;
            });
            var at = p.getLocation();
            server.onRegion(new org.domi.furnace.api.world.BlockPos(at.getBlockX(), at.getBlockY(), at.getBlockZ()), () -> {
                ShimBlockEntityStateProbe.part(out, "menus", () -> menus(out, p));
                ShimBlockEntityStateProbe.part(out, "tooltip", () -> tooltip(out, p));
                return null;
            });
        } finally {
            server.close();
        }
        return out;
    }

    /** 플러그인이 만든 레지스트리: 넣고, 태그를 묶고, 얼린다. */
    @SuppressWarnings("unchecked")
    static void pluginRegistry(List<String> out) throws Exception {
        ResourceKey<Registry<String>> key = ResourceKey.createRegistryKey(ResourceLocation.parse("probe:words"));
        Class<?> type = Class.forName("net.minecraft.core.MappedRegistry");
        Object stable = com.mojang.serialization.Lifecycle.stable();
        Registry<String> reg = (Registry<String>) type.getConstructor(ResourceKey.class, com.mojang.serialization.Lifecycle.class).newInstance(key, stable);
        Object info = Class.forName("net.minecraft.core.RegistrationInfo").getField("BUILT_IN").get(null);
        ResourceKey<String> one = ResourceKey.create(key, ResourceLocation.parse("probe:one"));
        Holder.Reference<String> h = (Holder.Reference<String>) call(reg, "register", one, "first", info);
        call(reg, "register", ResourceKey.create(key, ResourceLocation.parse("probe:two")), "second", info);
        check(out, "id", 1, reg.getId("second"));
        TagKey<String> tag = TagKey.create(key, ResourceLocation.parse("probe:odd"));
        HolderSet.Named<String> set = ((HolderGetter<String>) call(reg, "createRegistrationLookup")).getOrThrow(tag);
        check(out, "unbound tag", false, set.isBound());
        call(reg, "bindTag", tag, List.of(h));
        check(out, "tag contents", List.of(h), set.stream().toList());
        check(out, "same owner", true, call(set, "canSerializeIn", reg));
        check(out, "other owner", false, call(set, "canSerializeIn", BuiltInRegistries.BLOCK));
        call(reg, "freeze");   // 바닐라는 얼릴 때 손잡이에 값과 태그를 묶는다
        check(out, "tagged", true, h.is(tag));
        check(out, "tag contains", true, set.contains(h));
        check(out, "same tag", set, reg.get(tag).orElseThrow());
        check(out, "value", "first", h.value());
        check(out, "bound", true, h.isBound());
        try {
            call(reg, "register", ResourceKey.create(key, ResourceLocation.parse("probe:late")), "late", info);
            out.add("a frozen registry must refuse new values");
        } catch (IllegalStateException expected) {
            // 바닐라: Registry is already frozen
        }
        // 서버 레지스트리는 그대로 서버 태그를 본다
        check(out, "server tag", true, BuiltInRegistries.BLOCK.wrapAsHolder(Blocks.OAK_LOG).is(BlockTags.LOGS));
    }

    /** Item.BY_BLOCK 은 블록 아이템이 있는 블록만 담는다(공기·물은 없다). */
    static void blockItems(List<String> out) {
        check(out, "stone", Items.STONE, Item.BY_BLOCK.get(Blocks.STONE));
        check(out, "wall torch", Items.TORCH, Item.BY_BLOCK.get(Blocks.WALL_TORCH));
        check(out, "redstone wire", Items.REDSTONE, Item.BY_BLOCK.get(Blocks.REDSTONE_WIRE));
        check(out, "air", null, Item.BY_BLOCK.get(Blocks.AIR));
        check(out, "water", null, Item.BY_BLOCK.get(Blocks.WATER));
        check(out, "craft block type", Material.STONE, CraftBlockType.minecraftToBukkit(Blocks.STONE));
        check(out, "block type round trip", Blocks.STONE, CraftBlockType.bukkitToMinecraftNew(CraftBlockType.minecraftToBukkitNew(Blocks.STONE)));
        check(out, "item type round trip", Items.APPLE, CraftItemType.bukkitToMinecraftNew(CraftItemType.minecraftToBukkitNew(Items.APPLE)));
    }

    /** 글자 색·속성 색·소리 이름. */
    static void values(List<String> out) throws Exception {
        TextColor red = TextColor.fromLegacyFormat(net.minecraft.ChatFormatting.RED);
        check(out, "named color keeps its format", net.minecraft.ChatFormatting.RED, red.format);
        check(out, "rgb color has no format", null, TextColor.fromRgb(0x123456).format);
        check(out, "parse a name", red, ((com.mojang.serialization.DataResult<?>) call(TextColor.class, "parseColor", "red")).result().orElseThrow());
        check(out, "parse a number", 0x00FF7F, ((TextColor) ((com.mojang.serialization.DataResult<?>) call(TextColor.class, "parseColor", "#00FF7F")).result().orElseThrow()).getValue());
        // 바닐라: 오르면 좋은 속성은 파랑, 오르면 나쁜 속성은 빨강, 어느 쪽도 아니면 회색
        check(out, "attack damage up", net.minecraft.ChatFormatting.BLUE, call(Attributes.ATTACK_DAMAGE.value(), "getStyle", true));
        check(out, "burning time up", net.minecraft.ChatFormatting.RED, call(Attributes.BURNING_TIME.value(), "getStyle", true));
        check(out, "scale up", net.minecraft.ChatFormatting.GRAY, call(Attributes.SCALE.value(), "getStyle", true));
        check(out, "sound source", "record", net.minecraft.sounds.SoundSource.RECORDS.getName());
    }

    static void persistentData(List<String> out) {
        CraftPersistentDataTypeRegistry types = new CraftPersistentDataTypeRegistry();
        check(out, "wrap", IntTag.valueOf(5), types.wrap(PersistentDataType.INTEGER, 5));
        check(out, "extract", 5, types.extract(PersistentDataType.INTEGER, IntTag.valueOf(5)));
        check(out, "other type", false, types.isInstanceOf(PersistentDataType.STRING, IntTag.valueOf(5)));
        var strings = PersistentDataType.LIST.strings();
        check(out, "list", List.of("a", "b"), types.extract(strings, types.wrap(strings, List.of("a", "b"))));
        CraftPersistentDataContainer c = new CraftPersistentDataContainer(Map.of("probe:n", IntTag.valueOf(3)), types);
        NamespacedKey n = new NamespacedKey("probe", "n");
        check(out, "container from tags", 3, c.get(n, PersistentDataType.INTEGER));
        check(out, "registry", types, c.getDataTagTypeRegistry());
        DirtyCraftPersistentDataContainer d = new DirtyCraftPersistentDataContainer(Map.of("probe:n", IntTag.valueOf(3)), types);
        check(out, "clean at first", false, d.dirty());
        d.set(n, PersistentDataType.INTEGER, 4);
        check(out, "dirty after a write", true, d.dirty());
    }

    /** 플러그인이 만든 구조물 틀: 월드에서 뜨고, 저장물로 옮기고, 다른 칸에 놓는다. */
    static void template(List<String> out, World w) throws Exception {
        ServerLevel level = ((CraftWorld) w).getHandle();
        w.getBlockAt(3, 120, 3).setType(Material.GOLD_BLOCK);
        w.getBlockAt(4, 120, 3).setType(Material.OAK_PLANKS);
        Class<?> type = Class.forName("net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate");
        Object t = type.getConstructor().newInstance();
        ((CraftPersistentDataContainer) type.getField("persistentDataContainer").get(t)).set(new NamespacedKey("probe", "n"), PersistentDataType.INTEGER, 9);
        call(t, "fillFromWorld", level, new BlockPos(3, 120, 3), new Vec3i(2, 1, 1), false, Blocks.STRUCTURE_VOID);
        check(out, "size", new Vec3i(2, 1, 1), call(t, "getSize"));
        CompoundTag saved = (CompoundTag) call(t, "save", new CompoundTag());
        check(out, "blocks", 2, saved.getListOrEmpty("blocks").size());
        Object copy = type.getConstructor().newInstance();
        call(copy, "load", BuiltInRegistries.BLOCK, saved);
        check(out, "loaded size", new Vec3i(2, 1, 1), call(copy, "getSize"));
        check(out, "loaded data", 9, ((CraftPersistentDataContainer) type.getField("persistentDataContainer").get(copy))
                .get(new NamespacedKey("probe", "n"), PersistentDataType.INTEGER));
        check(out, "same saved form", saved, call(copy, "save", new CompoundTag()));
    }

    /** 플러그인이 만든 창의 Bukkit 보기: 칸·커서·결과가 그 창에 닿는다. */
    static void menus(List<String> out, CraftPlayer p) throws Exception {
        Object inventory = call(p.getHandle(), "getInventory");
        Class<?> type = Class.forName("net.minecraft.world.inventory.GrindstoneMenu");
        AbstractContainerMenu menu = null;
        for (var c : type.getConstructors()) if (c.getParameterCount() == 2) menu = (AbstractContainerMenu) c.newInstance(77, inventory);
        menu.setTitle(Component.literal("Grind"));
        InventoryView view = menu.getBukkitView();
        check(out, "one view", true, view == menu.getBukkitView());
        check(out, "title", "Grind", view.getTitle());
        check(out, "kind", org.bukkit.event.inventory.InventoryType.GRINDSTONE, view.getType());
        check(out, "slots", 3, view.getTopInventory().getSize());
        var sword = new org.bukkit.inventory.ItemStack(Material.DIAMOND_SWORD);
        sword.addEnchantment(org.bukkit.enchantments.Enchantment.UNBREAKING, 1);
        view.getTopInventory().setItem(0, sword);
        check(out, "bukkit write reaches the menu", Items.DIAMOND_SWORD, menu.getSlot(0).getItem().getItem());
        var result = view.getTopInventory().getItem(2);
        check(out, "result", Material.DIAMOND_SWORD, result == null ? null : result.getType());
        check(out, "enchantment removed", Map.of(), result == null ? null : result.getEnchantments());
        view.setCursor(new org.bukkit.inventory.ItemStack(Material.APPLE, 2));
        check(out, "cursor", 2, menu.getCarried().getCount());
        check(out, "cursor read", Material.APPLE, view.getCursor().getType());
    }

    static void tooltip(List<String> out, CraftPlayer p) throws Exception {
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        Object context = Class.forName("net.minecraft.world.item.Item$TooltipContext").getMethod("of", net.minecraft.world.level.Level.class).invoke(null, p.getHandle().level());
        Object flag = Class.forName("net.minecraft.world.item.TooltipFlag").getField("NORMAL").get(null);
        List<?> lines = (List<?>) call(sword, "getTooltipLines", context, p.getHandle(), flag);
        // 바닐라 다이아몬드 검: 이름, 빈 줄, "When in Main Hand:", 공격력, 공격 속도
        check(out, "tooltip lines", 5, lines.size());
    }
}

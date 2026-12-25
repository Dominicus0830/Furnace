package org.domi.furnace.compat.shimgen.o3;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.inventory.CraftItemStack;
import org.bukkit.inventory.RecipeChoice;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.test.FurnaceTestServer;

/** 글자 모양·마우스 올림 글의 코덱, 채팅 종류·등록표 목록, 지도 저장, 양조 목록, 서버 월드 표, 옛 저장 변환기 — 전체 껍데기 로더에서({@code TextValuesShellTest}). */
public final class ShimTextValuesProbe {

    private ShimTextValuesProbe() {}

    private static FurnaceTestServer server;
    private static final List<String> OUT = new ArrayList<>();

    private static void check(String what, Object expected, Object actual) {
        if (!Objects.equals(expected, actual)) OUT.add(what + ": expected " + expected + ", got " + actual);
    }

    private interface Body { void run() throws Exception; }

    private static void part(String name, Body body) {
        try {
            body.run();
        } catch (Throwable t) {
            var sw = new java.io.StringWriter();
            t.printStackTrace(new java.io.PrintWriter(sw));
            OUT.add(name + " threw: " + sw);
        }
    }

    /** adventure 글을 감싼 NMS 글의 코덱: 그 글이 그대로 부호화되고 다시 읽힌다. */
    private static void adventureText() {
        var component = net.kyori.adventure.text.Component.text("hi").color(net.kyori.adventure.text.format.NamedTextColor.RED);
        var wrapped = io.papermc.paper.adventure.PaperAdventure.asVanilla(component);
        var tag = net.minecraft.network.chat.ComponentSerialization.CODEC.encodeStart(NbtOps.INSTANCE, wrapped).getOrThrow();
        check("adventure text round trip", "hi", net.minecraft.network.chat.ComponentSerialization.CODEC.parse(NbtOps.INSTANCE, tag).getOrThrow().getString());
        var localized = io.papermc.paper.adventure.PaperAdventure.localizedCodec(java.util.Locale.US);
        check("localized codec", "hi", io.papermc.paper.adventure.PaperAdventure.asVanilla(
                localized.parse(NbtOps.INSTANCE, localized.encodeStart(NbtOps.INSTANCE, component).getOrThrow()).getOrThrow()).getString());
        check("no translations registered", false, io.papermc.paper.adventure.PaperAdventure.hasAnyTranslations());
    }

    public static List<String> run() {
        OUT.clear();
        try {
            server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
            Bukkit.setServer(CraftServer.INSTANCE);
            var world = (CraftWorld) Bukkit.getWorlds().get(0);
            var player = server.join("TextValues");
            server.awaitPlayersTicking();
            part("adventure text", ShimTextValuesProbe::adventureText);
            part("style", ShimTextValuesProbe::style);
            part("hover", ShimTextValuesProbe::hover);
            part("registries", ShimTextValuesProbe::registries);
            part("upgrade data", ShimTextValuesProbe::upgradeData);
            part("converter", ShimTextValuesProbe::converter);
            part("server", () -> server(world));
            part("brewing", ShimTextValuesProbe::brewing);
            part("map", () -> map(world));
        } catch (Throwable t) {
            part("setup", () -> { throw t instanceof Exception x ? x : new RuntimeException(t); });
        } finally {
            if (server != null) server.close();
        }
        return List.copyOf(OUT);
    }

    @SuppressWarnings("unchecked")
    private static <T> Codec<T> codec(String owner, String name) throws Exception {
        return (Codec<T>) Class.forName(owner).getField(name).get(null);
    }

    private static DynamicOps<Tag> ops() throws Exception {
        HolderLookup.Provider p = MinecraftServer.getServer().registryAccess();
        return RegistryOps.create(NbtOps.INSTANCE, p);
    }

    private static <T> Tag write(Codec<T> codec, T value) throws Exception {
        DataResult<Tag> r = codec.encode(value, ops(), new CompoundTag());
        return r.result().orElseThrow(() -> new IllegalStateException(r.toString()));
    }

    private static <T> T read(Codec<T> codec, String snbt) throws Exception {
        var r = codec.decode(ops(), TagParser.parseTag(snbt));
        return r.result().orElseThrow(() -> new IllegalStateException(r.toString())).getFirst();
    }

    /** 정하지 않은 칸은 빠지고(null), 거짓은 거짓으로 남고, 다시 읽으면 같다. */
    private static void style() throws Exception {
        Codec<Style> codec = codec("net.minecraft.network.chat.Style$Serializer", "CODEC");
        Style s = Style.EMPTY.withBold(true).withItalic(false).withColor(0x123456).withFont(ResourceLocation.parse("minecraft:uniform")).withInsertion("in")
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/x"));
        CompoundTag tag = (CompoundTag) write(codec, s);
        check("bold", true, tag.getBoolean("bold"));
        check("italic is kept as false", true, tag.contains("italic") && !tag.getBoolean("italic"));
        check("underlined is absent", false, tag.contains("underlined"));
        check("color", "#123456", tag.getString("color"));
        check("font", "minecraft:uniform", tag.getString("font"));
        check("click", "/x", tag.getCompound("clickEvent").getString("value"));
        check("round trip", s, read(codec, tag.toString()));
        check("empty style", Style.EMPTY, read(codec, "{}"));
    }

    private static void hover() throws Exception {
        Codec<HoverEvent> codec = codec("net.minecraft.network.chat.HoverEvent", "CODEC");
        HoverEvent text = new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal("hi"));
        check("text round trip", text, read(codec, write(codec, text).toString()));
        ItemStack sword = CraftItemStack.asNMSCopy(named());
        HoverEvent item = new HoverEvent(HoverEvent.Action.SHOW_ITEM, new HoverEvent.ItemStackInfo(sword));
        CompoundTag tag = (CompoundTag) write(codec, item);
        check("item id", "minecraft:diamond_sword", tag.getCompound("contents").getString("id"));
        check("item round trip", item, read(codec, tag.toString()));
        // 서버 글을 지나온 것도 같은 칸이다
        HoverEvent back = Style.EMPTY.withHoverEvent(item).getHoverEvent();
        check("item through a server text", item, back);
        check("item stack through a server text", true, ItemStack.isSameItemSameComponents(sword, back.getValue(HoverEvent.Action.SHOW_ITEM).getItemStack()));
        UUID id = new UUID(3, 4);
        HoverEvent entity = new HoverEvent(HoverEvent.Action.SHOW_ENTITY, new HoverEvent.EntityTooltipInfo(EntityType.PIG, id, Component.literal("Pig")));
        check("entity round trip", entity, read(codec, write(codec, entity).toString()));
        // 1.16 앞의 꼴: value 에 아이템 SNBT 글
        HoverEvent old = read(codec, "{action:\"show_item\",value:\"{id:\\\"minecraft:stone\\\",count:3}\"}");
        check("old item", Items.STONE, old.getValue(HoverEvent.Action.SHOW_ITEM).getItemStack().getItem());
        check("old item count", 3, old.getValue(HoverEvent.Action.SHOW_ITEM).count);
        check("old text", text, read(codec, "{action:\"show_text\",value:\"hi\"}"));
    }

    private static org.bukkit.inventory.ItemStack named() {
        var s = new org.bukkit.inventory.ItemStack(org.bukkit.Material.DIAMOND_SWORD);
        var m = s.getItemMeta();
        m.setDisplayName("Blade");
        m.addEnchant(org.bukkit.enchantments.Enchantment.SHARPNESS, 3, true);
        s.setItemMeta(m);
        return s;
    }

    /** 채팅 종류 코덱과 접속 때 보내는 등록표 목록이 만들어진다. */
    private static void registries() throws Exception {
        Object chat = read(codec("net.minecraft.network.chat.ChatType", "DIRECT_CODEC"),
                "{chat:{translation_key:\"chat.type.text\",parameters:[\"sender\",\"content\"]},narration:{translation_key:\"x\",parameters:[\"sender\"],style:{italic:1b}}}");
        check("chat type key", "chat.type.text", chat.getClass().getMethod("chat").invoke(chat).toString().replaceAll(".*translationKey=([^,]*),.*", "$1"));
        var synced = (List<?>) Class.forName("net.minecraft.resources.RegistryDataLoader").getField("SYNCHRONIZED_REGISTRIES").get(null);
        check("synchronized registries", 12, synced.size());
        Object enchantment = read(codec("net.minecraft.world.item.enchantment.Enchantment", "DIRECT_CODEC"),
                "{description:\"Mine\",supported_items:\"minecraft:stone\",weight:5,max_level:2,min_cost:{base:1,per_level_above_first:2},max_cost:{base:3,per_level_above_first:4},"
                        + "anvil_cost:1,slots:[\"any\"]}");
        check("plugin enchantment level", 2, enchantment.getClass().getMethod("getMaxLevel").invoke(enchantment));
        check("plugin enchantment name", "Mine", enchantment.toString());
    }

    private static void upgradeData() throws Exception {
        Class<?> fixers = Class.forName("net.minecraft.world.level.chunk.UpgradeData$BlockFixers");
        check("fixers", 5, fixers.getEnumConstants().length);
        var f = Class.forName("net.minecraft.world.level.chunk.UpgradeData").getDeclaredField("MAP");
        f.setAccessible(true);
        check("fixer table is filled", true, ((java.util.Map<?, ?>) f.get(null)).size() > 20);
    }

    /** 1.12 꼴 아이템을 지금 꼴로(번호 → 이름, tag → components). */
    private static void converter() throws Exception {
        Class<?> types = Class.forName("ca.spottedleaf.dataconverter.minecraft.datatypes.MCTypeRegistry");
        Object itemStack = types.getField("ITEM_STACK").get(null);
        var convert = java.util.Arrays.stream(Class.forName("ca.spottedleaf.dataconverter.minecraft.MCDataConverter").getMethods())
                .filter(m -> m.getName().equals("convertTag")).findFirst().orElseThrow();
        CompoundTag old = TagParser.parseTag("{id:\"minecraft:wool\",Count:3b,Damage:14s,tag:{display:{Name:\"Red\"}}}");
        CompoundTag now = (CompoundTag) convert.invoke(null, itemStack, old, 1343, org.domi.furnace.api.GameVersion.DATA_VERSION);
        check("converted id", "minecraft:red_wool", now.getString("id"));
        check("converted count", 3, now.getInt("count"));
        check("converted name", true, now.getCompound("components").getString("minecraft:custom_name").contains("Red"));
    }

    private static void server(CraftWorld world) throws Exception {
        var s = MinecraftServer.getServer();
        s.getClass().getMethod("addLevel", net.minecraft.server.level.ServerLevel.class).invoke(s, world.getHandle());
        try {
            s.getClass().getMethod("removeLevel", net.minecraft.server.level.ServerLevel.class).invoke(s, world.getHandle());
            OUT.add("removeLevel must refuse a running world");
        } catch (java.lang.reflect.InvocationTargetException e) {
            check("removeLevel", org.domi.furnace.compat.nms.UnsupportedNmsCall.class, e.getCause().getClass());
        }
        Bukkit.getServerLinks().addLink("Site", java.net.URI.create("https://example.org"));
        Object links = s.getClass().getMethod("serverLinks").invoke(s);
        check("server links", 1, ((List<?>) links.getClass().getMethod("entries").invoke(links)).size());
        var handle = ((org.bukkit.craftbukkit.entity.CraftPlayer) Bukkit.getOnlinePlayers().iterator().next()).getHandle();
        check("text filter", Class.forName("net.minecraft.server.network.TextFilter").getField("DUMMY").get(null),
                s.getClass().getMethod("createTextFilterForPlayer", net.minecraft.server.level.ServerPlayer.class).invoke(s, handle));
    }

    /** 바닐라 양조와, 어느 쪽에서 더하든 두 목록이 같은가. */
    private static void brewing() throws Exception {
        Object brewing = MinecraftServer.class.getMethod("potionBrewing").invoke(MinecraftServer.getServer());
        var has = brewing.getClass().getMethod("hasMix", ItemStack.class, ItemStack.class);
        var stone = new ItemStack(Items.STONE);
        var dirt = new ItemStack(Items.DIRT);
        var water = CraftItemStack.asNMSCopy(water());
        check("vanilla mix", true, has.invoke(brewing, water, new ItemStack(Items.NETHER_WART)));
        check("no mix yet", false, has.invoke(brewing, stone, dirt));
        var key = new NamespacedKey("probe", "mix");
        var mix = new io.papermc.paper.potion.PotionMix(key, new org.bukkit.inventory.ItemStack(org.bukkit.Material.DIAMOND),
                new RecipeChoice.MaterialChoice(org.bukkit.Material.STONE), new RecipeChoice.MaterialChoice(org.bukkit.Material.DIRT));
        Bukkit.getPotionBrewer().addPotionMix(mix);
        check("added through Bukkit", true, has.invoke(brewing, stone, dirt));
        Bukkit.getPotionBrewer().removePotionMix(key);
        check("removed through Bukkit", false, has.invoke(brewing, stone, dirt));
        brewing.getClass().getMethod("addPotionMix", io.papermc.paper.potion.PotionMix.class).invoke(brewing, mix);
        check("added through NMS", true, has.invoke(brewing, stone, dirt));
        try {
            Bukkit.getPotionBrewer().addPotionMix(mix);
            OUT.add("the server must already know the mix added through NMS");
        } catch (IllegalArgumentException expected) {
            // 같은 열쇠
        }
        check("remove through NMS", true, brewing.getClass().getMethod("removePotionMix", NamespacedKey.class).invoke(brewing, key));
        Bukkit.getPotionBrewer().addPotionMix(mix);
        Bukkit.getPotionBrewer().resetPotionMixes();
        check("reset", false, has.invoke(brewing, stone, dirt));
    }

    private static org.bukkit.inventory.ItemStack water() {
        var s = new org.bukkit.inventory.ItemStack(org.bukkit.Material.POTION);
        var m = (org.bukkit.inventory.meta.PotionMeta) s.getItemMeta();
        m.setBasePotionType(org.bukkit.potion.PotionType.WATER);
        s.setItemMeta(m);
        return s;
    }

    /** 저장한 것을 읽으면 같고, 서버에 두면 깃발·액자까지 옮겨 간다. 든 사람에게 보낼 조각도 나온다. */
    private static void map(CraftWorld world) throws Exception {
        HolderLookup.Provider registries = MinecraftServer.getServer().registryAccess();
        CompoundTag saved = TagParser.parseTag("{dimension:\"minecraft:overworld\",xCenter:64,zCenter:-64,scale:1b,trackingPosition:1b,unlimitedTracking:0b,locked:0b,"
                + "banners:[{pos:[I;70,64,-60],color:\"red\",name:'\"Home\"'}],frames:[{pos:[I;60,64,-70],rotation:90,entity_id:7}]}");
        byte[] colors = new byte[128 * 128];
        colors[5] = 33;
        saved.putByteArray("colors", colors);
        MapItemSavedData data = MapItemSavedData.load(saved, registries);
        check("color", (byte) 33, data.colors[5]);
        check("decorations", 2, data.decorations.size());
        check("banners", 1, data.getBanners().size());
        checkSaved("detached", data.save(new CompoundTag(), registries), world);
        var level = world.getHandle();
        var id = level.getFreeMapId();
        level.setMapData(id, data);
        check("id field", id, data.id);
        checkSaved("on the server", level.getMapData(id).save(new CompoundTag(), registries), world);
        var old = saved.copy();
        old.putInt("dimension", -1);
        check("old dimension number", net.minecraft.world.level.Level.NETHER, MapItemSavedData.load(old, registries).dimension);
        old.putInt("dimension", 12);
        check("unknown plugin world", "bukkit:_invalidworld_", MapItemSavedData.load(old, registries).dimension.location().toString());
        var craft = (org.bukkit.craftbukkit.entity.CraftPlayer) Bukkit.getOnlinePlayers().iterator().next();
        var l = craft.getLocation();
        Object[] packets = server.onRegion(new org.domi.furnace.api.world.BlockPos(l.getBlockX(), l.getBlockY(), l.getBlockZ()), () -> {
            MapItemSavedData live = level.getMapData(id);
            Object before = live.getUpdatePacket(id, craft.getHandle());
            live.getHoldingPlayer(craft.getHandle());
            return new Object[] {before, live.getUpdatePacket(id, craft.getHandle()), live.getUpdatePacket(id, craft.getHandle())};
        });
        check("nobody holds the map", null, packets[0]);
        var first = (net.minecraft.network.protocol.game.ClientboundMapItemDataPacket) packets[1];
        check("the first patch is the whole map", 128 * 128, first.colorPatch().map(p -> p.mapColors().length).orElse(-1));
        check("the first decorations", 2, first.decorations().map(List::size).orElse(-1));
        check("nothing new", null, packets[2]);
    }

    private static void checkSaved(String what, CompoundTag tag, CraftWorld world) {
        check(what + " center", 64, tag.getInt("xCenter"));
        check(what + " scale", (byte) 1, tag.getByte("scale"));
        check(what + " color", (byte) 33, tag.getByteArray("colors")[5]);
        check(what + " banner", "red", tag.getList("banners", 10).getCompound(0).getString("color"));
        check(what + " frame", 7, tag.getList("frames", 10).getCompound(0).getInt("entity_id"));
        check(what + " world", world.getUID().getMostSignificantBits(), tag.getLong("UUIDMost"));
        check(what + " dimension", "minecraft:overworld", tag.getString("dimension"));
    }
}

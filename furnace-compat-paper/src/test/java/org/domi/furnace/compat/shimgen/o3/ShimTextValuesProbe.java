package org.domi.furnace.compat.shimgen.o3;

import com.mojang.serialization.Codec;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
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

    /** adventure 글을 감싼 NMS 글: JSON 으로 쓰고 다시 읽으면 같은 글이다. */
    private static void adventureText() {
        var component = net.kyori.adventure.text.Component.text("hi").color(net.kyori.adventure.text.format.NamedTextColor.RED);
        var wrapped = io.papermc.paper.adventure.PaperAdventure.asVanilla(component);
        check("adventure text round trip", "hi", Component.Serializer.fromJson(Component.Serializer.toJson(wrapped)).getString());
    }

    @SuppressWarnings("unchecked")
    private static <T> Codec<T> codec(String owner, String name) throws Exception {
        return (Codec<T>) Class.forName(owner).getField(name).get(null);
    }

    private static <T> T read(Codec<T> codec, String snbt) throws Exception {
        var r = codec.decode(RegistryOps.create(NbtOps.INSTANCE, MinecraftServer.getServer().registryAccess()), TagParser.parseTag(snbt));
        return r.result().orElseThrow(() -> new IllegalStateException(r.toString())).getFirst();
    }

    /** 정하지 않은 칸은 빠지고(null), 거짓은 거짓으로 남고, 다시 읽으면 같다. */
    private static void style() throws Exception {
        Style s = Style.EMPTY.withBold(true).withItalic(false).withColor(0x123456).withFont(new ResourceLocation("minecraft:uniform")).withInsertion("in")
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/x"));
        var json = com.google.gson.JsonParser.parseString(Component.Serializer.toJson(Component.literal("x").withStyle(s))).getAsJsonObject();
        check("bold", true, json.get("bold").getAsBoolean());
        check("italic is kept as false", true, json.has("italic") && !json.get("italic").getAsBoolean());
        check("underlined is absent", false, json.has("underlined"));
        check("color", "#123456", json.get("color").getAsString());
        check("font", "minecraft:uniform", json.get("font").getAsString());
        check("click", "/x", json.getAsJsonObject("clickEvent").get("value").getAsString());
        check("round trip", s, Component.Serializer.fromJson(json).getStyle());
        check("empty style", Style.EMPTY, Component.Serializer.fromJson("{\"text\":\"\"}").getStyle());
    }

    private static HoverEvent hoverFrom(String json) {
        return HoverEvent.deserialize(com.google.gson.JsonParser.parseString(json).getAsJsonObject());
    }

    private static void hover() throws Exception {
        HoverEvent text = new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal("hi"));
        check("text round trip", text, HoverEvent.deserialize(text.serialize()));
        ItemStack sword = CraftItemStack.asNMSCopy(named());
        HoverEvent item = new HoverEvent(HoverEvent.Action.SHOW_ITEM, new HoverEvent.ItemStackInfo(sword));
        var json = item.serialize();
        check("item id", "minecraft:diamond_sword", json.getAsJsonObject("contents").get("id").getAsString());
        check("item round trip", item, HoverEvent.deserialize(json));
        // 서버 글을 지나온 것도 같은 칸이다
        HoverEvent back = Style.EMPTY.withHoverEvent(item).getHoverEvent();
        check("item through a server text", item, back);
        check("item stack through a server text", true, ItemStack.isSameItemSameTags(sword, back.getValue(HoverEvent.Action.SHOW_ITEM).getItemStack()));
        UUID id = new UUID(3, 4);
        HoverEvent entity = new HoverEvent(HoverEvent.Action.SHOW_ENTITY, new HoverEvent.EntityTooltipInfo(EntityType.PIG, id, Component.literal("Pig")));
        check("entity round trip", entity, HoverEvent.deserialize(entity.serialize()));
        // 1.16 앞의 꼴: value 에 아이템 SNBT 글
        HoverEvent old = hoverFrom("{\"action\":\"show_item\",\"value\":\"{id:\\\"minecraft:stone\\\",Count:3b}\"}");
        check("old item", Items.STONE, old.getValue(HoverEvent.Action.SHOW_ITEM).getItemStack().getItem());
        check("old item count", 3, old.getValue(HoverEvent.Action.SHOW_ITEM).getItemStack().getCount());
        check("old text", text, hoverFrom("{\"action\":\"show_text\",\"value\":\"hi\"}"));
    }

    private static org.bukkit.inventory.ItemStack named() {
        var s = new org.bukkit.inventory.ItemStack(org.bukkit.Material.DIAMOND_SWORD);
        var m = s.getItemMeta();
        m.setDisplayName("Blade");
        m.addEnchant(org.bukkit.enchantments.Enchantment.DAMAGE_ALL, 3, true);
        s.setItemMeta(m);
        return s;
    }

    /** 채팅 종류 코덱이 만들어진다. */
    private static void registries() throws Exception {
        Object chat = read(codec("net.minecraft.network.chat.ChatType", "CODEC"),
                "{chat:{translation_key:\"chat.type.text\",parameters:[\"sender\",\"content\"]},narration:{translation_key:\"x\",parameters:[\"sender\"],style:{italic:1b}}}");
        check("chat type key", "chat.type.text", chat.getClass().getMethod("chat").invoke(chat).toString().replaceAll(".*translationKey=([^,]*),.*", "$1"));
    }

    private static void upgradeData() throws Exception {
        Class<?> fixers = Class.forName("net.minecraft.world.level.chunk.UpgradeData$BlockFixers");
        check("fixers", 5, fixers.getEnumConstants().length);
        var f = Class.forName("net.minecraft.world.level.chunk.UpgradeData").getDeclaredField("MAP");
        f.setAccessible(true);
        check("fixer table is filled", true, ((java.util.Map<?, ?>) f.get(null)).size() > 20);
    }

    /** 1.12 꼴 아이템을 지금 꼴로(번호 → 이름, 이름 글 → JSON). */
    private static void converter() throws Exception {
        Class<?> types = Class.forName("ca.spottedleaf.dataconverter.minecraft.datatypes.MCTypeRegistry");
        Object itemStack = types.getField("ITEM_STACK").get(null);
        var convert = java.util.Arrays.stream(Class.forName("ca.spottedleaf.dataconverter.minecraft.MCDataConverter").getMethods())
                .filter(m -> m.getName().equals("convertTag")).findFirst().orElseThrow();
        CompoundTag old = TagParser.parseTag("{id:\"minecraft:wool\",Count:3b,Damage:14s,tag:{display:{Name:\"Red\"}}}");
        CompoundTag now = (CompoundTag) convert.invoke(null, itemStack, old, 1343, 3465);
        check("converted id", "minecraft:red_wool", now.getString("id"));
        check("converted count", (byte) 3, now.getByte("Count"));
        check("converted name", true, now.getCompound("tag").getCompound("display").getString("Name").contains("Red"));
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
        var handle = ((org.bukkit.craftbukkit.entity.CraftPlayer) Bukkit.getOnlinePlayers().iterator().next()).getHandle();
        check("text filter", Class.forName("net.minecraft.server.network.TextFilter").getField("DUMMY").get(null),
                s.getClass().getMethod("createTextFilterForPlayer", net.minecraft.server.level.ServerPlayer.class).invoke(s, handle));
    }

    /** 바닐라 양조와, 어느 쪽에서 더하든 두 목록이 같은가. */
    private static void brewing() throws Exception {
        Class<?> brewing = Class.forName("net.minecraft.world.item.alchemy.PotionBrewing");
        var has = brewing.getMethod("hasMix", ItemStack.class, ItemStack.class);
        var stone = new ItemStack(Items.STONE);
        var dirt = new ItemStack(Items.DIRT);
        var water = CraftItemStack.asNMSCopy(water());
        check("vanilla mix", true, has.invoke(null, water, new ItemStack(Items.NETHER_WART)));
        var brew = brewing.getMethod("mix", ItemStack.class, ItemStack.class);
        check("unchanged bottle", true, brew.invoke(null, stone, water) == water);
        check("brewed potion", "minecraft:awkward", ((ItemStack) brew.invoke(null, new ItemStack(Items.NETHER_WART), water)).getTag().getString("Potion"));
        var brewable = brewing.getMethod("isBrewablePotion", net.minecraft.world.item.alchemy.Potion.class);
        check("awkward can be brewed", true, brewable.invoke(null, net.minecraft.world.item.alchemy.Potion.byName("awkward")));
        check("water cannot be brewed", false, brewable.invoke(null, net.minecraft.world.item.alchemy.Potion.byName("water")));
        check("no mix yet", false, has.invoke(null, stone, dirt));
        var key = new NamespacedKey("probe", "mix");
        var mix = new io.papermc.paper.potion.PotionMix(key, new org.bukkit.inventory.ItemStack(org.bukkit.Material.DIAMOND),
                new RecipeChoice.MaterialChoice(org.bukkit.Material.STONE), new RecipeChoice.MaterialChoice(org.bukkit.Material.DIRT));
        Bukkit.getPotionBrewer().addPotionMix(mix);
        check("added through Bukkit", true, has.invoke(null, stone, dirt));
        Bukkit.getPotionBrewer().removePotionMix(key);
        check("removed through Bukkit", false, has.invoke(null, stone, dirt));
        brewing.getMethod("addPotionMix", io.papermc.paper.potion.PotionMix.class).invoke(null, mix);
        check("added through NMS", true, has.invoke(null, stone, dirt));
        try {
            Bukkit.getPotionBrewer().addPotionMix(mix);
            OUT.add("the server must already know the mix added through NMS");
        } catch (IllegalArgumentException expected) {
            // 같은 열쇠
        }
        check("remove through NMS", true, brewing.getMethod("removePotionMix", NamespacedKey.class).invoke(null, key));
        Bukkit.getPotionBrewer().addPotionMix(mix);
        Bukkit.getPotionBrewer().resetPotionMixes();
        check("reset", false, has.invoke(null, stone, dirt));
    }

    private static org.bukkit.inventory.ItemStack water() {
        var s = new org.bukkit.inventory.ItemStack(org.bukkit.Material.POTION);
        var m = (org.bukkit.inventory.meta.PotionMeta) s.getItemMeta();
        m.setBasePotionData(new org.bukkit.potion.PotionData(org.bukkit.potion.PotionType.WATER));
        s.setItemMeta(m);
        return s;
    }

    /** 저장한 것을 읽으면 같고, 서버에 두면 깃발·액자까지 옮겨 간다. 든 사람에게 보낼 조각도 나온다. */
    private static void map(CraftWorld world) throws Exception {
        CompoundTag saved = TagParser.parseTag("{dimension:\"minecraft:overworld\",xCenter:64,zCenter:-64,scale:1b,trackingPosition:1b,unlimitedTracking:0b,locked:0b,"
                + "banners:[{Pos:{X:70,Y:64,Z:-60},Color:\"red\",Name:'\"Home\"'}],frames:[{Pos:{X:60,Y:64,Z:-70},Rotation:90,EntityId:7}]}");
        byte[] colors = new byte[128 * 128];
        colors[5] = 33;
        saved.putByteArray("colors", colors);
        MapItemSavedData data = MapItemSavedData.load(saved);
        check("color", (byte) 33, data.colors[5]);
        check("decorations", 2, data.decorations.size());
        check("banners", 1, data.getBanners().size());
        checkSaved("detached", data.save(new CompoundTag()), world);
        var level = world.getHandle();
        var id = level.getFreeMapId();
        var key = "map_" + id;
        level.setMapData(key, data);
        check("id field", key, data.id);
        checkSaved("on the server", level.getMapData(key).save(new CompoundTag()), world);
        var old = saved.copy();
        old.putInt("dimension", -1);
        check("old dimension number", net.minecraft.world.level.Level.NETHER, MapItemSavedData.load(old).dimension);
        old.putInt("dimension", 12);
        check("unknown plugin world", "bukkit:_invalidworld_", MapItemSavedData.load(old).dimension.location().toString());
        var craft = (org.bukkit.craftbukkit.entity.CraftPlayer) Bukkit.getOnlinePlayers().iterator().next();
        var l = craft.getLocation();
        Object[] packets = server.onRegion(new org.domi.furnace.api.world.BlockPos(l.getBlockX(), l.getBlockY(), l.getBlockZ()), () -> {
            MapItemSavedData live = level.getMapData(key);
            Object before = live.getUpdatePacket(id, craft.getHandle());
            live.getHoldingPlayer(craft.getHandle());
            return new Object[] {before, live.getUpdatePacket(id, craft.getHandle()), live.getUpdatePacket(id, craft.getHandle())};
        });
        check("nobody holds the map", null, packets[0]);
        var first = (net.minecraft.network.protocol.game.ClientboundMapItemDataPacket) packets[1];
        var patch = (MapItemSavedData.MapPatch) first.schemaValues()[4];
        check("the first patch is the whole map", 128 * 128, patch == null ? -1 : patch.mapColors.length);
        var decorations = (List<?>) first.schemaValues()[3];
        check("the first decorations", 2, decorations == null ? -1 : decorations.size());
        check("nothing new", null, packets[2]);
    }

    private static void checkSaved(String what, CompoundTag tag, CraftWorld world) {
        check(what + " center", 64, tag.getInt("xCenter"));
        check(what + " scale", (byte) 1, tag.getByte("scale"));
        check(what + " color", (byte) 33, tag.getByteArray("colors")[5]);
        check(what + " banner", "red", tag.getList("banners", 10).getCompound(0).getString("Color"));
        check(what + " frame", 7, tag.getList("frames", 10).getCompound(0).getInt("EntityId"));
        check(what + " world", world.getUID().getMostSignificantBits(), tag.getLong("UUIDMost"));
        check(what + " dimension", "minecraft:overworld", tag.getString("dimension"));
    }
}

package org.domi.furnace.compat.shimgen.o3;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.lang.reflect.Method;
import java.net.InetAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Objects;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.block.entity.SignText;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.advancement.CraftAdvancementDisplay;
import org.bukkit.craftbukkit.block.sign.CraftSignSide;
import org.bukkit.craftbukkit.boss.CraftBossBar;
import org.bukkit.craftbukkit.boss.CraftKeyedBossbar;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.craftbukkit.help.SimpleHelpMap;
import org.bukkit.craftbukkit.inventory.CraftContainer;
import org.bukkit.craftbukkit.packs.CraftDataPackManager;
import org.bukkit.craftbukkit.scoreboard.CraftScoreboardManager;
import org.bukkit.craftbukkit.structure.CraftStructure;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.BlockVector;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.server.data.DataPackManager;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.world.Difficulty;
import org.domi.furnace.server.world.GameMode;
import org.domi.furnace.server.world.storage.LevelData;
import org.domi.furnace.test.FurnaceTestServer;

/** {@link FilledMembersShellTest} 가 껍데기 로더 안에서 부르는 몸통. 틀린 것만 줄로 돌려준다. */
public final class FilledMembersProbe {
    private FilledMembersProbe() {}

    private interface Part {
        void run() throws Throwable;
    }

    private static final List<String> OUT = new ArrayList<>();

    public static List<String> run() throws Throwable {
        FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        try {
            Bukkit.setServer(CraftServer.INSTANCE);
            var joined = server.join("Filled");
            server.awaitPlayersTicking();
            CraftPlayer player = (CraftPlayer) Bukkit.getPlayer(joined.uuid());
            Path vanilla = Path.of("../tools/vanilla-data/server-" + GameVersion.MINECRAFT);
            var level = LevelData.create("world", 1234L, true, false, GameMode.SURVIVAL, false, Difficulty.EASY, List.of("vanilla"), List.of());
            server.internals().dataPacks(DataPackManager.start(vanilla, Files.createTempDirectory("filled-probe"), level,
                    RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt"), true, List.of("vanilla"), List.of()));
            part("boss bars", () -> bossBars(player));
            part("bans", FilledMembersProbe::bans);
            part("packs", FilledMembersProbe::packs);
            // 월드·플레이어를 만지는 것은 그 자리를 가진 스레드에서(플러그인 이벤트 처리기와 같은 자리)
            part("scoreboards", () -> onOwner(server, player, () -> scoreboards(player)));
            part("sign", FilledMembersProbe::sign);
            part("structure", () -> onOwner(server, player, () -> structure(player)));
            part("containers", () -> onOwner(server, player, () -> containers(player)));
            part("inventory types", () -> onOwner(server, player, () -> inventoryTypes(player)));
            part("advancement", FilledMembersProbe::advancement);
            part("help", FilledMembersProbe::help);
            part("paper commands", FilledMembersProbe::paperCommands);
            part("config values", FilledMembersProbe::configValues);
            part("player", () -> onOwner(server, player, () -> player(player)));
        } finally {
            server.close();
            Files.deleteIfExists(Path.of("help.yml"));   // help 부분이 Paper 처럼 만든 파일
        }
        return OUT;
    }

    private static void bossBars(CraftPlayer player) {
        CraftBossBar bar = new CraftBossBar("One", BarColor.BLUE, BarStyle.SEGMENTED_10);
        bar.addPlayer(player);
        ServerBossEvent handle = bar.getHandle();
        check("handle name", "One", handle.getName().getString());
        check("handle players", List.of(player.getHandle()), new ArrayList<>(handle.getPlayers()));
        handle.setProgress(0.25F);
        check("handle writes the bar", 0.25, bar.getProgress());
        check("handle is kept", true, bar.getHandle() == handle);

        ServerBossEvent mine = new ServerBossEvent(Component.literal("Mine"), BossEvent.BossBarColor.GREEN, BossEvent.BossBarOverlay.NOTCHED_6);
        CraftBossBar wrapped = new CraftBossBar(mine);
        check("wrapped title", "Mine", wrapped.getTitle());
        check("wrapped color", BarColor.GREEN, wrapped.getColor());
        check("wrapped style", BarStyle.SEGMENTED_6, wrapped.getStyle());
        wrapped.setTitle("Two");
        check("wrapper writes the event", "Two", mine.getName().getString());
        check("wrapped handle", true, wrapped.getHandle() == mine);

        CraftKeyedBossbar keyed = (CraftKeyedBossbar) Bukkit.createBossBar(new NamespacedKey("probe", "filled"), "Keyed", BarColor.RED, BarStyle.SOLID);
        check("keyed handle", "Keyed", keyed.getHandle().getName().getString());
        check("keyed from handle", keyed.getKey(), new CraftKeyedBossbar(keyed.getHandle()).getKey());
        Bukkit.removeBossBar(keyed.getKey());
    }

    private static void bans() throws Throwable {
        Object players = call(MinecraftServer.getServer(), "getPlayerList");
        var nms = (net.minecraft.server.players.IpBanList) call(players, "getIpBans");
        var list = new org.bukkit.craftbukkit.ban.CraftIpBanList(nms);
        InetAddress address = InetAddress.getByName("203.0.113.7");
        list.addBan(address, "why", (Date) null, "probe");
        check("ban reaches the server list", true, Bukkit.getBanList(org.bukkit.BanList.Type.IP).isBanned("203.0.113.7"));
        check("ban reason", "why", list.getBanEntry(address).getReason());
        list.pardon(address);
        check("pardon", false, Bukkit.getBanList(org.bukkit.BanList.Type.IP).isBanned("203.0.113.7"));
    }

    private static void packs() throws Throwable {
        var repository = (net.minecraft.server.packs.repository.PackRepository) call(MinecraftServer.getServer(), "getPackRepository");
        var manager = new CraftDataPackManager(repository);
        check("same packs as the server", Bukkit.getDataPackManager().getDataPacks().stream().map(p -> p.getKey().toString()).sorted().toList(),
                manager.getDataPacks().stream().map(p -> p.getKey().toString()).sorted().toList());
        has("vanilla pack", "rawId=vanilla", manager.getDataPacks().toString());
        var paper = new io.papermc.paper.datapack.PaperDatapackManager(repository);
        check("paper packs", CraftServer.INSTANCE.getDatapackManager().getPacks().stream().map(p -> p.getName()).sorted().toList(),
                paper.getPacks().stream().map(p -> p.getName()).sorted().toList());
        check("paper enabled packs", true, paper.getEnabledPacks().stream().allMatch(p -> p.isEnabled()));
    }

    private static void scoreboards(CraftPlayer player) throws Throwable {
        CraftScoreboardManager manager = CraftServer.INSTANCE.getScoreboardManager();
        var board = manager.getNewScoreboard();
        board.registerNewObjective("probe", org.bukkit.scoreboard.Criteria.DUMMY, "Probe");
        manager.setPlayerBoard(player, board);
        check("player board", board, player.getScoreboard());
        check("manager board", board, manager.getPlayerBoard(player));
        manager.removePlayer(player);
        check("forgotten board", manager.getMainScoreboard(), manager.getPlayerBoard(player));
    }

    private static void sign() {
        Component[] lines = {Component.literal("a"), Component.literal("b"), Component.literal(""), Component.literal("d")};
        CraftSignSide side = new CraftSignSide(new SignText(lines, lines, net.minecraft.world.item.DyeColor.RED, true));
        check("line", "b", side.getLine(1));
        check("glow", true, side.isGlowingText());
        check("color", org.bukkit.DyeColor.RED, side.getColor());
        side.setLine(1, "bb");
        SignText text = side.applyLegacyStringToSignSide();
        check("applied line", "bb", text.getMessages(false)[1].getString());
        check("applied keeps the rest", "d", text.getMessages(false)[3].getString());
    }

    private static void structure(CraftPlayer player) {
        var at = player.getLocation().add(3, 5, 3).getBlock().getLocation();
        at.getBlock().setType(Material.GOLD_BLOCK, false);
        CraftStructure structure = (CraftStructure) Bukkit.getStructureManager().createStructure();
        structure.fill(at, new BlockVector(1, 1, 1), false);
        var handle = structure.getHandle();
        check("template size", 1, handle.getSize().getX());
        CraftStructure again = new CraftStructure(handle, net.minecraft.server.MinecraftServer.getServer().registryAccess());
        check("size from template", new BlockVector(1, 1, 1), again.getSize());
        check("palette block", Material.GOLD_BLOCK, again.getPalettes().get(0).getBlocks().get(0).getType());
        at.getBlock().setType(Material.AIR, false);
    }

    private static void containers(CraftPlayer player) {
        ServerPlayer handle = player.getHandle();
        for (InventoryType type : InventoryType.values()) {
            if (!type.isCreatable() || type == InventoryType.PLAYER || type == InventoryType.MERCHANT) continue;
            Inventory inventory = Bukkit.createInventory(null, type);
            CraftContainer menu;
            try {
                menu = new CraftContainer(inventory, handle, 5);
            } catch (Throwable t) {
                OUT.add("containers: " + type + " " + trace(t));
                continue;
            }
            check(type + " top", inventory, menu.getBukkitView().getTopInventory());
            check(type + " valid", true, menu.stillValid(handle));
            if (type != InventoryType.LECTERN) check(type + " slots", true, ((AbstractContainerMenu) menu).slots.size() >= inventory.getSize() + 36);
        }
        Inventory chest = Bukkit.createInventory(null, 27);
        chest.setItem(4, new ItemStack(Material.DIAMOND, 3));
        CraftContainer menu = new CraftContainer(chest, handle, 6);
        check("slot reads the inventory", 3, menu.slots.get(4).getItem().getCount());
        menu.quickMoveStack(handle, 4);
        check("quick move empties the chest", true, chest.isEmpty());
        check("quick move fills the player", true, player.getInventory().contains(Material.DIAMOND, 3));
        player.getInventory().clear();
    }

    private static void inventoryTypes(CraftPlayer player) {
        var at = player.getLocation().add(-3, 5, 3).getBlock();
        for (Material m : List.of(Material.DROPPER, Material.DISPENSER, Material.BLAST_FURNACE, Material.SMOKER, Material.FURNACE, Material.BREWING_STAND,
                Material.HOPPER, Material.SHULKER_BOX, Material.BARREL)) {
            at.setType(m, false);
            var inventory = ((org.bukkit.block.Container) at.getState()).getInventory();
            String want = m == Material.BREWING_STAND ? "BREWING" : m.name();
            check("type of " + m, want, inventory.getType().name());
            var nms = ((org.bukkit.craftbukkit.inventory.CraftInventory) inventory).getInventory();
            check("wrapped type of " + m, want, new org.bukkit.craftbukkit.inventory.CraftInventory(nms).getType().name());
        }
        at.setType(Material.AIR, false);
    }

    private static void advancement() throws Throwable {
        var advancement = Bukkit.getUnsafe().loadAdvancement(new NamespacedKey("probe", "root"), """
                {"display":{"icon":{"id":"minecraft:grass_block"},"title":"Root","description":"d","show_toast":false},
                 "criteria":{"c":{"trigger":"minecraft:impossible"}}}""");
        var info = (net.minecraft.advancements.DisplayInfo) call(advancement.getDisplay(), "handle");   // PaperAdvancementDisplay
        CraftAdvancementDisplay display = new CraftAdvancementDisplay(info);
        check("display title", "Root", display.getTitle());
        check("display icon", Material.GRASS_BLOCK, display.getIcon().getType());
        check("display toast", false, display.shouldShowToast());
        check("display handle", true, display.getHandle() == info);
    }

    private static void help() {
        SimpleHelpMap map = new SimpleHelpMap(CraftServer.INSTANCE);
        check("index first", "Index", map.getHelpTopic("").getName());
        map.initializeGeneralTopics();
        map.initializeCommands();
        String names = map.getHelpTopics().stream().map(t -> t.getName()).toList().toString();
        for (var command : CraftServer.INSTANCE.getCommandMap().getCommands()) has("topic", "/" + command.getLabel(), names);
        check("ignored plugins", List.of(), map.getIgnoredPlugins());
        map.clear();
        check("cleared", 0, map.getHelpTopics().size());
    }

    private static void paperCommands() throws Throwable {
        // 명령 객체는 하나만 만들 수 있다(Paper 도 생성자에서 권한을 등록해 두 번째는 거절된다)
        Class.forName("io.papermc.paper.command.PaperCommands").getMethod("registerCommands", MinecraftServer.class).invoke(null, MinecraftServer.getServer());
        var command = CraftServer.INSTANCE.getCommandMap().getCommand("paper");
        check("registered /paper", "io.papermc.paper.command.PaperCommand", command == null ? null : command.getClass().getName());
        String completions = command.tabComplete(Bukkit.getConsoleSender(), "paper", new String[] {""}, null).toString();
        has("subcommands", "heap", completions);
        has("subcommands", "dumplisteners", completions);
    }

    private static void configValues() throws Throwable {
        Class<?> duration = Class.forName("io.papermc.paper.configuration.type.Duration");
        Object ninety = duration.getMethod("of", String.class).invoke(null, "90s");
        check("duration seconds", 90L, duration.getMethod("seconds").invoke(ninety));
        check("duration ticks", 1800L, duration.getMethod("ticks").invoke(ninety));

        CompoundTag tag = new CompoundTag();
        tag.putInt("a", 1);
        check("nbt holder", "{a:1}", io.papermc.paper.adventure.PaperAdventure.asBinaryTagHolder(tag).string());
        check("ansi serializer keeps the text", true,
                io.papermc.paper.adventure.PaperAdventure.ANSI_SERIALIZER.serialize(net.kyori.adventure.text.Component.text("hi")).contains("hi"));
    }

    private static void player(CraftPlayer player) {
        player.setRealHealth(7.0);
        check("real health", 7.0, player.getHealth());
        player.setRealHealth(20.0);
    }

    /** 가벼운 컴파일 세계에 선언이 없는 공개 메서드를 이름으로 부른다. */
    private static Object call(Object target, String name) throws Throwable {
        Method m = target.getClass().getMethod(name);
        return m.invoke(target);
    }

    private static void onOwner(FurnaceTestServer server, CraftPlayer player, Part body) throws Throwable {
        var at = player.getLocation();
        Throwable thrown = server.onRegion(new org.domi.furnace.api.world.BlockPos(at.getBlockX(), at.getBlockY(), at.getBlockZ()), () -> {
            try {
                body.run();
                return null;
            } catch (Throwable t) {
                return t;
            }
        });
        if (thrown != null) throw thrown;
    }

    private static void part(String name, Part body) {
        int before = OUT.size();
        try {
            body.run();
        } catch (Throwable t) {
            OUT.add(trace(t));
        }
        for (int i = before; i < OUT.size(); i++) OUT.set(i, name + ": " + OUT.get(i));
    }

    private static String trace(Throwable t) {
        StringWriter w = new StringWriter();
        t.printStackTrace(new PrintWriter(w));
        return w.toString().lines().filter(l -> !l.startsWith("\tat ") || l.contains("furnace") || l.contains("craftbukkit")).limit(14)
                .reduce("", (a, b) -> a + b + "\n");
    }

    private static void has(String what, String part, String whole) {
        if (!whole.contains(part)) OUT.add(what + ": <" + part + "> not in <" + whole + ">");
    }

    private static void check(String what, Object expected, Object actual) {
        if (!Objects.equals(expected, actual)) OUT.add(what + ": expected <" + expected + "> but was <" + actual + ">");
    }
}

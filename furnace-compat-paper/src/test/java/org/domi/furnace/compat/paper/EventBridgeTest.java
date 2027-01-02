package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import org.bukkit.event.Event;
import org.domi.furnace.api.entity.GameMode;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.api.world.Location;
import org.domi.furnace.compat.paper.fixtures.Jars;
import org.domi.furnace.compat.paper.fixtures.OrderPlugin;
import org.domi.furnace.compat.paper.fixtures.RecorderPlugin;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Furnace 이벤트가 Bukkit 처리기에 닿고, 처리기가 바꾼 값이 Furnace 쪽에 돌아오는지 — 헤드리스 서버의 이벤트 버스에 직접 이벤트를 발행해 본다. */
class EventBridgeTest {

    @TempDir
    Path tmp;

    @BeforeEach
    void reset() {
        RecorderPlugin.reset();
        OrderPlugin.LOG.clear();
    }

    private Path recorderJar() throws Exception {
        return Jars.bukkit(tmp.resolve("recorder.jar"), """
                name: Recorder
                version: '1'
                main: org.domi.furnace.compat.paper.fixtures.RecorderPlugin
                api-version: '1.21'
                """, Map.of("config.yml", "a: 1\n"), RecorderPlugin.class);
    }

    private Path orderJar() throws Exception {
        return Jars.bukkit(tmp.resolve("order.jar"), "plugin.yml", """
                name: Order
                version: '1'
                main: org.domi.furnace.compat.paper.fixtures.OrderPlugin
                api-version: '1.21'
                """, OrderPlugin.class);
    }

    private static List<Event> seen(Class<? extends Event> type) {
        List<Event> out = new ArrayList<>();
        for (Event e : RecorderPlugin.SEEN) if (type.isInstance(e)) out.add(e);
        return out;
    }

    @SuppressWarnings("unchecked")
    private static <E extends Event> E only(Class<E> type) {
        List<Event> l = seen(type);
        assertEquals(1, l.size(), type.getSimpleName() + " 이 정확히 한 번 와야 한다: " + RecorderPlugin.SEEN);
        return (E) l.get(0);
    }

    private static org.domi.furnace.api.event.block.BlockLockCheckEvent lockCheck(Player p, String w, BlockPos bp) {
        return new org.domi.furnace.api.event.block.BlockLockCheckEvent(w, bp, p, "key", org.domi.furnace.api.item.ItemStack.of("minecraft:stick"),
                Text.translatable("container.isLocked", Text.text("Chest")),
                org.domi.furnace.api.audience.Sound.sound("minecraft:block.chest.locked", org.domi.furnace.api.audience.Sound.Source.BLOCK));
    }

    /** 지원하는 24종을 모두 한 번씩 발행해 Bukkit 처리기에 닿는지 본다. */
    /** 이 시험 서버엔 발전 과제 데이터가 없다. Paper 의 조건 획득 이벤트는 생성자가 플레이어의 진행을 읽으므로, 부르는 동안만 진행 조회를 바꿔 끼운다. */
    private static void withAdvancementProgress(Runnable run) throws Exception {
        var state = Compat.class.getDeclaredField("state");
        state.setAccessible(true);
        Object now = state.get(null);
        var field = now.getClass().getDeclaredField("furnace");
        field.setAccessible(true);
        var real = (org.domi.furnace.api.Furnace) field.get(now);
        var loader = EventBridgeTest.class.getClassLoader();
        var progress = java.lang.reflect.Proxy.newProxyInstance(loader, new Class<?>[] {org.domi.furnace.api.advancement.Advancements.Progress.class}, (x, m, a) -> null);
        var advancements = java.lang.reflect.Proxy.newProxyInstance(loader, new Class<?>[] {org.domi.furnace.api.advancement.Advancements.class},
                (x, m, a) -> m.getName().equals("progress") ? progress : null);
        var stand = java.lang.reflect.Proxy.newProxyInstance(loader, new Class<?>[] {org.domi.furnace.api.Furnace.class}, (x, m, a) -> m.getName().equals("advancements") ? advancements : m.invoke(real, a));
        var holder = Class.forName("org.domi.furnace.api.Furnace$Holder").getDeclaredField("server");   // Compat 은 이 서버와 자기 서버가 같을 때만 상태를 그대로 쓴다
        holder.setAccessible(true);
        field.set(now, stand);
        holder.set(null, stand);
        try {
            run.run();
        } finally {
            holder.set(null, real);
            field.set(now, real);
        }
    }

    @Test
    void everyBridgedEventReachesTheBukkitHandler() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).pluginJar(recorderJar()).start()) {
            TestPlayer tp = server.join("Dana");
            Player p = tp.player();
            server.tick(2);
            var bus = server.api().events();
            String w = "minecraft:overworld";
            Location at = new Location(w, 1, 64, 2);
            Location to = new Location(w, 5, 64, 6);
            var recorder = server.plugin("Recorder");
            // 스폰·버리기 이벤트는 월드에 있는 엔티티 핸들이 필요하다(몹과 떨어진 아이템 엔티티)
            var pig = server.await(server.overworld().spawnEntity("minecraft:pig", p.location()));
            var xpOrb = server.await(server.overworld().spawnEntity("minecraft:experience_orb", p.location()));
            var itemEntity = server.await(server.overworld().spawnEntity("minecraft:item", p.location()));
            var sheep = server.await(server.overworld().spawnEntity("minecraft:sheep", p.location()));
            var gwPos = new BlockPos(3, 64, 3);   // 엔드 관문 이벤트는 그 칸을 읽을 수 있어야 해서 칸 소유 스레드에서 부른다
            server.await(server.overworld().editBlocks(ed -> ed.set(gwPos, org.domi.furnace.api.world.BlockData.of("minecraft:end_gateway"))));
            var lecternPos = new BlockPos(5, 64, 5);
            server.await(server.overworld().editBlocks(ed -> ed.set(lecternPos, org.domi.furnace.api.world.BlockData.of("minecraft:lectern"))));
            var witch = server.await(server.overworld().spawnEntity("minecraft:witch", p.location()));
            var turtle = server.await(server.overworld().spawnEntity("minecraft:turtle", p.location()));
            // 크리퍼 이벤트는 크리퍼 핸들이 필요하다(이 시험은 틱을 돌리지 않아 다가와 터지지 않는다)
            var creeper = server.await(server.overworld().spawnEntity("minecraft:creeper", to));
            var frame = server.await(server.overworld().spawnEntity("minecraft:item_frame", p.location()));
            var lootCart = server.await(server.overworld().spawnEntity("minecraft:chest_minecart", to));   // 다시 채우기 이벤트의 용기
            var piglin = server.await(server.overworld().spawnEntity("minecraft:zombified_piglin", to));
            var enderDragon = server.await(server.overworld().spawnEntity("minecraft:ender_dragon", to));
            var pillager = server.await(server.overworld().spawnEntity("minecraft:pillager", to));
            var targetProj = server.await(server.overworld().spawnEntity("minecraft:snowball", p.location()));
            Map<Class<?>, Supplier<org.domi.furnace.api.event.Event>> fire = new java.util.LinkedHashMap<>();
            fire.put(org.bukkit.event.player.PlayerChannelEvent.class, () -> new org.domi.furnace.api.event.player.PlayerChannelEvent(p, "mod:a",
                    org.domi.furnace.api.event.player.PlayerChannelEvent.Action.REGISTER));
            fire.put(org.bukkit.event.player.PlayerJoinEvent.class, () -> new org.domi.furnace.api.event.player.PlayerJoinEvent(p, Text.text("hi")));
            fire.put(org.bukkit.event.player.PlayerQuitEvent.class, () -> new org.domi.furnace.api.event.player.PlayerQuitEvent(p, Text.text("bye")));
            fire.put(org.bukkit.event.player.PlayerKickEvent.class, () -> new org.domi.furnace.api.event.player.PlayerKickEvent(p, Text.text("no")));
            fire.put(org.bukkit.event.player.AsyncPlayerChatEvent.class, () -> new org.domi.furnace.api.event.player.AsyncChatEvent(p, "yo", Text.text("yo")));
            fire.put(org.bukkit.event.player.PlayerMoveEvent.class, () -> new org.domi.furnace.api.event.player.PlayerMoveEvent(p, at, to));
            fire.put(com.destroystokyo.paper.event.player.PlayerJumpEvent.class, () -> new org.domi.furnace.api.event.player.PlayerJumpEvent(p, at, to));
            fire.put(org.bukkit.event.player.PlayerVelocityEvent.class, () -> new org.domi.furnace.api.event.player.PlayerVelocityEvent(p, 0.1, 0.2, 0.3));
            fire.put(org.bukkit.event.player.PlayerTeleportEvent.class, () -> new org.domi.furnace.api.event.player.PlayerTeleportEvent(p, at, to));
            fire.put(org.bukkit.event.entity.EntityTeleportEvent.class, () -> new org.domi.furnace.api.event.entity.EntityTeleportEvent(pig, at, to));
            fire.put(org.bukkit.event.entity.EntityPortalExitEvent.class, () -> new org.domi.furnace.api.event.entity.EntityPortalExitEvent(pig, at, to,
                    org.domi.furnace.api.math.Vector3d.ZERO, new org.domi.furnace.api.math.Vector3d(0, 0.5, 0)));
            fire.put(org.bukkit.event.player.PlayerRespawnEvent.class, () -> new org.domi.furnace.api.event.player.PlayerRespawnEvent(p, at, true));
            fire.put(org.bukkit.event.player.PlayerChangedWorldEvent.class, () -> new org.domi.furnace.api.event.player.PlayerChangedWorldEvent(p, w));
            fire.put(org.bukkit.event.player.PlayerShowEntityEvent.class, () -> new org.domi.furnace.api.event.player.PlayerShowEntityEvent(p, pig));
            fire.put(org.bukkit.event.player.PlayerHideEntityEvent.class, () -> new org.domi.furnace.api.event.player.PlayerHideEntityEvent(p, pig));
            fire.put(org.bukkit.event.player.PlayerGameModeChangeEvent.class, () -> new org.domi.furnace.api.event.player.PlayerGameModeChangeEvent(p, GameMode.CREATIVE));
            fire.put(org.bukkit.event.player.PlayerToggleSneakEvent.class, () -> new org.domi.furnace.api.event.player.PlayerToggleSneakEvent(p, true));
            fire.put(org.bukkit.event.player.PlayerInputEvent.class, () -> new org.domi.furnace.api.event.player.PlayerInputEvent(p, 1));
            fire.put(org.bukkit.event.player.PlayerToggleSprintEvent.class, () -> new org.domi.furnace.api.event.player.PlayerToggleSprintEvent(p, true));
            fire.put(org.bukkit.event.player.PlayerToggleFlightEvent.class, () -> new org.domi.furnace.api.event.player.PlayerToggleFlightEvent(p, true));
            fire.put(org.bukkit.event.player.PlayerCommandPreprocessEvent.class, () -> new org.domi.furnace.api.event.player.PlayerCommandPreprocessEvent(p, "/list"));
            fire.put(org.bukkit.event.player.PlayerSpawnChangeEvent.class, () -> new org.domi.furnace.api.event.player.PlayerSpawnChangeEvent(p,
                    new org.domi.furnace.api.world.Location("minecraft:overworld", 1, 64, 2), false, org.domi.furnace.api.event.player.PlayerSpawnChangeEvent.Cause.PLUGIN));
            fire.put(com.destroystokyo.paper.event.player.PlayerSetSpawnEvent.class, () -> new org.domi.furnace.api.event.player.PlayerSetSpawnEvent(p,
                    org.domi.furnace.api.event.player.PlayerSetSpawnEvent.Cause.PLUGIN, null, false, false, null));
            fire.put(org.bukkit.event.player.PlayerLevelChangeEvent.class, () -> new org.domi.furnace.api.event.player.PlayerLevelChangeEvent(p, 1, 2));
            fire.put(com.destroystokyo.paper.event.player.PlayerPickupExperienceEvent.class, () -> new org.domi.furnace.api.event.player.PlayerPickupExperienceEvent(p, xpOrb));
            fire.put(org.bukkit.event.player.PlayerItemMendEvent.class, () -> new org.domi.furnace.api.event.player.PlayerItemMendEvent(p, xpOrb, org.domi.furnace.api.entity.EquipmentSlot.HEAD, org.domi.furnace.api.item.ItemStack.EMPTY, 4, 2));
            fire.put(com.destroystokyo.paper.event.player.PlayerStartSpectatingEntityEvent.class, () -> new org.domi.furnace.api.event.player.PlayerStartSpectatingEntityEvent(p, p, p));
            fire.put(com.destroystokyo.paper.event.player.PlayerStopSpectatingEntityEvent.class, () -> new org.domi.furnace.api.event.player.PlayerStopSpectatingEntityEvent(p, p));
            fire.put(org.bukkit.event.player.PlayerExpCooldownChangeEvent.class, () -> new org.domi.furnace.api.event.player.PlayerExpCooldownChangeEvent(p, 2, org.domi.furnace.api.event.player.PlayerExpCooldownChangeEvent.Reason.PLUGIN));
            fire.put(org.bukkit.event.player.PlayerEditBookEvent.class, () -> new org.domi.furnace.api.event.player.PlayerEditBookEvent(p, 2, java.util.List.of("a"), java.util.List.of("b"), null));
            fire.put(org.bukkit.event.player.PlayerExpChangeEvent.class, () -> new org.domi.furnace.api.event.player.PlayerExpChangeEvent(p, 7));
            fire.put(org.bukkit.event.block.BlockBreakEvent.class, () -> new org.domi.furnace.api.event.block.BlockBreakEvent(w, new BlockPos(1, 64, 2), "minecraft:stone", p));
            fire.put(io.papermc.paper.event.block.BlockBreakBlockEvent.class, () -> new org.domi.furnace.api.event.block.BlockBreakBlockEvent(w, new BlockPos(1, 64, 2),
                    new BlockPos(1, 65, 2), new java.util.ArrayList<>(java.util.List.of(org.domi.furnace.api.item.ItemStack.of("minecraft:stick"))), 3));
            fire.put(io.papermc.paper.event.block.BlockPreDispenseEvent.class, () -> new org.domi.furnace.api.event.block.BlockPreDispenseEvent(w, new BlockPos(1, 64, 2),
                    org.domi.furnace.api.item.ItemStack.of("minecraft:stick"), 3));
            fire.put(io.papermc.paper.event.block.BlockFailedDispenseEvent.class, () -> new org.domi.furnace.api.event.block.BlockFailedDispenseEvent(w, new BlockPos(1, 64, 2)));
            fire.put(io.papermc.paper.event.packet.PlayerChunkLoadEvent.class, () -> new org.domi.furnace.api.event.player.PlayerChunkLoadEvent(p, w, 3, 4));
            fire.put(io.papermc.paper.event.packet.PlayerChunkUnloadEvent.class, () -> new org.domi.furnace.api.event.player.PlayerChunkUnloadEvent(p, w, 3, 4));
            fire.put(io.papermc.paper.event.world.StructuresLocateEvent.class, () -> new org.domi.furnace.api.event.world.StructuresLocateEvent(w, new BlockPos(1, 64, 2),
                    java.util.List.of("minecraft:village_plains"), 100, false));
            fire.put(org.bukkit.event.world.AsyncStructureSpawnEvent.class, () -> new org.domi.furnace.api.event.world.StructureStartEvent(w, "minecraft:village_plains",
                    new org.domi.furnace.api.world.StructureStartInfo.Box(0, 60, 0, 40, 80, 40), 0, 0));
            fire.put(org.bukkit.event.world.AsyncStructureGenerateEvent.class, () -> new org.domi.furnace.api.event.world.StructureGenerateEvent(w, true,
                    org.domi.furnace.api.event.world.StructureGenerateEvent.Cause.WORLD_GENERATION, "minecraft:village_plains",
                    new org.domi.furnace.api.world.StructureStartInfo.Box(0, -63, 0, 15, 318, 15), 0, 0));
            fire.put(org.bukkit.event.world.EntitiesUnloadEvent.class, () -> new org.domi.furnace.api.event.world.EntitiesUnloadEvent(w, 3, 4, java.util.List.of()));
            fire.put(io.papermc.paper.event.block.TargetHitEvent.class, () -> new org.domi.furnace.api.event.block.TargetHitEvent(w, new BlockPos(1, 64, 2), targetProj, "north", 9));
            fire.put(io.papermc.paper.event.block.DragonEggFormEvent.class, () -> new org.domi.furnace.api.event.block.DragonEggFormEvent(w, new BlockPos(1, 64, 2),
                    org.domi.furnace.api.world.BlockData.of("minecraft:air"), org.domi.furnace.api.world.BlockData.of("minecraft:dragon_egg")));
            fire.put(org.bukkit.event.block.BellRingEvent.class, () -> new org.domi.furnace.api.event.block.BellRingEvent(w, new BlockPos(1, 64, 2), "north", p));
            fire.put(org.bukkit.event.block.BellResonateEvent.class, () -> new org.domi.furnace.api.event.block.BellResonateEvent(w, new BlockPos(1, 64, 2), new java.util.ArrayList<>()));
            fire.put(io.papermc.paper.event.block.BellRevealRaiderEvent.class, () -> new org.domi.furnace.api.event.block.BellRevealRaiderEvent(w, new BlockPos(1, 64, 2), pillager));
            fire.put(org.bukkit.event.world.SpawnChangeEvent.class, () -> new org.domi.furnace.api.event.world.SpawnChangeEvent(w,
                    new org.domi.furnace.api.world.Location(w, 1, 64, 2, 0f, 0f)));
            fire.put(org.bukkit.event.block.BlockDropItemEvent.class, () -> new org.domi.furnace.api.event.block.BlockDropItemEvent(w, new BlockPos(1, 64, 2),
                    org.domi.furnace.api.world.BlockData.of("minecraft:stone"), p, new java.util.ArrayList<>()));
            fire.put(org.bukkit.event.entity.EntityDamageEvent.class, () -> new org.domi.furnace.api.event.entity.EntityDamageEvent(p, "minecraft:fall", 3f));
            fire.put(org.bukkit.event.server.PluginEnableEvent.class, () -> new org.domi.furnace.api.event.server.PluginEnableEvent(recorder));
            fire.put(org.bukkit.event.server.PluginDisableEvent.class, () -> new org.domi.furnace.api.event.server.PluginDisableEvent(recorder));
            fire.put(org.bukkit.event.server.ServerCommandEvent.class, () -> new org.domi.furnace.api.event.server.ServerCommandEvent(server.api().console(), "list"));
            fire.put(org.bukkit.event.server.ServerListPingEvent.class, () -> new org.domi.furnace.api.event.server.ServerListPingEvent(java.net.InetAddress.getLoopbackAddress(),
                    "play.example.org", 25565, org.domi.furnace.api.GameVersion.PROTOCOL, Text.text("motd"), 1, 20, false, org.domi.furnace.api.GameVersion.MINECRAFT, org.domi.furnace.api.GameVersion.PROTOCOL, java.util.List.of()));
            fire.put(com.destroystokyo.paper.event.player.PlayerHandshakeEvent.class, () -> new org.domi.furnace.api.event.player.PlayerHandshakeEvent(p.connection(), "play.example.org", "127.0.0.1"));
            fire.put(org.spigotmc.event.player.PlayerSpawnLocationEvent.class, () -> new org.domi.furnace.api.event.player.PlayerSpawnLocationEvent(p, at, false));
            fire.put(com.destroystokyo.paper.event.server.ServerTickStartEvent.class, () -> new org.domi.furnace.api.event.server.ServerTickStartEvent(7));
            fire.put(com.destroystokyo.paper.event.server.ServerTickEndEvent.class, () -> new org.domi.furnace.api.event.server.ServerTickEndEvent(7, 12.5, 37_000_000L));
            fire.put(org.bukkit.event.command.UnknownCommandEvent.class, () -> new org.domi.furnace.api.event.server.UnknownCommandEvent(server.api().console(), "nope", Text.text("Unknown")));
            fire.put(org.bukkit.event.server.ServerLoadEvent.class, org.domi.furnace.api.event.server.ServerLoadEvent::new);
            fire.put(io.papermc.paper.event.server.ServerResourcesReloadedEvent.class, () -> new org.domi.furnace.api.event.server.DataPacksReloadedEvent(
                    org.domi.furnace.api.event.server.DataPacksReloadedEvent.Cause.PLUGIN));
            // 지도 번호는 미리 만들어 둔다(만드는 일 자체가 이 이벤트를 부른다) — 아래에서는 같은 번호로 다시 내보낸다
            int mapId = org.domi.furnace.compat.nms.NmsChunks.bridge().mapCreate("minecraft:overworld", 0, 0, (byte) 3, false, false);
            fire.put(org.bukkit.event.server.MapInitializeEvent.class, () -> new org.domi.furnace.api.event.server.MapInitializeEvent(mapId));
            // 접속·RCON(LuckPerms) — Bukkit PlayerLoginEvent 는 Player 가 처음 생기는 PlayerAdmitEvent 에서
            fire.put(org.bukkit.event.player.AsyncPlayerPreLoginEvent.class, () -> new org.domi.furnace.api.event.player.AsyncPlayerPreLoginEvent("Dana", p.uniqueId(), null));
            fire.put(org.bukkit.event.player.PlayerLoginEvent.class, () -> new org.domi.furnace.api.event.player.PlayerAdmitEvent(p, p.connection(), org.domi.furnace.api.event.player.PlayerLoginEvent.Result.ALLOWED, null));
            fire.put(org.bukkit.event.server.RemoteServerCommandEvent.class, () -> new org.domi.furnace.api.event.server.RemoteServerCommandEvent(
                    ((org.domi.furnace.server.plugin.PluginHost) server.api()).rconSender(t -> {}), "list"));
            fire.put(org.bukkit.event.world.WorldLoadEvent.class, () -> new org.domi.furnace.api.event.world.WorldLoadEvent(w, "world"));
            fire.put(org.bukkit.event.world.WorldInitEvent.class, () -> new org.domi.furnace.api.event.world.WorldInitEvent(w, "world"));
            fire.put(org.bukkit.event.world.WorldUnloadEvent.class, () -> new org.domi.furnace.api.event.world.WorldUnloadEvent(w, "world", false));
            fire.put(org.bukkit.event.world.LootGenerateEvent.class, () -> new org.domi.furnace.api.event.world.LootGenerateEvent(w, "minecraft:chests/simple_dungeon",
                    null, null, null, null, new double[] {1, 64, 2}, 0f, null, null, java.util.List.of(), false));
            fire.put(com.destroystokyo.paper.loottable.LootableInventoryReplenishEvent.class, () -> new org.domi.furnace.api.event.world.LootableReplenishEvent(w, p, null, lootCart, false));
            fire.put(org.bukkit.event.world.ChunkLoadEvent.class, () -> new org.domi.furnace.api.event.world.ChunkLoadEvent(w, 3, 4, true));
            fire.put(org.bukkit.event.world.ChunkUnloadEvent.class, () -> new org.domi.furnace.api.event.world.ChunkUnloadEvent(w, 3, 4));
            fire.put(io.papermc.paper.event.world.border.WorldBorderCenterChangeEvent.class, () -> new org.domi.furnace.api.event.world.WorldBorderCenterChangeEvent(w, 0, 0, 5, 5));
            fire.put(io.papermc.paper.event.world.border.WorldBorderBoundsChangeEvent.class, () -> new org.domi.furnace.api.event.world.WorldBorderBoundsChangeEvent(w, true, 100, 200, 1000));
            fire.put(io.papermc.paper.event.world.border.WorldBorderBoundsChangeFinishEvent.class, () -> new org.domi.furnace.api.event.world.WorldBorderBoundsChangeFinishEvent(w, 100, 200, 1000));
            fire.put(io.papermc.paper.event.world.WorldGameRuleChangeEvent.class, () -> new org.domi.furnace.api.event.world.GameRuleChangeEvent(w, server.api().console(), "doFireTick", "false"));
            var chest = new org.domi.furnace.api.inventory.InventorySnapshot("minecraft:generic_9x3", java.util.Collections.nCopies(63, org.domi.furnace.api.item.ItemStack.EMPTY));
            var stone = org.domi.furnace.api.item.ItemStack.of("minecraft:stone").withAmount(4);
            fire.put(org.bukkit.event.inventory.InventoryClickEvent.class, () -> new org.domi.furnace.api.event.inventory.InventoryClickEvent(p, chest, 3, 0, "pickup", org.domi.furnace.api.item.ItemStack.EMPTY));
            fire.put(org.bukkit.event.inventory.InventoryOpenEvent.class, () -> new org.domi.furnace.api.event.inventory.InventoryOpenEvent(p, chest));
            var trade = new org.domi.furnace.api.inventory.InventorySnapshot("minecraft:merchant", java.util.Collections.nCopies(39, org.domi.furnace.api.item.ItemStack.EMPTY),
                    new org.domi.furnace.api.inventory.MerchantLink(null, server.api().createMerchant(Text.text("Shop")), () -> 0, () -> -1));
            fire.put(org.bukkit.event.inventory.TradeSelectEvent.class, () -> new org.domi.furnace.api.event.inventory.TradeSelectEvent(p, trade, 2));
            fire.put(com.destroystokyo.paper.event.block.AnvilDamagedEvent.class, () -> new org.domi.furnace.api.event.inventory.AnvilDamagedEvent(p,
                    new org.domi.furnace.api.inventory.InventorySnapshot("minecraft:anvil", java.util.Collections.nCopies(39, org.domi.furnace.api.item.ItemStack.EMPTY)),
                    org.domi.furnace.api.event.inventory.AnvilDamagedEvent.DamageState.CHIPPED));
            fire.put(org.bukkit.event.inventory.InventoryCloseEvent.class, () -> new org.domi.furnace.api.event.inventory.InventoryCloseEvent(p, chest));
            fire.put(org.bukkit.event.entity.EntityDeathEvent.class, () -> new org.domi.furnace.api.event.player.PlayerDeathEvent(p, Text.text("Dana died"), false));
            // 끌어 나누기는 시작·칸·칸·끝 네 번의 quick_craft 클릭이 모여 Bukkit 이벤트 하나가 된다
            Map<Class<?>, List<org.domi.furnace.api.event.Event>> sequences = Map.of(org.bukkit.event.inventory.InventoryDragEvent.class, List.of(
                    new org.domi.furnace.api.event.inventory.InventoryClickEvent(p, chest, -999, 0, "quick_craft", stone),
                    new org.domi.furnace.api.event.inventory.InventoryClickEvent(p, chest, 1, 1, "quick_craft", stone),
                    new org.domi.furnace.api.event.inventory.InventoryClickEvent(p, chest, 2, 1, "quick_craft", stone),
                    new org.domi.furnace.api.event.inventory.InventoryClickEvent(p, chest, -999, 2, "quick_craft", stone)));
            fire.put(org.bukkit.event.inventory.InventoryDragEvent.class, null);
            fire.put(org.bukkit.event.player.PlayerInteractEntityEvent.class,
                    () -> new org.domi.furnace.api.event.player.PlayerInteractEntityEvent(p, p, org.domi.furnace.api.item.ItemStack.EMPTY, true));
            var bp = new BlockPos(1, 64, 2);
            var stoneData = org.domi.furnace.api.world.BlockData.of("minecraft:stone");
            fire.put(org.bukkit.event.player.PlayerInteractEvent.class, () -> new org.domi.furnace.api.event.player.PlayerInteractEvent(p,
                    org.domi.furnace.api.event.player.PlayerInteractEvent.Action.RIGHT_CLICK_BLOCK, stone,
                    new org.domi.furnace.api.world.BlockSnapshot(w, bp, stoneData), "up", true));
            fire.put(org.bukkit.event.player.PlayerItemHeldEvent.class, () -> new org.domi.furnace.api.event.player.PlayerItemHeldEvent(p, 0, 3));
            fire.put(org.bukkit.event.block.BlockPhysicsEvent.class, () -> new org.domi.furnace.api.event.block.BlockPhysicsEvent(w, bp, stoneData, new BlockPos(1, 65, 2), "minecraft:sand"));
            fire.put(org.bukkit.event.block.BlockFromToEvent.class, () -> new org.domi.furnace.api.event.block.BlockFromToEvent(w, bp, "minecraft:water", new BlockPos(1, 63, 2), "down"));
            fire.put(org.bukkit.event.block.BlockBurnEvent.class, () -> new org.domi.furnace.api.event.block.BlockBurnEvent(w, bp, "minecraft:oak_planks", new BlockPos(1, 65, 2)));
            fire.put(org.bukkit.event.block.BlockIgniteEvent.class, () -> new org.domi.furnace.api.event.block.BlockIgniteEvent(w, bp,
                    org.domi.furnace.api.event.block.BlockIgniteEvent.Cause.FLINT_AND_STEEL, null, p));
            fire.put(org.bukkit.event.block.BlockRedstoneEvent.class, () -> new org.domi.furnace.api.event.block.BlockRedstoneEvent(w, bp, "minecraft:redstone_wire", 0, 15));
            fire.put(org.bukkit.event.block.LeavesDecayEvent.class, () -> new org.domi.furnace.api.event.block.LeavesDecayEvent(w, bp, org.domi.furnace.api.world.BlockData.of("minecraft:oak_leaves")));
            fire.put(io.papermc.paper.event.block.BlockLockCheckEvent.class, () -> lockCheck(p, w, bp));
            fire.put(org.bukkit.event.inventory.FurnaceBurnEvent.class, () -> new org.domi.furnace.api.event.inventory.FurnaceBurnEvent(w, bp, "minecraft:furnace",
                    org.domi.furnace.api.item.ItemStack.of("minecraft:coal"), 1600));
            fire.put(org.bukkit.event.block.BlockExpEvent.class, () -> new org.domi.furnace.api.event.inventory.FurnaceExtractEvent(p, w, new BlockPos(1, 64, 2),
                    org.domi.furnace.api.item.ItemStack.of("minecraft:iron_ingot"), 1, 2));
            fire.put(org.bukkit.event.block.SpongeAbsorbEvent.class, () -> new org.domi.furnace.api.event.block.SpongeAbsorbEvent(w, new BlockPos(1, 64, 2),
                    List.of(new org.domi.furnace.api.world.BlockSnapshot(w, new BlockPos(2, 64, 2), org.domi.furnace.api.world.BlockData.of("minecraft:air")))));
            fire.put(org.bukkit.event.block.BlockCanBuildEvent.class, () -> new org.domi.furnace.api.event.block.BlockCanBuildEvent(w, new BlockPos(1, 64, 2),
                    null, org.domi.furnace.api.world.BlockData.of("minecraft:stone"), true, false));
            fire.put(io.papermc.paper.event.block.PlayerShearBlockEvent.class, () -> new org.domi.furnace.api.event.block.PlayerShearBlockEvent(w, new BlockPos(1, 64, 2),
                    p, org.domi.furnace.api.item.ItemStack.of("minecraft:shears"), false, List.of()));
            fire.put(org.bukkit.event.block.BlockReceiveGameEvent.class, () -> new org.domi.furnace.api.event.block.BlockReceiveGameEvent(w, new BlockPos(1, 64, 2),
                    "minecraft:step", p, false));
            fire.put(org.bukkit.event.block.SculkBloomEvent.class, () -> new org.domi.furnace.api.event.block.SculkBloomEvent(w, new BlockPos(1, 64, 2), 5));
            fire.put(org.bukkit.event.block.TNTPrimeEvent.class, () -> new org.domi.furnace.api.event.block.TntPrimeEvent(w, new BlockPos(1, 64, 2),
                    org.domi.furnace.api.event.block.TntPrimeEvent.Cause.DISPENSER, null, new BlockPos(1, 65, 2)));
            fire.put(com.destroystokyo.paper.event.block.TNTPrimeEvent.class, () -> new org.domi.furnace.api.event.block.TntPrimeEvent(w, new BlockPos(1, 64, 2),
                    org.domi.furnace.api.event.block.TntPrimeEvent.Cause.EXPLODED, null, null));
            fire.put(org.bukkit.event.block.BlockCookEvent.class, () -> new org.domi.furnace.api.event.inventory.FurnaceSmeltEvent(w, bp, "minecraft:furnace",
                    org.domi.furnace.api.item.ItemStack.of("minecraft:iron_ore"), org.domi.furnace.api.item.ItemStack.of("minecraft:iron_ingot")));

            // 결과를 정하는 인벤토리 이벤트(H4 묶음 D)
            fire.put(org.bukkit.event.inventory.PrepareItemCraftEvent.class, () -> new org.domi.furnace.api.event.inventory.PrepareItemCraftEvent(p,
                    InventoryResultEventsTest.window("minecraft:crafting", 10), "minecraft:oak_planks", org.domi.furnace.api.item.ItemStack.of("minecraft:oak_planks").withAmount(4)));
            fire.put(org.bukkit.event.inventory.PrepareInventoryResultEvent.class, () -> new org.domi.furnace.api.event.inventory.PrepareAnvilEvent(p,
                    InventoryResultEventsTest.window("minecraft:anvil", 3), stone, 3, 40, "x"));
            fire.put(org.bukkit.event.enchantment.PrepareItemEnchantEvent.class, () -> new org.domi.furnace.api.event.inventory.PrepareItemEnchantEvent(p,
                    InventoryResultEventsTest.window("minecraft:enchantment", 2), bp, stone, 15, new ArrayList<>(java.util.Arrays.asList(null, null, null))));
            fire.put(org.bukkit.event.enchantment.EnchantItemEvent.class, () -> new org.domi.furnace.api.event.inventory.EnchantItemEvent(p,
                    InventoryResultEventsTest.window("minecraft:enchantment", 2), bp, stone, 0, 1, new java.util.LinkedHashMap<>(Map.of("minecraft:sharpness", 1))));
            fire.put(org.bukkit.event.inventory.BrewEvent.class, () -> new org.domi.furnace.api.event.inventory.BrewEvent(w, bp,
                    new org.domi.furnace.api.inventory.InventorySnapshot("minecraft:brewing_stand", java.util.Collections.nCopies(5, org.domi.furnace.api.item.ItemStack.EMPTY)), 10));
            fire.put(org.bukkit.event.inventory.BrewingStandFuelEvent.class, () -> new org.domi.furnace.api.event.inventory.BrewingStandFuelEvent(w, bp,
                    org.domi.furnace.api.item.ItemStack.of("minecraft:blaze_powder"), 20));
            fire.put(org.bukkit.event.block.BrewingStartEvent.class, () -> new org.domi.furnace.api.event.inventory.BrewingStartEvent(w, bp,
                    org.domi.furnace.api.item.ItemStack.of("minecraft:nether_wart"), 400));
            // 이 시험 서버엔 레시피 데이터가 없어 레시피 조회를 바꿔 끼운다
            InventoryResultMappings.recipeLookup = id -> CompatRecipes.toBukkit(id, id.endsWith("planks") ? new org.domi.furnace.api.recipe.Recipe.Shapeless("",
                    org.domi.furnace.api.recipe.RecipeCategory.MISC, List.of(org.domi.furnace.api.recipe.RecipeChoice.item("oak_log")),
                    org.domi.furnace.api.item.ItemStack.of("minecraft:oak_planks")) : new org.domi.furnace.api.recipe.Recipe.Cooking(
                    id.contains("campfire") ? org.domi.furnace.api.recipe.Recipe.CookingKind.CAMPFIRE : org.domi.furnace.api.recipe.Recipe.CookingKind.SMOKING,
                    org.domi.furnace.api.recipe.RecipeChoice.item("beef"), org.domi.furnace.api.item.ItemStack.of("minecraft:cooked_beef"), 0.35f));
            fire.put(org.bukkit.event.inventory.FurnaceStartSmeltEvent.class, () -> new org.domi.furnace.api.event.inventory.FurnaceStartSmeltEvent(w, bp,
                    org.domi.furnace.api.item.ItemStack.of("minecraft:beef"), "minecraft:cooked_beef_from_smoking", 100));
            fire.put(org.bukkit.event.block.CrafterCraftEvent.class, () -> new org.domi.furnace.api.event.block.CrafterCraftEvent(w, bp, "minecraft:oak_planks",
                    new org.domi.furnace.api.item.ItemStack[0], org.domi.furnace.api.item.ItemStack.of("minecraft:oak_planks")));
            fire.put(com.destroystokyo.paper.event.player.PlayerConnectionCloseEvent.class, () -> new org.domi.furnace.api.event.player.PlayerConnectionCloseEvent("Dana",
                    p.uniqueId(), null, org.domi.furnace.api.net.ConnectionPhase.PLAY, true, org.domi.furnace.api.net.QuitReason.DISCONNECTED));
            fire.put(org.bukkit.event.entity.SheepDyeWoolEvent.class, () -> new org.domi.furnace.api.event.entity.SheepDyeWoolEvent(sheep, p, 1));
            fire.put(com.destroystokyo.paper.event.player.PlayerTeleportEndGatewayEvent.class, () -> new org.domi.furnace.api.event.player.PlayerTeleportEndGatewayEvent(p, p.location(), p.location(), gwPos));
            var launchSnow = server.await(server.overworld().spawnEntity("minecraft:snowball", p.location()));
            var launchRocket = server.await(server.overworld().spawnEntity("minecraft:firework_rocket", p.location()));
            fire.put(com.destroystokyo.paper.event.player.PlayerLaunchProjectileEvent.class, () -> new org.domi.furnace.api.event.player.PlayerLaunchProjectileEvent(p,
                    org.domi.furnace.api.item.ItemStack.of("minecraft:snowball"), launchSnow));
            fire.put(org.bukkit.event.player.PlayerShearEntityEvent.class, () -> new org.domi.furnace.api.event.player.PlayerShearEntityEvent(p, launchSnow,
                    org.domi.furnace.api.item.ItemStack.of("minecraft:shears"), org.domi.furnace.api.entity.Hand.MAIN_HAND));
            fire.put(com.destroystokyo.paper.event.player.PlayerElytraBoostEvent.class, () -> new org.domi.furnace.api.event.player.PlayerElytraBoostEvent(p,
                    org.domi.furnace.api.item.ItemStack.of("minecraft:firework_rocket"), launchRocket, org.domi.furnace.api.entity.Hand.MAIN_HAND));
            fire.put(org.bukkit.event.player.PlayerLinksSendEvent.class, () -> new org.domi.furnace.api.event.player.PlayerLinksSendEvent(p,
                    java.util.List.of(org.domi.furnace.api.net.ServerLinks.Link.known(org.domi.furnace.api.net.ServerLinks.KnownType.WEBSITE, java.net.URI.create("https://example.com")))));
            fire.put(io.papermc.paper.event.player.PlayerArmSwingEvent.class, () -> new org.domi.furnace.api.event.player.PlayerArmSwingEvent(p, org.domi.furnace.api.entity.Hand.MAIN_HAND));
            fire.put(org.bukkit.event.player.PlayerStatisticIncrementEvent.class, () -> new org.domi.furnace.api.event.player.PlayerStatisticIncrementEvent(p, "minecraft:jump", 3, 4));
            fire.put(io.papermc.paper.event.player.PlayerChangeBeaconEffectEvent.class, () -> new org.domi.furnace.api.event.player.PlayerChangeBeaconEffectEvent(p, w, bp, "minecraft:speed", null));
            fire.put(io.papermc.paper.event.player.PlayerBedFailEnterEvent.class, () -> new org.domi.furnace.api.event.player.PlayerBedFailEnterEvent(p,
                    org.domi.furnace.api.event.player.PlayerBedFailEnterEvent.FailReason.NOT_SAFE, w, bp, false, Text.text("no")));
            fire.put(org.bukkit.event.world.GenericGameEvent.class, () -> new org.domi.furnace.api.event.world.GenericGameEvent(w, "minecraft:step", at, pig, 16));
            fire.put(com.destroystokyo.paper.event.player.PlayerPostRespawnEvent.class, () -> new org.domi.furnace.api.event.player.PlayerPostRespawnEvent(p, at, false));
            fire.put(com.destroystokyo.paper.event.entity.WitchConsumePotionEvent.class, () -> new org.domi.furnace.api.event.entity.WitchConsumePotionEvent(witch,
                    org.domi.furnace.api.item.ItemStack.of("minecraft:potion")));
            fire.put(com.destroystokyo.paper.event.entity.TurtleStartDiggingEvent.class, () -> new org.domi.furnace.api.event.entity.TurtleStartDiggingEvent(turtle, p.location()));
            fire.put(com.destroystokyo.paper.event.entity.TurtleLayEggEvent.class, () -> new org.domi.furnace.api.event.entity.TurtleLayEggEvent(turtle, p.location(), 2));
            fire.put(io.papermc.paper.event.player.PlayerDeepSleepEvent.class, () -> new org.domi.furnace.api.event.player.PlayerDeepSleepEvent(p));
            fire.put(org.bukkit.event.entity.EntityCombustEvent.class,
                    () -> new org.domi.furnace.api.event.entity.EntityCombustEvent(turtle, 8.0F, null, true, w, bp));
            fire.put(com.destroystokyo.paper.event.player.PlayerAttackEntityCooldownResetEvent.class,
                    () -> new org.domi.furnace.api.event.player.PlayerAttackEntityCooldownResetEvent(p, turtle, 0.5F));
            // 플레이어·엔티티·탈것 이벤트(PlayerEntityEventMappings)
            fire.put(io.papermc.paper.event.entity.EntityEquipmentChangedEvent.class, () -> new org.domi.furnace.api.event.entity.EntityEquipmentChangedEvent(pig, java.util.List.of(
                    new org.domi.furnace.api.event.entity.EntityEquipmentChangedEvent.Change("mainhand", org.domi.furnace.api.item.ItemStack.EMPTY, org.domi.furnace.api.item.ItemStack.of("minecraft:stick")))));
            fire.put(io.papermc.paper.event.entity.EntityEffectTickEvent.class, () -> new org.domi.furnace.api.event.entity.EntityEffectTickEvent(pig, "minecraft:poison", 0));
            fire.put(io.papermc.paper.event.entity.EntityAttemptSmashAttackEvent.class, () -> new org.domi.furnace.api.event.entity.EntityAttemptSmashAttackEvent(p, pig,
                    org.domi.furnace.api.item.ItemStack.of("minecraft:mace"), true));
            fire.put(io.papermc.paper.event.packet.ClientTickEndEvent.class, () -> new org.domi.furnace.api.event.player.PlayerClientTickEndEvent(p));
            fire.put(io.papermc.paper.event.player.PlayerClientLoadedWorldEvent.class, () -> new org.domi.furnace.api.event.player.PlayerClientLoadedWorldEvent(p, true));
            fire.put(org.bukkit.event.player.PlayerItemConsumeEvent.class, () -> new org.domi.furnace.api.event.player.PlayerItemConsumeEvent(p, org.domi.furnace.api.item.ItemStack.of("minecraft:bread"), true));
            fire.put(org.bukkit.event.player.PlayerSwapHandItemsEvent.class, () -> new org.domi.furnace.api.event.player.PlayerSwapHandItemsEvent(p,
                    org.domi.furnace.api.item.ItemStack.of("minecraft:bread"), org.domi.furnace.api.item.ItemStack.of("minecraft:stick")));
            fire.put(org.bukkit.event.entity.EntityTameEvent.class, () -> new org.domi.furnace.api.event.entity.EntityTameEvent(pig, p));
            fire.put(org.bukkit.event.entity.EntityBreedEvent.class, () -> new org.domi.furnace.api.event.entity.EntityBreedEvent(pig,
                    (org.domi.furnace.api.entity.LivingEntity) pig, (org.domi.furnace.api.entity.LivingEntity) pig, p, org.domi.furnace.api.item.ItemStack.of("minecraft:carrot"), 3));
            fire.put(org.bukkit.event.entity.EntityKnockbackEvent.class, () -> new org.domi.furnace.api.event.entity.EntityKnockbackEvent(
                    (org.domi.furnace.api.entity.LivingEntity) pig, null, null, org.domi.furnace.api.event.entity.EntityKnockbackEvent.Cause.EXPLOSION, 0.5,
                    new double[] {0, 0, 0}, new double[] {0.5, 0.25, 0}));
            fire.put(io.papermc.paper.event.entity.EntityKnockbackEvent.class, () -> new org.domi.furnace.api.event.entity.EntityKnockbackEvent(
                    (org.domi.furnace.api.entity.LivingEntity) pig, null, null, org.domi.furnace.api.event.entity.EntityKnockbackEvent.Cause.EXPLOSION, 0.5,
                    new double[] {0, 0, 0}, new double[] {0.5, 0.25, 0}));
            fire.put(org.bukkit.event.entity.ItemDespawnEvent.class, () -> new org.domi.furnace.api.event.entity.ItemDespawnEvent(itemEntity));
            fire.put(org.bukkit.event.entity.ItemMergeEvent.class, () -> new org.domi.furnace.api.event.entity.ItemMergeEvent(itemEntity, itemEntity));
            fire.put(org.bukkit.event.entity.EntityResurrectEvent.class, () -> new org.domi.furnace.api.event.entity.EntityResurrectEvent(pig,
                    org.domi.furnace.api.entity.Hand.MAIN_HAND));
            fire.put(org.bukkit.event.entity.EntityTransformEvent.class, () -> new org.domi.furnace.api.event.entity.EntityTransformEvent(pig, pig,
                    org.domi.furnace.api.event.entity.EntityTransformEvent.Reason.UNKNOWN));
            fire.put(org.bukkit.event.entity.EntityShootBowEvent.class, () -> new org.domi.furnace.api.event.entity.EntityShootBowEvent(p, org.domi.furnace.api.item.ItemStack.of("minecraft:bow"),
                    org.domi.furnace.api.item.ItemStack.of("minecraft:arrow"), pig, true, 3.0F));
            fire.put(org.bukkit.event.entity.EntityUnleashEvent.class, () -> new org.domi.furnace.api.event.entity.EntityUnleashEvent(pig,
                    org.domi.furnace.api.event.entity.UnleashReason.DISTANCE, true, null, null));
            fire.put(org.bukkit.event.player.PlayerUnleashEntityEvent.class, () -> new org.domi.furnace.api.event.entity.EntityUnleashEvent(pig,
                    org.domi.furnace.api.event.entity.UnleashReason.PLAYER_UNLEASH, true, p, org.domi.furnace.api.entity.Hand.MAIN_HAND));
            fire.put(org.bukkit.event.entity.PlayerLeashEntityEvent.class, () -> new org.domi.furnace.api.event.player.PlayerLeashEntityEvent(p, pig, p,
                    org.domi.furnace.api.entity.Hand.MAIN_HAND));
            fire.put(org.bukkit.event.entity.EntityMountEvent.class, () -> new org.domi.furnace.api.event.entity.EntityMountEvent(pig, lootCart));
            fire.put(org.bukkit.event.entity.EntityDismountEvent.class, () -> new org.domi.furnace.api.event.entity.EntityDismountEvent(pig, lootCart, true));
            fire.put(org.bukkit.event.vehicle.VehicleEnterEvent.class, () -> new org.domi.furnace.api.event.vehicle.VehicleEnterEvent(lootCart, pig));
            fire.put(org.bukkit.event.vehicle.VehicleExitEvent.class, () -> new org.domi.furnace.api.event.vehicle.VehicleExitEvent(lootCart, pig, true));
            fire.put(org.bukkit.event.player.PlayerAttemptPickupItemEvent.class, () -> new org.domi.furnace.api.event.player.PlayerAttemptPickupItemEvent(p, itemEntity, 0));
            fire.put(org.bukkit.event.player.PlayerPickupItemEvent.class, () -> new org.domi.furnace.api.event.player.PlayerPickupItemEvent(p,
                    org.domi.furnace.api.item.ItemStack.of("minecraft:stone"), itemEntity, 0));
            fire.put(org.bukkit.event.entity.EntityPickupItemEvent.class, () -> new org.domi.furnace.api.event.entity.EntityPickupItemEvent(p, itemEntity, 0));
            fire.put(org.bukkit.event.entity.EntityInteractEvent.class, () -> new org.domi.furnace.api.event.entity.EntityInteractEvent(pig, "minecraft:overworld",
                    new org.domi.furnace.api.world.BlockPos(0, 64, 0)));
            fire.put(org.bukkit.event.hanging.HangingPlaceEvent.class, () -> new org.domi.furnace.api.event.hanging.HangingPlaceEvent(frame, p, "minecraft:overworld",
                    new org.domi.furnace.api.world.BlockPos(0, 64, 0), "east", org.domi.furnace.api.entity.Hand.MAIN_HAND, org.domi.furnace.api.item.ItemStack.of("minecraft:item_frame")));
            fire.put(org.bukkit.event.player.PlayerBucketFillEvent.class, () -> new org.domi.furnace.api.event.player.PlayerBucketFillEvent(p, "minecraft:overworld",
                    new org.domi.furnace.api.world.BlockPos(0, 64, 0), new org.domi.furnace.api.world.BlockPos(0, 64, 0), "up", org.domi.furnace.api.entity.Hand.MAIN_HAND,
                    org.domi.furnace.api.item.ItemStack.of("minecraft:bucket"), org.domi.furnace.api.item.ItemStack.of("minecraft:water_bucket")));
            fire.put(org.bukkit.event.player.PlayerBucketEmptyEvent.class, () -> new org.domi.furnace.api.event.player.PlayerBucketEmptyEvent(p, "minecraft:overworld",
                    new org.domi.furnace.api.world.BlockPos(0, 65, 0), new org.domi.furnace.api.world.BlockPos(0, 64, 0), "up", org.domi.furnace.api.entity.Hand.MAIN_HAND,
                    org.domi.furnace.api.item.ItemStack.of("minecraft:water_bucket"), org.domi.furnace.api.item.ItemStack.of("minecraft:bucket")));
            fire.put(org.bukkit.event.player.PlayerItemDamageEvent.class, () -> new org.domi.furnace.api.event.player.PlayerItemDamageEvent(p,
                    org.domi.furnace.api.item.ItemStack.of("minecraft:diamond_pickaxe"), 2, 3));
            fire.put(org.bukkit.event.player.PlayerItemBreakEvent.class, () -> new org.domi.furnace.api.event.player.PlayerItemBreakEvent(p,
                    org.domi.furnace.api.item.ItemStack.of("minecraft:diamond_pickaxe")));
            fire.put(com.destroystokyo.paper.event.player.PlayerArmorChangeEvent.class, () -> new org.domi.furnace.api.event.player.PlayerArmorChangeEvent(p,
                    org.domi.furnace.api.event.player.PlayerArmorChangeEvent.Slot.HEAD, org.domi.furnace.api.item.ItemStack.of("minecraft:air"), org.domi.furnace.api.item.ItemStack.of("minecraft:iron_helmet")));
            fire.put(org.bukkit.event.player.PlayerTakeLecternBookEvent.class, () -> new org.domi.furnace.api.event.player.PlayerTakeLecternBookEvent(p, "minecraft:overworld", lecternPos));
            fire.put(io.papermc.paper.event.player.PlayerLecternPageChangeEvent.class, () -> new org.domi.furnace.api.event.player.PlayerLecternPageChangeEvent(p, "minecraft:overworld", lecternPos,
                    org.domi.furnace.api.item.ItemStack.of("minecraft:writable_book"), org.domi.furnace.api.event.player.PlayerLecternPageChangeEvent.Direction.RIGHT, 0, 1));
            fire.put(io.papermc.paper.event.player.PlayerInsertLecternBookEvent.class, () -> new org.domi.furnace.api.event.player.PlayerInsertLecternBookEvent(p, "minecraft:overworld", lecternPos,
                    org.domi.furnace.api.item.ItemStack.of("minecraft:writable_book")));
            fire.put(io.papermc.paper.event.player.PlayerFailMoveEvent.class, () -> new org.domi.furnace.api.event.player.PlayerFailMoveEvent(p,
                    org.domi.furnace.api.event.player.PlayerFailMoveEvent.Reason.MOVED_WRONGLY, 0, 64, 0, 0f, 0f, 1, 64, 1, 0f, 0f, true));
            fire.put(org.bukkit.event.entity.EntityToggleGlideEvent.class, () -> new org.domi.furnace.api.event.entity.EntityToggleGlideEvent(p, true));
            fire.put(org.bukkit.event.entity.EntityToggleSwimEvent.class, () -> new org.domi.furnace.api.event.entity.EntityToggleSwimEvent(p, true));
            fire.put(io.papermc.paper.event.entity.EntityDamageItemEvent.class, () -> new org.domi.furnace.api.event.entity.EntityDamageItemEvent(pig,
                    org.domi.furnace.api.item.ItemStack.of("minecraft:iron_sword"), 1));
            fire.put(io.papermc.paper.event.player.PlayerStopUsingItemEvent.class, () -> new org.domi.furnace.api.event.player.PlayerStopUsingItemEvent(p,
                    org.domi.furnace.api.item.ItemStack.of("minecraft:bow"), 12));
            fire.put(org.bukkit.event.player.PlayerRiptideEvent.class, () -> new org.domi.furnace.api.event.player.PlayerRiptideEvent(p,
                    org.domi.furnace.api.item.ItemStack.of("minecraft:trident"), 1.0, 0.5, 0.0));
            var rocket = server.await(server.overworld().spawnEntity("minecraft:firework_rocket", to));
            fire.put(org.bukkit.event.entity.FireworkExplodeEvent.class, () -> new org.domi.furnace.api.event.entity.FireworkExplodeEvent(rocket));
            var tradeRecipe = new org.domi.furnace.api.entity.MerchantRecipe(org.domi.furnace.api.item.ItemStack.of("minecraft:emerald"), org.domi.furnace.api.item.ItemStack.EMPTY,
                    org.domi.furnace.api.item.ItemStack.of("minecraft:bread"), 0, 8, 1, 0.05f, true);
            var trader = server.await(server.overworld().spawnEntity("minecraft:villager", to));
            fire.put(io.papermc.paper.event.player.PlayerTradeEvent.class, () -> new org.domi.furnace.api.event.player.PlayerTradeEvent(p, trader, tradeRecipe, true, true));
            fire.put(io.papermc.paper.event.player.PlayerPurchaseEvent.class, () -> new org.domi.furnace.api.event.player.PlayerPurchaseEvent(p, tradeRecipe, false, true));
            fire.put(org.bukkit.event.vehicle.VehicleUpdateEvent.class, () -> new org.domi.furnace.api.event.vehicle.VehicleUpdateEvent(lootCart));
            fire.put(org.bukkit.event.vehicle.VehicleMoveEvent.class, () -> new org.domi.furnace.api.event.vehicle.VehicleMoveEvent(lootCart,
                    new org.domi.furnace.api.world.Location("minecraft:overworld", 0, 64, 0), new org.domi.furnace.api.world.Location("minecraft:overworld", 1, 64, 0)));
            fire.put(org.bukkit.event.hanging.HangingBreakEvent.class, () -> new org.domi.furnace.api.event.hanging.HangingBreakEvent(frame, org.domi.furnace.api.event.hanging.HangingBreakEvent.Cause.PHYSICS, null));
            fire.put(org.bukkit.event.vehicle.VehicleDamageEvent.class, () -> new org.domi.furnace.api.event.vehicle.VehicleDamageEvent(lootCart, p, 1.0));
            fire.put(org.bukkit.event.vehicle.VehicleDestroyEvent.class, () -> new org.domi.furnace.api.event.vehicle.VehicleDestroyEvent(lootCart, null));
            fire.put(org.bukkit.event.entity.FoodLevelChangeEvent.class, () -> new org.domi.furnace.api.event.player.PlayerFoodLevelChangeEvent(p, 15, null));
            fire.put(io.papermc.paper.event.player.PlayerItemFrameChangeEvent.class, () -> new org.domi.furnace.api.event.player.PlayerItemFrameChangeEvent(p, frame,
                    org.domi.furnace.api.item.ItemStack.of("minecraft:stone"), org.domi.furnace.api.event.player.PlayerItemFrameChangeEvent.Action.PLACE));
            fire.put(org.bukkit.event.entity.EntityPlaceEvent.class, () -> new org.domi.furnace.api.event.entity.EntityPlaceEvent(pig, p, bp, "up", true));
            fire.put(org.bukkit.event.player.PlayerBedLeaveEvent.class, () -> new org.domi.furnace.api.event.player.PlayerBedLeaveEvent(p, w, bp));
            fire.put(org.bukkit.event.world.StructureGrowEvent.class, () -> new org.domi.furnace.api.event.world.StructureGrowEvent(w, bp, "TREE", false, null,
                    java.util.List.of(new org.domi.furnace.api.world.BlockSnapshot(w, bp, org.domi.furnace.api.world.BlockData.AIR))));
            fire.put(org.bukkit.event.world.WorldSaveEvent.class, () -> new org.domi.furnace.api.event.world.WorldSaveEvent(w));
            fire.put(org.bukkit.event.world.ChunkPopulateEvent.class, () -> new org.domi.furnace.api.event.world.ChunkPopulateEvent(w, 3, 4));
            fire.put(org.bukkit.event.world.EntitiesLoadEvent.class, () -> new org.domi.furnace.api.event.world.EntitiesLoadEvent(w, 3, 4, java.util.List.of(pig)));
            fire.put(org.bukkit.event.block.BlockDispenseArmorEvent.class, () -> new org.domi.furnace.api.event.block.BlockDispenseArmorEvent(w, bp,
                    org.domi.furnace.api.item.ItemStack.of("minecraft:iron_helmet"), pig));
            fire.put(org.bukkit.event.block.BlockFertilizeEvent.class, () -> new org.domi.furnace.api.event.block.BlockFertilizeEvent(w, bp, null,
                    java.util.List.of(new org.domi.furnace.api.world.BlockSnapshot(w, bp, org.domi.furnace.api.world.BlockData.AIR)), false));
            fire.put(org.bukkit.event.block.BlockDispenseEvent.class, () -> new org.domi.furnace.api.event.block.BlockDispenseEvent(w, bp,
                    org.domi.furnace.api.item.ItemStack.of("minecraft:stone"), 0.1, 0.2, 0.3));
            fire.put(org.bukkit.event.block.BlockDamageEvent.class, () -> new org.domi.furnace.api.event.block.BlockDamageEvent(w, bp, p, "north",
                    org.domi.furnace.api.item.ItemStack.of("minecraft:stone"), false));
            fire.put(org.bukkit.event.block.BlockDamageAbortEvent.class, () -> new org.domi.furnace.api.event.block.BlockDamageAbortEvent(w, bp, p,
                    org.domi.furnace.api.item.ItemStack.of("minecraft:stone")));
            fire.put(org.bukkit.event.block.SignChangeEvent.class, () -> new org.domi.furnace.api.event.block.SignChangeEvent(w, bp, p, true,
                    java.util.List.of(org.domi.furnace.api.text.Text.text("a"), org.domi.furnace.api.text.Text.empty(), org.domi.furnace.api.text.Text.empty(), org.domi.furnace.api.text.Text.empty())));
            fire.put(io.papermc.paper.event.block.CompostItemEvent.class, () -> new org.domi.furnace.api.event.block.CompostItemEvent(w, bp,
                    org.domi.furnace.api.item.ItemStack.of("minecraft:wheat"), true));
            fire.put(io.papermc.paper.event.entity.EntityCompostItemEvent.class, () -> new org.domi.furnace.api.event.block.EntityCompostItemEvent(w, bp, p,
                    org.domi.furnace.api.item.ItemStack.of("minecraft:wheat"), true));
            fire.put(io.papermc.paper.event.block.BeaconActivatedEvent.class, () -> new org.domi.furnace.api.event.block.BeaconActivatedEvent(w, bp));
            fire.put(io.papermc.paper.event.block.BeaconDeactivatedEvent.class, () -> new org.domi.furnace.api.event.block.BeaconDeactivatedEvent(w, bp));
            fire.put(com.destroystokyo.paper.event.block.BeaconEffectEvent.class, () -> new org.domi.furnace.api.event.block.BeaconEffectEvent(w, bp, p,
                    org.domi.furnace.api.entity.MobEffect.of("minecraft:speed", 200, 0), true));
            fire.put(org.bukkit.event.block.CampfireStartEvent.class, () -> new org.domi.furnace.api.event.inventory.CampfireStartEvent(w, bp,
                    org.domi.furnace.api.item.ItemStack.of("minecraft:beef"), "minecraft:cooked_beef_from_campfire_cooking", 600));
            var pickupItem = server.await(server.overworld().spawnEntity("minecraft:item", p.location()));
            fire.put(org.bukkit.event.inventory.InventoryPickupItemEvent.class, () -> new org.domi.furnace.api.event.inventory.InventoryPickupItemEvent(
                    new org.domi.furnace.api.inventory.InventorySnapshot("minecraft:hopper", java.util.Collections.nCopies(5, org.domi.furnace.api.item.ItemStack.EMPTY)),
                    new Location(w, 1.5, 64.5, 2.5), pickupItem));
            fire.put(org.bukkit.event.inventory.InventoryMoveItemEvent.class, () -> new org.domi.furnace.api.event.inventory.InventoryMoveItemEvent(
                    new org.domi.furnace.api.inventory.InventorySnapshot("minecraft:chest", java.util.Collections.nCopies(27, org.domi.furnace.api.item.ItemStack.EMPTY)),
                    new Location(w, 1.5, 65.5, 2.5),
                    new org.domi.furnace.api.inventory.InventorySnapshot("minecraft:hopper", java.util.Collections.nCopies(5, org.domi.furnace.api.item.ItemStack.EMPTY)),
                    new Location(w, 1.5, 64.5, 2.5), stone, false));

            // 서버가 이미 내던 이벤트 여섯(O12 H1)
            fire.put(org.bukkit.event.block.BlockPlaceEvent.class, () -> new org.domi.furnace.api.event.block.BlockPlaceEvent(w, bp,
                    org.domi.furnace.api.world.BlockData.of("minecraft:stone"), org.domi.furnace.api.world.BlockData.AIR, new BlockPos(1, 63, 2), p, stone, true));
            fire.put(org.bukkit.event.block.BlockGrowEvent.class, () -> new org.domi.furnace.api.event.block.BlockGrowEvent(w, bp,
                    org.domi.furnace.api.world.BlockData.of("minecraft:wheat"), org.domi.furnace.api.world.BlockData.of("minecraft:wheat")));
            fire.put(org.bukkit.event.block.BlockFadeEvent.class, () -> new org.domi.furnace.api.event.block.BlockFadeEvent(w, bp, stoneData,
                    org.domi.furnace.api.world.BlockData.AIR));
            fire.put(org.bukkit.event.block.MoistureChangeEvent.class, () -> new org.domi.furnace.api.event.block.BlockMoistureChangeEvent(w, bp, stoneData,
                    org.domi.furnace.api.world.BlockData.AIR));
            fire.put(org.bukkit.event.block.CauldronLevelChangeEvent.class, () -> new org.domi.furnace.api.event.block.BlockCauldronLevelChangeEvent(w, bp, stoneData,
                    org.domi.furnace.api.world.BlockData.AIR, null, "UNKNOWN"));
            fire.put(com.destroystokyo.paper.event.block.BlockDestroyEvent.class, () -> new org.domi.furnace.api.event.block.BlockDestroyEvent(w, bp, stoneData,
                    org.domi.furnace.api.world.BlockData.AIR, 0, true));
            fire.put(org.bukkit.event.block.BlockExplodeEvent.class, () -> new org.domi.furnace.api.event.block.BlockExplodeEvent(w, bp, "minecraft:red_bed",
                    new ArrayList<>(List.of(new BlockPos(1, 64, 3))), org.domi.furnace.api.event.cause.CauseChain.NONE, 1f, "DESTROY"));
            fire.put(org.bukkit.event.entity.EntitySpawnEvent.class, () -> new org.domi.furnace.api.event.entity.EntitySpawnEvent(pig));
            fire.put(org.bukkit.event.player.PlayerDropItemEvent.class, () -> new org.domi.furnace.api.event.player.PlayerDropItemEvent(p, stone, itemEntity));

            // 보호 이벤트 여섯(T-040a)
            var snowball = server.await(server.overworld().spawnEntity("minecraft:snowball", p.location()));
            fire.put(org.bukkit.event.entity.EntityExplodeEvent.class, () -> new org.domi.furnace.api.event.entity.EntityExplodeEvent(pig, at,
                    new ArrayList<>(List.of(new BlockPos(1, 64, 3))), org.domi.furnace.api.event.cause.CauseChain.NONE, 1f, "DESTROY"));
            fire.put(org.bukkit.event.block.BlockPistonExtendEvent.class, () -> new org.domi.furnace.api.event.block.BlockPistonExtendEvent(w, bp, "up", false,
                    List.of(new BlockPos(1, 65, 2))));
            fire.put(org.bukkit.event.block.BlockPistonRetractEvent.class, () -> new org.domi.furnace.api.event.block.BlockPistonRetractEvent(w, bp, "up", true,
                    List.of(new BlockPos(1, 66, 2))));
            fire.put(org.bukkit.event.block.BlockFormEvent.class, () -> new org.domi.furnace.api.event.block.BlockFormEvent(w, bp,
                    org.domi.furnace.api.world.BlockData.of("minecraft:lava"), org.domi.furnace.api.world.BlockData.of("minecraft:obsidian")));
            fire.put(org.bukkit.event.block.BlockSpreadEvent.class, () -> new org.domi.furnace.api.event.block.BlockSpreadEvent(w, bp, new BlockPos(1, 64, 3),
                    org.domi.furnace.api.world.BlockData.of("minecraft:dirt"), org.domi.furnace.api.world.BlockData.of("minecraft:grass_block")));
            fire.put(org.bukkit.event.entity.ProjectileHitEvent.class, () -> new org.domi.furnace.api.event.entity.ProjectileHitEvent(snowball, null,
                    new org.domi.furnace.api.world.BlockSnapshot(w, bp, stoneData), "up"));
            // 명령 트리 전송·자동완성
            fire.put(org.bukkit.event.player.PlayerCommandSendEvent.class, () -> new org.domi.furnace.api.event.player.PlayerCommandSendEvent(p, List.of("list", "say")));
            fire.put(com.destroystokyo.paper.event.brigadier.AsyncPlayerSendCommandsEvent.class,
                    () -> new org.domi.furnace.api.event.player.AsyncPlayerSendCommandsEvent(p, false, org.domi.furnace.api.command.ClientCommandNode.root(), false));
            fire.put(com.destroystokyo.paper.event.brigadier.AsyncPlayerSendSuggestionsEvent.class, () -> new org.domi.furnace.api.event.player.AsyncPlayerSendSuggestionsEvent(p, false, "/li", 1, 3,
                    List.of(new org.domi.furnace.api.command.CommandBuilder.Suggestion(1, 3, "list", null, false))));
            fire.put(com.destroystokyo.paper.event.server.AsyncTabCompleteEvent.class, () -> new org.domi.furnace.api.event.server.AsyncTabCompleteEvent(p, "/li", true));
            // EntityChangeBlock(T-040b)
            fire.put(org.bukkit.event.entity.EntityChangeBlockEvent.class, () -> new org.domi.furnace.api.event.entity.EntityChangeBlockEvent(pig, w, bp,
                    org.domi.furnace.api.world.BlockData.of("minecraft:grass_block"), org.domi.furnace.api.world.BlockData.of("minecraft:dirt")));

            // 앉은 자세(Paper EntityToggleSitEvent)
            fire.put(io.papermc.paper.event.entity.EntityToggleSitEvent.class, () -> new org.domi.furnace.api.event.entity.EntityToggleSitEvent(pig, true));
            // 몹 공격 대상(Paper Mob#setTarget 의 EntityTargetLivingEntityEvent)
            fire.put(org.bukkit.event.entity.EntityTargetEvent.class, () -> new org.domi.furnace.api.event.entity.EntityTargetEvent(pig, p,
                    org.domi.furnace.api.event.entity.EntityTargetEvent.TargetReason.CLOSEST_PLAYER));
            // 체력 회복(Paper LivingEntity.heal 의 EntityRegainHealthEvent)
            fire.put(org.bukkit.event.entity.EntityRegainHealthEvent.class, () -> new org.domi.furnace.api.event.entity.EntityRegainHealthEvent(pig, 1.0,
                    org.domi.furnace.api.event.entity.EntityRegainHealthEvent.RegainReason.MAGIC, false));
            // 터지기 직전(Paper ExplosionPrimeEvent)·크리퍼 충전(CreeperPowerEvent)·점화(Paper CreeperIgniteEvent)
            fire.put(org.bukkit.event.entity.ExplosionPrimeEvent.class, () -> new org.domi.furnace.api.event.entity.ExplosionPrimeEvent(creeper, 3.0F, false));
            fire.put(org.bukkit.event.entity.CreeperPowerEvent.class, () -> new org.domi.furnace.api.event.entity.CreeperPowerEvent(creeper, null,
                    org.domi.furnace.api.event.entity.CreeperPowerEvent.PowerCause.SET_ON));
            fire.put(com.destroystokyo.paper.event.entity.CreeperIgniteEvent.class, () -> new org.domi.furnace.api.event.entity.CreeperIgniteEvent(creeper, true));
            // 좀비 피글린 화남(Paper PigZombieAngerEvent)
            fire.put(org.bukkit.event.entity.PigZombieAngerEvent.class, () -> new org.domi.furnace.api.event.entity.PigZombieAngerEvent(piglin, p, 500));
            // 드래곤 단계 바뀜(Paper EnderDragonChangePhaseEvent)
            fire.put(org.bukkit.event.entity.EnderDragonChangePhaseEvent.class, () -> new org.domi.furnace.api.event.entity.EnderDragonChangePhaseEvent(enderDragon, 10, 2));
            // 자세 바뀜(Paper Entity#setPose 의 EntityPoseChangeEvent)
            fire.put(org.bukkit.event.entity.EntityPoseChangeEvent.class, () -> new org.domi.furnace.api.event.entity.EntityPoseChangeEvent(pig, org.domi.furnace.api.entity.Pose.SITTING));
            // 리소스 팩 응답(Paper PlayerResourcePackStatusEvent)
            fire.put(org.bukkit.event.player.PlayerResourcePackStatusEvent.class, () -> new org.domi.furnace.api.event.player.PlayerResourcePackStatusEvent(p,
                    java.util.UUID.randomUUID(), org.domi.furnace.api.net.ResourcePackStatus.DOWNLOADED));
            fire.put(org.bukkit.event.player.PlayerLocaleChangeEvent.class, () -> new org.domi.furnace.api.event.player.PlayerLocaleChangeEvent(p, "ko_kr"));
            // 지우기 알림(Paper EntityRemoveEvent)
            fire.put(org.bukkit.event.entity.EntityRemoveEvent.class, () -> new org.domi.furnace.api.event.entity.EntityRemoveEvent(pig,
                    org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.DESPAWN));
            // 효과 변경(Paper EntityPotionEffectEvent)
            fire.put(org.bukkit.event.entity.EntityPotionEffectEvent.class, () -> new org.domi.furnace.api.event.entity.EntityPotionEffectEvent(pig, null,
                    org.domi.furnace.api.entity.MobEffect.of("minecraft:speed", 100, 0), org.domi.furnace.api.event.entity.EntityPotionEffectEvent.Cause.BEACON,
                    org.domi.furnace.api.event.entity.EntityPotionEffectEvent.Action.ADDED, false));

            // 낚시찌는 API 로 만들 수 없다(낚싯대로만 생긴다) — 종류와 UUID 만 아는 가짜 핸들로 다리가 FishHook 을 만드는지만 본다
            var bobberId = java.util.UUID.randomUUID();
            var bobber = (org.domi.furnace.api.entity.Entity) java.lang.reflect.Proxy.newProxyInstance(getClass().getClassLoader(),
                    new Class<?>[] {org.domi.furnace.api.entity.Entity.class}, (proxy, m, a) -> switch (m.getName()) {
                        case "uniqueId" -> bobberId;
                        case "type" -> "minecraft:fishing_bobber";
                        case "hashCode" -> bobberId.hashCode();
                        case "equals" -> proxy == a[0];
                        case "toString" -> "bobber";
                        default -> m.getReturnType() == boolean.class ? (Object) false : m.getReturnType() == int.class ? (Object) 0
                                : m.getReturnType() == double.class ? (Object) 0.0 : m.getReturnType() == float.class ? (Object) 0f
                                : m.getReturnType() == long.class ? (Object) 0L : null;
                    });
            fire.put(org.bukkit.event.player.PlayerBedEnterEvent.class, () -> new org.domi.furnace.api.event.player.PlayerBedEnterEvent(p,
                    new org.domi.furnace.api.world.BlockSnapshot(w, new BlockPos(1, 64, 2), org.domi.furnace.api.world.BlockData.of("minecraft:red_bed"))));
            fire.put(org.bukkit.event.player.PlayerAdvancementDoneEvent.class, () -> new org.domi.furnace.api.event.player.PlayerAdvancementDoneEvent(p,
                    "minecraft:story/mine_stone", Text.text("done")));
            fire.put(org.bukkit.event.player.PlayerFishEvent.class, () -> new org.domi.furnace.api.event.player.PlayerFishEvent(p, null, bobber,
                    org.domi.furnace.api.entity.Hand.OFF_HAND, org.domi.furnace.api.event.player.PlayerFishEvent.State.REEL_IN, 0));
            fire.put(org.bukkit.event.world.PortalCreateEvent.class, () -> new org.domi.furnace.api.event.world.PortalCreateEvent(w,
                    List.of(new org.domi.furnace.api.world.BlockSnapshot(w, new BlockPos(1, 64, 2), org.domi.furnace.api.world.BlockData.of("minecraft:nether_portal").with("axis", "z")),
                            new org.domi.furnace.api.world.BlockSnapshot(w, new BlockPos(1, 65, 2), org.domi.furnace.api.world.BlockData.of("minecraft:nether_portal").with("axis", "z"))),
                    org.domi.furnace.api.event.world.PortalCreateEvent.Reason.NETHER_PAIR, pig));
            fire.put(org.bukkit.event.weather.WeatherChangeEvent.class, () -> new org.domi.furnace.api.event.world.WeatherChangeEvent(w, true,
                    org.domi.furnace.api.event.world.WeatherChangeEvent.Cause.COMMAND));
            fire.put(org.bukkit.event.weather.ThunderChangeEvent.class, () -> new org.domi.furnace.api.event.world.ThunderChangeEvent(w, false,
                    org.domi.furnace.api.event.world.ThunderChangeEvent.Cause.SLEEP));
            fire.put(org.bukkit.event.world.TimeSkipEvent.class, () -> new org.domi.furnace.api.event.world.TimeSkipEvent(w,
                    org.domi.furnace.api.event.world.TimeSkipEvent.Reason.NIGHT_SKIP, 11000));
            var bolt = server.await(server.overworld().spawnEntity("minecraft:lightning_bolt", p.location()));
            fire.put(org.bukkit.event.weather.LightningStrikeEvent.class, () -> new org.domi.furnace.api.event.entity.LightningStrikeEvent(bolt,
                    org.domi.furnace.api.event.entity.LightningStrikeEvent.Cause.TRIDENT));
            var stand = server.await(server.overworld().spawnEntity("minecraft:armor_stand", to));
            var egg = server.await(server.overworld().spawnEntity("minecraft:egg", to));
            var arrow = server.await(server.overworld().spawnEntity("minecraft:arrow", to));
            var villager = server.await(server.overworld().spawnEntity("minecraft:villager", to));
            fire.put(org.bukkit.event.player.PlayerPortalEvent.class, () -> new org.domi.furnace.api.event.player.PlayerPortalEvent(p, at, "minecraft:the_nether", org.domi.furnace.api.event.player.PlayerPortalEvent.Cause.NETHER_PORTAL, to, 16, true, 16));
            fire.put(org.bukkit.event.entity.EntityPortalEvent.class, () -> new org.domi.furnace.api.event.entity.EntityPortalEvent(pig, at, "minecraft:the_nether", org.domi.furnace.api.event.player.PlayerPortalEvent.Cause.NETHER_PORTAL, to, 16, true, 0));
            fire.put(org.bukkit.event.entity.EntityPortalEnterEvent.class, () -> new org.domi.furnace.api.event.entity.EntityPortalEnterEvent(pig, at, org.domi.furnace.api.event.player.PlayerPortalEvent.Cause.NETHER_PORTAL));
            fire.put(io.papermc.paper.event.entity.EntityPortalReadyEvent.class, () -> new org.domi.furnace.api.event.entity.EntityPortalReadyEvent(pig, "minecraft:overworld"));
            fire.put(org.bukkit.event.player.PlayerInteractAtEntityEvent.class, () -> new org.domi.furnace.api.event.player.PlayerInteractAtEntityEvent(p, pig, org.domi.furnace.api.item.ItemStack.of("minecraft:stick"), true, new org.domi.furnace.api.math.Vector3d(0, 0.5, 0)));
            fire.put(org.bukkit.event.player.PlayerArmorStandManipulateEvent.class, () -> new org.domi.furnace.api.event.player.PlayerArmorStandManipulateEvent(p, stand, org.domi.furnace.api.item.ItemStack.of("minecraft:stick"), org.domi.furnace.api.item.ItemStack.EMPTY, org.domi.furnace.api.entity.EquipmentSlot.HEAD, true));
            fire.put(io.papermc.paper.event.player.PlayerTrackEntityEvent.class, () -> new org.domi.furnace.api.event.player.PlayerTrackEntityEvent(p, pig));
            fire.put(io.papermc.paper.event.player.PlayerUntrackEntityEvent.class, () -> new org.domi.furnace.api.event.player.PlayerUntrackEntityEvent(p, pig));
            var shearStack = org.domi.furnace.api.item.ItemStack.of("minecraft:shears");
            var wool = org.domi.furnace.api.item.ItemStack.of("minecraft:white_wool");
            fire.put(io.papermc.paper.event.block.BlockBreakProgressUpdateEvent.class,
                    () -> new org.domi.furnace.api.event.block.BlockBreakProgressUpdateEvent(w, bp, 0.5F, pig));
            fire.put(org.bukkit.event.block.BlockDispenseLootEvent.class,
                    () -> new org.domi.furnace.api.event.block.BlockDispenseLootEvent(w, bp, p, List.of(wool)));
            fire.put(org.bukkit.event.block.VaultDisplayItemEvent.class,
                    () -> new org.domi.furnace.api.event.block.VaultDisplayItemEvent(w, bp, wool));
            fire.put(org.bukkit.event.block.BlockShearEntityEvent.class,
                    () -> new org.domi.furnace.api.event.block.BlockShearEntityEvent(w, bp, pig, shearStack, List.of(wool)));
            fire.put(org.bukkit.event.inventory.HopperInventorySearchEvent.class, () -> new org.domi.furnace.api.event.inventory.HopperInventorySearchEvent(w, bp,
                    new BlockPos(1, 65, 2), org.domi.furnace.api.event.inventory.HopperInventorySearchEvent.ContainerType.SOURCE, null));
            fire.put(org.bukkit.event.block.FluidLevelChangeEvent.class,
                    () -> new org.domi.furnace.api.event.block.FluidLevelChangeEvent(w, bp, org.domi.furnace.api.world.BlockData.of("minecraft:water")));
            fire.put(org.bukkit.event.entity.EntityAirChangeEvent.class, () -> new org.domi.furnace.api.event.entity.EntityAirChangeEvent(pig, 100));
            fire.put(org.bukkit.event.player.PlayerEggThrowEvent.class, () -> new org.domi.furnace.api.event.player.PlayerEggThrowEvent(p, egg, true, 2, "minecraft:chicken"));
            fire.put(com.destroystokyo.paper.event.entity.ThrownEggHatchEvent.class, () -> new org.domi.furnace.api.event.entity.ThrownEggHatchEvent(egg, true, 2, "minecraft:chicken"));
            fire.put(org.bukkit.event.player.PlayerPickupArrowEvent.class, () -> new org.domi.furnace.api.event.player.PlayerPickupArrowEvent(p, itemEntity, arrow));
            fire.put(io.papermc.paper.event.player.PlayerInventorySlotChangeEvent.class, () -> new org.domi.furnace.api.event.player.PlayerInventorySlotChangeEvent(p, 36, 0, org.domi.furnace.api.item.ItemStack.of("minecraft:stick"), org.domi.furnace.api.item.ItemStack.of("minecraft:stick"), true));
            fire.put(org.bukkit.event.entity.VillagerAcquireTradeEvent.class, () -> new org.domi.furnace.api.event.entity.VillagerAcquireTradeEvent(villager, org.domi.furnace.api.entity.MerchantRecipe.of(org.domi.furnace.api.item.ItemStack.of("minecraft:wheat"), null, org.domi.furnace.api.item.ItemStack.of("minecraft:emerald"), 12)));
            fire.put(org.bukkit.event.entity.VillagerReplenishTradeEvent.class, () -> new org.domi.furnace.api.event.entity.VillagerReplenishTradeEvent(villager, org.domi.furnace.api.entity.MerchantRecipe.of(org.domi.furnace.api.item.ItemStack.of("minecraft:wheat"), null, org.domi.furnace.api.item.ItemStack.of("minecraft:emerald"), 12)));
            fire.put(com.destroystokyo.paper.event.entity.PreCreatureSpawnEvent.class, () -> new org.domi.furnace.api.event.entity.PreCreatureSpawnEvent(at, "minecraft:zombie", org.domi.furnace.api.event.entity.CreatureSpawnEvent.SpawnReason.NATURAL, false));
            fire.put(com.destroystokyo.paper.event.entity.PreSpawnerSpawnEvent.class, () -> new org.domi.furnace.api.event.entity.PreSpawnerSpawnEvent(at, "minecraft:zombie", org.domi.furnace.api.event.entity.CreatureSpawnEvent.SpawnReason.SPAWNER, to, false));
            fire.put(com.destroystokyo.paper.event.entity.PhantomPreSpawnEvent.class, () -> new org.domi.furnace.api.event.entity.PhantomPreSpawnEvent(at, "minecraft:phantom", org.domi.furnace.api.event.entity.CreatureSpawnEvent.SpawnReason.NATURAL, p, false));
            fire.put(io.papermc.paper.event.entity.EntityMoveEvent.class, () -> new org.domi.furnace.api.event.entity.EntityMoveEvent(pig, at, to));

            var enderman = server.await(server.overworld().spawnEntity("minecraft:enderman", to));
            var slime = server.await(server.overworld().spawnEntity("minecraft:slime", to));
            var trapHorse = server.await(server.overworld().spawnEntity("minecraft:skeleton_horse", to));
            var boat = server.await(server.overworld().spawnEntity("minecraft:oak_boat", to));
            var otherOrb = server.await(server.overworld().spawnEntity("minecraft:experience_orb", p.location()));
            var signPos = new BlockPos(5, 65, 6);
            server.await(server.overworld().editBlocks(ed -> ed.set(signPos, org.domi.furnace.api.world.BlockData.of("minecraft:oak_sign"))));
            fire.put(com.destroystokyo.paper.event.entity.EndermanAttackPlayerEvent.class, () -> new org.domi.furnace.api.event.entity.EndermanAttackPlayerEvent(enderman, p));
            fire.put(com.destroystokyo.paper.event.entity.EndermanEscapeEvent.class, () -> new org.domi.furnace.api.event.entity.EndermanEscapeEvent(enderman, org.domi.furnace.api.event.entity.EndermanEscapeEvent.Reason.STARE));
            fire.put(com.destroystokyo.paper.event.entity.EntityJumpEvent.class, () -> new org.domi.furnace.api.event.entity.EntityJumpEvent(pig));
            fire.put(com.destroystokyo.paper.event.entity.EntityPathfindEvent.class, () -> new org.domi.furnace.api.event.entity.EntityPathfindEvent(pig, to, sheep));
            fire.put(com.destroystokyo.paper.event.entity.EntityAddToWorldEvent.class, () -> new org.domi.furnace.api.event.entity.EntityAddToWorldEvent(pig, "minecraft:overworld"));
            fire.put(com.destroystokyo.paper.event.entity.EntityRemoveFromWorldEvent.class, () -> new org.domi.furnace.api.event.entity.EntityRemoveFromWorldEvent(pig, "minecraft:overworld"));
            fire.put(com.destroystokyo.paper.event.entity.ExperienceOrbMergeEvent.class, () -> new org.domi.furnace.api.event.entity.ExperienceOrbMergeEvent(xpOrb, otherOrb));
            fire.put(com.destroystokyo.paper.event.entity.SkeletonHorseTrapEvent.class, () -> new org.domi.furnace.api.event.entity.SkeletonHorseTrapEvent(trapHorse, List.of(p)));
            fire.put(com.destroystokyo.paper.event.entity.SlimeWanderEvent.class, () -> new org.domi.furnace.api.event.entity.SlimeWanderEvent(slime));
            fire.put(com.destroystokyo.paper.event.entity.SlimeSwimEvent.class, () -> new org.domi.furnace.api.event.entity.SlimeSwimEvent(slime));
            fire.put(com.destroystokyo.paper.event.entity.SlimeTargetLivingEntityEvent.class, () -> new org.domi.furnace.api.event.entity.SlimeTargetLivingEntityEvent(slime, pig));
            fire.put(com.destroystokyo.paper.event.entity.SlimeChangeDirectionEvent.class, () -> new org.domi.furnace.api.event.entity.SlimeChangeDirectionEvent(slime, 90f));
            fire.put(org.bukkit.event.entity.SlimeSplitEvent.class, () -> new org.domi.furnace.api.event.entity.SlimeSplitEvent(slime, 3));
            fire.put(io.papermc.paper.event.entity.EntityInsideBlockEvent.class, () -> new org.domi.furnace.api.event.entity.EntityInsideBlockEvent(pig, lecternPos));
            fire.put(org.bukkit.event.entity.EntityDropItemEvent.class, () -> new org.domi.furnace.api.event.entity.EntityDropItemEvent(pig, itemEntity));
            fire.put(org.bukkit.event.entity.SheepRegrowWoolEvent.class, () -> new org.domi.furnace.api.event.entity.SheepRegrowWoolEvent(sheep));
            fire.put(org.bukkit.event.vehicle.VehicleBlockCollisionEvent.class, () -> new org.domi.furnace.api.event.vehicle.VehicleBlockCollisionEvent(boat, lecternPos, new org.domi.furnace.api.math.Vector3d(1, 0, 0)));
            fire.put(org.bukkit.event.vehicle.VehicleEntityCollisionEvent.class, () -> new org.domi.furnace.api.event.vehicle.VehicleEntityCollisionEvent(boat, pig));
            fire.put(com.destroystokyo.paper.event.player.PlayerAdvancementCriterionGrantEvent.class, () -> new org.domi.furnace.api.event.player.PlayerAdvancementCriterionGrantEvent(p, "minecraft:story/mine_stone", "get_stone"));
            fire.put(com.destroystokyo.paper.event.player.PlayerReadyArrowEvent.class, () -> new org.domi.furnace.api.event.player.PlayerReadyArrowEvent(p, stone, stone));
            fire.put(io.papermc.paper.event.player.PlayerFlowerPotManipulateEvent.class, () -> new org.domi.furnace.api.event.player.PlayerFlowerPotManipulateEvent(p, lecternPos, stone, true));
            fire.put(io.papermc.paper.event.player.PlayerOpenSignEvent.class, () -> new org.domi.furnace.api.event.player.PlayerOpenSignEvent(p, signPos, false, org.domi.furnace.api.event.player.PlayerOpenSignEvent.Cause.INTERACT));
            fire.put(org.bukkit.event.player.PlayerSignOpenEvent.class, () -> new org.domi.furnace.api.event.player.PlayerOpenSignEvent(p, signPos, false, org.domi.furnace.api.event.player.PlayerOpenSignEvent.Cause.INTERACT));
            fire.put(io.papermc.paper.event.player.PlayerPickItemEvent.class, () -> new org.domi.furnace.api.event.player.PlayerPickItemEvent(p, 4, 9, new org.domi.furnace.api.world.BlockPos(0, 64, 0), null, false));
            fire.put(io.papermc.paper.event.player.PlayerCustomClickEvent.class, () -> new org.domi.furnace.api.event.player.PlayerCustomClickEvent(p, "test:click", "{a:1}"));
            fire.put(io.papermc.paper.event.player.PrePlayerAttackEntityEvent.class, () -> new org.domi.furnace.api.event.player.PrePlayerAttackEntityEvent(p, pig, true));
            var witch2 = server.await(server.overworld().spawnEntity("minecraft:witch", to));
            var wolf2 = server.await(server.overworld().spawnEntity("minecraft:wolf", to));
            var warden2 = server.await(server.overworld().spawnEntity("minecraft:warden", to));
            var pufferfish2 = server.await(server.overworld().spawnEntity("minecraft:pufferfish", to));
            var shulker2 = server.await(server.overworld().spawnEntity("minecraft:shulker", to));
            var elderguardian2 = server.await(server.overworld().spawnEntity("minecraft:elder_guardian", to));
            var turtle2 = server.await(server.overworld().spawnEntity("minecraft:turtle", to));
            var bee2 = server.await(server.overworld().spawnEntity("minecraft:bee", to));
            var enderdragon2 = server.await(server.overworld().spawnEntity("minecraft:ender_dragon", to));
            var dragonfireball2 = server.await(server.overworld().spawnEntity("minecraft:dragon_fireball", to));
            var areaeffectcloud2 = server.await(server.overworld().spawnEntity("minecraft:area_effect_cloud", to));
            fire.put(io.papermc.paper.event.entity.EntityPushedByEntityAttackEvent.class, () -> new org.domi.furnace.api.event.entity.EntityPushedByAttackEvent(pig, sheep, new double[] {0, 0.1, 0}));
            fire.put(com.destroystokyo.paper.event.entity.WitchThrowPotionEvent.class, () -> new org.domi.furnace.api.event.entity.WitchThrowPotionEvent(witch2, pig, stone));
            fire.put(io.papermc.paper.event.entity.EntityDyeEvent.class, () -> new org.domi.furnace.api.event.entity.EntityDyeEvent(wolf2, p, 3));
            fire.put(io.papermc.paper.event.entity.WardenAngerChangeEvent.class, () -> new org.domi.furnace.api.event.entity.WardenAngerChangeEvent(warden2, pig, 5, 40));
            fire.put(io.papermc.paper.event.entity.PufferFishStateChangeEvent.class, () -> new org.domi.furnace.api.event.entity.PufferFishStateChangeEvent(pufferfish2, 1));
            fire.put(io.papermc.paper.event.entity.ShulkerDuplicateEvent.class, () -> new org.domi.furnace.api.event.entity.ShulkerDuplicateEvent(shulker2, shulker2));
            fire.put(io.papermc.paper.event.entity.TameableDeathMessageEvent.class, () -> new org.domi.furnace.api.event.entity.TameableDeathMessageEvent(wolf2, org.domi.furnace.api.text.Text.text("bye")));
            fire.put(io.papermc.paper.event.entity.ElderGuardianAppearanceEvent.class, () -> new org.domi.furnace.api.event.entity.ElderGuardianAppearanceEvent(elderguardian2, p));
            fire.put(io.papermc.paper.event.entity.EntityLoadCrossbowEvent.class, () -> new org.domi.furnace.api.event.entity.EntityLoadCrossbowEvent(pig, stone, org.domi.furnace.api.entity.Hand.MAIN_HAND, true));
            fire.put(org.bukkit.event.entity.EntityEnterBlockEvent.class, () -> new org.domi.furnace.api.event.entity.EntityEnterBlockEvent(bee2, lecternPos));
            fire.put(com.destroystokyo.paper.event.entity.TurtleGoHomeEvent.class, () -> new org.domi.furnace.api.event.entity.TurtleGoHomeEvent(turtle2));
            fire.put(com.destroystokyo.paper.event.entity.EnderDragonFireballHitEvent.class, () -> new org.domi.furnace.api.event.entity.EnderDragonFireballHitEvent(dragonfireball2, List.of(pig), areaeffectcloud2));
            fire.put(com.destroystokyo.paper.event.entity.EnderDragonFlameEvent.class, () -> new org.domi.furnace.api.event.entity.EnderDragonFlameEvent(enderdragon2, areaeffectcloud2));
            fire.put(com.destroystokyo.paper.event.entity.EnderDragonShootFireballEvent.class, () -> new org.domi.furnace.api.event.entity.EnderDragonShootFireballEvent(enderdragon2, dragonfireball2));
            var potion3 = server.await(server.overworld().spawnEntity("minecraft:splash_potion", to));
            var bottle3 = server.await(server.overworld().spawnEntity("minecraft:experience_bottle", to));
            var bolt3 = server.await(server.overworld().spawnEntity("minecraft:lightning_bolt", to));
            var villager3 = server.await(server.overworld().spawnEntity("minecraft:villager", to));
            var evoker3 = server.await(server.overworld().spawnEntity("minecraft:evoker", to));
            var bat3 = server.await(server.overworld().spawnEntity("minecraft:bat", to));
            var piglin3 = server.await(server.overworld().spawnEntity("minecraft:piglin", to));
            var horse3 = server.await(server.overworld().spawnEntity("minecraft:horse", to));
            var strider3 = server.await(server.overworld().spawnEntity("minecraft:strider", to));
            fire.put(org.bukkit.event.entity.PotionSplashEvent.class, () -> new org.domi.furnace.api.event.entity.PotionSplashEvent(potion3, pig, null, null, java.util.Map.of(pig, 0.5)));
            fire.put(io.papermc.paper.event.entity.WaterBottleSplashEvent.class, () -> new org.domi.furnace.api.event.entity.WaterBottleSplashEvent(potion3, pig, null, null, new java.util.ArrayList<>(List.of(pig)), new java.util.ArrayList<>(List.of()), new java.util.ArrayList<>(List.of(sheep))));
            fire.put(org.bukkit.event.entity.LingeringPotionSplashEvent.class, () -> new org.domi.furnace.api.event.entity.LingeringPotionSplashEvent(potion3, pig, null, null, areaeffectcloud2, false));
            fire.put(org.bukkit.event.entity.ExpBottleEvent.class, () -> new org.domi.furnace.api.event.entity.ExpBottleEvent(bottle3, pig, null, null, 5, true));
            fire.put(org.bukkit.event.entity.AreaEffectCloudApplyEvent.class, () -> new org.domi.furnace.api.event.entity.AreaEffectCloudApplyEvent(areaeffectcloud2, new java.util.ArrayList<>(List.of(pig))));
            fire.put(com.destroystokyo.paper.event.entity.ProjectileCollideEvent.class, () -> new org.domi.furnace.api.event.entity.ProjectileCollideEvent(bottle3, pig));
            fire.put(org.bukkit.event.entity.SpawnerSpawnEvent.class, () -> new org.domi.furnace.api.event.entity.SpawnerSpawnEvent(pig, w, null));
            fire.put(org.bukkit.event.entity.TrialSpawnerSpawnEvent.class, () -> new org.domi.furnace.api.event.entity.TrialSpawnerSpawnEvent(pig, w, lecternPos));
            fire.put(com.destroystokyo.paper.event.entity.EntityZapEvent.class, () -> new org.domi.furnace.api.event.entity.EntityZapEvent(villager3, bolt3, witch2));
            fire.put(org.bukkit.event.entity.VillagerCareerChangeEvent.class, () -> new org.domi.furnace.api.event.entity.VillagerCareerChangeEvent(villager3, "minecraft:mason", org.domi.furnace.api.event.entity.VillagerCareerChangeEvent.Reason.EMPLOYED));
            fire.put(org.bukkit.event.entity.EntityEnterLoveModeEvent.class, () -> new org.domi.furnace.api.event.entity.EntityEnterLoveModeEvent(pig, p, 600));
            fire.put(org.bukkit.event.entity.EntitySpellCastEvent.class, () -> new org.domi.furnace.api.event.entity.EntitySpellCastEvent(evoker3, org.domi.furnace.api.event.entity.EntitySpellCastEvent.Spell.FANGS));
            fire.put(org.bukkit.event.entity.BatToggleSleepEvent.class, () -> new org.domi.furnace.api.event.entity.BatToggleSleepEvent(bat3, true));
            fire.put(org.bukkit.event.entity.PiglinBarterEvent.class, () -> new org.domi.furnace.api.event.entity.PiglinBarterEvent(piglin3, stone, new java.util.ArrayList<>(List.of(stone))));
            fire.put(org.bukkit.event.entity.HorseJumpEvent.class, () -> new org.domi.furnace.api.event.entity.HorseJumpEvent(horse3, 0.6F));
            fire.put(org.bukkit.event.entity.StriderTemperatureChangeEvent.class, () -> new org.domi.furnace.api.event.entity.StriderTemperatureChangeEvent(strider3, true));
            fire.put(com.destroystokyo.paper.event.entity.WitchReadyPotionEvent.class, () -> new org.domi.furnace.api.event.entity.WitchReadyPotionEvent(witch2, stone));
            fire.put(io.papermc.paper.event.entity.EntityFertilizeEggEvent.class, () -> new org.domi.furnace.api.event.entity.EntityFertilizeEggEvent(turtle2, turtle2, p, stone, 4));
            fire.put(org.bukkit.event.entity.ArrowBodyCountChangeEvent.class, () -> new org.domi.furnace.api.event.entity.ArrowBodyCountChangeEvent(pig, false, 1, 2));
            var cod3 = server.await(server.overworld().spawnEntity("minecraft:cod", to));
            var raid3 = new org.domi.furnace.api.world.RaidInfo(7, w, lecternPos, org.domi.furnace.api.world.RaidStatus.ONGOING, true, true, 1, 1, 5, 1, 24.0F, 0, false, java.util.Set.of(), 1L, List.of());
            fire.put(org.bukkit.event.entity.EntityExhaustionEvent.class, () -> new org.domi.furnace.api.event.player.PlayerExhaustionEvent(p, org.domi.furnace.api.event.player.PlayerExhaustionEvent.Reason.JUMP, 0.05F));
            fire.put(org.bukkit.event.player.PlayerRecipeDiscoverEvent.class, () -> new org.domi.furnace.api.event.player.PlayerRecipeDiscoverEvent(p, "minecraft:stick"));
            fire.put(com.destroystokyo.paper.event.player.PlayerRecipeBookClickEvent.class, () -> new org.domi.furnace.api.event.player.PlayerRecipeBookClickEvent(p, "minecraft:stick", true));
            fire.put(org.bukkit.event.player.PlayerRecipeBookClickEvent.class, () -> new org.domi.furnace.api.event.player.PlayerRecipeBookClickEvent(p, "minecraft:oak_planks", false));
            fire.put(org.bukkit.event.player.PlayerRecipeBookSettingsChangeEvent.class, () -> new org.domi.furnace.api.event.player.PlayerRecipeBookSettingsChangeEvent(p, org.domi.furnace.api.event.player.PlayerRecipeBookSettingsChangeEvent.Book.SMOKER, true, false));
            fire.put(org.bukkit.event.player.PlayerHarvestBlockEvent.class, () -> new org.domi.furnace.api.event.player.PlayerHarvestBlockEvent(p, new org.domi.furnace.api.world.BlockSnapshot(w, lecternPos, stoneData), org.domi.furnace.api.entity.Hand.MAIN_HAND, new java.util.ArrayList<>(List.of(stone))));
            fire.put(org.bukkit.event.player.PlayerBucketEntityEvent.class, () -> new org.domi.furnace.api.event.player.PlayerBucketEntityEvent(p, cod3, stone, stone, org.domi.furnace.api.entity.Hand.MAIN_HAND));
            fire.put(com.destroystokyo.paper.event.player.PlayerUseUnknownEntityEvent.class, () -> new org.domi.furnace.api.event.player.PlayerUseUnknownEntityEvent(p, 5, false, org.domi.furnace.api.entity.Hand.MAIN_HAND, null));
            fire.put(org.bukkit.event.raid.RaidTriggerEvent.class, () -> new org.domi.furnace.api.event.world.RaidTriggerEvent(raid3, p));
            fire.put(org.bukkit.event.raid.RaidSpawnWaveEvent.class, () -> new org.domi.furnace.api.event.world.RaidSpawnWaveEvent(raid3, evoker3, List.of(evoker3)));
            fire.put(org.bukkit.event.raid.RaidFinishEvent.class, () -> new org.domi.furnace.api.event.world.RaidFinishEvent(raid3, List.of(p)));
            fire.put(com.destroystokyo.paper.event.server.ServerExceptionEvent.class,
                    () -> new org.domi.furnace.api.event.server.ServerInternalErrorEvent("Entity threw exception", new IllegalStateException("x"), false));
            fire.put(org.bukkit.event.raid.RaidStopEvent.class, () -> new org.domi.furnace.api.event.world.RaidStopEvent(raid3, org.domi.furnace.api.event.world.RaidStopEvent.Reason.TIMEOUT));
            fire.put(io.papermc.paper.event.player.PlayerNameEntityEvent.class, () -> new org.domi.furnace.api.event.player.PlayerNameEntityEvent(p, pig, org.domi.furnace.api.text.Text.text("Ham"), true));
            fire.put(io.papermc.paper.event.player.PlayerShieldDisableEvent.class, () -> new org.domi.furnace.api.event.player.PlayerShieldDisableEvent(p, pig, 100));
            fire.put(com.destroystokyo.paper.event.player.PlayerClientOptionsChangeEvent.class, () -> new org.domi.furnace.api.event.player.PlayerClientOptionsChangeEvent(p, "ko_kr", 8, 0, true, 127, true, false, true, 1));
            fire.put(org.bukkit.event.player.PlayerChangedMainHandEvent.class, () -> new org.domi.furnace.api.event.player.PlayerChangedMainHandEvent(p, false));
            fire.put(com.destroystokyo.paper.event.entity.PlayerNaturallySpawnCreaturesEvent.class, () -> new org.domi.furnace.api.event.player.PlayerNaturallySpawnCreaturesEvent(p, 8));
            var profile = new org.domi.furnace.api.entity.ProfileData(java.util.UUID.randomUUID(), "Prof");
            fire.put(com.destroystokyo.paper.event.server.WhitelistToggleEvent.class, () -> new org.domi.furnace.api.event.server.WhitelistToggleEvent(true));
            fire.put(io.papermc.paper.event.server.WhitelistStateUpdateEvent.class, () -> new org.domi.furnace.api.event.server.WhitelistStateUpdateEvent(profile, org.domi.furnace.api.event.server.WhitelistStateUpdateEvent.Status.ADDED));
            fire.put(com.destroystokyo.paper.event.profile.ProfileWhitelistVerifyEvent.class, () -> new org.domi.furnace.api.event.server.ProfileWhitelistVerifyEvent(profile, true, false, false, Text.text("no")));
            fire.put(org.bukkit.event.player.PlayerPreLoginEvent.class, () -> new org.domi.furnace.api.event.player.PlayerPreLoginEvent("Prof", profile.id(),
                    java.net.InetAddress.getLoopbackAddress(), org.domi.furnace.api.event.player.AsyncPlayerPreLoginEvent.Result.ALLOWED, Text.empty()));
            fire.put(com.destroystokyo.paper.event.profile.PreLookupProfileEvent.class, () -> new org.domi.furnace.api.event.server.PreLookupProfileEvent("Prof"));
            fire.put(com.destroystokyo.paper.event.profile.LookupProfileEvent.class, () -> new org.domi.furnace.api.event.server.LookupProfileEvent(profile));
            fire.put(com.destroystokyo.paper.event.profile.PreFillProfileEvent.class, () -> new org.domi.furnace.api.event.server.PreFillProfileEvent(profile));
            fire.put(com.destroystokyo.paper.event.profile.FillProfileEvent.class, () -> new org.domi.furnace.api.event.server.FillProfileEvent(profile));
            fire.put(com.destroystokyo.paper.event.server.GS4QueryEvent.class, () -> new org.domi.furnace.api.event.server.ServerQueryEvent(org.domi.furnace.api.event.server.ServerQueryEvent.Type.FULL,
                    java.net.InetAddress.getLoopbackAddress(), "m", "world", 1, 20, 25565, "h", org.domi.furnace.api.GameVersion.MINECRAFT, "Furnace", java.util.List.of(), java.util.List.of("Alex")));

            // 시험이 빠뜨린 짝이 없는지: 다리가 아는 이벤트 = 이 시험이 발행한 이벤트
            assertEquals(EventBridge.bridgedEvents(), new HashSet<Class<?>>(fire.keySet()));

            for (var en : fire.entrySet()) {
                RecorderPlugin.SEEN.clear();
                if (en.getValue() == null) sequences.get(en.getKey()).forEach(bus::call);
                else if (en.getKey() == com.destroystokyo.paper.event.player.PlayerTeleportEndGatewayEvent.class) {
                    var ev = en.getValue().get();
                    server.await(server.overworld().scheduler(gwPos).submit(() -> bus.call(ev)));
                } else if (en.getKey() == org.bukkit.event.player.PlayerTakeLecternBookEvent.class
                        || en.getKey() == io.papermc.paper.event.player.PlayerLecternPageChangeEvent.class
                        || en.getKey() == org.bukkit.event.entity.TrialSpawnerSpawnEvent.class
                        || en.getKey() == io.papermc.paper.event.player.PlayerInsertLecternBookEvent.class) {   // 독서대 상태는 칸 소유 스레드에서만 읽힌다
                    var ev = en.getValue().get();
                    server.await(server.overworld().scheduler(lecternPos).submit(() -> bus.call(ev)));
                } else if (en.getKey() == com.destroystokyo.paper.event.player.PlayerAdvancementCriterionGrantEvent.class) {
                    var ev = en.getValue().get();
                    withAdvancementProgress(() -> bus.call(ev));
                } else if (en.getKey() == io.papermc.paper.event.player.PlayerOpenSignEvent.class || en.getKey() == org.bukkit.event.player.PlayerSignOpenEvent.class) {   // 표지판 상태도 칸 소유 스레드에서만
                    var ev = en.getValue().get();
                    server.await(server.overworld().scheduler(signPos).submit(() -> bus.call(ev)));
                } else bus.call(en.getValue().get());
                assertEquals(1, seen((Class<? extends Event>) en.getKey()).size(), en.getKey().getSimpleName() + " 이 처리기에 오지 않았다");
                if (en.getKey() == org.bukkit.event.block.BlockFormEvent.class) {   // 엔티티가 만든 블록은 하위 이벤트로 온다
                    assertFalse(seen(org.bukkit.event.block.BlockFormEvent.class).get(0) instanceof org.bukkit.event.block.EntityBlockFormEvent);
                    RecorderPlugin.SEEN.clear();
                    bus.call(new org.domi.furnace.api.event.block.BlockFormEvent(w, bp, org.domi.furnace.api.world.BlockData.of("minecraft:air"),
                            org.domi.furnace.api.world.BlockData.of("minecraft:snow"), pig));
                    var formed = org.junit.jupiter.api.Assertions.assertInstanceOf(org.bukkit.event.block.EntityBlockFormEvent.class, seen(org.bukkit.event.block.BlockFormEvent.class).get(0));
                    assertEquals(pig.uniqueId(), formed.getEntity().getUniqueId());
                    assertEquals(org.bukkit.Material.SNOW, formed.getNewState().getType());
                }
                if (en.getKey() == org.bukkit.event.player.PlayerSignOpenEvent.class) {
                    var so = (org.bukkit.event.player.PlayerSignOpenEvent) seen(org.bukkit.event.player.PlayerSignOpenEvent.class).get(0);
                    assertEquals(org.bukkit.block.sign.Side.BACK, so.getSide());
                    assertEquals(new org.bukkit.Location(so.getPlayer().getWorld(), 5, 65, 6), so.getSign().getLocation());
                    assertEquals(org.bukkit.event.player.PlayerSignOpenEvent.Cause.INTERACT, so.getCause());
                }
                if (en.getKey() == org.bukkit.event.vehicle.VehicleBlockCollisionEvent.class) {
                    var vb = (org.bukkit.event.vehicle.VehicleBlockCollisionEvent) seen(org.bukkit.event.vehicle.VehicleBlockCollisionEvent.class).get(0);
                    assertEquals(boat.uniqueId(), vb.getVehicle().getUniqueId());
                    assertEquals(new org.bukkit.util.Vector(1, 0, 0), vb.getVelocity());
                }
                if (en.getKey() == com.destroystokyo.paper.event.player.PlayerAdvancementCriterionGrantEvent.class) {
                    var cg = (com.destroystokyo.paper.event.player.PlayerAdvancementCriterionGrantEvent) seen(com.destroystokyo.paper.event.player.PlayerAdvancementCriterionGrantEvent.class).get(0);
                    assertEquals("minecraft:story/mine_stone", cg.getAdvancement().getKey().toString());
                    assertEquals("get_stone", cg.getCriterion());
                }
                if (en.getKey() == org.bukkit.event.player.PlayerFishEvent.class) {
                    var fe = (org.bukkit.event.player.PlayerFishEvent) seen(org.bukkit.event.player.PlayerFishEvent.class).get(0);
                    assertEquals(org.bukkit.inventory.EquipmentSlot.OFF_HAND, fe.getHand(), "낚시 손이 Paper 처럼 간다");
                }
                if (en.getKey() == io.papermc.paper.event.server.ServerResourcesReloadedEvent.class) {
                    var re = (io.papermc.paper.event.server.ServerResourcesReloadedEvent) seen(io.papermc.paper.event.server.ServerResourcesReloadedEvent.class).get(0);
                    assertEquals(io.papermc.paper.event.server.ServerResourcesReloadedEvent.Cause.PLUGIN, re.getCause());
                }
                if (en.getKey() == org.bukkit.event.weather.WeatherChangeEvent.class) {
                    var we = (org.bukkit.event.weather.WeatherChangeEvent) seen(org.bukkit.event.weather.WeatherChangeEvent.class).get(0);
                    assertEquals(org.bukkit.event.weather.WeatherChangeEvent.Cause.COMMAND, we.getCause());
                    assertTrue(we.toWeatherState());
                }
                if (en.getKey() == org.bukkit.event.world.TimeSkipEvent.class) {
                    var te = (org.bukkit.event.world.TimeSkipEvent) seen(org.bukkit.event.world.TimeSkipEvent.class).get(0);
                    assertEquals(org.bukkit.event.world.TimeSkipEvent.SkipReason.NIGHT_SKIP, te.getSkipReason());
                    assertEquals(11000, te.getSkipAmount());
                }
                if (en.getKey() == org.bukkit.event.weather.LightningStrikeEvent.class) {
                    var le = (org.bukkit.event.weather.LightningStrikeEvent) seen(org.bukkit.event.weather.LightningStrikeEvent.class).get(0);
                    assertEquals(org.bukkit.event.weather.LightningStrikeEvent.Cause.TRIDENT, le.getCause());
                    org.junit.jupiter.api.Assertions.assertNotNull(le.getLightning());
                }
                if (en.getKey() == org.bukkit.event.world.PortalCreateEvent.class) {
                    var pe = (org.bukkit.event.world.PortalCreateEvent) seen(org.bukkit.event.world.PortalCreateEvent.class).get(0);
                    assertEquals(org.bukkit.event.world.PortalCreateEvent.CreateReason.NETHER_PAIR, pe.getReason());
                    assertEquals(2, pe.getBlocks().size());
                    assertEquals(org.bukkit.Material.NETHER_PORTAL, pe.getBlocks().get(0).getType());
                    org.junit.jupiter.api.Assertions.assertNotNull(pe.getEntity(), "원인 엔티티가 간다");
                }
                if (en.getKey() == org.bukkit.event.world.ChunkLoadEvent.class) {
                    assertTrue(((org.bukkit.event.world.ChunkLoadEvent) seen(org.bukkit.event.world.ChunkLoadEvent.class).get(0)).isNewChunk(),
                            "서버 이벤트의 newChunk 가 Bukkit isNewChunk 로 이어진다(A15-04)");
                }
            }
        }
    }

    /** 허기 양·누른 조합법·딴 열매·받을 양동이를 Bukkit 처리기가 바꾸면 Furnace 이벤트로 돌아가고, 물고기는 PlayerBucketFishEvent 로 온다. */
    @Test
    void playerValuesRoundTrip() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).pluginJar(recorderJar()).start()) {
            Player p = server.join("Dana").player();
            server.tick(2);
            var to = new org.domi.furnace.api.world.Location("minecraft:overworld", 1.5, 65, 1.5, 0, 0);
            var events = server.api().events();
            var main = org.domi.furnace.api.entity.Hand.MAIN_HAND;
            RecorderPlugin.ACTIONS.put("EntityExhaustionEvent", e -> ((org.bukkit.event.entity.EntityExhaustionEvent) e).setExhaustion(1.5F));
            assertEquals(1.5F, events.call(new org.domi.furnace.api.event.player.PlayerExhaustionEvent(p, org.domi.furnace.api.event.player.PlayerExhaustionEvent.Reason.REGEN, 6.0F)).exhaustion());

            var lookup = InventoryResultMappings.recipeLookup;
            InventoryResultMappings.recipeLookup = id -> null;   // 그런 조합법이 없으면 Bukkit 의 낡은 이벤트는 오지 않는다
            try {
                RecorderPlugin.SEEN.clear();
                RecorderPlugin.ACTIONS.put("PlayerRecipeBookClickEvent", e -> {
                    var x = (com.destroystokyo.paper.event.player.PlayerRecipeBookClickEvent) e;
                    x.setRecipe(org.bukkit.NamespacedKey.minecraft("torch"));
                    x.setMakeAll(false);
                });
                var click = events.call(new org.domi.furnace.api.event.player.PlayerRecipeBookClickEvent(p, "minecraft:stick", true));
                assertEquals("minecraft:torch", click.recipe());
                assertFalse(click.makeAll());
                // 그 사이 서버가 틱하면 다른 이벤트도 기록되므로 이 둘만 센다
                assertEquals(1, seen(com.destroystokyo.paper.event.player.PlayerRecipeBookClickEvent.class).size());
                assertEquals(0, seen(org.bukkit.event.player.PlayerRecipeBookClickEvent.class).size());
            } finally {
                InventoryResultMappings.recipeLookup = lookup;
            }

            var berries = org.domi.furnace.api.item.ItemStack.of("minecraft:sweet_berries");
            RecorderPlugin.ACTIONS.put("PlayerHarvestBlockEvent", e -> ((org.bukkit.event.player.PlayerHarvestBlockEvent) e).getItemsHarvested().get(0).setAmount(9));
            var harvest = events.call(new org.domi.furnace.api.event.player.PlayerHarvestBlockEvent(p, new org.domi.furnace.api.world.BlockSnapshot("minecraft:overworld", new org.domi.furnace.api.world.BlockPos(1, 64, 1),
                    org.domi.furnace.api.world.BlockData.of("minecraft:sweet_berry_bush")), main, new java.util.ArrayList<>(List.of(berries))));
            assertEquals(List.of(9), harvest.items().stream().map(x -> x.amount()).toList());

            var water = org.domi.furnace.api.item.ItemStack.of("minecraft:water_bucket");
            var filled = org.domi.furnace.api.item.ItemStack.of("minecraft:cod_bucket");
            for (String kind : List.of("cod", "axolotl")) {
                var mob = server.await(server.overworld().spawnEntity("minecraft:" + kind, to));
                String name = kind.equals("cod") ? "PlayerBucketFishEvent" : "PlayerBucketEntityEvent";
                RecorderPlugin.ACTIONS.put(name, e -> ((org.bukkit.event.player.PlayerBucketEntityEvent) e).getEntityBucket().setType(org.bukkit.Material.LAVA_BUCKET));
                assertEquals("minecraft:lava_bucket", events.call(new org.domi.furnace.api.event.player.PlayerBucketEntityEvent(p, mob, water, filled, main)).entityBucket().type(), kind);
            }
        }
    }

    /** 물약 세기·적실 대상·직업·답례를 Bukkit 처리기가 바꾸면 Furnace 이벤트로 돌아가고, 번개 맞은 돼지는 PigZapEvent 로만 온다. */
    @Test
    void potionAndMobValuesRoundTrip() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).pluginJar(recorderJar()).start()) {
            Player p = server.join("Dana").player();
            server.tick(2);
            var to = new org.domi.furnace.api.world.Location("minecraft:overworld", 1.5, 65, 1.5, 0, 0);
            var world = server.overworld();
            var pig = server.await(world.spawnEntity("minecraft:pig", to));
            var cow = server.await(world.spawnEntity("minecraft:cow", to));
            var potion = server.await(world.spawnEntity("minecraft:splash_potion", to));
            var events = server.api().events();
            RecorderPlugin.ACTIONS.put("PotionSplashEvent", e -> {
                var x = (org.bukkit.event.entity.PotionSplashEvent) e;
                assertEquals(2, x.getAffectedEntities().size());
                for (var le : List.copyOf(x.getAffectedEntities())) x.setIntensity(le, le instanceof org.bukkit.entity.Pig ? 0 : 0.25);
                x.setIntensity(org.bukkit.Bukkit.getPlayer("Dana"), 0.75);
            });
            var splash = events.call(new org.domi.furnace.api.event.entity.PotionSplashEvent(potion, pig, null, null, java.util.Map.of(pig, 1.0, cow, 0.5)));
            assertEquals(java.util.Set.of(cow.uniqueId(), p.uniqueId()), splash.affectedEntities().stream().map(x -> x.uniqueId()).collect(java.util.stream.Collectors.toSet()));
            assertEquals(0.25, splash.intensity(cow));
            assertEquals(0.75, splash.intensity(p));

            RecorderPlugin.ACTIONS.put("WaterBottleSplashEvent", e -> {
                var x = (io.papermc.paper.event.entity.WaterBottleSplashEvent) e;
                x.doNotDamageAsWaterSensitive((org.bukkit.entity.LivingEntity) x.getHitEntity());
                x.getToExtinguish().clear();
            });
            var water = events.call(new org.domi.furnace.api.event.entity.WaterBottleSplashEvent(potion, pig, null, null, new java.util.ArrayList<>(List.of(pig, cow)), new java.util.ArrayList<>(),
                    new java.util.ArrayList<>(List.of(p))));
            assertEquals(List.of(cow.uniqueId()), water.toDamage().stream().map(x -> x.uniqueId()).toList());
            assertTrue(water.toExtinguish().isEmpty());

            var villager = server.await(world.spawnEntity("minecraft:villager", to));
            RecorderPlugin.ACTIONS.put("VillagerCareerChangeEvent", e -> ((org.bukkit.event.entity.VillagerCareerChangeEvent) e).setProfession(org.bukkit.entity.Villager.Profession.CLERIC));
            assertEquals("minecraft:cleric", events.call(new org.domi.furnace.api.event.entity.VillagerCareerChangeEvent(villager, "minecraft:mason",
                    org.domi.furnace.api.event.entity.VillagerCareerChangeEvent.Reason.EMPLOYED)).profession());

            var piglin = server.await(world.spawnEntity("minecraft:piglin", to));
            var gold = org.domi.furnace.api.item.ItemStack.of("minecraft:gold_ingot");
            RecorderPlugin.ACTIONS.put("PiglinBarterEvent", e -> ((org.bukkit.event.entity.PiglinBarterEvent) e).getOutcome().add(new org.bukkit.inventory.ItemStack(org.bukkit.Material.STONE, 3)));
            var barter = events.call(new org.domi.furnace.api.event.entity.PiglinBarterEvent(piglin, gold, new java.util.ArrayList<>(List.of(gold))));
            assertEquals(List.of("minecraft:gold_ingot", "minecraft:stone"), barter.outcome().stream().map(s -> s.type()).toList());

            var bolt = server.await(world.spawnEntity("minecraft:lightning_bolt", to));
            var zombified = server.await(world.spawnEntity("minecraft:zombified_piglin", to));
            RecorderPlugin.SEEN.clear();
            events.call(new org.domi.furnace.api.event.entity.EntityZapEvent(pig, bolt, zombified));
            events.call(new org.domi.furnace.api.event.entity.EntityTransformEvent(pig, zombified, org.domi.furnace.api.event.entity.EntityTransformEvent.Reason.LIGHTNING));
            assertEquals(1, seen(org.bukkit.event.entity.EntityTransformEvent.class).size(), "Paper 는 돼지에서 EntityTransformEvent 를 따로 부르지 않는다");
            assertEquals(1, seen(org.bukkit.event.entity.PigZapEvent.class).size());
        }
    }

    /** Paper 처럼 못 자는 이유가 있어도 PlayerBedEnterEvent 가 오고(취소 상태 = DEFAULT 인데 OK 아님), ALLOW 로 뒤집으면 Furnace 쪽에 돌아간다. */
    @Test
    void bedEnterCarriesTheVanillaResultAndUseBed() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).pluginJar(recorderJar()).start()) {
            Player p = server.join("Dana").player();
            server.tick(2);
            RecorderPlugin.ACTIONS.put("PlayerBedEnterEvent", e -> {
                var x = (org.bukkit.event.player.PlayerBedEnterEvent) e;
                org.junit.jupiter.api.Assertions.assertTrue(x.isCancelled(), "결과가 OK 가 아니면 DEFAULT 여도 취소 상태다");
                x.setUseBed(org.bukkit.event.Event.Result.ALLOW);
            });
            var snap = new org.domi.furnace.api.world.BlockSnapshot("minecraft:overworld", new BlockPos(1, 64, 2), org.domi.furnace.api.world.BlockData.of("minecraft:red_bed"));
            var ev = server.api().events().call(new org.domi.furnace.api.event.player.PlayerBedEnterEvent(p, snap, org.domi.furnace.api.event.player.PlayerBedEnterEvent.Result.NOT_SAFE));
            assertEquals(org.bukkit.event.player.PlayerBedEnterEvent.BedEnterResult.NOT_SAFE,
                    ((org.bukkit.event.player.PlayerBedEnterEvent) only(org.bukkit.event.player.PlayerBedEnterEvent.class)).getBedEnterResult());
            assertEquals(org.domi.furnace.api.event.player.PlayerBedEnterEvent.UseBed.ALLOW, ev.useBed());
            assertFalse(ev.isCancelled());
        }
    }

    @Test
    void joinAndQuitMessagesRoundTrip() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).pluginJar(recorderJar()).start()) {
            RecorderPlugin.ACTIONS.put("PlayerJoinEvent", e -> {
                var j = (org.bukkit.event.player.PlayerJoinEvent) e;
                j.setJoinMessage("§aWelcome " + j.getPlayer().getName());
            });
            TestPlayer tp = server.join("Dana");
            server.tick(2);
            var j = only(org.bukkit.event.player.PlayerJoinEvent.class);
            assertEquals("Dana", ((org.bukkit.event.player.PlayerJoinEvent) j).getPlayer().getName());
            // 바닐라 접속 알림은 다른 사람에게 가는 방송 — 접속한 사람이 아닌 이에게 바뀐 문구가 간다
            TestPlayer other = server.join("Lee");
            server.tick(2);
            assertTrue(other.messageLines().stream().anyMatch(s -> s.contains("Welcome Lee")) || tp.messageLines().stream().anyMatch(s -> s.contains("Welcome Lee")),
                    "바꾼 접속 문구가 방송돼야 한다: " + tp.messageLines());
        }
    }

    @Test
    void chatMessageAndFormatWriteBack() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).pluginJar(recorderJar()).start()) {
            TestPlayer tp = server.join("Dana");
            server.tick(2);
            RecorderPlugin.SEEN.clear();
            RecorderPlugin.ACTIONS.put("AsyncPlayerChatEvent", e -> {
                var c = (org.bukkit.event.player.AsyncPlayerChatEvent) e;
                c.setMessage(c.getMessage().toUpperCase());
                c.setFormat("[%1$s] %2$s");
            });
            tp.chat("hello");
            server.tick(3);
            only(org.bukkit.event.player.AsyncPlayerChatEvent.class);
            assertTrue(tp.messageLines().stream().anyMatch(s -> s.equals("[Dana] HELLO")), "서식과 내용이 되돌려져야 한다: " + tp.messageLines());
        }
    }

    @Test
    void cancellingChatStopsTheBroadcast() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).pluginJar(recorderJar()).start()) {
            TestPlayer tp = server.join("Dana");
            server.tick(2);
            tp.clearMessages();
            RecorderPlugin.ACTIONS.put("AsyncPlayerChatEvent", e -> ((org.bukkit.event.Cancellable) e).setCancelled(true));
            tp.chat("secret");
            server.tick(3);
            assertFalse(tp.messageLines().stream().anyMatch(s -> s.contains("secret")), tp.messageLines().toString());
        }
    }

    @Test
    void writeBacksReachTheFurnaceEvents() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).pluginJar(recorderJar()).start()) {
            Player p = server.join("Dana").player();
            server.tick(2);
            var bus = server.api().events();
            Location at = new Location("minecraft:overworld", 1, 64, 2);

            RecorderPlugin.ACTIONS.put("PlayerCommandPreprocessEvent", e -> ((org.bukkit.event.player.PlayerCommandPreprocessEvent) e).setMessage("/seed"));
            var cmd = bus.call(new org.domi.furnace.api.event.player.PlayerCommandPreprocessEvent(p, "/list"));
            assertEquals("/seed", cmd.message());

            RecorderPlugin.ACTIONS.put("PlayerExpChangeEvent", e -> ((org.bukkit.event.player.PlayerExpChangeEvent) e).setAmount(99));
            assertEquals(99, bus.call(new org.domi.furnace.api.event.player.PlayerExpChangeEvent(p, 7)).amount());

            RecorderPlugin.ACTIONS.put("PlayerEditBookEvent", e -> {
                var ev = (org.bukkit.event.player.PlayerEditBookEvent) e;
                assertEquals(2, ev.getSlot());
                assertTrue(ev.isSigning());
                var meta = ev.getNewBookMeta();
                assertEquals("T", meta.getTitle());
                assertEquals("Dana", meta.getAuthor());
                assertEquals(java.util.List.of("p1"), meta.getPages());
                meta.setTitle("New");
                meta.setAuthor("Bob");
                meta.pages(net.kyori.adventure.text.Component.text("§cx"), net.kyori.adventure.text.Component.text("y"));
                ev.setNewBookMeta(meta);
            });
            var book = bus.call(new org.domi.furnace.api.event.player.PlayerEditBookEvent(p, 2, java.util.List.of("old"), java.util.List.of("p1"), "T"));
            assertEquals("New", book.title());
            assertEquals("Bob", book.author());
            assertEquals(2, book.pageTexts().size());

            RecorderPlugin.SEEN.clear();
            bus.call(new org.domi.furnace.api.event.block.BlockPlaceEvent("minecraft:overworld", new BlockPos(1, 64, 2), org.domi.furnace.api.world.BlockData.parse("minecraft:red_bed[part=foot,facing=east]"),
                    org.domi.furnace.api.world.BlockData.AIR, new BlockPos(1, 63, 2), p, org.domi.furnace.api.item.ItemStack.of("minecraft:red_bed"), true));
            var multi = org.junit.jupiter.api.Assertions.assertInstanceOf(org.bukkit.event.block.BlockMultiPlaceEvent.class, seen(org.bukkit.event.block.BlockPlaceEvent.class).get(0));
            assertEquals(2, multi.getReplacedBlockStates().size());
            assertEquals(multi.getReplacedBlockStates().get(0).getX() + 1, multi.getReplacedBlockStates().get(1).getX(), "머리는 바라보는 쪽");

            RecorderPlugin.ACTIONS.put("PlayerExpCooldownChangeEvent", e -> ((org.bukkit.event.player.PlayerExpCooldownChangeEvent) e).setNewCooldown(9));
            assertEquals(9, bus.call(new org.domi.furnace.api.event.player.PlayerExpCooldownChangeEvent(p, 2, org.domi.furnace.api.event.player.PlayerExpCooldownChangeEvent.Reason.PICKUP_ORB)).newCooldown());

            RecorderPlugin.ACTIONS.put("EntityDamageEvent", e -> ((org.bukkit.event.entity.EntityDamageEvent) e).setDamage(1.5));
            assertEquals(1.5f, bus.call(new org.domi.furnace.api.event.entity.EntityDamageEvent(p, "minecraft:fall", 3f)).damage());

            RecorderPlugin.ACTIONS.put("SignChangeEvent", e -> {
                var ev = (org.bukkit.event.block.SignChangeEvent) e;
                assertEquals(4, ev.lines().size());
                assertEquals("one", ev.getLine(0));
                ev.line(1, net.kyori.adventure.text.Component.text("two", net.kyori.adventure.text.format.NamedTextColor.RED));
                ev.setLine(2, "§athree");
            });
            var sign = bus.call(new org.domi.furnace.api.event.block.SignChangeEvent("minecraft:overworld", new BlockPos(1, 64, 2), p, true,
                    java.util.List.of(org.domi.furnace.api.text.Text.text("one"), org.domi.furnace.api.text.Text.empty(), org.domi.furnace.api.text.Text.empty(), org.domi.furnace.api.text.Text.empty())));
            assertEquals("one", sign.line(0).plainText());
            assertEquals("two", sign.line(1).plainText());
            assertEquals("three", sign.line(2).plainText());

            RecorderPlugin.ACTIONS.put("PaperServerListPingEvent", e -> {
                var b = (com.destroystokyo.paper.event.server.PaperServerListPingEvent) e;
                assertEquals("play.example.org", b.getClient().getVirtualHost().getHostString());
                assertEquals(org.domi.furnace.api.GameVersion.PROTOCOL, b.getClient().getProtocolVersion());
                b.setMaxPlayers(7);
                b.setVersion("Proxy");
                b.setCancelled(true);
            });
            var ping = bus.call(new org.domi.furnace.api.event.server.ServerListPingEvent(java.net.InetAddress.getLoopbackAddress(),
                    "play.example.org", 25565, org.domi.furnace.api.GameVersion.PROTOCOL, Text.text("motd"), 1, 20, false, org.domi.furnace.api.GameVersion.MINECRAFT, org.domi.furnace.api.GameVersion.PROTOCOL, java.util.List.of()));
            assertEquals(7, ping.maxPlayers());
            assertEquals("Proxy", ping.versionName());
            assertTrue(ping.isCancelled());
            RecorderPlugin.ACTIONS.put("PlayerHandshakeEvent", e -> {
                var b = (com.destroystokyo.paper.event.player.PlayerHandshakeEvent) e;
                assertEquals("play.example.org", b.getOriginalHandshake());
                b.setFailed(true);
            });
            var hs = bus.call(new org.domi.furnace.api.event.player.PlayerHandshakeEvent(p.connection(), "play.example.org", "127.0.0.1"));
            assertTrue(hs.isCancelled());
            RecorderPlugin.ACTIONS.put("PlayerSpawnLocationEvent", e -> ((org.spigotmc.event.player.PlayerSpawnLocationEvent) e).setSpawnLocation(
                    new org.bukkit.Location(((org.spigotmc.event.player.PlayerSpawnLocationEvent) e).getSpawnLocation().getWorld(), 5, 70, 6)));
            var spawn = bus.call(new org.domi.furnace.api.event.player.PlayerSpawnLocationEvent(p, at, false));
            assertEquals(5.0, spawn.spawnLocation().x());
            RecorderPlugin.ACTIONS.put("UnknownCommandEvent", e -> ((org.bukkit.event.command.UnknownCommandEvent) e).message(null));
            assertEquals(null, bus.call(new org.domi.furnace.api.event.server.UnknownCommandEvent(server.api().console(), "nope", Text.text("Unknown"))).message());
            RecorderPlugin.ACTIONS.put("ServerCommandEvent", e -> ((org.bukkit.event.server.ServerCommandEvent) e).setCommand("seed"));
            assertEquals("seed", bus.call(new org.domi.furnace.api.event.server.ServerCommandEvent(server.api().console(), "list")).command());

            RecorderPlugin.ACTIONS.put("PlayerKickEvent", e -> ((org.bukkit.event.player.PlayerKickEvent) e).setReason("§cBye"));
            assertEquals("Bye", bus.call(new org.domi.furnace.api.event.player.PlayerKickEvent(p, Text.text("no"))).reason().plainText());

            // 원인이 Bukkit 이벤트까지 그대로 간다(Paper PlayerKickEvent#getCause)
            var seenCause = new java.util.concurrent.atomic.AtomicReference<org.bukkit.event.player.PlayerKickEvent.Cause>();
            RecorderPlugin.ACTIONS.put("PlayerKickEvent", e -> seenCause.set(((org.bukkit.event.player.PlayerKickEvent) e).getCause()));
            bus.call(new org.domi.furnace.api.event.player.PlayerKickEvent(p, Text.text("no"), org.domi.furnace.api.event.player.PlayerKickEvent.Cause.IDLING));
            assertEquals(org.bukkit.event.player.PlayerKickEvent.Cause.IDLING, seenCause.get());

            RecorderPlugin.ACTIONS.put("PlayerRespawnEvent", e -> {
                var r = (org.bukkit.event.player.PlayerRespawnEvent) e;
                var l = r.getRespawnLocation();
                l.setX(40);
                r.setRespawnLocation(l);
            });
            assertEquals(40.0, bus.call(new org.domi.furnace.api.event.player.PlayerRespawnEvent(p, at, true)).respawnLocation().x());

            RecorderPlugin.ACTIONS.put("PlayerToggleSneakEvent", e -> ((org.bukkit.event.Cancellable) e).setCancelled(true));
            assertTrue(bus.call(new org.domi.furnace.api.event.player.PlayerToggleSneakEvent(p, true)).isCancelled());

            // Paper BlockLockCheckEvent: 결과·따로 정한 열쇠가 돌아오고, 기본 열쇠는 누를 때 든 것
            var bp = new BlockPos(1, 64, 2);
            org.bukkit.inventory.ItemStack[] defaultKey = {null};
            RecorderPlugin.ACTIONS.put("BlockLockCheckEvent", e -> {
                var l = (io.papermc.paper.event.block.BlockLockCheckEvent) e;
                defaultKey[0] = l.getKeyItem();
                assertFalse(l.isUsingCustomKeyItemStack());
                l.setResult(org.bukkit.event.Event.Result.DENY);
                l.setKeyItem(new org.bukkit.inventory.ItemStack(org.bukkit.Material.TRIPWIRE_HOOK));
            });
            var lc = bus.call(lockCheck(p, "minecraft:overworld", bp));
            assertEquals(org.bukkit.Material.STICK, defaultKey[0].getType(), "기본 열쇠 = 누를 때 든 것");
            assertEquals(org.domi.furnace.api.event.block.BlockLockCheckEvent.Result.DENY, lc.result());
            assertTrue(lc.isUsingCustomKeyItem());
            assertEquals("minecraft:tripwire_hook", lc.keyItem().type());
            assertEquals("container.isLocked", lc.lockedMessage().translationKey(), "처리기가 안 바꾼 알림 글은 그대로");
            assertEquals("minecraft:block.chest.locked", lc.lockedSound().key());
            RecorderPlugin.ACTIONS.put("BlockLockCheckEvent", e -> {
                var l = (io.papermc.paper.event.block.BlockLockCheckEvent) e;
                assertEquals("block.chest.locked", l.getLockedSound().name().value());
                l.denyWithMessageAndSound(net.kyori.adventure.text.Component.text("no entry"), null);
            });
            var said = bus.call(lockCheck(p, "minecraft:overworld", bp));
            assertEquals(org.domi.furnace.api.event.block.BlockLockCheckEvent.Result.DENY, said.result());
            assertEquals(Text.text("no entry"), said.lockedMessage());
            assertEquals(null, said.lockedSound());

            // Paper PlayerGameModeChangeEvent: 까닭이 보이고 취소 글이 돌아온다
            RecorderPlugin.ACTIONS.put("PlayerGameModeChangeEvent", e -> {
                var g = (org.bukkit.event.player.PlayerGameModeChangeEvent) e;
                assertEquals(org.bukkit.event.player.PlayerGameModeChangeEvent.Cause.COMMAND, g.getCause());
                assertEquals(net.kyori.adventure.text.Component.empty(), g.cancelMessage());
                g.setCancelled(true);
                g.cancelMessage(net.kyori.adventure.text.Component.text("stay"));
            });
            var mode = bus.call(new org.domi.furnace.api.event.player.PlayerGameModeChangeEvent(p, GameMode.CREATIVE,
                    org.domi.furnace.api.event.player.PlayerGameModeChangeEvent.Cause.COMMAND, Text.empty()));
            assertTrue(mode.isCancelled());
            assertEquals(Text.text("stay"), mode.cancelMessage());
            RecorderPlugin.ACTIONS.put("BlockLockCheckEvent", e -> ((io.papermc.paper.event.block.BlockLockCheckEvent) e).resetKeyItem());
            var reset = lockCheck(p, "minecraft:overworld", bp);
            reset.setKeyItem(org.domi.furnace.api.item.ItemStack.of("minecraft:stone"));
            assertFalse(bus.call(reset).isUsingCustomKeyItem(), "Bukkit 처리기가 지운 열쇠는 Furnace 쪽에서도 지워진다");
            // #398 검토: Furnace 쪽에서 먼저 정한 열쇠가 Bukkit 처리기에 보이고, Bukkit ALLOW 가 돌아온다
            boolean[] sawCustom = {false};
            String[] sawType = {null};
            RecorderPlugin.ACTIONS.put("BlockLockCheckEvent", e -> {
                var l = (io.papermc.paper.event.block.BlockLockCheckEvent) e;
                sawCustom[0] = l.isUsingCustomKeyItemStack();
                sawType[0] = l.getKeyItem().getType().name();
                l.setResult(org.bukkit.event.Event.Result.ALLOW);
            });
            var pre = lockCheck(p, "minecraft:overworld", bp);
            pre.setKeyItem(org.domi.furnace.api.item.ItemStack.of("minecraft:stone"));
            var preOut = bus.call(pre);
            assertTrue(sawCustom[0], "Furnace 쪽 따로 정한 열쇠가 Bukkit 에 보인다");
            assertEquals("STONE", sawType[0]);
            assertEquals(org.domi.furnace.api.event.block.BlockLockCheckEvent.Result.ALLOW, preOut.result());
            assertTrue(preOut.isUsingCustomKeyItem());
            assertEquals("minecraft:stone", preOut.keyItem().type());

            // Paper BlockBreakEvent: 서버가 미리 담은 경험치가 보이고, setDropItems·setExpToDrop 이 돌아온다
            RecorderPlugin.ACTIONS.put("BlockBreakEvent", e -> {
                var x = (org.bukkit.event.block.BlockBreakEvent) e;
                assertEquals(7, x.getExpToDrop());
                assertTrue(x.isDropItems());
                x.setDropItems(false);
                x.setExpToDrop(2);
            });
            var brk = bus.call(new org.domi.furnace.api.event.block.BlockBreakEvent("minecraft:overworld", new BlockPos(1, 64, 2), "minecraft:stone", p, 7));
            assertFalse(brk.dropItems());
            assertEquals(2, brk.expToDrop());
            // Paper BlockDropItemEvent: 목록에서 뺀 아이템은 돌아온 목록에서도 빠진다
            var dropped = server.await(server.overworld().spawnEntity("minecraft:item", p.location()));
            RecorderPlugin.ACTIONS.put("BlockDropItemEvent", e -> {
                var x = (org.bukkit.event.block.BlockDropItemEvent) e;
                assertEquals("STONE", x.getBlockState().getType().name());
                assertEquals(1, x.getItems().size());
                x.getItems().clear();
            });
            var keepAll = new java.util.ArrayList<org.domi.furnace.api.entity.Entity>(java.util.List.of(dropped));
            var dropEv = bus.call(new org.domi.furnace.api.event.block.BlockDropItemEvent("minecraft:overworld", new BlockPos(1, 64, 2),
                    org.domi.furnace.api.world.BlockData.of("minecraft:stone"), p, keepAll));
            assertTrue(dropEv.items().isEmpty());
            RecorderPlugin.ACTIONS.remove("BlockDropItemEvent");
            RecorderPlugin.ACTIONS.put("BlockBreakEvent", e -> ((org.bukkit.event.Cancellable) e).setCancelled(true));
            assertTrue(bus.call(new org.domi.furnace.api.event.block.BlockBreakEvent("minecraft:overworld", new BlockPos(1, 64, 2), "minecraft:stone", p)).isCancelled());

            // Paper EntityPortalExitEvent: 도착 위치·도착 속도가 돌아온다
            var pig = server.await(server.overworld().spawnEntity("minecraft:pig", p.location()));
            RecorderPlugin.ACTIONS.put("EntityPortalExitEvent", e -> {
                var x = (org.bukkit.event.entity.EntityPortalExitEvent) e;
                assertEquals(0.5, x.getAfter().getY(), 1e-9);
                x.setAfter(new org.bukkit.util.Vector(1, 2, 3));
                var l = x.getTo();
                l.setX(77);
                x.setTo(l);
            });
            var exit = bus.call(new org.domi.furnace.api.event.entity.EntityPortalExitEvent(pig, at, at,
                    org.domi.furnace.api.math.Vector3d.ZERO, new org.domi.furnace.api.math.Vector3d(0, 0.5, 0)));
            assertEquals(new org.domi.furnace.api.math.Vector3d(1, 2, 3), exit.after());
            assertEquals(77.0, exit.to().x());

            // Paper EntityPotionEffectEvent: 원인·동작·효과가 그대로 가고 덮기(override)·취소가 돌아온다
            var seenPotion = new java.util.concurrent.atomic.AtomicReference<String>();
            RecorderPlugin.ACTIONS.put("EntityPotionEffectEvent", e -> {
                var x = (org.bukkit.event.entity.EntityPotionEffectEvent) e;
                seenPotion.set(x.getCause() + ":" + x.getAction() + ":" + x.getModifiedType().getKey() + ":" + x.getOldEffect().getAmplifier()
                        + ">" + x.getNewEffect().getAmplifier() + ":" + x.isOverride() + ":" + (x.getEntity() instanceof org.bukkit.entity.LivingEntity));
                x.setOverride(false);
                x.setCancelled(true);
            });
            var potion = bus.call(new org.domi.furnace.api.event.entity.EntityPotionEffectEvent(pig, org.domi.furnace.api.entity.MobEffect.of("minecraft:speed", 100, 0),
                    org.domi.furnace.api.entity.MobEffect.of("minecraft:speed", 100, 2), org.domi.furnace.api.event.entity.EntityPotionEffectEvent.Cause.ATTACK,
                    org.domi.furnace.api.event.entity.EntityPotionEffectEvent.Action.CHANGED, true));
            assertEquals("ATTACK:CHANGED:minecraft:speed:0>2:true:true", seenPotion.get());
            assertFalse(potion.override());
            assertTrue(potion.isCancelled());
        }
    }

    /** 엔드 관문으로 건너는 엔티티의 EntityTeleportEvent 는 Bukkit 에서 Paper EntityTeleportEndGatewayEvent(같은 처리기 목록)로 온다. */
    @Test
    void endGatewayTeleportArrivesAsTheGatewaySubclass() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).pluginJar(recorderJar()).start()) {
            Player p = server.join("Dana").player();
            server.tick(2);
            var world = server.overworld();
            var gw = new BlockPos(3, 64, 3);
            server.await(world.editBlocks(ed -> ed.set(gw, org.domi.furnace.api.world.BlockData.of("minecraft:end_gateway"))));
            var pig = server.await(world.spawnEntity("minecraft:pig", p.location()));
            Location at = new Location("minecraft:overworld", 3.5, 64, 3.5);
            RecorderPlugin.SEEN.clear();
            server.await(world.scheduler(gw).submit(() -> {
                server.api().events().call(new org.domi.furnace.api.event.entity.EntityTeleportEvent(pig, at, at, gw));
                server.api().events().call(new org.domi.furnace.api.event.entity.EntityTeleportEvent(pig, at, at, new BlockPos(9, 64, 9)));
                return null;
            }));
            var got = seen(org.bukkit.event.entity.EntityTeleportEvent.class);
            assertEquals(2, got.size(), RecorderPlugin.SEEN.toString());
            var g = org.junit.jupiter.api.Assertions.assertInstanceOf(com.destroystokyo.paper.event.entity.EntityTeleportEndGatewayEvent.class, got.get(0));
            assertEquals(3, g.getGateway().getX());
            assertFalse(got.get(1) instanceof com.destroystokyo.paper.event.entity.EntityTeleportEndGatewayEvent, "관문이 아닌 칸이면 보통 이벤트");
        }
    }

    /** 엔드 관문으로 건너는 플레이어는 Paper PlayerTeleportEndGatewayEvent(PlayerTeleportEvent 처리기 목록, 원인 END_GATEWAY)로 온다(원인 END_GATEWAY, 관문 칸 포함). */
    @Test
    void playerEndGatewayTeleportArrivesAsTheGatewaySubclass() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).pluginJar(recorderJar()).start()) {
            Player p = server.join("Dana").player();
            server.tick(2);
            var world = server.overworld();
            var gw = new BlockPos(3, 64, 3);
            server.await(world.editBlocks(ed -> ed.set(gw, org.domi.furnace.api.world.BlockData.of("minecraft:end_gateway"))));
            Location from = new Location("minecraft:overworld", 3.5, 64, 3.5);
            Location to = new Location("minecraft:overworld", 100.5, 70, 100.5);
            RecorderPlugin.SEEN.clear();
            var ev = server.await(world.scheduler(gw).submit(() ->
                    server.api().events().call(new org.domi.furnace.api.event.player.PlayerTeleportEndGatewayEvent(p, from, to, gw))));
            var got = seen(org.bukkit.event.player.PlayerTeleportEvent.class);
            assertEquals(1, got.size(), RecorderPlugin.SEEN.toString());
            var g = org.junit.jupiter.api.Assertions.assertInstanceOf(com.destroystokyo.paper.event.player.PlayerTeleportEndGatewayEvent.class, got.get(0));
            assertEquals(3, g.getGateway().getX());
            assertEquals(org.bukkit.event.player.PlayerTeleportEvent.TeleportCause.END_GATEWAY, g.getCause());
            assertEquals(100.5, g.getTo().getX());
            assertFalse(ev.isCancelled());
        }
    }

    @Test
    void priorityIgnoreCancelledAndNativeObserversSeeTheSameOrder() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).pluginJar(orderJar()).start()) {
            Player p = server.join("Dana").player();
            server.tick(2);
            OrderPlugin.LOG.clear();
            var e = server.api().events().call(new org.domi.furnace.api.event.player.PlayerToggleSneakEvent(p, true));
            assertTrue(e.isCancelled());
            // LOWEST → LOW → NORMAL → HIGH(취소함) → HIGHEST(취소된 건 건너뜀) → MONITOR
            assertEquals(List.of("LOWEST cancelled=false", "LOW cancelled=false", "NORMAL cancelled=false", "HIGH cancelled=false", "MONITOR cancelled=true"),
                    OrderPlugin.LOG);
        }
    }

    @Test
    void paperJumpEventSetFromAndSetToStoreTheValuesLikePaper() {
        var a = new org.bukkit.Location(null, 1, 2, 3);
        var b = new org.bukkit.Location(null, 4, 5, 6);
        var e = new com.destroystokyo.paper.event.player.PlayerJumpEvent(null, a, b);
        e.setFrom(b);
        e.setTo(a);
        org.junit.jupiter.api.Assertions.assertSame(b, e.getFrom());
        org.junit.jupiter.api.Assertions.assertSame(a, e.getTo());
    }

    @Test
    void unsupportedWritesSayWhatIsMissing() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).pluginJar(recorderJar()).start()) {
            Player p = server.join("Dana").player();
            server.tick(2);
            RecorderPlugin.SEEN.clear();
            server.api().events().call(new org.domi.furnace.api.event.player.PlayerMoveEvent(p, new Location("minecraft:overworld", 0, 64, 0), new Location("minecraft:overworld", 1, 64, 0)));
            var mv = only(org.bukkit.event.player.PlayerMoveEvent.class);
            var moved = (org.bukkit.event.player.PlayerMoveEvent) mv;
            moved.setFrom(moved.getTo());
            assertEquals(moved.getTo(), moved.getFrom());
            RecorderPlugin.SEEN.clear();
            server.api().events().call(new org.domi.furnace.api.event.player.AsyncChatEvent(p, "x", Text.text("x")));
            var chat = (org.bukkit.event.player.AsyncPlayerChatEvent) only(org.bukkit.event.player.AsyncPlayerChatEvent.class);
            assertEquals(1, chat.getRecipients().size(), "받는 사람은 그 시점의 접속자 전원이다");
            chat.getRecipients().clear();   // 받는 사람은 바꿀 수 있다 — ChatAdapterTest
        }
    }

    @Test
    void realPlayerActionsProduceBukkitEvents() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).pluginJar(recorderJar()).start()) {
            TestPlayer tp = server.join("Dana");
            server.tick(2);
            assertEquals(1, seen(org.bukkit.event.player.PlayerJoinEvent.class).size());
            RecorderPlugin.SEEN.clear();
            tp.command("list");
            server.tick(2);
            var pre = (org.bukkit.event.player.PlayerCommandPreprocessEvent) only(org.bukkit.event.player.PlayerCommandPreprocessEvent.class);
            assertEquals("/list", pre.getMessage());
            tp.close();
            server.tick(3);
            assertEquals(1, seen(org.bukkit.event.player.PlayerQuitEvent.class).size());
            assertEquals(org.bukkit.event.player.PlayerQuitEvent.QuitReason.DISCONNECTED,
                    ((org.bukkit.event.player.PlayerQuitEvent) seen(org.bukkit.event.player.PlayerQuitEvent.class).get(0)).getReason());
        }
    }
}

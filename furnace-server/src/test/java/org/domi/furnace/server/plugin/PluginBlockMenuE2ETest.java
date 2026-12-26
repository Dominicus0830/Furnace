// 플러그인 API 블록 창 열기(Player#openBlockMenu)와 커서 아이템(cursorItem/setCursorItem): 실제 접속에서 화면 열림·force·커서 동기화.
package org.domi.furnace.server.plugin;

import org.domi.furnace.api.GameVersion;
import static org.junit.jupiter.api.Assertions.*;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import org.domi.furnace.server.ConcurrentEmbeddedChannel;
import org.domi.furnace.server.ServerCore;
import org.domi.furnace.server.TestPluginContexts;
import org.domi.furnace.server.TestServers;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.entity.BeaconBlockEntity;
import org.domi.furnace.server.block.entity.ContainerBlockEntity;
import org.domi.furnace.server.data.TagRegistries;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.net.ConnectionHandler;
import org.domi.furnace.server.net.ServerLoginContextAccess;
import org.domi.furnace.server.net.io.Types;
import org.domi.furnace.server.item.ItemTools;
import org.domi.furnace.server.net.protocol.play.OpenScreen;
import org.domi.furnace.server.net.protocol.play.SoundPacket;
import org.domi.furnace.server.net.protocol.play.SystemChat;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;
import org.domi.furnace.server.world.ChunkPos;
import org.domi.furnace.server.world.Region;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PluginBlockMenuE2ETest {

    private static final ChunkPos C00 = new ChunkPos(0, 0);
    private static final byte[] LOCKED = "container.isLocked".getBytes(StandardCharsets.UTF_8);

    @TempDir Path tmp;
    private FurnaceSchedulerImpl sched;
    private ServerCore core;
    private PluginHost host;
    private EmbeddedChannel ch;
    private ConnectionHandler handler;
    private Player p;
    private final List<Pkt> out = new ArrayList<>();

    record Pkt(int id, byte[] body) {}

    @BeforeAll
    static void install() { ItemContext.install(new TagRegistries(RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt"))); }

    @BeforeEach
    void setUp() throws Exception {
        sched = new FurnaceSchedulerImpl(50_000_000L, 1);
        core = TestServers.core(tmp, sched);
        host = core.plugins();
        core.world().setRegistries(org.domi.furnace.server.world.BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt"), org.domi.furnace.server.world.ItemRegistry.load("items/" + GameVersion.RESOURCE_TAG + ".txt"));
        plugin.setEnabled(true);
        core.world().submitAtChunk(C00, r -> r.chunkAtBlocking(C00)).get(30, TimeUnit.SECONDS);
        join();
        p.vitals().setGameMode(org.domi.furnace.server.world.GameMode.SURVIVAL);
        spot = new Pos((int) Math.floor(p.x()) + 2, -60, (int) Math.floor(p.z()));
    }

    /** 플레이어 옆 바닥 위 칸. */
    private Pos spot;
    private final TestPlugins.Gamma plugin = new TestPlugins.Gamma();

    private <E extends org.domi.furnace.api.event.Event> void on(Class<E> type, Consumer<? super E> h) {
        host.eventsImpl().subscribe(plugin, type, h);
    }

    @AfterEach
    void tearDown() throws Exception {
        host.eventsImpl().unregisterAll(plugin);
        if (ch != null) ch.close();
        host.close();
        sched.close();
        TestServers.drainIoPools();
    }

    private static ByteBuf frame(int id, Consumer<ByteBuf> body) {
        ByteBuf b = Unpooled.buffer();
        Types.writeVarInt(b, id);
        if (body != null) body.accept(b);
        return b;
    }

    private Object field(String name) throws Exception {
        Field f = ConnectionHandler.class.getDeclaredField(name);
        f.setAccessible(true);
        return f.get(handler);
    }

    /** 접속하고 스폰 청크 전달이 끝날 때까지 나간 패킷을 모두 모은다(지우지 않는다). */
    private void join() throws Exception {
        var login = ServerLoginContextAccess.offline("t").core(core);
        handler = new ConnectionHandler(login, -1, sched, core.world(), core.world().entityIds());
        ch = new ConcurrentEmbeddedChannel(handler);
        ch.writeInbound(frame(0x00, b -> { Types.writeVarInt(b, org.domi.furnace.api.GameVersion.PROTOCOL); Types.writeString(b, "localhost"); b.writeShort(25565); Types.writeVarInt(b, 2); }));
        ch.writeInbound(frame(0x00, b -> { Types.writeString(b, "Tester"); Types.writeUuid(b, new UUID(0, 0)); }));
        ch.writeInbound(frame(0x03, null));
        ch.writeInbound(frame(0x07, b -> Types.writeVarInt(b, 0)));
        ch.writeInbound(frame(0x03, null));
        long deadline = System.nanoTime() + 20_000_000_000L;
        while (!(boolean) field("spawnChunksDelivered")) {
            ch.runPendingTasks();
            drain();
            assertTrue(System.nanoTime() < deadline, "스폰 청크 전달이 끝나지 않음");
            Thread.sleep(20);
        }
        ch.writeInbound(frame(0x00, b -> Types.writeVarInt(b, 1)));
        ch.writeInbound(frame(org.domi.furnace.server.net.protocol.PacketIds.PLAY_SERVERBOUND_PLAYER_LOADED, b -> { }));
        ch.runPendingTasks();
        p = (Player) field("player");
        assertNotNull(p);
        double sx = (double) field("ix"), sz = (double) field("iz");
        var rp = new org.domi.furnace.api.sched.RegionPos(Math.floorDiv((int) Math.floor(sx), 16), Math.floorDiv((int) Math.floor(sz), 16));
        sched.region(rp).execute(() -> { }).get();
        p.drainPending();   // 접속 대기 중인 위치를 region 이 반영
        drain();
    }

    private void drain() {
        ch.runPendingTasks();
        Object o;
        while ((o = ch.readOutbound()) != null) {
            ByteBuf bb = (ByteBuf) o;
            int id = Types.readVarInt(bb);
            byte[] body = new byte[bb.readableBytes()];
            bb.readBytes(body);
            bb.release();
            out.add(new Pkt(id, body));
        }
    }

    private <T> T at(java.util.function.Function<Region, T> f) throws Exception {
        return core.world().submitAtChunk(C00, f).get(30, TimeUnit.SECONDS);
    }

    /** 몇 틱 돌리며 나간 패킷을 모은다. */
    private void settle() throws Exception {
        for (int i = 0; i < 10; i++) {
            core.world().submitAtChunk(p.chunkPos(), r -> { r.tick(); return null; }).get(30, TimeUnit.SECONDS);
            drain();
            Thread.sleep(20);
        }
    }


    private int count(int id) { return (int) out.stream().filter(k -> k.id() == id).count(); }

    /** 블록에 매인 창 여덟(블록 없이 여는 창은 아래 detachedKindsOpenWithoutABlock). */
    private static final org.domi.furnace.api.menu.BlockMenu[] KINDS = java.util.Arrays.copyOfRange(org.domi.furnace.api.menu.BlockMenu.values(), 0, 8);

    /** 연결 스레드(EmbeddedChannel 이벤트 루프)가 대기열을 돌려야 끝난다 — 끝날 때까지 돌린다. */
    private boolean open(org.domi.furnace.api.menu.BlockMenu kind, int x, int y, int z, boolean force) throws Exception {
        var f = handle().openBlockMenu(kind, x, y, z, force);
        long deadline = System.nanoTime() + 20_000_000_000L;
        while (!f.isDone()) {
            ch.runPendingTasks();
            assertTrue(System.nanoTime() < deadline, "창 열기가 끝나지 않음");
            Thread.sleep(5);
        }
        drain();
        return f.get();
    }

    private PlayerHandle handle() { return host.player(p); }

    /** 서버에서 연 창의 이름(menuType 키). */
    private String openType() { return p.containerMenu() == p.inventoryMenu() ? null : p.containerMenu().menuType(); }

    @Test
    void everyKindOpensItsMenuAndSendsOpenScreen() throws Exception {
        String[] expect = {"minecraft:crafting", "minecraft:anvil", "minecraft:loom", "minecraft:grindstone", "minecraft:stonecutter",
                "minecraft:cartography_table", "minecraft:smithing", "minecraft:enchantment"};
        for (int i = 0; i < KINDS.length; i++) {
            out.clear();
            boolean opened = open(KINDS[i], (int) Math.floor(p.x()), (int) Math.floor(p.y()), (int) Math.floor(p.z()), true);
            drain();
            assertTrue(opened, KINDS[i] + " 열림");
            assertEquals(1, count(OpenScreen.ID), KINDS[i] + " open_screen 하나");
            assertEquals(expect[i], openType(), KINDS[i] + " 서버 메뉴 종류");
            assertEquals(expect[i], p.containerMenu().menuType());
            assertFalse(p.containerMenu().checkReachable, "force 면 검사를 끈다");
        }
    }

    /** Paper MenuType#create 의 블록 없는 창: 화로·양조대·신호기·책 선반·제작기가 안 놓인 블록 엔티티로 열리고, 준 제목으로 열린다. */
    @Test
    void detachedKindsOpenWithoutABlock() throws Exception {
        var K = org.domi.furnace.api.menu.BlockMenu.class;
        Object[][] cases = {{org.domi.furnace.api.menu.BlockMenu.FURNACE, "minecraft:furnace"}, {org.domi.furnace.api.menu.BlockMenu.BLAST_FURNACE, "minecraft:blast_furnace"},
                {org.domi.furnace.api.menu.BlockMenu.SMOKER, "minecraft:smoker"}, {org.domi.furnace.api.menu.BlockMenu.BREWING_STAND, "minecraft:brewing_stand"},
                {org.domi.furnace.api.menu.BlockMenu.BEACON, "minecraft:beacon"}, {org.domi.furnace.api.menu.BlockMenu.LECTERN, "minecraft:lectern"},
                {org.domi.furnace.api.menu.BlockMenu.CRAFTER, "minecraft:crafter_3x3"}};
        int x = (int) Math.floor(p.x()), y = (int) Math.floor(p.y()), z = (int) Math.floor(p.z());
        for (Object[] c : cases) {
            out.clear();
            var kind = (org.domi.furnace.api.menu.BlockMenu) c[0];
            var f = handle().openBlockMenu(kind, x, y, z, true, org.domi.furnace.api.text.Text.text("Mine " + kind));
            long deadline = System.nanoTime() + 20_000_000_000L;
            while (!f.isDone()) {
                ch.runPendingTasks();
                assertTrue(System.nanoTime() < deadline, "창 열기가 끝나지 않음");
                Thread.sleep(5);
            }
            drain();
            assertTrue(f.get(), kind + " 열림");
            assertEquals(1, count(OpenScreen.ID), kind + " open_screen 하나");
            assertEquals(c[1], p.containerMenu().menuType(), kind.toString());
            assertFalse(p.containerMenu().checkReachable, kind + ": 검사 없음");
            assertTrue(p.containerMenu().stillValid(null), kind + ": 늘 유효");
            assertEquals("Mine " + kind, ((org.domi.furnace.api.text.Text) handle().openContainerTitle()).plainText(), kind + ": 준 제목");
        }
    }

    /** 블록 없는 화로 창의 칸에 쓰기·빼기가 된다. */
    @Test
    void detachedFurnaceTakesAndKeepsItems() throws Exception {
        int x = (int) Math.floor(p.x()), y = (int) Math.floor(p.y()), z = (int) Math.floor(p.z());
        assertTrue(open(org.domi.furnace.api.menu.BlockMenu.FURNACE, x, y, z, true));
        var menu = p.containerMenu();
        // region 문맥(MenuBlockContext) 밖에서 칸에 쓰기·빼기가 된다 — 안 놓인 블록 엔티티라 월드를 건드리지 않는다
        menu.getSlot(1).set(new org.domi.furnace.server.entity.ItemStack(org.domi.furnace.server.item.ItemContext.id("minecraft:item", "minecraft:coal"), 5));
        assertEquals(5, menu.getSlot(1).getItem().count(), "연료 칸에 들어갔다");
        assertEquals(2, menu.getSlot(1).remove(2).count());
        assertEquals(3, menu.getSlot(1).getItem().count());
    }

    @Test
    void forcedMenuStaysValidFarAwayAndOnNonBlock() throws Exception {
        int x = (int) Math.floor(p.x()) + 100, y = -60, z = (int) Math.floor(p.z());
        assertTrue(open(org.domi.furnace.api.menu.BlockMenu.ANVIL, x, y, z, true));
        var menu = p.containerMenu();
        assertTrue(menu.stillValid(null), "force: 멀고 모루가 아니어도 유효(checkReachable=false)");
        assertFalse(menu.checkReachable);
        assertEquals("container.repair", menu.titleKey, "Paper 처럼 번역 키 제목");
        // 멀리 안 불러온 청크의 칸이어도 창이 닫히지 않는다(Paper: 블록 접근이 청크를 불러온다)
        settle();
        core.world().submitAtChunk(new org.domi.furnace.server.world.ChunkPos(Math.floorDiv(x, 16), Math.floorDiv(z, 16)), r -> null).get(30, TimeUnit.SECONDS);
        settle();
        assertSame(menu, p.containerMenu(), "force 창은 청크가 안 불려 있어도 유지");
    }

    /** 연결 스레드(이벤트 루프) 안의 플러그인 처리기에서 불러도 같은 스레드가 스스로를 기다리지 않는다 — 부른 자리에서 바로 끝난다. */
    @Test
    void openFromInsideEventLoopCompletesInline() throws Exception {
        var holder = new java.util.concurrent.atomic.AtomicReference<java.util.concurrent.CompletableFuture<Boolean>>();
        ch.eventLoop().execute(() -> holder.set(handle().openBlockMenu(org.domi.furnace.api.menu.BlockMenu.LOOM, 0, -60, 0, true)));
        ch.runPendingTasks();
        assertTrue(holder.get().isDone(), "이벤트 루프 안이면 대기열을 거치지 않는다");
        assertTrue(holder.get().get());
        assertEquals("minecraft:loom", openType());
    }

    /** 열린 모루 메뉴의 블록 접근(BlockAccess)으로 anvilUsed 를 12% 확률 분기가 나올 때까지 불러 이벤트 몇 번에 무엇이 되는지 본다. */
    private void useAnvil(Pos pos, int times) throws Exception {
        var menu = p.containerMenu();
        var f = org.domi.furnace.server.menu.ItemCombinerMenu.class.getDeclaredField("access");
        f.setAccessible(true);
        var access = (org.domi.furnace.server.menu.BlockAccess) f.get(menu);
        at(r -> {
            org.domi.furnace.server.world.MenuBlockContext.runIn(r, () -> { for (int i = 0; i < times; i++) access.anvilUsed(false); });
            return null;
        });
    }

    private String blockAt(Pos pos) throws Exception {
        return at(r -> core.world().blockRegistry().nameOf(r.getBlock(pos.x(), pos.y(), pos.z())));
    }

    @Test
    void anvilDamageCancelKeepsBlockAndPluginCanChooseTheShape() throws Exception {
        var reg = org.domi.furnace.server.world.BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt");
        int anvil = reg.stateIdOrAir("minecraft:anvil", java.util.Map.of("facing", "east"));
        at(r -> { r.placeBlock(spot.x(), spot.y(), spot.z(), anvil); return null; });
        assertTrue(open(org.domi.furnace.api.menu.BlockMenu.ANVIL, spot.x(), spot.y(), spot.z(), false));
        var seen = new java.util.ArrayList<org.domi.furnace.api.event.inventory.AnvilDamagedEvent.DamageState>();
        var choose = new java.util.concurrent.atomic.AtomicReference<org.domi.furnace.api.event.inventory.AnvilDamagedEvent.DamageState>();
        var cancel = new java.util.concurrent.atomic.AtomicBoolean(true);
        on(org.domi.furnace.api.event.inventory.AnvilDamagedEvent.class, e -> {
            seen.add(e.damageState());
            if (cancel.get()) e.setCancelled(true);
            else if (choose.get() != null) e.setDamageState(choose.get());
        });
        useAnvil(spot, 300);
        assertFalse(seen.isEmpty(), "12% 분기에서 이벤트가 불린다");
        assertEquals(org.domi.furnace.api.event.inventory.AnvilDamagedEvent.DamageState.CHIPPED, seen.get(0), "처음엔 금 간 모루가 된다");
        assertEquals("minecraft:anvil", blockAt(spot), "취소하면 손상 없음");
        cancel.set(false);
        choose.set(org.domi.furnace.api.event.inventory.AnvilDamagedEvent.DamageState.DAMAGED);
        seen.clear();
        useAnvil(spot, 300);
        assertEquals("minecraft:damaged_anvil", blockAt(spot), "처리기가 고른 모양");
        int st = at(r -> r.getBlock(spot.x(), spot.y(), spot.z()));
        assertEquals(reg.stateIdOrAir("minecraft:damaged_anvil", java.util.Map.of("facing", "east")), st, "방향은 그대로");
        choose.set(org.domi.furnace.api.event.inventory.AnvilDamagedEvent.DamageState.BROKEN);
        useAnvil(spot, 300);
        assertEquals("minecraft:air", blockAt(spot), "BROKEN 이면 블록이 사라진다");
    }

    @Test
    void notForcedMenuIsReachableChecked() throws Exception {
        int x = (int) Math.floor(p.x()), y = (int) Math.floor(p.y()), z = (int) Math.floor(p.z());
        assertTrue(open(org.domi.furnace.api.menu.BlockMenu.GRINDSTONE, x, y, z, false));
        assertTrue(p.containerMenu().checkReachable, "force 가 아니면 검사를 켠다");
    }

    @Test
    void cancelledOpenReportsFalseAndKeepsCurrentWindow() throws Exception {
        on(org.domi.furnace.api.event.inventory.InventoryOpenEvent.class, e -> e.setCancelled(true));
        out.clear();
        boolean opened = open(org.domi.furnace.api.menu.BlockMenu.CRAFTING_TABLE, 0, 0, 0, true);
        drain();
        assertFalse(opened, "InventoryOpenEvent 취소 → 열리지 않는다");
        assertEquals(0, count(OpenScreen.ID));
        assertNull(openType(), "지금 창 그대로(인벤토리 창)");
    }

    @Test
    void cursorItemRoundTripAndSyncsToClient() throws Exception {
        assertTrue(handle().cursorItem().isEmpty(), "처음엔 빈 커서");
        out.clear();
        handle().setCursorItem(new org.domi.furnace.api.item.ItemStack("minecraft:diamond", 3));
        drain();
        assertEquals("minecraft:diamond", handle().cursorItem().type());
        assertEquals(3, handle().cursorItem().amount());
        assertEquals(1, count(org.domi.furnace.server.net.protocol.play.SetCursorItem.ID), "커서 칸(-1) 바로 간다");
        // 같은 값을 다시 써도 CraftBukkit 은 다시 보낸다
        handle().setCursorItem(new org.domi.furnace.api.item.ItemStack("minecraft:diamond", 3));
        drain();
        assertEquals(2, count(org.domi.furnace.server.net.protocol.play.SetCursorItem.ID));
        handle().setCursorItem(null);
        drain();
        assertTrue(handle().cursorItem().isEmpty());
    }

    /** 사용자 블록의 아이템 칸 창: 정한 모양·제목으로 열리고, shift-클릭은 넣어도 되는 칸에만 넣으며, 블록이 빠지면 닫힌다. */
    @Test
    void customBlockInventoryOpensWithItsShapeAndObeysTheSlotRules() throws Exception {
        TestPluginContexts.init(plugin, host, "menu-blocks", tmp);
        var spec = org.domi.furnace.api.world.custom.CustomBlockSpec.of(org.domi.furnace.api.world.BlockData.of("minecraft:note_block"))
                .inventory(org.domi.furnace.api.world.custom.CustomBlockInventory.of(org.domi.furnace.api.menu.MenuType.HOPPER, org.domi.furnace.api.text.Text.text("Mill")));
        var type = host.customBlocks().register(plugin, "mill", spec, new org.domi.furnace.api.world.custom.CustomBlockBehavior() {
            @Override
            public boolean canInsert(org.domi.furnace.api.world.custom.CustomBlock b, int slot, org.domi.furnace.api.item.ItemStack s, org.domi.furnace.api.world.BlockFace side) {
                return slot == 2 && side == null;
            }
        });
        try {
            var world = host.worldHandle("minecraft:overworld");
            var pos = new org.domi.furnace.api.world.BlockPos(spot.x(), spot.y(), spot.z());
            assertTrue(host.customBlocks().place(world, pos, type, null, null).get(30, TimeUnit.SECONDS));
            var dirt = org.domi.furnace.api.item.ItemStack.of("minecraft:dirt");
            boolean asked = at(r -> {
                var b = host.customBlocks().atNow(world, pos).orElseThrow();
                b.setItem(0, dirt);   // 넣기 금지 칸에 이미 같은 아이템 — 합쳐지면 안 된다
                return b.openInventory(handle());
            });
            assertTrue(asked);
            settle();
            assertEquals(1, count(OpenScreen.ID));
            assertEquals("minecraft:hopper", openType());
            assertTrue(new String(out.stream().filter(k -> k.id() == OpenScreen.ID).findFirst().orElseThrow().body(), StandardCharsets.UTF_8).contains("Mill"));

            p.inventory().set(9, ApiConvert.item(dirt.withAmount(10), core.world().itemRegistry()));
            at(r -> {
                org.domi.furnace.server.world.MenuBlockContext.runIn(r, () -> p.containerMenu().quickMoveStack(null, 5));   // 배낭 첫 칸
                return null;
            });
            int[] n = at(r -> {
                var b = host.customBlocks().atNow(world, pos).orElseThrow();
                return new int[] {b.item(0).amount(), b.item(1).amount(), b.item(2).amount()};
            });
            assertArrayEquals(new int[] {1, 0, 10}, n);

            at(r -> r.level().destroyBlock(spot, false));
            settle();
            assertNull(openType(), "블록이 빠지면 창이 닫힌다");
        } finally {
            host.customBlocks().removeAll(plugin);
        }
    }
}

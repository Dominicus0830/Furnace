// 이벤트 취소 계약(docs/api/event-cancel-contract.md)의 끝-끝 시험: 진짜 연결 핸들러에 클라이언트 패킷을 넣고,
// 플러그인이 이벤트를 취소하면 ① 서버 상태가 하나도 안 바뀌고 ② 클라이언트가 먼저 예측했을 수 있는 것을 코어가 되돌려 보내는지 본다.
// 클라이언트는 평소 칸 개수·블록·능력·위치를 먼저 바꿔 보므로(예측), "되돌려 보내는 패킷"이 나가야 화면이 어긋나지 않는다.
package org.domi.furnace.server.plugin;

import org.domi.furnace.api.GameVersion;
import static org.junit.jupiter.api.Assertions.*;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import java.lang.reflect.Field;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.Predicate;
import org.domi.furnace.api.event.block.BlockBreakEvent;
import org.domi.furnace.api.event.block.BlockCanBuildEvent;
import org.domi.furnace.api.event.block.BlockPlaceEvent;
import org.domi.furnace.api.event.entity.EntitySpawnEvent;
import org.domi.furnace.api.event.entity.ProjectileLaunchEvent;
import org.domi.furnace.api.event.inventory.InventoryClickEvent;
import org.domi.furnace.api.event.player.PlayerDropItemEvent;
import org.domi.furnace.api.event.player.PlayerEditBookEvent;
import org.domi.furnace.api.event.player.PlayerFishEvent;
import org.domi.furnace.api.event.player.PlayerInteractEntityEvent;
import org.domi.furnace.api.event.player.PlayerInteractEvent;
import org.domi.furnace.api.event.player.PlayerItemConsumeEvent;
import org.domi.furnace.api.event.player.PlayerItemHeldEvent;
import org.domi.furnace.api.event.player.PlayerMoveEvent;
import org.domi.furnace.api.event.player.PlayerSwapHandItemsEvent;
import org.domi.furnace.api.event.player.PlayerToggleFlightEvent;
import org.domi.furnace.api.event.player.PlayerToggleSneakEvent;
import org.domi.furnace.api.event.player.PlayerToggleSprintEvent;
import org.domi.furnace.server.ConcurrentEmbeddedChannel;
import org.domi.furnace.server.ServerCore;
import org.domi.furnace.server.TestServers;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.data.TagRegistries;
import org.domi.furnace.server.entity.Cow;
import org.domi.furnace.server.entity.ItemEntity;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.net.ConnectionHandler;
import org.domi.furnace.server.net.ServerLoginContextAccess;
import org.domi.furnace.server.net.io.Types;
import org.domi.furnace.server.net.protocol.play.BlockChangedAck;
import org.domi.furnace.server.net.protocol.play.BlockUpdate;
import org.domi.furnace.server.net.protocol.play.ContainerSetContent;
import org.domi.furnace.server.net.protocol.play.ContainerSetSlot;
import org.domi.furnace.server.net.protocol.play.PlayerAbilities;
import org.domi.furnace.server.net.protocol.play.SetHeldSlot;
import org.domi.furnace.server.net.protocol.play.SyncPlayerPosition;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;
import org.domi.furnace.server.world.ChunkPos;
import org.domi.furnace.server.world.GameMode;
import org.domi.furnace.server.world.Region;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CancelResyncE2ETest {

    private static final ChunkPos C00 = new ChunkPos(0, 0);
    private static final int AIR = B.defaultState("minecraft:air");

    @TempDir Path tmp;
    private FurnaceSchedulerImpl sched;
    private ServerCore core;
    private PluginHost host;
    private final TestPlugins.Gamma plugin = new TestPlugins.Gamma();
    private final List<AutoCloseable> opened = new java.util.ArrayList<>();
    private EmbeddedChannel ch;
    private ConnectionHandler handler;
    private Player p;
    /** 나간 패킷(id, 본문) 누적. */
    private final List<Pkt> out = new ArrayList<>();

    record Pkt(int id, byte[] body) {
        ByteBuf buf() { return Unpooled.wrappedBuffer(body); }
    }

    @BeforeAll
    static void install() {
        org.domi.furnace.server.data.DynamicRegistries.install(null);   // 앞서 돈 시험이 남긴 데이터 팩 레지스트리(paper:raw 면 채팅 줄이 서명 채팅으로 간다)를 내장 목록으로
        ItemContext.install(new TagRegistries(RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
    }

    @BeforeEach
    void setUp() throws Exception {
        sched = new FurnaceSchedulerImpl(50_000_000L, 1);
        core = TestServers.core(tmp, sched);
        host = core.plugins();
        core.world().setRegistries(org.domi.furnace.server.world.BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt"), org.domi.furnace.server.world.ItemRegistry.load("items/" + GameVersion.RESOURCE_TAG + ".txt"));
        plugin.setEnabled(true);
        core.world().submitAtChunk(C00, r -> r.chunkAtBlocking(C00)).get(30, TimeUnit.SECONDS);
        join();
    }

    @AfterEach
    void tearDown() throws Exception {
        host.eventsImpl().unregisterAll(plugin);
        if (ch != null) ch.close();
        // 퇴장 저장은 주인 region 이 뜬다 — 스케줄러를 먼저 닫으면 영영 끝나지 않아 뒤 시험까지 기다리게 만든다
        assertTrue(org.domi.furnace.server.entity.PlayerData.awaitIo(30, TimeUnit.SECONDS));
        host.close();
        sched.close();
        for (AutoCloseable c : opened) c.close();
        TestServers.drainIoPools();
    }

    // ------------------------------------------------------------------ 접속·패킷 도우미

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
            assertTrue(System.nanoTime() < deadline, "스폰 청크 전달이 끝나지 않음");
            Thread.sleep(20);
        }
        ch.writeInbound(frame(0x00, b -> Types.writeVarInt(b, 1)));   // 스폰 텔레포트 확인
        ch.runPendingTasks();
        p = (Player) field("player");
        assertNotNull(p);
        double sx = (double) field("ix"), sz = (double) field("iz");
        var rp = new org.domi.furnace.api.sched.RegionPos(Math.floorDiv((int) Math.floor(sx), 16), Math.floorDiv((int) Math.floor(sz), 16));
        sched.region(rp).execute(() -> { }).get();
        p.drainPending();   // 접속 대기 중인 위치를 region 이 반영
        p.vitals().setGameMode(GameMode.SURVIVAL);
        drain();
        out.clear();
        gx = (int) Math.floor(p.x()) + 2;
        gz = (int) Math.floor(p.z());
    }

    /** 플레이어 옆 바닥 블록(그 위 칸이 설치 자리). */
    private int gx, gz;
    private static final int GY = -61;

    /** 플레이어가 속한 region 을 n 틱 돌린다(이 시험의 스케줄러는 스스로 틱하지 않는다). */
    private void tick(int n) throws Exception {
        for (int i = 0; i < n; i++) {
            core.world().submitAtChunk(p.chunkPos(), r -> { r.tick(); return null; }).get(30, TimeUnit.SECONDS);
        }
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

    /** 조건을 만족하는 패킷이 나올 때까지(최대 10초) 모은다. */
    private Pkt await(int id, Predicate<Pkt> test, String what) throws Exception {
        long deadline = System.nanoTime() + 10_000_000_000L;
        while (true) {
            tick(1);
            drain();
            for (Pkt k : out) if (k.id() == id && test.test(k)) return k;
            if (System.nanoTime() > deadline) fail("기다린 패킷이 안 나왔다: " + what + " / 나간 것: " + ids());
            Thread.sleep(20);
        }
    }

    /** 일정 시간(1초) 동안 모아서 그런 패킷이 하나도 없는지 본다. */
    private boolean none(int id, Predicate<Pkt> test) throws Exception {
        for (int i = 0; i < 20; i++) { tick(1); drain(); }
        for (Pkt k : out) if (k.id() == id && test.test(k)) return false;
        return true;
    }

    private List<String> ids() {
        List<String> r = new ArrayList<>();
        for (Pkt k : out) r.add("0x" + Integer.toHexString(k.id()));
        return r;
    }

    private void send(ByteBuf f) { ch.writeInbound(f); }

    private <E extends org.domi.furnace.api.event.Event> void on(Class<E> type, Consumer<? super E> h) {
        host.eventsImpl().subscribe(plugin, type, h);
    }

    private <T> T at(java.util.function.Function<Region, T> f) throws Exception {
        return core.world().submitAtChunk(C00, f).get(30, TimeUnit.SECONDS);
    }

    private int blockAt(int x, int y, int z) throws Exception {
        return at(r -> r.level().getBlockState(new Pos(x, y, z)));
    }

    /** container_set_slot 본문: 창 id(byte), 상태(VarInt), 칸(short), 개수(VarInt), 아이템(VarInt). */
    private record Slot(int container, int slot, int count, int item) {}

    private static Slot slotOf(Pkt k) {
        ByteBuf b = k.buf();
        int c = b.readByte();
        Types.readVarInt(b);
        int s = b.readShort();
        int n = Types.readVarInt(b);
        int item = n > 0 ? Types.readVarInt(b) : 0;
        return new Slot(c, s, n, item);
    }

    private static boolean setSlot(Pkt k, int container, int slot, int count) {
        Slot s = slotOf(k);
        return s.container() == container && s.slot() == slot && s.count() == count;
    }

    /** set_player_inventory: 칸 번호, 아이템(개수가 앞). */
    private static boolean handSlot(Pkt k, int slot, int count) {
        ByteBuf b = k.buf();
        return Types.readVarInt(b) == slot && Types.readVarInt(b) == count;
    }

    private static int handItem(Pkt k) {
        ByteBuf b = k.buf();
        Types.readVarInt(b);
        return Types.readVarInt(b) > 0 ? Types.readVarInt(b) : 0;
    }

    private static int[] blockUpdateAt(Pkt k) {
        ByteBuf b = k.buf();
        int[] pos = Types.readBlockPos(b);
        return new int[] {pos[0], pos[1], pos[2], Types.readVarInt(b)};
    }

    private static boolean blockUpdateIs(Pkt k, int x, int y, int z, int state) {
        int[] u = blockUpdateAt(k);
        return u[0] == x && u[1] == y && u[2] == z && u[3] == state;
    }

    private void give(int windowSlot, String item, int n) {
        p.inventory().set(windowSlot, B.stack(item, n));
    }

    private int count(int windowSlot) { return p.inventory().get(windowSlot).count(); }

    private void useItemOn(int hand, int x, int y, int z, int face, int seq) {
        send(frame(org.domi.furnace.server.net.protocol.PacketIds.PLAY_SERVERBOUND_USE_ITEM_ON, b -> {
            Types.writeVarInt(b, hand);
            Types.writeBlockPos(b, x, y, z);
            Types.writeVarInt(b, face);
            b.writeFloat(0.5f); b.writeFloat(1.0f); b.writeFloat(0.5f);
            b.writeBoolean(false); b.writeBoolean(false);   // 블록 안, 월드 경계
            Types.writeVarInt(b, seq);
        }));
    }

    private void useItem(int hand, int seq) {
        send(frame(org.domi.furnace.server.net.protocol.PacketIds.PLAY_SERVERBOUND_USE_ITEM, b -> { Types.writeVarInt(b, hand); Types.writeVarInt(b, seq); b.writeFloat(p.yaw()); b.writeFloat(p.pitch()); }));
    }

    private void playerAction(int status, int x, int y, int z, int face, int seq) {
        send(frame(org.domi.furnace.server.net.protocol.PacketIds.PLAY_SERVERBOUND_PLAYER_ACTION, b -> { Types.writeVarInt(b, status); Types.writeBlockPos(b, x, y, z); b.writeByte(face); Types.writeVarInt(b, seq); }));
    }

    private static final int HOT0 = 36;   // 창 칸 36 = 단축 칸 0 = Inventory 번호 0

    // ------------------------------------------------------------------ 블록 설치

    @Test
    void blockPlaceCancelKeepsWorldAndResendsHandAndBlock() throws Exception {
        List<String> log = new java.util.concurrent.CopyOnWriteArrayList<>();
        on(BlockPlaceEvent.class, e -> { log.add(e.placedType()); e.setCancelled(true); });
        give(HOT0, "minecraft:stone", 5);
        useItemOn(0, gx, GY, gz, 1, 7);
        await(BlockChangedAck.ID, k -> true, "block_changed_ack");
        Pkt hand = await(org.domi.furnace.server.net.protocol.play.SetPlayerInventory.ID, k -> handSlot(k, 0, 5), "손 칸(-2, 0번) 5개로 되돌림");
        assertEquals(B.stack("minecraft:stone", 5).itemId(), handItem(hand));
        await(BlockUpdate.ID, k -> blockUpdateIs(k, gx, GY + 1, gz, AIR), "설치하려던 칸을 공기로");
        assertEquals(AIR, blockAt(gx, GY + 1, gz), "취소하면 블록이 놓이지 않는다");
        assertEquals(5, count(HOT0), "취소하면 아이템이 줄지 않는다");
        assertEquals(List.of("minecraft:stone"), log);
    }

    @Test
    void blockCanBuildCanRefusePlacement() throws Exception {
        List<String> log = new java.util.concurrent.CopyOnWriteArrayList<>();
        on(BlockCanBuildEvent.class, e -> { log.add(e.data().type() + "|" + e.isBuildable() + "|" + e.offHand()); e.setBuildable(false); });
        give(HOT0, "minecraft:stone", 5);
        useItemOn(0, gx, GY, gz, 1, 7);
        await(BlockChangedAck.ID, k -> true, "ack");
        assertEquals(AIR, blockAt(gx, GY + 1, gz), "못 놓는다고 하면 놓이지 않는다");
        assertEquals(5, count(HOT0));
        assertEquals(List.of("minecraft:stone|true|false"), log);
    }

    @Test
    void shearingAPumpkinCanBeCancelledOrDropSomethingElse() throws Exception {
        var cancel = new java.util.concurrent.atomic.AtomicBoolean(true);
        List<String> log = new java.util.concurrent.CopyOnWriteArrayList<>();
        on(org.domi.furnace.api.event.block.PlayerShearBlockEvent.class, e -> {
            log.add(e.item().type() + "|" + e.drops().get(0).type() + "x" + e.drops().get(0).amount());
            e.setCancelled(cancel.get());
            e.setDrops(List.of());
        });
        give(HOT0, "minecraft:pumpkin", 1);
        useItemOn(0, gx, GY, gz, 1, 7);
        await(BlockChangedAck.ID, k -> true, "ack");
        give(HOT0, "minecraft:shears", 1);
        useItemOn(0, gx, GY + 1, gz, 4, 8);
        await(BlockChangedAck.ID, k -> true, "ack 2");
        assertEquals(B.defaultState("minecraft:pumpkin"), blockAt(gx, GY + 1, gz), "취소하면 그대로");
        cancel.set(false);
        useItemOn(0, gx, GY + 1, gz, 4, 9);
        await(BlockChangedAck.ID, k -> true, "ack 3");
        assertTrue(blockAt(gx, GY + 1, gz) != B.defaultState("minecraft:pumpkin"), "깎인다");
        assertEquals(List.of("minecraft:shears|minecraft:pumpkin_seedsx4", "minecraft:shears|minecraft:pumpkin_seedsx4"), log);
    }

    @Test
    void blockPlaceWithoutCancelStillConsumes() throws Exception {
        give(HOT0, "minecraft:stone", 5);
        useItemOn(0, gx, GY, gz, 1, 7);
        await(BlockChangedAck.ID, k -> true, "ack");
        assertEquals(B.defaultState("minecraft:stone"), blockAt(gx, GY + 1, gz));
        assertEquals(4, count(HOT0));
    }

    @Test
    void blockPlaceEventCarriesPlacedStateReplacedBlockItemAndHand() throws Exception {
        List<String> log = new java.util.concurrent.CopyOnWriteArrayList<>();
        on(BlockPlaceEvent.class, e -> log.add(e.placedData().type() + "|" + e.replacedData().type() + "|" + e.item().type() + "x" + e.item().amount()
                + "|" + e.isMainHand() + "|" + e.against().y()));
        give(HOT0, "minecraft:stone", 5);
        useItemOn(0, gx, GY, gz, 1, 7);
        await(BlockChangedAck.ID, k -> true, "ack");
        assertEquals(List.of("minecraft:stone|minecraft:air|minecraft:stonex5|true|" + GY), log, "놓일 상태·교체될 블록·손 아이템·손·맞닿은 칸");
        // 왼손(오프핸드 칸 45)으로 놓으면 손이 거짓이다
        log.clear();
        give(45, "minecraft:dirt", 3);
        useItemOn(1, gx, GY, gz + 1, 1, 8);   // 이미 stone 이 놓인 칸이 아닌 옆 바닥 윗면
        await(BlockChangedAck.ID, k -> true, "ack 2");
        assertEquals(1, log.size(), log.toString());
        assertTrue(log.get(0).startsWith("minecraft:dirt|") && log.get(0).contains("dirtx3|false|"), log.get(0));
    }

    @Test
    void dropEventCarriesTheNotYetSpawnedItemEntity() throws Exception {
        give(HOT0, "minecraft:stick", 3);
        List<String> log = new java.util.concurrent.CopyOnWriteArrayList<>();
        on(PlayerDropItemEvent.class, e -> {
            var it = e.entity();
            log.add(it.type() + "|" + it.droppedItem().type() + "x" + it.droppedItem().amount() + "|" + it.pickupDelay() + "|" + e.item().amount());
        });
        playerAction(4, 0, 0, 0, 0, 0);   // DROP_ITEM(Q)
        until(() -> !log.isEmpty(), "드롭 이벤트");
        assertEquals(List.of("minecraft:item|minecraft:stickx1|40|1"), log, "이벤트가 던질 아이템 엔티티(줍기 지연 40)를 보인다");
        until(() -> {
            try {
                return !at(r -> r.level().getEntities(null, new org.domi.furnace.server.entity.AABB(p.x() - 5, p.y() - 5, p.z() - 5, p.x() + 5, p.y() + 5, p.z() + 5),
                        e -> e instanceof ItemEntity)).isEmpty();
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        }, "허용하면 그 엔티티가 월드에 들어간다");
        assertEquals(2, count(HOT0));
    }

    // ------------------------------------------------------------------ 도우미(조건 기다리기)

    /** 조건이 참이 될 때까지 region 을 돌리며 기다린다(최대 10초). */
    private void until(java.util.function.BooleanSupplier cond, String what) throws Exception {
        long deadline = System.nanoTime() + 10_000_000_000L;
        while (!cond.getAsBoolean()) {
            if (System.nanoTime() > deadline) fail("조건이 안 맞았다: " + what + " / 나간 것: " + ids());
            tick(1);
            drain();
        }
    }

    private static final java.util.List<String> NONE = java.util.List.of();

    private ItemStack inv(int windowSlot) { return p.inventory().get(windowSlot); }

    // ------------------------------------------------------------------ 블록 부수기·왼쪽 클릭

    @Test
    void blockBreakCancelKeepsBlockAndResendsIt() throws Exception {
        p.vitals().setGameMode(GameMode.CREATIVE);
        List<String> log = new java.util.concurrent.CopyOnWriteArrayList<>();
        on(BlockBreakEvent.class, e -> { log.add(e.blockType()); e.setCancelled(true); });
        int ground = blockAt(gx, GY, gz);
        drain();
        out.clear();
        playerAction(0, gx, GY, gz, 1, 3);   // START_DESTROY_BLOCK — 창조 모드는 한 번에 부순다
        await(BlockUpdate.ID, k -> blockUpdateIs(k, gx, GY, gz, ground), "부수려던 블록을 원래 상태로");
        assertEquals(ground, blockAt(gx, GY, gz), "취소하면 블록이 그대로");
        assertEquals(1, log.size());
    }

    @Test
    void blockBreakCancelResendsBlockEntityToo() throws Exception {
        p.vitals().setGameMode(GameMode.CREATIVE);
        int sign = B.defaultState("minecraft:oak_sign");
        at(r -> { r.level().setBlock(new Pos(gx, GY + 1, gz), sign, 3); return null; });
        assertTrue(at(r -> (Object) r.level().getBlockEntity(new Pos(gx, GY + 1, gz)) != null).booleanValue(), "표지판 블록 엔티티");
        on(BlockBreakEvent.class, e -> e.setCancelled(true));
        tick(2);
        drain();
        out.clear();
        playerAction(0, gx, GY + 1, gz, 1, 3);
        await(BlockUpdate.ID, k -> blockUpdateIs(k, gx, GY + 1, gz, sign), "표지판 상태 재전송");
        await(org.domi.furnace.server.net.protocol.play.BlockEntityDataPacket.ID, k -> true, "표지판 블록 엔티티 재전송");
        assertEquals(sign, blockAt(gx, GY + 1, gz));
    }

    @Test
    void leftClickBlockCancelResendsBlock() throws Exception {
        p.vitals().setGameMode(GameMode.CREATIVE);
        on(PlayerInteractEvent.class, e -> { if (e.action().isLeftClick()) e.setCancelled(true); });
        int ground = blockAt(gx, GY, gz);
        drain();
        out.clear();
        playerAction(0, gx, GY, gz, 1, 3);
        await(BlockUpdate.ID, k -> blockUpdateIs(k, gx, GY, gz, ground), "왼쪽 클릭 취소 → 블록 재전송");
        assertEquals(ground, blockAt(gx, GY, gz));
    }

    // ------------------------------------------------------------------ 오른쪽 클릭

    @Test
    void interactAirCancelResendsHand() throws Exception {
        give(HOT0, "minecraft:stone", 5);
        List<String> log = new java.util.concurrent.CopyOnWriteArrayList<>();
        on(PlayerInteractEvent.class, e -> { log.add(e.action().name()); e.setCancelled(true); });
        useItem(0, 4);
        await(org.domi.furnace.server.net.protocol.play.SetPlayerInventory.ID, k -> handSlot(k, 0, 5), "손 칸 재전송");
        assertEquals(List.of("RIGHT_CLICK_AIR"), log);
        assertEquals(5, count(HOT0));
    }

    @Test
    void interactBlockCancelResendsHandAndBothBlocks() throws Exception {
        give(HOT0, "minecraft:stone", 5);
        on(PlayerInteractEvent.class, e -> { if (e.action().isRightClick()) e.setCancelled(true); });
        int ground = blockAt(gx, GY, gz);
        useItemOn(0, gx, GY, gz, 1, 9);
        await(org.domi.furnace.server.net.protocol.play.SetPlayerInventory.ID, k -> handSlot(k, 0, 5), "손 칸 재전송");
        await(BlockUpdate.ID, k -> blockUpdateIs(k, gx, GY, gz, ground), "눌린 블록 재전송");
        await(BlockUpdate.ID, k -> blockUpdateIs(k, gx, GY + 1, gz, AIR), "면 너머 칸 재전송");
        assertEquals(AIR, blockAt(gx, GY + 1, gz));
        assertEquals(5, count(HOT0));
    }

    @Test
    void interactEntityCancelResendsHandAndDoesNothing() throws Exception {
        give(HOT0, "minecraft:wheat", 4);
        Cow[] cow = new Cow[1];
        int eid = at(r -> {
            var l = r.level();
            cow[0] = new Cow(l, l.nextEntityId());
            cow[0].moveTo(p.x() + 1.5, p.y(), p.z(), 0, 0);
            l.addFreshEntity(cow[0]);
            return cow[0].id();
        });
        List<String> log = new java.util.concurrent.CopyOnWriteArrayList<>();
        on(PlayerInteractEntityEvent.class, e -> { log.add(e.target().type()); e.setCancelled(true); });
        send(frame(org.domi.furnace.server.net.protocol.PacketIds.PLAY_SERVERBOUND_INTERACT, b -> { Types.writeVarInt(b, eid); Types.writeVarInt(b, 0); Types.writeVarInt(b, 0); b.writeBoolean(false); }));
        await(org.domi.furnace.server.net.protocol.play.SetPlayerInventory.ID, k -> handSlot(k, 0, 4), "손 칸 재전송");
        assertEquals(List.of("minecraft:cow"), log);
        assertEquals(4, count(HOT0), "취소하면 밀을 먹이지 않는다");
        assertEquals(0, (int) at(r -> cow[0].inLoveTime()), "사랑 상태가 되지 않는다");
    }

    private <E extends org.domi.furnace.server.entity.Entity> E beside(java.util.function.Function<org.domi.furnace.server.block.ChunkLevel, E> make) throws Exception {
        return at(r -> {
            E e = make.apply(r.level());
            e.moveTo(p.x() + 1.5, p.y(), p.z(), 0, 0);
            r.level().addFreshEntity(e);
            return e;
        });
    }

    private void interact(org.domi.furnace.server.entity.Entity e, int action) {
        send(frame(org.domi.furnace.server.net.protocol.PacketIds.PLAY_SERVERBOUND_INTERACT, b -> {
            Types.writeVarInt(b, e.id());
            Types.writeVarInt(b, action);
            if (action != 1) Types.writeVarInt(b, 0);
            b.writeBoolean(false);
        }));
    }

    /** 바닐라 handleInteract: 이 월드에서 꺼진 기능의 아이템을 들면 때리지도, 상호작용하지도 않는다. */
    @Test
    void disabledItemInHandDoesNothingToAnEntity() throws Exception {
        Cow cow = beside(l -> new Cow(l, l.nextEntityId()));
        List<String> log = new java.util.concurrent.CopyOnWriteArrayList<>();
        on(PlayerInteractEntityEvent.class, e -> log.add(e.target().type()));
        Float full = at(r -> cow.health());
        give(HOT0, "minecraft:pale_oak_planks", 1);
        interact(cow, 0);
        interact(cow, 1);
        tick(3);
        assertEquals(List.of(), log);
        assertEquals(full, at(r -> cow.health()));
        give(HOT0, "minecraft:oak_planks", 1);
        interact(cow, 0);
        interact(cow, 1);
        until(() -> log.size() == 1 && cow.health() < full, "켜진 아이템이면 상호작용하고 때린다");
    }

    /** Mob.checkAndHandleImportantInteractions 의 스폰 알은 SUCCESS_SERVER — 본인에게도 휘두르기가 간다. */
    @Test
    void spawnEggOnTheSameMobSwingsForTheClicker() throws Exception {
        Cow cow = beside(l -> new Cow(l, l.nextEntityId()));
        give(HOT0, "minecraft:cow_spawn_egg", 2);
        tick(2);
        drain();
        out.clear();
        interact(cow, 0);
        await(org.domi.furnace.server.net.protocol.PacketIds.PLAY_CLIENTBOUND_ANIMATE, k -> Types.readVarInt(k.buf()) == p.id(), "본인 휘두르기");
        assertEquals(1, count(HOT0));
    }

    /** 바닐라 onAttack: 떨어진 아이템을 때렸다는 패킷은 연결을 끊는다. */
    @Test
    void attackingADroppedItemDisconnects() throws Exception {
        List<Object> causes = new java.util.concurrent.CopyOnWriteArrayList<>();
        on(org.domi.furnace.api.event.player.PlayerKickEvent.class, e -> causes.add(e.cause()));
        ItemEntity item = at(r -> {
            var e = new ItemEntity(r.level(), r.level().nextEntityId(), p.x() + 1.5, p.y(), p.z(), B.stack("minecraft:stone", 1));
            e.setPickUpDelay(200);
            r.level().addFreshEntity(e);
            return e;
        });
        interact(item, 1);
        until(() -> !causes.isEmpty(), "끊기");
        assertEquals(List.of(org.domi.furnace.api.event.player.PlayerKickEvent.Cause.INVALID_ENTITY_ATTACKED), causes);
    }

    /** ServerPlayerGameMode.useItem 의 끝: 손의 스택이 갈리면 칸 하나씩이 아니라 인벤토리 전체를 보낸다. 쓰기 시작한 것(먹기)은 보내지 않는다. */
    @Test
    void useThatChangesTheHandSendsTheWholeInventory() throws Exception {
        give(HOT0, "minecraft:elytra", 1);
        tick(2);
        drain();
        out.clear();
        useItem(0, 41);
        until(() -> count(6) == 1 && count(HOT0) == 0, "겉날개 입기");
        await(ContainerSetContent.ID, k -> k.buf().readByte() == 0, "인벤토리 전체");
        assertTrue(none(ContainerSetSlot.ID, k -> setSlot(k, 0, 6, 1)), "흉갑 칸을 따로 보내지 않는다");
        give(HOT0, "minecraft:golden_apple", 2);
        tick(2);
        drain();
        out.clear();
        useItem(0, 42);
        until(() -> p.usingHand == 0, "먹기 시작");
        assertTrue(none(ContainerSetContent.ID, k -> true), "쓰는 중이면 보내지 않는다");
    }

    /** handleUseItem 은 무엇을 쓰든 보낸 시선으로 먼저 돌린다(먹기·방패도). */
    @Test
    void useItemTurnsThePlayerFirst() throws Exception {
        int seq = 50;
        for (String item : List.of("minecraft:golden_apple", "minecraft:shield")) {
            give(HOT0, item, 1);
            float yaw = seq, pitch = seq - 40;
            int n = seq++;
            send(frame(org.domi.furnace.server.net.protocol.PacketIds.PLAY_SERVERBOUND_USE_ITEM, b -> { Types.writeVarInt(b, 0); Types.writeVarInt(b, n); b.writeFloat(yaw); b.writeFloat(pitch); }));
            until(() -> p.usingHand == 0, item + " 쓰기 시작");
            assertEquals(yaw, p.yaw());
            assertEquals(pitch, p.pitch());
            p.stopUsingItem();
        }
    }

    /** 크리에이티브는 useOn·interactOn 이 줄인 손 스택의 개수를 되돌린다: 하나뿐인 스폰 알·끈이 없어지지 않는다. */
    @Test
    void creativeKeepsLastItem() throws Exception {
        p.vitals().setGameMode(GameMode.CREATIVE);
        for (int hand = 0; hand < 2; hand++) {
            int h = hand, slot = hand == 0 ? HOT0 : 45;
            give(HOT0, "minecraft:air", 0);
            give(slot, "minecraft:pig_spawn_egg", 1);
            useItemOn(h, gx, GY, gz, 1, 20 + h);
            until(() -> entities("minecraft:pig") == h + 1, "돼지 소환");
            assertEquals(1, count(slot), "알이 남는다(손 " + h + ")");
        }
        give(45, "minecraft:air", 0);
        give(HOT0, "minecraft:lead", 1);
        var cow = at(r -> {
            var c = new Cow(r.level(), r.level().nextEntityId());
            c.moveTo(p.x() + 1.5, p.y(), p.z(), 0, 0);
            r.level().addFreshEntity(c);
            return c;
        });
        send(frame(org.domi.furnace.server.net.protocol.PacketIds.PLAY_SERVERBOUND_INTERACT, b -> { Types.writeVarInt(b, cow.id()); Types.writeVarInt(b, 0); Types.writeVarInt(b, 0); b.writeBoolean(false); }));
        until(cow::isLeashed, "끈 묶기");
        tick(1);
        assertEquals(1, count(HOT0), "끈이 남는다");
    }

    private long entities(String type) {
        try {
            return at(r -> r.level().entities().tickSnapshot().stream().filter(e -> e.typeName().equals(type)).count());
        } catch (Exception e) {
            throw new AssertionError(e);
        }
    }

    private void interactAt(int eid, float x, float y, float z) {
        send(frame(org.domi.furnace.server.net.protocol.PacketIds.PLAY_SERVERBOUND_INTERACT, b -> { Types.writeVarInt(b, eid); Types.writeVarInt(b, 2); b.writeFloat(x); b.writeFloat(y); b.writeFloat(z); Types.writeVarInt(b, 0); b.writeBoolean(false); }));
    }

    /** 열매 따기와 몹 담기는 클라이언트가 먼저 그린다: 막으면 덤불·손 칸·물고기를 다시 보낸다. */
    @Test
    void harvestAndBucketCancelResend() throws Exception {
        on(org.domi.furnace.api.event.player.PlayerHarvestBlockEvent.class, e -> e.setCancelled(true));
        on(org.domi.furnace.api.event.player.PlayerBucketEntityEvent.class, e -> e.setCancelled(true));
        int bush = B.prop("age").withInt(B.defaultState("minecraft:sweet_berry_bush"), 3);
        at(r -> r.level().setBlock(new Pos(gx, GY + 1, gz), bush, 2));
        drain();
        out.clear();
        useItemOn(0, gx, GY + 1, gz, 1, 9);
        await(BlockUpdate.ID, k -> blockUpdateIs(k, gx, GY + 1, gz, bush), "덤불 재전송");
        assertEquals(bush, blockAt(gx, GY + 1, gz));

        give(HOT0, "minecraft:water_bucket", 1);
        var cod = at(r -> {
            var c = new org.domi.furnace.server.entity.Cod(r.level(), r.level().nextEntityId());
            c.moveTo(p.x() + 1.5, p.y(), p.z(), 0, 0);
            r.level().addFreshEntity(c);
            return c;
        });
        tick(2);
        drain();
        out.clear();
        send(frame(org.domi.furnace.server.net.protocol.PacketIds.PLAY_SERVERBOUND_INTERACT, b -> { Types.writeVarInt(b, cod.id()); Types.writeVarInt(b, 0); Types.writeVarInt(b, 0); b.writeBoolean(false); }));
        await(ContainerSetContent.ID, k -> true, "창 재전송");
        await(org.domi.furnace.server.net.protocol.play.AddEntity.ID, k -> Types.readVarInt(k.buf()) == cod.id(), "물고기 재전송");
        assertFalse(cod.isRemoved());
    }

    /** Paper: 서버에 없는 번호는 거리를 재지 않고 알린다. 서버에 있는 번호는 알리지 않는다. */
    @Test
    void unknownEntityClicksAreReported() throws Exception {
        List<String> log = new java.util.concurrent.CopyOnWriteArrayList<>();
        on(org.domi.furnace.api.event.player.PlayerUseUnknownEntityEvent.class, e -> log.add(e.entityId() + " " + e.attack() + " " + e.hand() + " "
                + (e.clickedPosition() == null ? "-" : e.clickedPosition().y())));
        int known = at(r -> {
            var c = new Cow(r.level(), r.level().nextEntityId());
            c.moveTo(p.x() + 1.5, p.y(), p.z(), 0, 0);
            r.level().addFreshEntity(c);
            return c.id();
        });
        interactAt(known, 0, 0.5F, 0);
        interactAt(987654, 0, 0.5F, 0);
        send(frame(org.domi.furnace.server.net.protocol.PacketIds.PLAY_SERVERBOUND_INTERACT, b -> { Types.writeVarInt(b, 987654); Types.writeVarInt(b, 0); Types.writeVarInt(b, 1); b.writeBoolean(false); }));
        send(frame(org.domi.furnace.server.net.protocol.PacketIds.PLAY_SERVERBOUND_INTERACT, b -> { Types.writeVarInt(b, 987654); Types.writeVarInt(b, 1); b.writeBoolean(false); }));
        waitFor(log, 3);
        assertEquals(List.of("987654 false MAIN_HAND 0.5", "987654 false OFF_HAND -", "987654 true MAIN_HAND -"), log);
    }

    private void waitFor(List<String> log, int n) throws Exception {
        for (int i = 0; i < 200 && log.size() < n; i++) {
            tick(1);
            drain();
            Thread.sleep(10);
        }
    }

    @Test
    void recipeBookClickAndSettingsReachPlugins() throws Exception {
        List<String> log = new java.util.concurrent.CopyOnWriteArrayList<>();
        on(org.domi.furnace.api.event.player.PlayerRecipeBookClickEvent.class, e -> {
            log.add(e.recipe() + " " + e.makeAll());
            e.setCancelled(true);
        });
        on(org.domi.furnace.api.event.player.PlayerRecipeBookSettingsChangeEvent.class, e -> log.add(e.book() + " " + e.open() + " " + e.filtering() + " " + p.recipeBook().isOpen(1)));
        int place = org.domi.furnace.server.net.protocol.PacketIds.PLAY_SERVERBOUND_PLACE_RECIPE;
        // 조합법 책은 표시 번호로 고르므로 조합법 데이터가 있어야 한다
        var vanilla = java.nio.file.Path.of("../tools/vanilla-data/server-" + GameVersion.MINECRAFT);
        org.junit.jupiter.api.Assumptions.assumeTrue(java.nio.file.Files.isDirectory(vanilla.resolve("data/minecraft/recipe")), "로컬 바닐라 데이터 없음");
        var packs = org.domi.furnace.server.data.DataPackManager.start(vanilla, tmp, org.domi.furnace.server.world.storage.LevelData.create("world", 1L, true, false,
                org.domi.furnace.server.world.GameMode.SURVIVAL, false, org.domi.furnace.server.world.Difficulty.EASY, List.of("vanilla"), List.of()),
                org.domi.furnace.server.net.registry.RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt"), true, List.of("vanilla"), List.of());
        opened.add(packs);
        core.dataPacks(packs);
        var stick = org.domi.furnace.server.data.ResourceId.parse("minecraft:stick");
        p.recipeBook().addRecipes(List.of(stick), core.recipes());
        int display = core.recipes().displayOf(stick).id();
        send(frame(place, b -> { Types.writeVarInt(b, 9); Types.writeVarInt(b, display); b.writeBoolean(true); }));   // 열린 창이 아니면 묻지 않는다
        send(frame(place, b -> { Types.writeVarInt(b, 0); Types.writeVarInt(b, display); b.writeBoolean(true); }));
        send(frame(org.domi.furnace.server.net.protocol.PacketIds.PLAY_SERVERBOUND_RECIPE_BOOK_CHANGE_SETTINGS, b -> { Types.writeVarInt(b, 1); b.writeBoolean(true); b.writeBoolean(false); }));
        waitFor(log, 2);
        assertEquals(List.of("minecraft:stick true", "FURNACE true false false"), log, "설정은 바뀌기 직전에 알린다");
        assertTrue(p.recipeBook().isOpen(1));
    }

    /** 갑옷 거치대는 INTERACT_AT 으로만 만진다: 지점 클릭 취소도, 장비 바꾸기 취소도 거치대와 손을 그대로 둔다(Paper PlayerInteractAtEntityEvent·PlayerArmorStandManipulateEvent). */
    @Test
    void interactAtAndArmorStandCancelLeaveTheStandAlone() throws Exception {
        give(HOT0, "minecraft:diamond_helmet", 1);
        var stand = new org.domi.furnace.server.entity.ArmorStand[1];
        int eid = at(r -> {
            var l = r.level();
            stand[0] = new org.domi.furnace.server.entity.ArmorStand(l, l.nextEntityId());
            stand[0].moveTo(p.x() + 1.5, p.y(), p.z(), 0, 0);
            l.addFreshEntity(stand[0]);
            return stand[0].id();
        });
        List<String> log = new java.util.concurrent.CopyOnWriteArrayList<>();
        boolean[] stop = {true, true};
        on(org.domi.furnace.api.event.player.PlayerInteractAtEntityEvent.class, e -> { log.add("at " + e.target().type() + " " + Math.round(e.position().y() * 10)); e.setCancelled(stop[0]); });
        on(org.domi.furnace.api.event.player.PlayerArmorStandManipulateEvent.class, e -> { log.add("stand " + e.playerItem().type() + " " + e.slot()); e.setCancelled(stop[1]); });
        interactAt(eid, 0, 1.6f, 0);
        until(() -> log.size() == 1, "지점 클릭 " + log);
        tick(1);
        assertEquals(List.of("at minecraft:armor_stand 16"), log);
        assertEquals(1, count(HOT0));
        stop[0] = false;
        interactAt(eid, 0, 1.6f, 0);
        until(() -> log.size() == 3, "장비 바꾸기 " + log);
        tick(1);
        assertEquals("stand minecraft:diamond_helmet HEAD", log.get(2));
        assertEquals(1, count(HOT0), "장비 바꾸기를 취소하면 투구가 손에 남는다");
        stop[1] = false;
        interactAt(eid, 0, 1.6f, 0);
        until(() -> count(HOT0) == 0, "허용하면 거치대가 쓴다");
    }

    private String under() throws Exception {
        return org.domi.furnace.server.block.Blocks.get().describe(blockAt((int) Math.floor(p.x()), GY + 1, (int) Math.floor(p.z())));
    }

    private void putUnder(String block) throws Exception {
        Pos at = new Pos((int) Math.floor(p.x()), GY + 1, (int) Math.floor(p.z()));
        at(r -> r.level().setBlock(at, B.defaultState(block), 2 | 16));
    }

    /** 바닐라 Entity.checkInsideBlocks 는 플레이어에게도 돈다: 압력판·철사 덫을 처음 밟으면 눌리고, 위더 장미는 시듦을 건다. Paper EntityInsideBlockEvent 를 취소하면 셋 다 없다. */
    @Test
    void playerPressesPlatesAndWiresUnlessInsideBlockIsCancelled() throws Exception {
        boolean[] stop = {true};
        List<String> log = new java.util.concurrent.CopyOnWriteArrayList<>();
        on(org.domi.furnace.api.event.entity.EntityInsideBlockEvent.class, e -> { log.add(e.block().toString()); e.setCancelled(stop[0]); });
        for (String block : new String[] {"minecraft:stone_pressure_plate", "minecraft:light_weighted_pressure_plate", "minecraft:tripwire", "minecraft:wither_rose"}) {
            stop[0] = true;
            log.clear();
            putUnder(block);
            String before = under();
            tick(2);
            assertFalse(log.isEmpty(), block);
            assertEquals(before, under(), block + ": 취소하면 그대로");
            assertFalse(p.vitals().hasEffect(org.domi.furnace.server.effect.MobEffect.WITHER));
            stop[0] = false;
            tick(1);
            if (block.endsWith("rose")) assertTrue(p.vitals().hasEffect(org.domi.furnace.server.effect.MobEffect.WITHER), block);
            else assertNotEquals(before, under(), block + ": 밟으면 눌린다");
        }
    }

    /** Paper EntityAddToWorldEvent·EntityRemoveFromWorldEvent: 플레이어도 나갈 때 빠진다. */
    @Test
    void playerLeavesTheWorldOnQuit() throws Exception {
        List<String> log = new java.util.concurrent.CopyOnWriteArrayList<>();
        on(org.domi.furnace.api.event.entity.EntityRemoveFromWorldEvent.class, e -> log.add("-" + e.entity().type() + " " + e.world()));
        on(org.domi.furnace.api.event.entity.EntityAddToWorldEvent.class, e -> log.add("+" + e.entity().type()));
        ch.close();
        until(() -> !log.isEmpty(), "퇴장 " + log);
        assertEquals(List.of("-minecraft:player minecraft:overworld"), log);
    }

    /** Paper PrePlayerAttackEntityEvent: 피해를 재기 전에 막는다. */
    @Test
    void preAttackCancelLeavesTheTargetUnhurt() throws Exception {
        var cow = new Cow[1];
        int eid = at(r -> {
            var l = r.level();
            cow[0] = new Cow(l, l.nextEntityId());
            cow[0].moveTo(p.x() + 1.5, p.y(), p.z(), 0, 0);
            l.addFreshEntity(cow[0]);
            return cow[0].id();
        });
        boolean[] stop = {true};
        List<Boolean> log = new java.util.concurrent.CopyOnWriteArrayList<>();
        on(org.domi.furnace.api.event.player.PrePlayerAttackEntityEvent.class, e -> { log.add(e.willAttack()); e.setCancelled(stop[0]); });
        float full = cow[0].health();
        send(frame(org.domi.furnace.server.net.protocol.PacketIds.PLAY_SERVERBOUND_INTERACT, b -> { Types.writeVarInt(b, eid); Types.writeVarInt(b, 1); b.writeBoolean(false); }));
        until(() -> log.size() == 1, "공격 전 이벤트");
        tick(1);
        assertEquals(List.of(true), log);
        assertEquals(full, cow[0].health());
        stop[0] = false;
        send(frame(org.domi.furnace.server.net.protocol.PacketIds.PLAY_SERVERBOUND_INTERACT, b -> { Types.writeVarInt(b, eid); Types.writeVarInt(b, 1); b.writeBoolean(false); }));
        until(() -> cow[0].health() < full, "허용하면 다친다");
    }

    /** Paper PlayerPickItemEvent: 취소하면 칸이 그대로, 바꾼 단축 칸으로 옮긴다. */
    @Test
    void pickItemCancelAndRedirect() throws Exception {
        Pos block = new Pos(gx, GY + 1, gz);
        at(r -> r.level().setBlock(block, B.defaultState("minecraft:diamond_block"), 3));
        give(9, "minecraft:diamond_block", 1);   // 창 칸 9 = 인벤토리 번호 9
        boolean[] stop = {true};
        List<String> log = new java.util.concurrent.CopyOnWriteArrayList<>();
        on(org.domi.furnace.api.event.player.PlayerPickItemEvent.class, e -> { log.add(e.targetSlot() + " " + e.sourceSlot()); e.targetSlot(4); e.setCancelled(stop[0]); });
        send(frame(org.domi.furnace.server.net.protocol.PacketIds.PLAY_SERVERBOUND_PICK_ITEM_FROM_BLOCK, b -> { Types.writeBlockPos(b, block.x(), block.y(), block.z()); b.writeBoolean(false); }));
        until(() -> log.size() == 1, "고르기 이벤트");
        tick(1);
        assertEquals(1, count(9));
        stop[0] = false;
        send(frame(org.domi.furnace.server.net.protocol.PacketIds.PLAY_SERVERBOUND_PICK_ITEM_FROM_BLOCK, b -> { Types.writeBlockPos(b, block.x(), block.y(), block.z()); b.writeBoolean(false); }));
        until(() -> count(40) == 1, "넷째 단축 칸으로");
        assertEquals(4, p.inventory().selected());
        assertEquals("0 9", log.getFirst());
    }

    /** Paper PlayerFlowerPotManipulateEvent·PlayerOpenSignEvent. */
    @Test
    void flowerPotAndSignCancelKeepThemAsTheyWere() throws Exception {
        Pos pot = new Pos(gx, GY + 1, gz);
        at(r -> r.level().setBlock(pot, B.defaultState("minecraft:flower_pot"), 3));
        give(HOT0, "minecraft:poppy", 1);
        boolean[] stop = {true};
        List<String> log = new java.util.concurrent.CopyOnWriteArrayList<>();
        on(org.domi.furnace.api.event.player.PlayerFlowerPotManipulateEvent.class, e -> { log.add(e.item().type() + " " + e.placing()); e.setCancelled(stop[0]); });
        on(org.domi.furnace.api.event.player.PlayerOpenSignEvent.class, e -> { log.add("sign " + e.front() + " " + e.cause()); e.setCancelled(stop[0]); });
        useItemOn(0, gx, GY + 1, gz, 1, 5);
        until(() -> log.size() == 1, "심기 " + log);
        tick(1);
        assertEquals("minecraft:poppy true", log.getFirst());
        assertEquals(B.defaultState("minecraft:flower_pot"), blockAt(gx, GY + 1, gz));
        assertEquals(1, count(HOT0));
        stop[0] = false;
        useItemOn(0, gx, GY + 1, gz, 1, 6);
        until(() -> count(HOT0) == 0, "허용하면 심는다");
        assertEquals(B.defaultState("minecraft:potted_poppy"), blockAt(gx, GY + 1, gz));
        stop[0] = true;
        log.clear();
        useItemOn(0, gx, GY + 1, gz, 1, 7);
        until(() -> log.size() == 1, "꺼내기 " + log);
        tick(1);
        assertEquals("minecraft:poppy false", log.getFirst());
        assertEquals(B.defaultState("minecraft:potted_poppy"), blockAt(gx, GY + 1, gz));

        log.clear();
        out.clear();
        at(r -> r.level().setBlock(pot, B.defaultState("minecraft:oak_sign"), 3));
        useItemOn(0, gx, GY + 1, gz, 1, 8);
        until(() -> log.size() == 1, "표지판 " + log);
        assertTrue(log.getFirst().endsWith("INTERACT"), log.toString());
        assertTrue(none(org.domi.furnace.server.net.protocol.play.OpenSignEditor.ID, k -> true), "취소하면 편집 화면이 안 열린다");
        stop[0] = false;
        useItemOn(0, gx, GY + 1, gz, 1, 9);
        await(org.domi.furnace.server.net.protocol.play.OpenSignEditor.ID, k -> true, "편집 화면");
    }

    /** Paper PlayerTrackEntityEvent: 취소하면 스폰 묶음을 보내지 않고, 사라질 때 PlayerUntrackEntityEvent 가 온다. */
    @Test
    void cancelledTrackHidesTheEntity() throws Exception {
        List<String> log = new java.util.concurrent.CopyOnWriteArrayList<>();
        on(org.domi.furnace.api.event.player.PlayerTrackEntityEvent.class, e -> { log.add("+" + e.entity().type()); e.setCancelled(true); });
        on(org.domi.furnace.api.event.player.PlayerUntrackEntityEvent.class, e -> log.add("-" + e.entity().type()));
        Cow[] cow = new Cow[1];
        out.clear();
        at(r -> {
            var l = r.level();
            cow[0] = new Cow(l, l.nextEntityId());
            cow[0].moveTo(p.x() + 1.5, p.y(), p.z(), 0, 0);
            l.addFreshEntity(cow[0]);
            return null;
        });
        until(() -> log.contains("+minecraft:cow"), "보기 시작 " + log);
        assertTrue(none(org.domi.furnace.server.net.protocol.play.AddEntity.ID, k -> true), "취소하면 스폰을 보내지 않는다");
        at(r -> { cow[0].discard(); return null; });
        until(() -> log.contains("-minecraft:cow"), "그만 보기 " + log);
    }

    // ------------------------------------------------------------------ 던지기·놓기로 엔티티를 만드는 아이템

    @Test
    void projectileLaunchCancelKeepsSnowballAndResendsHand() throws Exception {
        give(HOT0, "minecraft:snowball", 5);
        List<String> log = new java.util.concurrent.CopyOnWriteArrayList<>();
        on(ProjectileLaunchEvent.class, e -> { log.add(e.entity().type()); e.setCancelled(true); });
        useItem(0, 4);
        await(org.domi.furnace.server.net.protocol.play.SetPlayerInventory.ID, k -> handSlot(k, 0, 5), "눈덩이 5개로 되돌림");
        assertEquals(List.of("minecraft:snowball"), log);
        assertEquals(5, count(HOT0), "취소하면 눈덩이가 줄지 않는다");
    }

    @Test
    void entitySpawnCancelKeepsArmorStandItemAndResendsHand() throws Exception {
        give(HOT0, "minecraft:armor_stand", 3);
        on(EntitySpawnEvent.class, e -> e.setCancelled(true));
        useItemOn(0, gx, GY, gz, 1, 5);
        await(org.domi.furnace.server.net.protocol.play.SetPlayerInventory.ID, k -> handSlot(k, 0, 3), "거치대 3개로 되돌림");
        assertEquals(3, count(HOT0), "취소하면 아이템이 줄지 않는다");
    }

    @Test
    void entitySpawnCancelClearsFishingHook() throws Exception {
        give(HOT0, "minecraft:fishing_rod", 1);
        List<String> log = new java.util.concurrent.CopyOnWriteArrayList<>();
        on(EntitySpawnEvent.class, e -> { log.add(e.entity().type()); e.setCancelled(true); });
        useItem(0, 4);
        until(() -> !log.isEmpty(), "낚시찌 스폰 이벤트");
        assertNull(p.fishing, "취소된 낚시찌가 플레이어에게 남으면 다음 우클릭이 회수로 간다");
    }

    @Test
    void fishCastCancelThrowsNoHookAndLeavesRodAlone() throws Exception {
        give(HOT0, "minecraft:fishing_rod", 1);
        ItemStack before = p.inventory().get(HOT0);
        boolean[] cancel = {true};
        List<String> log = new java.util.concurrent.CopyOnWriteArrayList<>();
        on(PlayerFishEvent.class, e -> { log.add(e.state().name()); e.setCancelled(cancel[0]); });
        useItem(0, 4);
        until(() -> !log.isEmpty(), "낚시 이벤트");
        tick(3);
        assertEquals(List.of("FISHING"), log);
        assertNull(p.fishing, "취소하면 낚시찌가 연결되지 않는다");
        assertEquals(0, (int) at(r -> r.level().getEntities(null, new org.domi.furnace.server.entity.AABB(p.x() - 8, p.y() - 8, p.z() - 8, p.x() + 8, p.y() + 8, p.z() + 8),
                e -> e instanceof org.domi.furnace.server.entity.FishingHook).size()), "낚시찌 엔티티가 생기지 않는다");
        assertTrue(before.sameItemSameComponents(p.inventory().get(HOT0)), "낚싯대는 그대로");
        cancel[0] = false;   // 대조: 허용하면 던져진다
        useItem(0, 5);
        until(() -> p.fishing != null, "허용하면 낚시찌가 연결된다");
    }

    // ------------------------------------------------------------------ 책 편집

    @Test
    void editBookCancelLeavesBookAlone() throws Exception {
        give(HOT0, "minecraft:writable_book", 1);
        ItemStack before = p.inventory().get(HOT0);
        boolean[] cancel = {true};
        List<String> log = new java.util.concurrent.CopyOnWriteArrayList<>();
        on(PlayerEditBookEvent.class, e -> { log.add(e.pages().toString()); e.setCancelled(cancel[0]); });
        Runnable edit = () -> send(frame(org.domi.furnace.server.net.protocol.PacketIds.PLAY_SERVERBOUND_EDIT_BOOK, b -> { Types.writeVarInt(b, 0); Types.writeVarInt(b, 1); Types.writeString(b, "hello"); b.writeBoolean(false); }));
        edit.run();
        until(() -> !log.isEmpty(), "책 편집 이벤트");
        tick(3);
        assertTrue(before.sameItemSameComponents(p.inventory().get(HOT0)), "취소하면 책 내용이 그대로");
        cancel[0] = false;   // 대조: 허용하면 저장된다
        edit.run();
        until(() -> !before.sameItemSameComponents(p.inventory().get(HOT0)), "허용하면 책이 바뀐다");
    }

    // ------------------------------------------------------------------ 버리기

    @Test
    void dropOneCancelReturnsToHeldSlotAndResendsInventory() throws Exception {
        give(HOT0, "minecraft:stick", 3);
        List<Integer> log = new java.util.concurrent.CopyOnWriteArrayList<>();
        on(PlayerDropItemEvent.class, e -> { log.add(1); e.setCancelled(true); });
        playerAction(4, 0, 0, 0, 0, 0);   // DROP_ITEM(Q)
        until(() -> !log.isEmpty(), "드롭 이벤트");
        await(ContainerSetContent.ID, k -> true, "인벤토리 전체 재전송");
        assertEquals(3, count(HOT0), "취소하면 든 칸으로 돌아온다");
        assertEquals(0, (int) at(r -> r.level().getEntities(null, new org.domi.furnace.server.entity.AABB(p.x() - 5, p.y() - 5, p.z() - 5, p.x() + 5, p.y() + 5, p.z() + 5),
                e -> e instanceof ItemEntity).size()), "아이템 엔티티가 생기지 않는다");
    }

    @Test
    void dropAllCancelReturnsWholeStackToHeldSlot() throws Exception {
        give(HOT0, "minecraft:stick", 7);
        give(HOT0 + 1, "minecraft:stick", 7);
        List<Integer> log = new java.util.concurrent.CopyOnWriteArrayList<>();
        on(PlayerDropItemEvent.class, e -> { log.add(1); e.setCancelled(true); });
        playerAction(3, 0, 0, 0, 0, 0);   // DROP_ALL_ITEMS(Ctrl+Q)
        until(() -> !log.isEmpty(), "드롭 이벤트");
        await(ContainerSetContent.ID, k -> true, "인벤토리 전체 재전송");
        assertEquals(7, count(HOT0), "한 덩이가 통째로 든 칸에 돌아온다(옆 칸에 합쳐지지 않는다)");
        assertEquals(7, count(HOT0 + 1));
    }

    // ------------------------------------------------------------------ 창 클릭·단축 칸·손 바꾸기

    @Test
    void inventoryClickCancelResendsWholeMenu() throws Exception {
        give(HOT0, "minecraft:stone", 5);
        List<Integer> log = new java.util.concurrent.CopyOnWriteArrayList<>();
        on(InventoryClickEvent.class, e -> { log.add(e.slot()); e.setCancelled(true); });
        int state = p.inventoryMenu().getStateId();
        ItemStack stack = inv(HOT0);
        send(frame(org.domi.furnace.server.net.protocol.PacketIds.PLAY_SERVERBOUND_CONTAINER_CLICK, b -> {
            Types.writeVarInt(b, 0);
            Types.writeVarInt(b, state);
            b.writeShort(HOT0);
            b.writeByte(0);
            Types.writeVarInt(b, 0);   // PICKUP
            Types.writeVarInt(b, 1);
            b.writeShort(HOT0);
            org.domi.furnace.server.item.ItemStackCodecs.writeStack(b, ItemStack.EMPTY);   // 클라이언트 예측: 칸이 빔
            org.domi.furnace.server.item.ItemStackCodecs.writeStack(b, stack);             // 클라이언트 예측: 커서에 듦
        }));
        await(ContainerSetContent.ID, k -> true, "전체 내용(커서 포함) 재전송");
        assertEquals(List.of(HOT0), log);
        assertSame(stack, inv(HOT0), "취소하면 칸은 그대로");
    }

    @Test
    void itemHeldCancelResendsSelectedSlot() throws Exception {
        List<String> log = new java.util.concurrent.CopyOnWriteArrayList<>();
        on(PlayerItemHeldEvent.class, e -> { log.add(e.previousSlot() + ">" + e.newSlot()); e.setCancelled(true); });
        send(frame(org.domi.furnace.server.net.protocol.PacketIds.PLAY_SERVERBOUND_SET_CARRIED_ITEM, b -> b.writeShort(3)));
        await(SetHeldSlot.ID, k -> k.buf().readByte() == 0, "선택 칸 0 으로 되돌림");
        assertEquals(List.of("0>3"), log);
        assertEquals(0, p.inventory().selected());
    }

    @Test
    void swapHandsCancelLeavesBothHandsAlone() throws Exception {
        give(HOT0, "minecraft:stone", 2);
        give(45, "minecraft:stick", 1);
        ItemStack main = inv(HOT0), off = inv(45);
        List<Integer> log = new java.util.concurrent.CopyOnWriteArrayList<>();
        on(PlayerSwapHandItemsEvent.class, e -> { log.add(1); e.setCancelled(true); });
        playerAction(6, 0, 0, 0, 0, 0);
        until(() -> !log.isEmpty(), "손 바꾸기 이벤트");
        assertSame(main, inv(HOT0));
        assertSame(off, inv(45));
        // 클라이언트는 손 바꾸기를 먼저 해 보지 않는다(서버 응답을 기다림) — 되돌릴 것이 없다
    }

    // ------------------------------------------------------------------ 먹기

    @Test
    void consumeCancelKeepsFoodAndResendsHand() throws Exception {
        give(HOT0, "minecraft:golden_apple", 3);
        p.vitals().setFoodLevel(10);
        List<Integer> log = new java.util.concurrent.CopyOnWriteArrayList<>();
        on(PlayerItemConsumeEvent.class, e -> { log.add(1); e.setCancelled(true); });
        useItem(0, 4);
        until(() -> !log.isEmpty(), "먹기 이벤트(약 32틱)");
        await(ContainerSetContent.ID, k -> true, "인벤토리 전체 재전송");   // 1.21.3 Paper: updateInventory()
        assertEquals(3, count(HOT0));
        assertEquals(10, p.vitals().foodLevel(), "허기 상태가 바뀌지 않았다");
    }

    // ------------------------------------------------------------------ 웅크림·달리기·비행·이동

    @Test
    void toggleFlightCancelResendsAbilities() throws Exception {
        p.vitals().setGameMode(GameMode.CREATIVE);
        tick(2);
        drain();
        out.clear();
        List<Boolean> log = new java.util.concurrent.CopyOnWriteArrayList<>();
        on(PlayerToggleFlightEvent.class, e -> { log.add(e.isFlying()); e.setCancelled(true); });
        send(frame(org.domi.furnace.server.net.protocol.PacketIds.PLAY_SERVERBOUND_PLAYER_ABILITIES, b -> b.writeByte(0x02)));   // 비행 시작
        await(PlayerAbilities.ID, k -> true, "능력 재전송");
        assertEquals(List.of(true), log);
        assertFalse(p.vitals().isFlying(), "취소하면 날지 않는다");
    }

    @Test
    void toggleSneakAndSprintCancelKeepServerState() throws Exception {
        List<String> log = new java.util.concurrent.CopyOnWriteArrayList<>();
        on(PlayerToggleSneakEvent.class, e -> { log.add("sneak"); e.setCancelled(true); });
        on(PlayerToggleSprintEvent.class, e -> { log.add("sprint"); e.setCancelled(true); });
        send(frame(org.domi.furnace.server.net.protocol.PacketIds.PLAY_SERVERBOUND_PLAYER_COMMAND, b -> { Types.writeVarInt(b, p.entityId()); Types.writeVarInt(b, 0); Types.writeVarInt(b, 0); }));   // PRESS_SHIFT_KEY
        send(frame(org.domi.furnace.server.net.protocol.PacketIds.PLAY_SERVERBOUND_PLAYER_COMMAND, b -> { Types.writeVarInt(b, p.entityId()); Types.writeVarInt(b, 3); Types.writeVarInt(b, 0); }));   // START_SPRINTING
        until(() -> log.size() == 2, "두 이벤트");
        assertFalse(p.sneaking(), "취소하면 서버는 웅크리지 않은 것으로 둔다");
        assertFalse(p.sprinting());
        // 웅크림·달리기는 클라이언트가 직접 정하는 입력이라 되돌려 보낼 방법이 없다 — 계약서 "클라이언트 주도"
    }

    @Test
    void moveCancelTeleportsBackAndKeepsPosition() throws Exception {
        double x0 = p.x(), y0 = p.y(), z0 = p.z();
        List<Integer> log = new java.util.concurrent.CopyOnWriteArrayList<>();
        on(PlayerMoveEvent.class, e -> { log.add(1); e.setCancelled(true); });
        send(frame(org.domi.furnace.server.net.protocol.PacketIds.PLAY_SERVERBOUND_MOVE_PLAYER_POS, b -> { b.writeDouble(x0 + 0.4); b.writeDouble(y0); b.writeDouble(z0); b.writeBoolean(true); }));
        await(SyncPlayerPosition.ID, k -> true, "되돌림 텔레포트");
        tick(3);   // 되돌린 위치는 다음 틱에 반영된다
        assertEquals(List.of(1), log);
        assertEquals(x0, p.x(), 1e-9, "취소하면 서버 위치가 그대로");
    }

    // ------------------------------------------------------------------ 텔레포트·게임 모드(서버가 시작 — 클라이언트 예측 없음)

    @Test
    void teleportCancelSendsThePlayerBackToWhereItIs() throws Exception {
        double x0 = p.x();
        List<Integer> log = new java.util.concurrent.CopyOnWriteArrayList<>();
        on(org.domi.furnace.api.event.player.PlayerTeleportEvent.class, e -> { log.add(1); e.setCancelled(true); });
        at(r -> { p.teleportTo(x0 + 50, p.y(), p.z()); return null; });
        assertEquals(List.of(1), log);
        assertFalse(none(SyncPlayerPosition.ID, k -> true), "Paper: 취소하면 지금 자리로 보정 패킷이 간다");
        assertEquals(x0, p.x(), 1e-9);
    }

    @Test
    void gameModeChangeCancelKeepsMode() throws Exception {
        List<Integer> log = new java.util.concurrent.CopyOnWriteArrayList<>();
        on(org.domi.furnace.api.event.player.PlayerGameModeChangeEvent.class, e -> { log.add(1); e.setCancelled(true); });
        assertFalse(p.vitals().setGameMode(GameMode.CREATIVE));
        assertEquals(List.of(1), log);
        assertEquals(GameMode.SURVIVAL, p.gameMode());
    }

    @Test
    void cancelledGameModeCommandShowsTheCancelMessage() throws Exception {
        List<Object> seen = new java.util.concurrent.CopyOnWriteArrayList<>();
        on(org.domi.furnace.api.event.player.PlayerGameModeChangeEvent.class, e -> {
            seen.add(e.cause());
            seen.add(e.cancelMessage());
            e.setCancelled(true);
            e.setCancelMessage(org.domi.furnace.api.text.Text.text("stay"));
        });
        List<Object> said = new java.util.concurrent.CopyOnWriteArrayList<>();
        var cause = org.domi.furnace.api.event.player.PlayerGameModeChangeEvent.Cause.COMMAND;
        assertFalse(p.vitals().setGameMode(GameMode.CREATIVE, cause, said::add));
        assertEquals(List.of(cause, org.domi.furnace.api.text.Text.empty()), seen, "명령은 빈 글로 시작한다(Paper)");
        assertEquals(List.of(org.domi.furnace.api.text.Text.text("stay")), said);
        assertEquals(GameMode.SURVIVAL, p.gameMode());
    }

    @Test
    void spawnChangeCancelKeepsRespawnPoint() throws Exception {
        int[] before = p.vitals().respawnPos();
        List<String> log = new java.util.concurrent.CopyOnWriteArrayList<>();
        on(org.domi.furnace.api.event.player.PlayerSpawnChangeEvent.class, e -> log.add("change"));
        on(org.domi.furnace.api.event.player.PlayerSetSpawnEvent.class, e -> { log.add("set"); e.setCancelled(true); });
        assertFalse(p.vitals().setRespawnPosition("minecraft:overworld", new int[] {gx, GY + 1, gz}, 0f, true, false,
                org.domi.furnace.api.event.player.PlayerSetSpawnEvent.Cause.PLUGIN));
        assertEquals(List.of("change", "set"), log, "Paper: 바뀜 이벤트 먼저, 그다음 정함 이벤트");
        assertArrayEquals(before, p.vitals().respawnPos(), "취소하면 리스폰 지점이 그대로");
    }

    @Test
    void spawnChangeEventCancelKeepsRespawnPoint() throws Exception {
        int[] before = p.vitals().respawnPos();
        on(org.domi.furnace.api.event.player.PlayerSpawnChangeEvent.class, e -> e.setCancelled(true));
        List<Boolean> seen = new java.util.concurrent.CopyOnWriteArrayList<>();
        on(org.domi.furnace.api.event.player.PlayerSetSpawnEvent.class, e -> seen.add(e.isCancelled()));
        assertFalse(p.vitals().setRespawnPosition("minecraft:overworld", new int[] {gx, GY + 2, gz}, 0f, true, false,
                org.domi.furnace.api.event.player.PlayerSetSpawnEvent.Cause.PLUGIN));
        assertEquals(List.of(true), seen, "Paper: 앞 이벤트의 취소가 정함 이벤트에 옮겨 간다");
        assertArrayEquals(before, p.vitals().respawnPos());
    }

    // ------------------------------------------------------------------ 불 붙이기·창 열기·채팅·명령

    @Test
    void blockIgniteCancelKeepsFireOutAndResendsBlock() throws Exception {
        give(HOT0, "minecraft:flint_and_steel", 1);
        List<String> log = new java.util.concurrent.CopyOnWriteArrayList<>();
        on(org.domi.furnace.api.event.block.BlockIgniteEvent.class, e -> { log.add("ignite"); e.setCancelled(true); });
        useItemOn(0, gx, GY, gz, 1, 6);
        await(BlockChangedAck.ID, k -> true, "ack");
        await(BlockUpdate.ID, k -> blockUpdateIs(k, gx, GY + 1, gz, AIR), "불 자리를 공기로 되돌림");
        assertEquals(List.of("ignite"), log);
        assertEquals(AIR, blockAt(gx, GY + 1, gz), "취소하면 불이 붙지 않는다");
    }

    @Test
    void inventoryOpenCancelOpensNothing() throws Exception {
        int table = B.defaultState("minecraft:crafting_table");
        at(r -> { r.level().setBlock(new Pos(gx, GY + 1, gz), table, 3); return null; });
        List<String> log = new java.util.concurrent.CopyOnWriteArrayList<>();
        on(org.domi.furnace.api.event.inventory.InventoryOpenEvent.class, e -> { log.add("open"); e.setCancelled(true); });
        tick(2);
        drain();
        out.clear();
        useItemOn(0, gx, GY + 1, gz, 1, 8);
        until(() -> !log.isEmpty(), "창 열기 이벤트");
        assertTrue(none(org.domi.furnace.server.net.protocol.play.OpenScreen.ID, k -> true), "취소하면 창을 열라는 패킷이 나가지 않는다");
        assertSame(p.inventoryMenu(), p.containerMenu(), "취소하면 열린 창이 없다");
    }

    @Test
    void chestOpenFiresEventAndCancelOpensNothing() throws Exception {
        int chest = B.defaultState("minecraft:chest");
        at(r -> { r.level().setBlock(new Pos(gx, GY + 1, gz), chest, 3); return null; });
        List<String> log = new java.util.concurrent.CopyOnWriteArrayList<>();
        on(org.domi.furnace.api.event.inventory.InventoryOpenEvent.class, e -> { log.add(e.inventory().type()); e.setCancelled(true); });
        tick(2);
        drain();
        out.clear();
        useItemOn(0, gx, GY + 1, gz, 1, 8);
        until(() -> !log.isEmpty(), "상자 열기 이벤트(Paper ServerPlayer.openMenu)");
        assertTrue(none(org.domi.furnace.server.net.protocol.play.OpenScreen.ID, k -> true), "취소하면 창을 열라는 패킷이 나가지 않는다");
        assertSame(p.inventoryMenu(), p.containerMenu(), "취소하면 열린 창이 없다");
    }

    @Test
    void openTitleOverrideRenamesTheScreen() throws Exception {
        int chest = B.defaultState("minecraft:chest");
        at(r -> { r.level().setBlock(new Pos(gx, GY + 1, gz), chest, 3); return null; });
        on(org.domi.furnace.api.event.inventory.InventoryOpenEvent.class, e -> e.titleOverride(org.domi.furnace.api.text.Text.text("Renamed Box")));
        tick(2);
        drain();
        out.clear();
        useItemOn(0, gx, GY + 1, gz, 1, 8);
        await(org.domi.furnace.server.net.protocol.play.OpenScreen.ID,
                k -> new String(k.body(), java.nio.charset.StandardCharsets.UTF_8).contains("Renamed Box"), "덮어쓴 제목의 열기 패킷");
        assertTrue(p.containerMenu() != p.inventoryMenu(), "창이 열렸다");
    }

    @Test
    void tradeSelectCancelKeepsSelectionAndResendsWindow() throws Exception {
        var merchant = new org.domi.furnace.server.trade.PluginMerchant(org.domi.furnace.api.text.Text.text("Shop"));
        p.inventoryHost().openMerchant(merchant, org.domi.furnace.api.text.Text.text("Shop"), 1);
        until(() -> p.containerMenu() instanceof org.domi.furnace.server.menu.MerchantMenu, "거래 창 열림");
        List<Integer> log = new java.util.concurrent.CopyOnWriteArrayList<>();
        on(org.domi.furnace.api.event.inventory.TradeSelectEvent.class, e -> { log.add(e.index()); e.setCancelled(true); });
        drain();
        out.clear();
        send(frame(org.domi.furnace.server.net.protocol.PacketIds.PLAY_SERVERBOUND_SELECT_TRADE, b -> Types.writeVarInt(b, 1)));
        await(ContainerSetContent.ID, k -> true, "거래 창 전체 재전송");
        assertEquals(List.of(1), log);
        assertEquals(0, ((org.domi.furnace.server.menu.MerchantMenu) p.containerMenu()).tradeContainer().selectionHint(), "취소하면 고른 거래 번호가 그대로");
    }

    @Test
    void commandPreprocessCancelRunsNothing() throws Exception {
        List<String> log = new java.util.concurrent.CopyOnWriteArrayList<>();
        on(org.domi.furnace.api.event.player.PlayerCommandPreprocessEvent.class, e -> { log.add(e.message()); e.setCancelled(true); });
        send(frame(org.domi.furnace.server.net.protocol.PacketIds.PLAY_SERVERBOUND_CHAT_COMMAND, b -> Types.writeString(b, "me waves")));
        until(() -> !log.isEmpty(), "명령 사전 처리 이벤트");
        assertEquals(List.of("/me waves"), log);
        assertTrue(none(org.domi.furnace.server.net.protocol.play.SystemChat.ID, k -> true), "취소하면 명령이 실행되지 않는다(/me 의 알림이 없다)");
    }

    @Test
    void sendSuggestionsCancelSendsNoResponse() throws Exception {
        List<String> log = new java.util.concurrent.CopyOnWriteArrayList<>();
        on(org.domi.furnace.api.event.player.AsyncPlayerSendSuggestionsEvent.class, e -> { log.add(e.buffer()); e.setCancelled(true); });
        send(frame(org.domi.furnace.server.net.protocol.PacketIds.PLAY_SERVERBOUND_COMMAND_SUGGESTION, b -> {
            Types.writeVarInt(b, 7);
            Types.writeString(b, "/ti");
        }));
        until(() -> !log.isEmpty(), "자동완성 응답 이벤트");
        assertEquals(List.of("/ti"), log);
        assertTrue(none(org.domi.furnace.server.net.protocol.play.CommandSuggestionsResponse.ID, k -> true), "취소하면 자동완성 응답이 가지 않는다");
    }

    @Test
    void chatCancelBroadcastsNothing() throws Exception {
        List<String> log = new java.util.concurrent.CopyOnWriteArrayList<>();
        on(org.domi.furnace.api.event.player.AsyncChatEvent.class, e -> { log.add(e.message().toString()); e.setCancelled(true); });
        send(frame(org.domi.furnace.server.net.protocol.PacketIds.PLAY_SERVERBOUND_CHAT, b -> {
            Types.writeString(b, "hello");
            b.writeLong(System.currentTimeMillis());
            b.writeLong(0L);
            b.writeBoolean(false);
            Types.writeVarInt(b, 0);
            b.writeBytes(new byte[3]);
        }));
        until(() -> !log.isEmpty(), "채팅 이벤트");
        assertTrue(none(org.domi.furnace.server.net.protocol.play.PlayerChatPacket.ID, k -> true), "취소하면 아무에게도 가지 않는다");
    }

    @Test
    void chatRendererBuildsOneUnsignedLinePerViewer() throws Exception {
        List<String> seen = new java.util.concurrent.CopyOnWriteArrayList<>();
        on(org.domi.furnace.api.event.player.AsyncChatEvent.class, e -> e.renderer((source, name, message, viewer) -> {
            String who = viewer instanceof org.domi.furnace.api.entity.Player pl ? pl.name() : "console";
            seen.add(who);
            return org.domi.furnace.api.text.Text.text("[to " + who + "] " + source.name() + ": " + message.getString());
        }));
        send(frame(org.domi.furnace.server.net.protocol.PacketIds.PLAY_SERVERBOUND_CHAT, b -> {
            Types.writeString(b, "hello");
            b.writeLong(System.currentTimeMillis());
            b.writeLong(0L);
            b.writeBoolean(false);
            Types.writeVarInt(b, 0);
            b.writeBytes(new byte[3]);
        }));
        Pkt line = await(org.domi.furnace.server.net.protocol.play.SystemChat.ID,
                k -> new String(k.body(), java.nio.charset.StandardCharsets.UTF_8).contains("[to Tester] Tester: hello"), "받는 사람 서식의 줄");
        assertNotNull(line);
        assertTrue(seen.contains("Tester") && seen.contains("console"), "받는 사람마다(콘솔 포함) 한 번씩 불린다: " + seen);
        assertTrue(none(org.domi.furnace.server.net.protocol.play.PlayerChatPacket.ID, k -> true), "서명 있는 채팅 패킷은 가지 않는다");
    }

    // ------------------------------------------------------------------ 2026-12-22 더한 이벤트

    @Test
    void entityPlaceCancelKeepsArmorStandItem() throws Exception {
        give(HOT0, "minecraft:armor_stand", 3);
        List<String> log = new java.util.concurrent.CopyOnWriteArrayList<>();
        on(org.domi.furnace.api.event.entity.EntityPlaceEvent.class, e -> { log.add(e.entity().type() + " " + e.block().y() + " " + e.blockFace() + " " + e.isMainHand()); e.setCancelled(true); });
        useItemOn(0, gx, GY, gz, 1, 5);
        await(org.domi.furnace.server.net.protocol.play.SetPlayerInventory.ID, k -> handSlot(k, 0, 3), "거치대 3개로 되돌림");
        assertEquals(List.of("minecraft:armor_stand " + GY + " up true"), log);
        assertEquals(3, count(HOT0));
    }

    @Test
    void cauldronWashCancelKeepsItemAndWater() throws Exception {
        give(HOT0, "minecraft:red_shulker_box", 1);
        at(r -> { r.level().setBlock(new Pos(gx, GY + 1, gz), B.withPropertiesOf(B.id("water_cauldron"), B.defaultState("minecraft:water_cauldron")), 3); return null; });
        List<String> log = new java.util.concurrent.CopyOnWriteArrayList<>();
        on(org.domi.furnace.api.event.player.PlayerCauldronWashEvent.class, e -> { log.add(e.item().type()); e.setCancelled(true); });
        int before = blockAt(gx, GY + 1, gz);
        useItemOn(0, gx, GY + 1, gz, 1, 6);
        until(() -> !log.isEmpty(), "씻기 이벤트");
        tick(2);
        assertEquals(before, blockAt(gx, GY + 1, gz));
        assertEquals("minecraft:red_shulker_box", org.domi.furnace.server.item.ItemTools.itemName(inv(HOT0)));
    }

    @Test
    void candleExtinguishCancelKeepsFlame() throws Exception {
        Pos at = new Pos(gx, GY + 1, gz);
        boolean[] cancel = {true};
        on(org.domi.furnace.api.event.block.BlockExtinguishEvent.class, e -> e.setCancelled(cancel[0]));
        boolean[] res = at(r -> {
            var l = r.level();
            int lit = B.prop("lit").with(B.defaultState("minecraft:candle"), true);
            l.setBlock(at, lit, 3);
            org.domi.furnace.server.block.types.AbstractCandleBlock.extinguish(null, lit, l, at);
            boolean kept = B.prop("lit").is(l.getBlockState(at));
            cancel[0] = false;
            org.domi.furnace.server.block.types.AbstractCandleBlock.extinguish(null, lit, l, at);
            return new boolean[] {kept, !B.prop("lit").is(l.getBlockState(at))};
        });
        assertTrue(res[0], "취소하면 켜진 채");
        assertTrue(res[1], "대조: 꺼진다");
    }

    @Test
    void fireTicksChangeCancelKeepsOldValue() throws Exception {
        boolean[] cancel = {true};
        List<String> log = new java.util.concurrent.CopyOnWriteArrayList<>();
        on(org.domi.furnace.api.event.entity.EntityFireTicksChangeEvent.class, e -> { log.add(e.oldTicks() + ">" + e.newTicks()); e.setCancelled(cancel[0]); });
        int[] res = at(r -> {
            p.setRemainingFireTicks(100);
            int kept = p.remainingFireTicks();
            cancel[0] = false;
            p.setRemainingFireTicks(100);
            p.setRemainingFireTicks(99);   // 저절로 줄어드는 것은 부르지 않는다
            return new int[] {kept, p.remainingFireTicks()};
        });
        assertEquals(0, Math.max(0, res[0]));
        assertEquals(99, res[1]);
        assertEquals(2, log.size(), log.toString());
    }

    @Test
    void collideCancelKeepsMobsStill() throws Exception {
        boolean[] cancel = {true};
        List<String> log = new java.util.concurrent.CopyOnWriteArrayList<>();
        on(org.domi.furnace.api.event.entity.EntityCollideEvent.class, e -> { log.add("c"); e.setCancelled(cancel[0]); });
        double[] res = at(r -> {
            var l = r.level();
            var a = new org.domi.furnace.server.entity.Cow(l, l.nextEntityId());
            var b = new org.domi.furnace.server.entity.Cow(l, l.nextEntityId());
            a.moveTo(gx + 2.5, GY + 1, gz + 0.5, 0, 0);
            b.moveTo(gx + 2.8, GY + 1, gz + 0.5, 0, 0);
            a.setNoAi(true);
            b.setNoAi(false);
            b.setDeltaMovement(0, 0, 0);
            l.addFreshEntity(a);
            l.addFreshEntity(b);
            a.tick();
            double still = b.vx();
            cancel[0] = false;
            a.tick();
            return new double[] {still, b.vx()};
        });
        assertFalse(log.isEmpty(), "부딪힘 이벤트");
        assertEquals(0.0, res[0], 1e-9, "취소하면 안 밀린다");
        assertNotEquals(0.0, res[1], "대조: 밀린다");
    }

    @Test
    void openBookCancelSendsNoBookScreen() throws Exception {
        give(HOT0, "minecraft:written_book", 1);
        at(r -> {   // 1.21.2 부터 글이 든 책(written_book_content)만 열린다
            var inv = p.inventory();
            inv.set(HOT0, org.domi.furnace.server.item.ItemTools.with(inv.get(HOT0), "minecraft:written_book_content",
                    java.util.Map.of("title", java.util.Map.of("raw", "t"), "author", "a", "pages", List.of(), "resolved", true)));
            return null;
        });
        List<String> log = new java.util.concurrent.CopyOnWriteArrayList<>();
        on(org.domi.furnace.api.event.player.PlayerOpenBookEvent.class, e -> { log.add(e.book().type()); e.setCancelled(true); });
        out.clear();
        useItem(0, 7);
        until(() -> !log.isEmpty(), "책 열기 이벤트");
        assertTrue(none(org.domi.furnace.server.net.protocol.play.OpenBook.ID, k -> true), "open_book 을 보내지 않는다");
    }

    @Test
    void privateMessageCancelAndCommandExecutedIsReported() throws Exception {
        List<String> log = new java.util.concurrent.CopyOnWriteArrayList<>();
        on(org.domi.furnace.api.event.server.PrivateMessageEvent.class, e -> { log.add("msg:" + e.senderName() + ":" + e.message().getString()); e.setCancelled(true); });
        on(org.domi.furnace.api.event.server.CommandExecutedEvent.class, e -> log.add("done:" + e.command() + ":" + e.success()));
        core.commands().performPrefixedCommandAsync(org.domi.furnace.server.command.CommandSource.console(core), "msg Tester hi");
        until(() -> log.size() >= 2, "귓속말·명령 이벤트 " + log);
        assertEquals(List.of("msg:Server:hi", "done:msg Tester hi:true"), log);
    }

    @Test
    void bowWithoutArrowCanBeAllowed() throws Exception {
        give(HOT0, "minecraft:bow", 1);
        boolean[] allow = {false};
        List<String> log = new java.util.concurrent.CopyOnWriteArrayList<>();
        on(org.domi.furnace.api.event.player.PlayerBowWithoutArrowEvent.class, e -> { log.add("bow"); e.setAllowed(allow[0]); });
        useItem(0, 8);
        until(() -> !log.isEmpty(), "활 이벤트");
        tick(1);
        assertEquals(-1, p.usingHand, "허용하지 않으면 당기지 않는다");
        allow[0] = true;
        useItem(0, 9);
        until(() -> p.usingHand == 0, "허용하면 당긴다");
    }

    @Test
    void hopperMoveAndEatingSaturationAreReported() throws Exception {
        List<String> log = new java.util.concurrent.CopyOnWriteArrayList<>();
        on(org.domi.furnace.api.event.inventory.InventoryItemMovedEvent.class,
                e -> log.add(e.item().type() + " " + e.source().blockY() + ">" + e.destination().blockY()));
        on(org.domi.furnace.api.event.player.PlayerFoodLevelChangeEvent.class, e -> e.setSaturation(0.5f));
        at(r -> {
            var l = r.level();
            l.setBlock(new Pos(gx, GY + 1, gz), B.defaultState("minecraft:chest"), 3);
            l.setBlock(new Pos(gx, GY + 2, gz), B.defaultState("minecraft:hopper"), 3);
            var h = (org.domi.furnace.server.block.entity.HopperBlockEntity) l.getBlockEntity(new Pos(gx, GY + 2, gz));
            h.items[0] = B.stack("minecraft:dirt", 2);
            h.setChanged(l);
            return null;
        });
        until(() -> !log.isEmpty(), "옮김 이벤트");
        assertEquals("minecraft:dirt " + (GY + 2) + ">" + (GY + 1), log.get(0));
        float saturation = at(r -> {
            p.vitals().setFoodLevel(10);
            p.vitals().setSaturation(0);
            p.vitals().eatFood(4, 3.0f, B.stack("minecraft:bread", 1));
            return p.vitals().saturation();
        });
        assertEquals(0.5f, saturation, 1e-6);
    }
}

// 공개 API 아이템 동작의 오래 쓰기(startUsing → useTick·releaseUsing·finishUsing·cancelUsing)와 엔티티 쓰기(useOnEntity), 딸려 온 클릭 버리기.
package org.domi.furnace.server.plugin;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.api.item.ItemBehavior;
import org.domi.furnace.api.item.ItemUseContext;
import org.domi.furnace.api.item.ItemUseResult;
import org.domi.furnace.api.item.ItemUsingContext;
import org.domi.furnace.server.ConcurrentEmbeddedChannel;
import org.domi.furnace.server.ServerCore;
import org.domi.furnace.server.TestPluginContexts;
import org.domi.furnace.server.TestServers;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.InteractionResult;
import org.domi.furnace.server.data.TagRegistries;
import org.domi.furnace.server.entity.Consuming;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.entity.PlayerInventory;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;
import org.domi.furnace.server.world.ChunkPos;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ItemUsingApiTest {

    private static final ChunkPos C00 = new ChunkPos(0, 0);

    @TempDir Path tmp;
    private FurnaceSchedulerImpl sched;
    private ServerCore core;
    private PluginHost host;
    private final TestPlugins.Gamma a = new TestPlugins.Gamma();
    private final TestPlugins.Gamma b = new TestPlugins.Gamma();

    @BeforeAll
    static void install() {
        ItemContext.install(new TagRegistries(RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
    }

    @BeforeEach
    void setUp() throws Exception {
        sched = new FurnaceSchedulerImpl(50_000_000L, 1);
        core = TestServers.core(tmp, sched);
        host = core.plugins();
        core.world().setRegistries(org.domi.furnace.server.world.BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt"),
                org.domi.furnace.server.world.ItemRegistry.load("items/" + GameVersion.RESOURCE_TAG + ".txt"));
        TestPluginContexts.init(a, host, "items-a", tmp);
        TestPluginContexts.init(b, host, "items-b", tmp);
        core.world().submitAtChunk(C00, r -> r.chunkAtBlocking(C00)).get(30, TimeUnit.SECONDS);
    }

    @AfterEach
    void tearDown() throws Exception {
        host.itemBehaviors().removeAll(a);
        host.itemBehaviors().removeAll(b);
        host.close();
        sched.close();
        TestServers.drainIoPools();
    }

    private Player player(PlayerInventory inv) {
        Player p = new Player(core.world().entityIds().next(), UUID.randomUUID(), "A", new ConcurrentEmbeddedChannel());
        p.inventory(inv);
        p.inventoryHost(new Player.InventoryHost() {
            public ItemStack slot(int w) { return inv.get(w); }
            public int selected() { return 0; }
            public void replace(int w, ItemStack expect, ItemStack now) { inv.replace(w, expect, now); }
            public int permissionLevel() { return 0; }
        });
        p.applyMove(8.5, -60, 8.5, 0, 0, true);
        return p;
    }

    private <T> T at(java.util.function.Function<org.domi.furnace.server.world.Region, T> f) throws Exception {
        return core.world().submitAtChunk(C00, f::apply).get(30, TimeUnit.SECONDS);
    }

    /** 부른 처리기를 "이름 쓴틱/남은틱" 으로 적는 동작. use 는 ticks 만큼 오래 쓰기를 시작한다. */
    private static class Recorder implements ItemBehavior {
        final List<String> seen = java.util.Collections.synchronizedList(new ArrayList<>());
        final int ticks;

        Recorder(int ticks) { this.ticks = ticks; }

        private void add(String n, ItemUsingContext c) { seen.add(n + " " + c.usedTicks() + "/" + c.remainingTicks()); }

        @Override public ItemUseResult use(ItemUseContext ctx) {
            seen.add("use");
            ctx.startUsing(ticks);
            return ItemUseResult.PASS;
        }

        @Override public void useTick(ItemUsingContext c) { add("tick", c); }

        @Override public void releaseUsing(ItemUsingContext c) { add("release", c); }

        @Override public void finishUsing(ItemUsingContext c) {
            add("finish", c);
            c.setStack(c.stack().withAmount(c.stack().amount() - 1));
        }

        @Override public void cancelUsing(ItemUsingContext c) {
            add("cancel", c);
            c.setStack(org.domi.furnace.api.item.ItemStack.of("minecraft:diamond"));   // 끊길 때는 손을 못 바꾼다
        }
    }

    private static PlayerInventory holding(String item, int n) {
        PlayerInventory inv = new PlayerInventory();
        inv.set(36, B.stack(item, n));
        return inv;
    }

    @Test
    void holdingTicksThenReleases() throws Exception {
        Recorder rec = new Recorder(72000);
        host.itemBehaviors().register(a, "stick", rec);
        PlayerInventory inv = holding("minecraft:stick", 1);
        Player p = player(inv);
        at(r -> {
            r.adopt(p);
            r.handleUseItem(p, 0, 1, 0f, 0f);
            assertEquals(0, p.usingHand);
            assertEquals(1, p.livingFlags() & 1, "클라이언트에 사용 중 표시가 간다");
            r.handleUseItem(p, 0, 2, 0f, 0f);   // 표시가 닿기 전에 되풀이한 클릭은 버린다
            Consuming.tick(p, r);
            Consuming.tick(p, r);
            r.handleReleaseUsing(p);
            Consuming.tick(p, r);
            return null;
        });
        assertEquals(List.of("use", "tick 0/72000", "tick 1/71999", "release 2/71998"), rec.seen);
        assertEquals(-1, p.usingHand);
        assertNull(p.itemHold);
    }

    @Test
    void fullDurationFinishesAndCanConsume() throws Exception {
        Recorder rec = new Recorder(2);
        host.itemBehaviors().register(a, "bread", rec);   // 바닐라 먹기 대신 동작이 맡는다
        PlayerInventory inv = holding("minecraft:bread", 3);
        Player p = player(inv);
        at(r -> {
            r.adopt(p);
            r.handleUseItem(p, 0, 1, 0f, 0f);
            for (int i = 0; i < 4; i++) Consuming.tick(p, r);
            return null;
        });
        assertEquals(List.of("use", "tick 0/2", "tick 1/1", "finish 2/0"), rec.seen);
        assertEquals(2, inv.get(36).count());
        assertEquals(-1, p.usingHand);
    }

    /** 바닐라 물약: 손에 남고 인벤토리가 가득이면 use_remainder 유리병을 떨어뜨린다(handleExtraItemsCreatedOnUse). */
    @Test
    void extraBottleDropsWhenInventoryIsFull() throws Exception {
        PlayerInventory inv = holding("minecraft:potion", 2);
        for (int i = 9; i < 45; i++) if (i != 36) inv.set(i, B.stack("minecraft:stone", 64));
        Player p = player(inv);
        int dropped = at(r -> {
            r.adopt(p);
            r.handleUseItem(p, 0, 1, 0f, 0f);
            assertEquals(0, p.usingHand);
            assertEquals(32, p.usingTicks);
            for (int i = 0; i < 32; i++) Consuming.tick(p, r);
            int n = 0;
            for (var e : r.level().entities().all()) {
                if (e instanceof org.domi.furnace.server.entity.ItemEntity ie
                        && "minecraft:glass_bottle".equals(org.domi.furnace.server.item.ItemTools.itemName(ie.getItem()))) n += ie.getItem().count();
            }
            return n;
        });
        assertEquals(-1, p.usingHand);
        assertEquals(1, inv.get(36).count());
        assertEquals(1, dropped);
    }

    @Test
    void changingTheItemCancelsAndUnregisteringStaysSilent() throws Exception {
        Recorder rec = new Recorder(100);
        host.itemBehaviors().register(a, "stick", rec);
        PlayerInventory inv = holding("minecraft:stick", 1);
        Player p = player(inv);
        at(r -> {
            r.adopt(p);
            r.handleUseItem(p, 0, 1, 0f, 0f);
            Consuming.tick(p, r);
            inv.set(36, B.stack("minecraft:dirt", 1));
            Consuming.tick(p, r);
            return null;
        });
        assertEquals(List.of("use", "tick 0/100", "cancel 1/99"), rec.seen);
        assertEquals(-1, p.usingHand);
        assertEquals("minecraft:dirt", org.domi.furnace.server.item.ItemTools.itemName(inv.get(36)));

        rec.seen.clear();
        inv.set(36, B.stack("minecraft:stick", 1));
        at(r -> {
            r.handleUseItem(p, 0, 2, 0f, 0f);
            host.itemBehaviors().removeAll(a);
            Consuming.tick(p, r);
            return null;
        });
        assertEquals(List.of("use"), rec.seen, "꺼진 플러그인의 동작은 끊긴 알림도 받지 않는다");
        assertEquals(-1, p.usingHand);
    }

    @Test
    void behaviourCanStopItselfAndShieldBaseDoesNotBlock() throws Exception {
        Recorder rec = new Recorder(72000) {
            @Override public void useTick(ItemUsingContext c) {
                super.useTick(c);
                if (c.usedTicks() == 6) c.stop();
            }
        };
        host.itemBehaviors().register(a, "shield", rec);
        Player p = player(holding("minecraft:shield", 1));
        at(r -> {
            r.adopt(p);
            r.handleUseItem(p, 0, 1, 0f, 0f);
            for (int i = 0; i < 6; i++) Consuming.tick(p, r);
            assertFalse(org.domi.furnace.server.entity.Shields.isBlocking(p), "동작이 맡은 오래 쓰기는 방패 막기가 아니다");
            Consuming.tick(p, r);
            assertEquals(-1, p.usingHand);
            return null;
        });
        assertEquals("tick 6/71994", rec.seen.get(rec.seen.size() - 1), "stop 뒤에는 다른 처리기가 없다");
    }

    @Test
    void bowPowerMatchesVanilla() {
        for (int t = 0; t < 40; t++) {
            assertEquals(org.domi.furnace.server.entity.RangedWeapons.bowPower(t),
                    new ItemUsingContext(host.player(player(new PlayerInventory())), host.worldHandle("minecraft:overworld"),
                            org.domi.furnace.api.item.ItemStack.of("bow"), true, t, 0).bowPower());
        }
    }

    @Test
    void useOnEntityRunsOnceAndSwallowsTheTrailingClicks() throws Exception {
        List<String> seen = new ArrayList<>();
        host.itemBehaviors().register(a, "stick", new ItemBehavior() {
            @Override public ItemUseResult useOnEntity(ItemUseContext ctx, org.domi.furnace.api.entity.Entity target) {
                seen.add("entity " + target.type());
                ctx.setStack(ctx.stack().withAmount(ctx.stack().amount() - 1));
                return ItemUseResult.CONSUME;
            }
            @Override public ItemUseResult use(ItemUseContext ctx) {
                seen.add("air");
                return ItemUseResult.CONSUME;
            }
        });
        PlayerInventory inv = holding("minecraft:stick", 3);
        inv.set(45, B.stack("minecraft:snowball", 4));
        Player p = player(inv);
        Player other = player(new PlayerInventory());
        at(r -> {
            r.adopt(p);
            r.adopt(other);
            var level = r.level();
            var cow = new org.domi.furnace.server.entity.Cow(level, level.nextEntityId());
            cow.moveTo(8, -60, 8, 0, 0);
            level.addFreshEntity(cow);
            assertEquals(InteractionResult.CONSUME, r.useItemOnEntity(p, 0, cow));
            r.handleUseItem(p, 0, 1, 0f, 0f);   // 같은 클릭에 딸려 온 허공 클릭·왼손 던지기
            r.handleUseItem(p, 1, 2, 0f, 0f);
            assertEquals(InteractionResult.CONSUME, r.useItemOnEntity(p, 0, other), "새 클릭(플레이어에게도)");
            return null;
        });
        assertEquals(List.of("entity minecraft:cow", "entity minecraft:player"), seen);
        assertEquals(1, inv.get(36).count());
        assertEquals(4, inv.get(45).count(), "왼손 눈덩이는 던져지지 않는다");
    }
}

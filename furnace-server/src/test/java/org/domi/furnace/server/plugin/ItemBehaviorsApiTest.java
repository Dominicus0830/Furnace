// 공개 API 아이템 동작: 허공·블록 오른쪽 클릭이 바닐라 Item.use/useOn 자리에서 처리기를 부르고, PASS 면 바닐라가 이어지며, 사용자 아이템 키가 종류보다 먼저다.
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
import org.domi.furnace.api.world.BlockFace;
import org.domi.furnace.server.ConcurrentEmbeddedChannel;
import org.domi.furnace.server.ServerCore;
import org.domi.furnace.server.TestPluginContexts;
import org.domi.furnace.server.TestServers;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockPlacement;
import org.domi.furnace.server.block.BreakerActor;
import org.domi.furnace.server.block.Hit;
import org.domi.furnace.server.block.InteractionResult;
import org.domi.furnace.server.block.ItemBehaviorHooks;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.data.TagRegistries;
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

class ItemBehaviorsApiTest {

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

    private void useAir(Player p) throws Exception {
        core.world().submitAtChunk(C00, r -> {
            r.adopt(p);
            r.handleUseItem(p, 0, 1, 0f, 0f);
            return null;
        }).get(30, TimeUnit.SECONDS);
    }

    @Test
    void airUseReplacesVanillaAndCanChangeTheStack() throws Exception {
        List<ItemUseContext> seen = new ArrayList<>();
        host.itemBehaviors().register(a, "snowball", new ItemBehavior() {
            @Override public ItemUseResult use(ItemUseContext ctx) {
                seen.add(ctx);
                ctx.setStack(ctx.stack().withAmount(ctx.stack().amount() + 5));
                return ItemUseResult.CONSUME;
            }
        });
        PlayerInventory inv = new PlayerInventory();
        inv.set(36, B.stack("minecraft:snowball", 3));
        useAir(player(inv));
        assertEquals(1, seen.size());
        assertTrue(seen.get(0).mainHand());
        assertNull(seen.get(0).block(), "허공");
        assertEquals("minecraft:snowball", seen.get(0).stack().type());
        assertEquals(8, inv.get(36).count(), "처리기가 바꾼 스택이 손에, 바닐라 던지기(하나 줄기)는 없음");
    }

    @Test
    void passAndThrowingBehaviourLeaveVanillaInCharge() throws Exception {
        host.itemBehaviors().register(a, "minecraft:snowball", new ItemBehavior() {
            @Override public ItemUseResult use(ItemUseContext ctx) { throw new IllegalStateException("boom"); }
        });
        PlayerInventory inv = new PlayerInventory();
        inv.set(36, B.stack("minecraft:snowball", 3));
        useAir(player(inv));
        assertEquals(2, inv.get(36).count(), "예외는 PASS 로 보고 바닐라가 눈덩이를 던진다");

        host.itemBehaviors().register(a, "minecraft:snowball", new ItemBehavior() {});   // 아무것도 안 고친 동작 = PASS
        useAir(player(inv));
        assertEquals(1, inv.get(36).count());
    }

    @Test
    void useOnRunsBeforeVanillaPlacementAndGetsTheClickedFace() throws Exception {
        List<ItemUseContext> seen = new ArrayList<>();
        host.itemBehaviors().register(a, "dirt", new ItemBehavior() {
            @Override public ItemUseResult useOn(ItemUseContext ctx) { seen.add(ctx); return ItemUseResult.FAIL; }
        });
        PlayerInventory inv = new PlayerInventory();
        ItemStack dirt = B.stack("minecraft:dirt", 4);
        Player p = player(inv);
        var out = core.world().submitAtChunk(C00, r -> {
            r.adopt(p);
            var actor = new BreakerActor(p, dirt, ItemStack.EMPTY, ItemStack.EMPTY, 0, false, 36);
            Pos below = new Pos(3, -61, 3);
            int before = r.level().getBlockState(below.above());
            var res = BlockPlacement.useOn(r.level(), actor, 0, new Hit(below, 1, 3.5, -60, 3.5, false));
            return new Object[] {res, r.level().getBlockState(below.above()) == before, actor.itemInHand(0).count()};
        }).get(30, TimeUnit.SECONDS);
        assertEquals(InteractionResult.FAIL, out[0]);
        assertEquals(true, out[1], "FAIL 이면 바닐라 설치가 없다");
        assertEquals(4, out[2]);
        assertEquals(1, seen.size());
        assertEquals(new org.domi.furnace.api.world.BlockPos(3, -61, 3), seen.get(0).block());
        assertEquals(BlockFace.UP, seen.get(0).face());
    }

    @Test
    void customKeyWinsOverItemTypeAndRegistrationsFollowTheirOwner() {
        ItemBehavior byType = new ItemBehavior() {}, byKey = new ItemBehavior() {};
        var api = host.itemBehaviors();
        api.register(a, "minecraft:diamond", byType);
        api.register(b, "test:ruby", byKey);
        var items = core.world().itemRegistry();
        var tagged = api.tag(org.domi.furnace.api.item.ItemStack.of("minecraft:diamond"), "test:ruby");
        assertEquals("test:ruby", api.keyOf(tagged));
        assertNull(api.keyOf(org.domi.furnace.api.item.ItemStack.of("minecraft:diamond")));
        assertSame(byKey, api.find(ApiConvert.item(tagged, items)));
        assertSame(byType, api.find(B.stack("minecraft:diamond", 1)));
        assertNull(api.find(B.stack("minecraft:emerald", 1)));
        assertSame(api, ItemBehaviorHooks.get(), "걸린 동작이 있으면 서버 입구에 끼워진다");

        assertFalse(api.unregister(a, "test:ruby"), "남의 것은 못 뗀다");
        api.removeAll(b);
        assertSame(byType, api.find(ApiConvert.item(tagged, items)), "키 동작이 빠지면 종류 동작");
        assertTrue(api.unregister(a, "diamond"));
        assertNull(ItemBehaviorHooks.get(), "다 떼면 입구가 비어 바닐라만 돈다");
    }

    @Test
    void hurtMineAndInventoryTickReachTheBehaviour() throws Exception {
        List<String> seen = new ArrayList<>();
        host.itemBehaviors().register(a, "stick", new ItemBehavior() {
            @Override public void hurtEnemy(org.domi.furnace.api.entity.Player attacker, org.domi.furnace.api.entity.Entity target, org.domi.furnace.api.item.ItemStack weapon) {
                seen.add("hurt " + target.type() + " " + weapon.type());
            }
            @Override public void mineBlock(org.domi.furnace.api.entity.Player player, org.domi.furnace.api.world.World world, org.domi.furnace.api.world.BlockPos pos,
                                            org.domi.furnace.api.world.BlockData block, org.domi.furnace.api.item.ItemStack tool) {
                seen.add("mine " + world.dimension() + " " + pos + " " + block.type());
            }
            @Override public void inventoryTick(org.domi.furnace.api.entity.Player player, org.domi.furnace.api.item.ItemStack stack, int slot, boolean selected) {
                seen.add("tick " + slot + " " + selected);
                if (slot == 40) throw new IllegalStateException("boom");   // 경고만, 다른 칸·다음 틱은 계속
            }
        });
        PlayerInventory inv = new PlayerInventory();
        inv.set(36, B.stack("minecraft:stick", 1));   // 단축 칸 0(든 칸)
        inv.set(10, B.stack("minecraft:dirt", 1));    // 동작 없음
        inv.set(45, B.stack("minecraft:stick", 2));   // 왼손
        Player p = player(inv);
        core.world().submitAtChunk(C00, r -> {
            r.adopt(p);
            var level = r.level();
            var cow = new org.domi.furnace.server.entity.Cow(level, level.nextEntityId());
            cow.moveTo(8, -50, 8, 0, 0);
            level.addFreshEntity(cow);
            var hooks = ItemBehaviorHooks.get();
            hooks.hurtEnemy(p, cow, inv.get(36));
            hooks.mineBlock(level, new BreakerActor(p, inv.get(36), ItemStack.EMPTY, ItemStack.EMPTY, 0, false, 36), new Pos(1, 2, 3),
                    B.defaultState("minecraft:stone"), inv.get(36));
            hooks.inventoryTick(p);
            hooks.inventoryTick(p);
            return null;
        }).get(30, TimeUnit.SECONDS);
        assertEquals(List.of("hurt minecraft:cow minecraft:stick",
                "mine minecraft:overworld " + new org.domi.furnace.api.world.BlockPos(1, 2, 3) + " minecraft:stone",
                "tick 0 true", "tick 40 false", "tick 0 true", "tick 40 false"), seen);
    }

    /** 마법부여 효과: 그 마법부여가 걸린 스택만, 레벨과 함께. 떼면 입구가 빈다. */
    @Test
    void enchantmentBehaviourRunsForEnchantedStacksOnly() throws Exception {
        List<String> seen = new ArrayList<>();
        var api = host.enchantmentBehaviors();
        api.register(a, "sharpness", new org.domi.furnace.api.item.EnchantmentBehavior() {
            @Override public void onAttack(org.domi.furnace.api.entity.Player attacker, org.domi.furnace.api.entity.Entity target,
                                           org.domi.furnace.api.item.ItemStack weapon, int level) {
                seen.add("attack " + target.type() + " " + level);
            }
            @Override public void onTick(org.domi.furnace.api.entity.Player player, org.domi.furnace.api.entity.EquipmentSlot slot,
                                         org.domi.furnace.api.item.ItemStack stack, int level) {
                seen.add("tick " + slot + " " + level);
                throw new IllegalStateException("boom");
            }
        });
        var sharp = ApiConvert.item(org.domi.furnace.api.item.ItemStack.of("minecraft:stick")
                .with(org.domi.furnace.api.item.ItemComponents.ENCHANTMENTS, new org.domi.furnace.api.item.ItemEnchantments(java.util.Map.of("minecraft:sharpness", 3), true)),
                core.world().itemRegistry());
        PlayerInventory inv = new PlayerInventory();
        inv.set(36, sharp);
        inv.set(45, B.stack("minecraft:stick", 1));   // 왼손: 마법부여 없음
        Player p = player(inv);
        core.world().submitAtChunk(C00, r -> {
            r.adopt(p);
            var level = r.level();
            var cow = new org.domi.furnace.server.entity.Cow(level, level.nextEntityId());
            cow.moveTo(8, -50, 8, 0, 0);
            level.addFreshEntity(cow);
            var hooks = org.domi.furnace.server.block.EnchantmentHooks.get();
            hooks.attack(p, cow, inv.get(36));
            hooks.attack(p, cow, inv.get(45));
            hooks.tick(p);
            hooks.tick(p);
            return null;
        }).get(30, TimeUnit.SECONDS);
        assertEquals(List.of("attack minecraft:cow 3", "tick MAIN_HAND 3", "tick MAIN_HAND 3"), seen);
        assertTrue(api.unregister(a, "minecraft:sharpness"));
        assertNull(org.domi.furnace.server.block.EnchantmentHooks.get());
    }
}

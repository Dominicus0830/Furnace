// 공개 API BlockHooks: 바닐라 블록의 이웃 갱신·예약 틱·무작위 틱·오른쪽 클릭에 코드를 끼우고, true 면 바닐라를 막으며, 등록이 없으면 바닐라만 돈다.
package org.domi.furnace.server.plugin;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.api.item.ItemUseContext;
import org.domi.furnace.api.item.ItemUseResult;
import org.domi.furnace.api.world.BlockData;
import org.domi.furnace.api.world.BlockHook;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.api.world.World;
import org.domi.furnace.server.ConcurrentEmbeddedChannel;
import org.domi.furnace.server.ServerCore;
import org.domi.furnace.server.TestPluginContexts;
import org.domi.furnace.server.TestServers;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockPlacement;
import org.domi.furnace.server.block.BreakerActor;
import org.domi.furnace.server.block.Dir;
import org.domi.furnace.server.block.Hit;
import org.domi.furnace.server.block.InteractionResult;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.VanillaBlockHooks;
import org.domi.furnace.server.data.TagRegistries;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.entity.PlayerInventory;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;
import org.domi.furnace.server.world.ChunkPos;
import org.domi.furnace.server.world.Region;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BlockHooksApiTest {

    private static final ChunkPos C00 = new ChunkPos(0, 0);
    private static final BlockPos AT = new BlockPos(3, -60, 3);
    private static final Pos POS = new Pos(3, -60, 3);

    @TempDir Path tmp;
    private FurnaceSchedulerImpl sched;
    private ServerCore core;
    private PluginHost host;
    private final TestPlugins.Gamma a = new TestPlugins.Gamma();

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
        TestPluginContexts.init(a, host, "hooks-a", tmp);
        core.world().submitAtChunk(C00, r -> r.chunkAtBlocking(C00)).get(30, TimeUnit.SECONDS);
    }

    @AfterEach
    void tearDown() throws Exception {
        host.blockHooks().removeAll(a);
        host.close();
        sched.close();
        TestServers.drainIoPools();
    }

    private <T> T inRegion(Function<Region, T> f) throws Exception {
        return core.world().submitAtChunk(C00, f).get(30, TimeUnit.SECONDS);
    }

    /** 부른 걸개를 적고, handled 면 바닐라를 막는다. */
    private static class Recording implements BlockHook {
        final List<String> calls = new ArrayList<>();
        volatile boolean handled = true;
        @Override public boolean neighborChanged(World w, BlockPos pos, BlockData block, BlockPos from) { calls.add("neighbor " + from.y()); return handled; }
        @Override public boolean scheduledTick(World w, BlockPos pos, BlockData block) { calls.add("tick " + block.type()); return handled; }
        @Override public boolean randomTick(World w, BlockPos pos, BlockData block) { calls.add("random"); return handled; }
        @Override public ItemUseResult use(BlockData block, ItemUseContext ctx) { calls.add("use"); return handled ? ItemUseResult.SUCCESS : ItemUseResult.PASS; }
    }

    @Test
    void unknownBlockIsRejectedAndServerEntryFollowsRegistrations() {
        var api = host.blockHooks();
        assertThrows(IllegalArgumentException.class, () -> api.register(a, "no_such_block", new Recording()));
        int stone = B.defaultState("minecraft:stone");
        assertNull(VanillaBlockHooks.of(stone), "등록이 없으면 바닐라만");
        api.register(a, "stone", new Recording());
        assertNotNull(VanillaBlockHooks.of(stone));
        assertNull(VanillaBlockHooks.of(B.defaultState("minecraft:dirt")));
        assertTrue(api.unregister(a, "minecraft:stone"));
        assertNull(VanillaBlockHooks.of(stone));
        assertFalse(api.unregister(a, "stone"));
    }

    /** 음표 블록 오른쪽 클릭(바닐라는 음을 올린다)·레드스톤 램프 이웃 갱신(바닐라는 켠다): true 면 그대로, false 면 바닐라가 이어간다. */
    @Test
    void hooksReplaceOrFollowVanillaReactions() throws Exception {
        var rec = new Recording();
        host.blockHooks().register(a, "note_block", rec);
        host.blockHooks().register(a, "redstone_lamp", rec);
        PlayerInventory inv = new PlayerInventory();
        var p = new org.domi.furnace.server.entity.Player(core.world().entityIds().next(), UUID.randomUUID(), "A", new ConcurrentEmbeddedChannel());
        p.inventory(inv);
        p.applyMove(8.5, -60, 8.5, 0, 0, true);
        int note = B.defaultState("minecraft:note_block");
        int lamp = B.defaultState("minecraft:redstone_lamp");
        Pos lampAt = POS.relative(Dir.EAST).relative(Dir.EAST);
        Pos power = lampAt.relative(Dir.EAST);
        Object[] out = inRegion(r -> {
            r.adopt(p);
            var level = r.level();
            level.setBlock(POS, note, 3);
            int placed = level.getBlockState(POS);
            var actor = new BreakerActor(p, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, 0, false, 36);
            var used = BlockPlacement.useItemOn(level, actor, 0, new Hit(POS, Dir.UP, 3.5, -59, 3.5, false));
            int afterUse = level.getBlockState(POS);
            level.scheduleTick(POS, B.block(note), 1);
            level.runScheduledTicks();
            level.runScheduledTicks();
            level.setBlock(lampAt, lamp, 3);
            level.setBlock(power, B.defaultState("minecraft:redstone_block"), 3);
            int kept = level.getBlockState(lampAt);
            rec.handled = false;
            level.setBlock(power, B.defaultState("minecraft:stone"), 3);
            level.setBlock(power, B.defaultState("minecraft:redstone_block"), 3);
            return new Object[] {used, placed, afterUse, kept, level.getBlockState(lampAt)};
        });
        assertEquals(InteractionResult.SUCCESS_SERVER, out[0]);
        assertEquals(out[1], out[2], "바닐라 음 올리기 없음");
        assertEquals(lamp, out[3], "true 면 바닐라 반응 없음(램프가 안 켜짐)");
        assertNotEquals(lamp, out[4], "false 면 바닐라가 이어간다(켜짐)");
        assertTrue(rec.calls.stream().anyMatch(c -> c.startsWith("neighbor")), rec.calls.toString());
        assertTrue(rec.calls.contains("use"), rec.calls.toString());
        assertTrue(rec.calls.contains("tick minecraft:note_block"), rec.calls.toString());
    }

    @Test
    void randomTickReachesTheHookOnlyForVanillaTickingStates() throws Exception {
        var rec = new Recording();
        host.blockHooks().register(a, "grass_block", rec);
        inRegion(r -> {
            var level = r.level();
            level.setBlock(POS.below(), B.defaultState("minecraft:grass_block"), 3);
            level.tickChunk(0, 0, 40_000);
            return null;
        });
        assertTrue(rec.calls.contains("random"), rec.calls.stream().distinct().toList().toString());
    }
}

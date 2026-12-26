// 플레이어 블록 부수기의 Paper 순서: BlockBreakEvent(setDropItems·setExpToDrop) → 드롭 모으기 → BlockDropItemEvent → 월드에 넣기 → 이벤트 경험치.
package org.domi.furnace.server.block;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.data.TagRegistries;
import org.domi.furnace.server.entity.ItemEntity;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.world.GameMode;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class BlockBreakDropControlTest {

    @BeforeAll
    static void install() { ItemContext.install(new TagRegistries(RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt"))); }

    static final Blocks B = Blocks.get();
    static final Pos POS = new Pos(0, -60, 0);

    static final class Lvl extends BlockPlacementTest.TestLevel {
        final List<Integer> xp = new ArrayList<>();
        @Override public void popExperience(Pos pos, int amount, UUID trigger) { xp.add(amount); }
        /** 시험 레벨엔 전리품 표 서비스가 없다 — 다이아 하나로 대신한다. */
        @Override public List<ItemStack> lootDrops(String table, int state, Pos pos, BlockActor entity, ItemStack tool, Float radius, org.domi.furnace.server.net.io.nbt.NbtCompound be) {
            return List.of(stack("minecraft:diamond"));
        }
    }

    static final class Host implements BlockBreaking.Host {
        boolean allow = true, dropItems = true, cancelDrops;
        int expOverride = -1;
        int exp = -1;                       // decideBreak 가 받은 기본 경험치
        List<ItemStack> offered;            // dropItems 에 들어온 모은 목록
        public void sendBlockUpdate(BlockLevel level, Pos pos) {}
        @Override public boolean controlsBreak() { return true; }
        @Override public BlockBreaking.BreakDecision decideBreak(BlockLevel level, Pos pos, int state, int e) {
            exp = e;
            return new BlockBreaking.BreakDecision(allow, dropItems, expOverride >= 0 ? expOverride : e);
        }
        @Override public List<ItemEntity> dropItems(BlockLevel level, Pos pos, int oldState, List<ItemEntity> items) {
            offered = items.stream().map(ItemEntity::getItem).toList();
            return cancelDrops ? List.of() : items;
        }
    }

    private static ItemStack stack(String item) { return new ItemStack(ItemContext.id("minecraft:item", item), 1); }

    private static BreakerActor actor(GameMode mode, String tool) {
        Player p = new Player(7, UUID.randomUUID(), "Breaker", null);
        p.vitals().loadGameTypes(null, mode, true);
        p.applyMove(0.5, -60, -1.5, 0, 30, true);
        return new BreakerActor(p, tool == null ? ItemStack.EMPTY : stack(tool), ItemStack.EMPTY, ItemStack.EMPTY, 0, false, 36);
    }

    private static long itemsIn(Lvl level) { return level.entities().tickSnapshot().stream().filter(e -> e instanceof ItemEntity).count(); }

    private static Lvl ore() {
        var level = new Lvl();
        level.setBlock(POS, B.defaultState("minecraft:diamond_ore"), 3);
        return level;
    }

    @Test
    void controlledBreakCollectsDropsThenSpawnsAndPopsEventExp() {
        var level = ore();
        var host = new Host();
        assertTrue(new BlockBreaking().destroyBlock(level, actor(GameMode.SURVIVAL, "minecraft:iron_pickaxe"), host, POS));
        assertTrue(host.exp >= 3 && host.exp <= 7, "다이아 광석 기본 경험치 3~7: " + host.exp);
        assertEquals(1, host.offered.size(), "모은 드롭은 다이아 하나");
        assertEquals(1L, itemsIn(level));
        assertEquals(List.of(host.exp), level.xp, "경험치는 이벤트 값으로 한 번만(떨굼 안에서 또 뽑지 않는다)");
    }

    @Test
    void setDropItemsFalseSkipsDropsAndDropEventButKeepsExp() {
        var level = ore();
        var host = new Host();
        host.dropItems = false;
        host.expOverride = 11;
        assertTrue(new BlockBreaking().destroyBlock(level, actor(GameMode.SURVIVAL, "minecraft:iron_pickaxe"), host, POS));
        assertNull(host.offered, "드롭을 끄면 BlockDropItemEvent 를 부르지 않는다");
        assertEquals(0L, itemsIn(level));
        assertEquals(List.of(11), level.xp);
    }

    @Test
    void cancelledDropEventSpawnsNothingAndZeroExpPopsNothing() {
        var level = ore();
        var host = new Host();
        host.cancelDrops = true;
        host.expOverride = 0;
        assertTrue(new BlockBreaking().destroyBlock(level, actor(GameMode.SURVIVAL, "minecraft:iron_pickaxe"), host, POS));
        assertEquals(1, host.offered.size());
        assertEquals(0L, itemsIn(level));
        assertTrue(level.xp.isEmpty());
    }

    @Test
    void cancelledBreakLeavesBlockAndCapturesNothing() {
        var level = ore();
        var host = new Host();
        host.allow = false;
        assertFalse(new BlockBreaking().destroyBlock(level, actor(GameMode.SURVIVAL, "minecraft:iron_pickaxe"), host, POS));
        assertEquals(B.defaultState("minecraft:diamond_ore"), level.getBlockState(POS));
        assertNull(host.offered);
        assertEquals(0L, itemsIn(level));
    }

    @Test
    void creativeBreakStillFiresDropEventWithNoDropsAndNoDefaultExp() {
        var level = ore();
        var host = new Host();
        assertTrue(new BlockBreaking().destroyBlock(level, actor(GameMode.CREATIVE, null), host, POS));
        assertEquals(0, host.exp);
        assertEquals(List.of(), host.offered);
        assertTrue(level.xp.isEmpty());
    }

    @Test
    void captureIsOffAfterTheBreakSoLaterDropsSpawnNormally() {
        var level = ore();
        assertTrue(new BlockBreaking().destroyBlock(level, actor(GameMode.SURVIVAL, "minecraft:iron_pickaxe"), new Host(), POS));
        assertNull(level.setCaptureDrops(null), "부순 뒤에는 모으기가 꺼져 있다");
        level.popResource(POS, stack("minecraft:stick"));
        assertEquals(2L, itemsIn(level));
    }
}

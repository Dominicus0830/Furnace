// 플레이어 아이템 내구도 PlayerItemDamageEvent·PlayerItemBreakEvent(Paper ItemStack.hurtAndBreak): 피해량을 바꾸거나 취소할 수 있고, 마지막 한 개가 부서질 때만 부서짐 이벤트가 불린다.
package org.domi.furnace.server.entity;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.util.ArrayList;
import java.util.List;
import org.domi.furnace.server.block.BlockBreaking;
import org.domi.furnace.server.block.BlockPlacementTest;
import org.domi.furnace.server.block.PlayerActor;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.item.ItemTools;
import org.domi.furnace.server.plugin.GameEvents;
import org.domi.furnace.server.world.GameMode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ItemDamageEventTest {

    @BeforeEach
    void install() throws Exception {
        assumeTrue(org.domi.furnace.server.recipe.TestRecipes.manager() != null);
    }

    static final class Lvl extends BlockPlacementTest.TestLevel {
        boolean cancel;
        int set = -2;   // -2: 그대로
        final List<String> log = new ArrayList<>();
        final List<org.domi.furnace.api.event.entity.ItemDamageCause> causes = new ArrayList<>();
        @Override public GameEvents gameEvents() {
            return new GameEvents() {
                @Override public int playerItemDamage(Player p, ItemStack item, int damage, int original, org.domi.furnace.api.event.entity.ItemDamageCause cause, Object other) {
                    log.add("damage:" + damage + "/" + original);
                    causes.add(cause);
                    return cancel ? -1 : set == -2 ? damage : set;
                }
                @Override public void playerItemBreak(Player p, ItemStack item) {
                    log.add("break:" + ItemTools.damage(item));
                }
            };
        }
    }

    private static Player player() {
        var p = new Player(9, java.util.UUID.randomUUID(), "Alex", new org.domi.furnace.server.ConcurrentEmbeddedChannel());
        p.vitals().env(new PlayerVitalsTest.TestEnv());
        p.vitals().loadGameTypes(null, GameMode.SURVIVAL, false);
        return p;
    }

    private static ItemStack pickaxe(int count, int damage) {
        var s = new ItemStack(ItemContext.id("minecraft:item", "minecraft:diamond_pickaxe"), count);
        return damage == 0 ? s : ItemTools.withDamage(s, damage);
    }

    @Test
    void cancelKeepsTheToolAndHandlerCanChangeDamage() {
        var level = new Lvl();
        var actor = new PlayerActor(player(), pickaxe(1, 0), ItemStack.EMPTY, 0);

        level.cancel = true;
        BlockBreaking.hurtAndBreak(level, actor, 0, actor.itemInHand(0), 1);
        assertEquals(0, ItemTools.damage(actor.itemInHand(0)), "취소하면 안 깎인다");
        assertEquals(List.of("damage:1/1"), level.log);

        level.cancel = false;
        level.set = 5;
        BlockBreaking.hurtAndBreak(level, actor, 0, actor.itemInHand(0), 1);
        assertEquals(5, ItemTools.damage(actor.itemInHand(0)), "처리기가 바꾼 피해량만큼 깎인다");

        level.set = 0;
        BlockBreaking.hurtAndBreak(level, actor, 0, actor.itemInHand(0), 1);
        assertEquals(5, ItemTools.damage(actor.itemInHand(0)), "0 이면 안 깎인다");
    }

    @Test
    void breakEventFiresOnlyForTheLastItemOfTheStack() {
        var level = new Lvl();
        int max = ItemTools.maxDamage(pickaxe(1, 0));
        var one = new PlayerActor(player(), pickaxe(1, max - 1), ItemStack.EMPTY, 0);
        BlockBreaking.hurtAndBreak(level, one, 0, one.itemInHand(0), 1);
        assertEquals(List.of("damage:1/1", "break:" + max), level.log);
        assertTrue(one.itemInHand(0).isEmpty());

        level.log.clear();
        var two = new PlayerActor(player(), pickaxe(2, max - 1), ItemStack.EMPTY, 0);
        BlockBreaking.hurtAndBreak(level, two, 0, two.itemInHand(0), 1);
        assertEquals(List.of("damage:1/1"), level.log, "두 개째가 남으면 부서짐 이벤트가 없다");
        assertEquals(1, two.itemInHand(0).count());
    }

    @Test
    void entityDamageItemCancelAndChange() {
        var pig = new Pig(new DimensionTestLevel(org.domi.furnace.server.block.types.EndPortalBlock.OVERWORLD), 5);
        int[] mode = {0};   // 0 그대로, 1 취소, 2 피해량 7
        var events = new GameEvents() {
            @Override public int entityDamageItem(Entity e, ItemStack item, int damage, org.domi.furnace.api.event.entity.ItemDamageCause cause, Object other) { return mode[0] == 1 ? -1 : mode[0] == 2 ? 7 : damage; }
        };
        var tool = pickaxe(1, 0);
        assertEquals(3, ItemDamage.fire(events, pig, tool, 3, 3, org.domi.furnace.api.event.entity.ItemDamageCause.ITEM_USE, null));
        mode[0] = 1;
        assertEquals(-1, ItemDamage.fire(events, pig, tool, 3, 3, org.domi.furnace.api.event.entity.ItemDamageCause.ITEM_USE, null));
        mode[0] = 2;
        assertEquals(7, ItemDamage.fire(events, pig, tool, 3, 3, org.domi.furnace.api.event.entity.ItemDamageCause.ITEM_USE, null));
    }

    @Test
    void causeIsCarriedToTheEvent() {
        var level = new Lvl();
        var p = player();
        var actor = new PlayerActor(p, pickaxe(1, 0), ItemStack.EMPTY, 0);
        BlockBreaking.hurtAndBreak(level, actor, 0, actor.itemInHand(0), 1);
        BlockBreaking.hurtAndBreak(level, actor, 0, actor.itemInHand(0), 1, org.domi.furnace.api.event.entity.ItemDamageCause.BLOCK_BREAK, null);
        assertEquals(List.of(org.domi.furnace.api.event.entity.ItemDamageCause.ITEM_USE, org.domi.furnace.api.event.entity.ItemDamageCause.BLOCK_BREAK), level.causes);
    }
}

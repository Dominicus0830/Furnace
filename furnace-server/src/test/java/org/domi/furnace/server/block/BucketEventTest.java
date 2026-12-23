// 양동이 PlayerBucketFillEvent·PlayerBucketEmptyEvent(Paper): 뜰·부을 수 있는 칸을 정한 뒤 월드를 바꾸기 전에 불리고, 취소하면 월드·손이 그대로다.
package org.domi.furnace.server.block;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.ConcurrentEmbeddedChannel;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.item.ItemTools;
import org.domi.furnace.server.plugin.GameEvents;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class BucketEventTest {

    @BeforeAll
    static void install() {
        ItemContext.install(new org.domi.furnace.server.data.TagRegistries(
                org.domi.furnace.server.net.registry.RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
    }

    private static ItemStack item(String n) { return new ItemStack(ItemContext.id("minecraft:item", n), 1); }

    static final class Lvl extends BlockPlacementTest.TestLevel {
        boolean cancel;
        ItemStack fillResult, emptyLeft;
        final List<String> log = new ArrayList<>();
        @Override public GameEvents gameEvents() {
            return new GameEvents() {
                @Override public ItemStack bucketFill(Player p, String dimension, Pos pos, int face, int hand, ItemStack bucket, ItemStack filled) {
                    log.add("fill:" + pos + ":" + ItemTools.itemName(bucket) + ">" + ItemTools.itemName(filled));
                    return cancel ? null : fillResult != null ? fillResult : filled;
                }
                @Override public BucketEmpty bucketEmpty(Player p, String dimension, Pos target, Pos clicked, int face, int hand, ItemStack bucket) {
                    log.add("empty:" + target + ":" + clicked + ":" + ItemTools.itemName(bucket));
                    return cancel ? new BucketEmpty(true, false, null) : emptyLeft != null ? new BucketEmpty(false, true, emptyLeft) : BUCKET_EMPTY_DEFAULT;
                }
            };
        }
    }

    /** 바로 아래를 보는 플레이어. handle 은 진짜 서버 Player(이벤트는 플레이어일 때만 불린다). */
    static final class User extends BlockPlacementTest.Actor {
        final Player player = new Player(1, UUID.randomUUID(), "A", new ConcurrentEmbeddedChannel());
        User() { xRot = 90; }
        @Override public Object handle() { return player; }
    }

    private static final Pos GROUND = new Pos(0, -61, 0), ABOVE = new Pos(0, -60, 0);

    @Test
    void emptyCancelKeepsWorldAndBucket() {
        var level = new Lvl();
        var u = new User();
        u.hands[0] = item("water_bucket");
        level.cancel = true;
        var r = ItemUse.useItem(level, u, 0);
        assertFalse(r.consumesAction(), "취소하면 실패: " + r);
        assertEquals("minecraft:water_bucket", ItemTools.itemName(u.hands[0]));
        assertTrue(B.isAir(level.getBlockState(ABOVE)));
        assertEquals(List.of("empty:" + ABOVE + ":" + GROUND + ":minecraft:water_bucket"), level.log);

        level.cancel = false;
        r = ItemUse.useItem(level, u, 0);
        assertTrue(r.consumesAction(), "부었다: " + r);
        assertEquals("minecraft:bucket", ItemTools.itemName(u.hands[0]));
        assertFalse(B.isAir(level.getBlockState(ABOVE)));
    }

    @Test
    void emptyCanChangeWhatStaysInHand() {
        var level = new Lvl();
        var u = new User();
        u.hands[0] = item("water_bucket");
        level.emptyLeft = item("stick");
        ItemUse.useItem(level, u, 0);
        assertEquals("minecraft:stick", ItemTools.itemName(u.hands[0]));
    }

    @Test
    void fillCancelKeepsWaterAndCanChangeTheFilledItem() {
        var level = new Lvl();
        level.setBlock(ABOVE, Fluids.createLegacyBlock(Fluids.WATER_SOURCE), 3);
        var u = new User();
        u.hands[0] = item("bucket");

        level.cancel = true;
        var r = ItemUse.useItem(level, u, 0);
        assertFalse(r.consumesAction(), "취소하면 실패: " + r);
        assertEquals("minecraft:bucket", ItemTools.itemName(u.hands[0]));
        assertFalse(B.isAir(level.getBlockState(ABOVE)), "물이 그대로");
        assertEquals(List.of("fill:" + ABOVE + ":minecraft:bucket>minecraft:water_bucket"), level.log);

        level.cancel = false;
        level.fillResult = item("lava_bucket");
        r = ItemUse.useItem(level, u, 0);
        assertTrue(r.consumesAction(), "떴다: " + r);
        assertEquals("minecraft:lava_bucket", ItemTools.itemName(u.hands[0]));
        assertTrue(B.isAir(level.getBlockState(ABOVE)));
    }

    @Test
    void cauldronBucketsFireTheSameEvents() {
        var level = new Lvl();
        level.setBlock(ABOVE, B.defaultState("cauldron"), 3);
        var u = new User();
        var water = item("water_bucket");
        u.hands[0] = water;
        var hit = new Hit(ABOVE, Dir.UP, 0.5, -59.0, 0.5, false);

        level.cancel = true;
        var r = use(level, u, hit);
        assertEquals(ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION, r);
        assertEquals("minecraft:water_bucket", ItemTools.itemName(u.hands[0]));
        assertEquals(B.defaultState("cauldron"), level.getBlockState(ABOVE));

        level.cancel = false;
        use(level, u, hit);
        assertEquals("minecraft:bucket", ItemTools.itemName(u.hands[0]));
        assertNotEquals(B.defaultState("cauldron"), level.getBlockState(ABOVE));

        level.fillResult = item("lava_bucket");   // 돌려받은 아이템을 쥐여 준다
        use(level, u, hit);
        assertEquals("minecraft:lava_bucket", ItemTools.itemName(u.hands[0]));
        assertEquals(B.defaultState("cauldron"), level.getBlockState(ABOVE));
        assertEquals(List.of("empty:" + ABOVE + ":" + ABOVE + ":minecraft:water_bucket", "empty:" + ABOVE + ":" + ABOVE + ":minecraft:water_bucket",
                "fill:" + ABOVE + ":minecraft:bucket>minecraft:water_bucket"), level.log);
    }

    private static ItemInteractionResult use(Lvl level, User u, Hit hit) {
        int state = level.getBlockState(hit.pos());
        return BlockBehaviors.at(level, hit.pos(), state).useItemOn(u.hands[0], state, level, hit.pos(), u, 0, hit);
    }
}

// 되살아남 EntityResurrectEvent(Paper): 토템이 없어도 불리고(처음부터 취소), 처리기가 풀면 토템 없이 살며, 토템이 있어도 취소하면 토템을 안 쓰고 죽는다.
package org.domi.furnace.server.entity;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import org.domi.furnace.server.block.BlockPlacementTest;
import org.domi.furnace.server.plugin.GameEvents;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class ResurrectEventTest {

    @BeforeAll
    static void install() { TotemAndProtectionTest.install(); }

    static final class Lvl extends BlockPlacementTest.TestLevel {
        /** 0 토템 있으면 허용·없으면 취소(기본), 1 모두 허용, 2 모두 취소 */
        int mode;
        final List<Integer> hands = new ArrayList<>();
        @Override public GameEvents gameEvents() {
            return new GameEvents() {
                @Override public boolean entityResurrect(Entity e, int hand) {
                    hands.add(hand);
                    return mode == 1 || (mode == 0 && hand >= 0);
                }
            };
        }
    }

    private static Zombie zombie(Lvl level) {
        var z = new Zombie(level, level.nextEntityId());
        z.moveTo(0.5, -60, 0.5, 0, 0);
        level.addFreshEntity(z);
        return z;
    }

    @Test
    void handlerCanReviveWithoutATotemOrBlockTheTotem() {
        var level = new Lvl();
        var z = zombie(level);
        z.hurt(Entity.Damage.CACTUS, 1000f);
        assertTrue(z.isDeadOrDying(), "토템도 없고 취소 그대로면 죽는다");
        assertEquals(List.of(-1), level.hands);

        level = new Lvl();
        level.mode = 1;
        z = zombie(level);
        z.hurt(Entity.Damage.CACTUS, 1000f);
        assertFalse(z.isDeadOrDying(), "처리기가 취소를 풀면 토템 없이도 산다");
        assertEquals(1f, z.health(), 0.0f);

        level = new Lvl();
        level.mode = 2;
        z = zombie(level);
        z.setItemSlot(EquipmentSlot.OFFHAND, TotemAndProtectionTest.item("minecraft:totem_of_undying", 1));
        z.hurt(Entity.Damage.CACTUS, 1000f);
        assertTrue(z.isDeadOrDying(), "토템이 있어도 취소하면 죽는다");
        assertEquals(List.of(1), level.hands);
        assertFalse(z.getItemBySlot(EquipmentSlot.OFFHAND).isEmpty(), "취소하면 토템은 그대로");
    }
}

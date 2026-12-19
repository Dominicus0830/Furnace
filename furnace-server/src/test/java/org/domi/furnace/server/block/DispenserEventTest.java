// 발사기 기본 던지기의 BlockDispenseEvent: 취소하면 던지지 않고 아이템 그대로, 처리기가 아이템·속도를 바꿀 수 있다.
package org.domi.furnace.server.block;

import static org.junit.jupiter.api.Assertions.*;

import org.domi.furnace.server.entity.ItemEntity;
import org.domi.furnace.server.plugin.GameEvents;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class DispenserEventTest {

    @BeforeAll
    static void install() { DispenserBlockTest.install(); }

    @Test
    void blockDispenseEventCanCancelOrChangeItemAndVelocity() {
        GameEvents.Dispensed[] asked = {null};
        java.util.function.UnaryOperator<GameEvents.Dispensed>[] handler = new java.util.function.UnaryOperator[] {(java.util.function.UnaryOperator<GameEvents.Dispensed>) w -> w};
        var l = new DispenserBlockTest.Lvl() {
            @Override public GameEvents gameEvents() {
                return new GameEvents() {
                    @Override public boolean wantsBlockDispense() { return true; }
                    @Override public Dispensed blockDispense(String dimension, Pos pos, Dispensed what) { asked[0] = what; return handler[0].apply(what); }
                };
            }
        };
        var be = DispenserBlockTest.place(l, "dispenser", "east");
        be.items[4] = DispenserBlockTest.item("stone", 3);

        handler[0] = w -> null;   // 취소: 던지지 않고 아이템 그대로
        DispenserBlockTest.fire(l);
        assertEquals(3, be.items[4].count());
        assertEquals(0, DispenserBlockTest.entities(l, ItemEntity.class).size());
        assertEquals(1, asked[0].item().count());
        assertTrue(asked[0].vx() > 0.0);

        handler[0] = w -> new GameEvents.Dispensed(DispenserBlockTest.item("dirt", 1), 0.0, 1.0, 0.0);   // 아이템·속도 바꾸기
        DispenserBlockTest.fire(l);
        assertEquals(2, be.items[4].count());
        var items = DispenserBlockTest.entities(l, ItemEntity.class);
        assertEquals(1, items.size());
        assertEquals(DispenserBlockTest.item("dirt", 1).itemId(), items.get(0).getItem().itemId());
        assertEquals(1.0, items.get(0).vy(), 1e-9);
    }

    @Test
    void projectileFlintAndBoneMealDispenseCanBeCancelled() {
        java.util.function.UnaryOperator<GameEvents.Dispensed>[] handler = new java.util.function.UnaryOperator[] {(java.util.function.UnaryOperator<GameEvents.Dispensed>) w -> null};
        int[] calls = {0};
        var l = new DispenserBlockTest.Lvl() {
            @Override public GameEvents gameEvents() {
                return new GameEvents() {
                    @Override public boolean wantsBlockDispense() { return true; }
                    @Override public Dispensed blockDispense(String dimension, Pos pos, Dispensed what) { calls[0]++; return handler[0].apply(what); }
                };
            }
        };
        var be = DispenserBlockTest.place(l, "dispenser", "east");
        for (String id : new String[] {"arrow", "flint_and_steel", "bone_meal"}) {
            be.items[4] = DispenserBlockTest.item(id, 2);
            int before = calls[0];
            DispenserBlockTest.fire(l);
            assertEquals(before + 1, calls[0], id);   // 전용 동작에서도 이벤트가 한 번 불린다
            assertEquals(2, be.items[4].count(), id); // 취소: 소모되지 않는다
        }
        assertEquals(0, DispenserBlockTest.entities(l, ItemEntity.class).size());
    }
}

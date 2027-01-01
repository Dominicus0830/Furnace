// 바닥 아이템 이벤트(Paper ItemDespawnEvent·ItemMergeEvent): 사라지기 직전·합치기 직전에 불리고, 취소하면 나이를 0 으로 되돌리거나 합치지 않는다.
package org.domi.furnace.server.entity;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.plugin.GameEvents;
import org.junit.jupiter.api.Test;

class ItemEntityEventsTest {

    private static ItemEntity item(DimensionTestLevel level, double x, int count) {
        var it = new ItemEntity(level, level.nextEntityId(), x, -60, 8, B.stack("minecraft:stick", count));
        level.addFreshEntity(it);
        return it;
    }

    @Test
    void despawnEventCancelResetsAgeAndMergeEventCancelKeepsBothStacks() {
        var level = new DimensionTestLevel("minecraft:overworld");
        boolean[] cancel = {true};
        List<String> log = new ArrayList<>();
        level.events = new GameEvents() {
            @Override public boolean itemDespawn(Entity item) { log.add("despawn"); return !cancel[0]; }
            @Override public boolean itemMerge(Entity src, Entity dest) { log.add("merge:" + (src == dest)); return !cancel[0]; }
        };

        // 사라짐: 나이가 차기 직전에서 한 틱 → 이벤트, 취소면 나이 0 으로 되돌리고 남는다
        var a = item(level, 8.5, 3);
        a.setAge(5999);
        a.inactiveTick();
        assertEquals(List.of("despawn"), log);
        assertFalse(a.isRemoved());
        assertEquals(0, a.age());
        // 취소하지 않으면 사라진다
        cancel[0] = false;
        a.setAge(5999);
        a.inactiveTick();
        assertTrue(a.isRemoved());

        // 합치기: 취소면 둘 다 그대로, 아니면 합쳐진다
        log.clear();
        cancel[0] = true;
        var b = item(level, 8.5, 3);
        var c = item(level, 8.6, 4);
        b.mergeWithNeighbours();
        c.mergeWithNeighbours();
        assertFalse(log.isEmpty(), "합치기 이벤트가 불렸다");
        assertEquals(3, b.getItem().count());
        assertEquals(4, c.getItem().count());
        cancel[0] = false;
        b.mergeWithNeighbours();
        assertEquals(7, b.getItem().count() + c.getItem().count() - (b.isRemoved() ? b.getItem().count() : 0) - (c.isRemoved() ? c.getItem().count() : 0), "한쪽으로 합쳐졌다");
        assertTrue(b.isRemoved() ^ c.isRemoved());
    }

    /** furnace.yml items.despawn-ticks: 종류별 시간, 안 사라짐, 도는 중 바꾸기, 바닐라 Age 칸(짧은 수)을 넘는 나이의 저장. */
    @Test
    void despawnTimeFollowsTheSettings() {
        var level = new DimensionTestLevel("minecraft:overworld");
        level.game = org.domi.furnace.server.config.game.GameTest.values("items:\n  despawn-ticks: 40000\n  by-item:\n    stick: {despawn-ticks: 100}\n");
        var stick = item(level, 8.5, 3);
        stick.setAge(98);
        stick.inactiveTick();
        assertFalse(stick.isRemoved());
        stick.inactiveTick();
        assertTrue(stick.isRemoved());

        var stone = new ItemEntity(level, level.nextEntityId(), 2, -60, 2, B.stack("minecraft:stone", 1));
        level.addFreshEntity(stone);
        stone.setAge(39_000);
        stone.inactiveTick();
        assertFalse(stone.isRemoved());
        var loaded = new ItemEntity(level, level.nextEntityId(), 2, -60, 2, B.stack("minecraft:stone", 1));
        loaded.load(stone.saveWithoutId(new org.domi.furnace.server.net.io.nbt.NbtCompound()));
        assertEquals(39_001, loaded.age(), "저장했다 읽어도 나이가 그대로");

        level.game = org.domi.furnace.server.config.game.GameTest.values("items: {despawn-ticks: -1}\n");
        stone.setAge(1_000_000);
        stone.inactiveTick();
        assertFalse(stone.isRemoved(), "-1 이면 안 사라진다");
        level.game = org.domi.furnace.server.config.game.GameValues.DEFAULT;
        stone.inactiveTick();
        assertTrue(stone.isRemoved(), "바꾼 값이 이미 떨어진 아이템에도 닿는다");
    }

    @Test
    void transformEventCancelKeepsTheOldMobAndReasonFollowsTheCause() {
        var level = new DimensionTestLevel("minecraft:overworld");
        boolean[] cancel = {true};
        List<String> log = new ArrayList<>();
        level.events = new GameEvents() {
            @Override public boolean entityTransform(Entity from, Entity to, String reason) {
                log.add(reason + ":" + (from != to) + ":" + to.isRemoved());
                return !cancel[0];
            }
        };
        var zombie = new Zombie(level, level.nextEntityId());
        zombie.moveTo(8, -60, 8, 0, 0);
        level.addFreshEntity(zombie);
        assertNull(zombie.convertTo(new Drowned(level, level.nextEntityId()), true, "DROWNED"), "취소하면 null");
        assertFalse(zombie.isRemoved(), "옛 몹이 남는다");
        assertEquals(List.of("DROWNED:true:false"), log);
        cancel[0] = false;
        var drowned = zombie.convertTo(new Drowned(level, level.nextEntityId()), true, "DROWNED");
        assertNotNull(drowned);
        assertTrue(zombie.isRemoved());
    }

    /** Paper finishConversion: 변환이 취소되면 오버월드에 있던 시간을 0 으로 되돌려 300틱 뒤에 다시 한다(안 되돌리면 매 틱 소리와 이벤트가 되풀이된다). */
    @Test
    void cancelledZombificationStartsCountingAgain() {
        var level = new DimensionTestLevel("minecraft:overworld");
        int[] asked = {0};
        level.events = new GameEvents() {
            @Override public boolean entityTransform(Entity from, Entity to, String reason) {
                asked[0]++;
                return false;
            }
        };
        var piglin = new Piglin(level, level.nextEntityId());
        piglin.moveTo(8, -60, 8, 0, 0);
        level.addFreshEntity(piglin);
        piglin.setConversionTime(AbstractPiglin.CONVERSION_TIME);
        piglin.customServerAiStep();
        assertEquals(1, asked[0]);
        assertEquals(0, piglin.timeInOverworld());
        piglin.customServerAiStep();
        assertEquals(1, asked[0], "다음 틱에 다시 묻지 않는다");
        assertEquals(1, piglin.timeInOverworld());

        var hoglin = new Hoglin(level, level.nextEntityId());
        hoglin.moveTo(8, -60, 8, 0, 0);
        level.addFreshEntity(hoglin);
        hoglin.setConversionTime(Hoglin.CONVERSION_TIME);
        hoglin.customServerAiStep();
        assertEquals(2, asked[0]);
        assertEquals(0, hoglin.timeInOverworld());
    }
}

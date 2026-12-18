// 퇴비통 이벤트 시험: 구독자가 있으면 Paper 처럼 난수를 먼저 뽑고(CompostItemEvent·EntityCompostItemEvent), 처리기가 단계 오름을 바꾸거나 엔티티 쪽을 취소할 수 있다.
package org.domi.furnace.server.block;

import static org.junit.jupiter.api.Assertions.*;

import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.block.types.ComposterBlock;
import org.domi.furnace.server.entity.Entities;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class ComposterEventTest {

    @BeforeAll
    static void install() {
        org.domi.furnace.server.item.ItemContext.install(new org.domi.furnace.server.data.TagRegistries(
                org.domi.furnace.server.net.registry.RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
    }

    private static final Pos POS = new Pos(1, -60, 1);

    @Test
    void compostEventsCanCancelOrChangeTheLevelRaise() {
        int[] verdict = {1};   // 1 단계 오름, 0 안 오름, -1 취소
        int[] asked = {0};
        Object[] lastWho = {"unset"};
        var level = new BlockPlacementTest.TestLevel() {
            @Override public org.domi.furnace.server.plugin.GameEvents gameEvents() {
                return new org.domi.furnace.server.plugin.GameEvents() {
                    @Override public boolean wantsCompostEvent() { return true; }
                    @Override public int compostItem(org.domi.furnace.server.entity.Rider who, String dimension, Pos pos, org.domi.furnace.server.entity.ItemStack stack, boolean willRaise) {
                        asked[0]++;
                        lastWho[0] = who;
                        return verdict[0];
                    }
                };
            }
        };
        int state = B.defaultState("minecraft:composter");
        var wheat = B.stack("minecraft:wheat", 4);

        // 호퍼 같은 비엔티티(who 없음): 단계 오름을 그대로 따른다
        int up = ComposterBlock.insertItem(null, state, level, wheat, POS);
        assertEquals(1, asked[0]);
        assertNull(lastWho[0]);
        assertEquals(1, B.prop("level").intValue(up));

        verdict[0] = 0;
        assertEquals(1, B.prop("level").intValue(ComposterBlock.insertItem(null, up, level, wheat, POS)), "안 오르게 바꾸면 그대로");

        // 엔티티(주민 등)가 넣을 때: 취소하면 -1(아이템·통 그대로)
        var zombie = (org.domi.furnace.server.entity.Rider) Entities.create(level, "minecraft:zombie");
        verdict[0] = -1;
        assertEquals(-1, ComposterBlock.insertItemBy(zombie, state, level, wheat, POS));
        assertSame(zombie, lastWho[0]);
    }
}

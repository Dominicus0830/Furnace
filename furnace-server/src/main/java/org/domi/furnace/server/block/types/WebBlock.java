// 바닐라 WebBlock: 거미줄. 안에 든 엔티티를 느리게 한다(엔티티 동작뿐).
package org.domi.furnace.server.block.types;

import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockLevel;
import org.domi.furnace.server.block.Pos;

import org.domi.furnace.server.block.BlockBehavior;

@VanillaPort("net.minecraft.world.level.block.WebBlock")
public class WebBlock extends BlockBehavior {

    public WebBlock(int block) { super(block); }

    /** entityInside: makeStuckInBlock(0.25, 0.05, 0.25) — 거미줄 짜기(WEAVING) 효과 생물이면 (0.5, 0.25, 0.5). */
    @Override
    public void entityInside(int state, BlockLevel level, Pos pos, org.domi.furnace.server.entity.Entity entity) {
        if (entity instanceof org.domi.furnace.server.entity.Spider) return;   // Spider.makeStuckInBlock: 거미줄이면 무시(CaveSpider 포함)
        if (entity instanceof org.domi.furnace.server.entity.LivingEntity le && le.hasEffect(org.domi.furnace.server.effect.MobEffect.WEAVING)) {
            entity.makeStuckInBlock(WEAVING_XZ, WEAVING_Y, WEAVING_XZ);
        } else {
            entity.makeStuckInBlock(STUCK_XZ, STUCK_Y, STUCK_XZ);
        }
    }

    // 몹·플레이어(서버 이동의 그림자)가 같은 숫자를 쓴다
    public static final double WEAVING_XZ = 0.5, WEAVING_Y = 0.25;
    public static final double STUCK_XZ = 0.25, STUCK_Y = 0.05F;
}

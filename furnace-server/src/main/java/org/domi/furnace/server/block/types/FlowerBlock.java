// 바닐라 FlowerBlock: 꽃. 덤불처럼 흙류 위에서 살고(모양은 위치 어긋남), 수상한 스튜 효과는 아이템 쪽.
package org.domi.furnace.server.block.types;

import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.effect.MobEffectInstance;

@VanillaPort("net.minecraft.world.level.block.FlowerBlock")
public class FlowerBlock extends VegetationBlock {

    public FlowerBlock(int block) { super(block); }

    /** getBeeInteractionEffect: 이 꽃을 먹거나 닿은 벌이 얻는 효과(없으면 null). */
    public MobEffectInstance beeInteractionEffect() { return null; }
}

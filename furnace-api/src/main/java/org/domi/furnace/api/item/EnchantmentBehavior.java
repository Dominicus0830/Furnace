// 코드로 만든 마법부여(또는 바닐라 마법부여)에 붙이는 효과. 아이템 동작(ItemBehavior)과 같은 자리에서, 그 마법부여가 걸린 스택이면 불린다.
package org.domi.furnace.api.item;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.entity.EquipmentSlot;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.world.BlockData;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.api.world.World;

/**
 * 안 고친 메서드는 아무 일도 하지 않고, 바닐라 동작(그 마법부여의 데이터 팩 효과 포함)은 그대로다. 모두 그 플레이어를 가진 region 스레드에서 불린다.
 * {@link EnchantmentBehaviors#register} 로 건다.
 */
public interface EnchantmentBehavior {

    /** 이 마법부여가 걸린 아이템을 주 손에 들고 근접 공격으로 생물을 맞힌 뒤. level 은 그 스택의 레벨. */
    default void onAttack(Player attacker, Entity target, ItemStack weapon, int level) {}

    /** 이 마법부여가 걸린 아이템을 주 손에 들고 블록을 캔 뒤(크리에이티브 제외). block 은 부수기 전 상태. */
    default void onMine(Player player, World world, BlockPos pos, BlockData block, ItemStack tool, int level) {}

    /** 이 마법부여가 걸린 아이템을 손이나 방어구 칸에 둔 동안 매 틱(칸마다 따로). 자주 불리니 가볍게 쓴다. */
    default void onTick(Player player, EquipmentSlot slot, ItemStack stack, int level) {}
}

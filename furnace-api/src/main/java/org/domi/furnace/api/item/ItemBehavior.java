// 플러그인이 아이템에 붙이는 동작({@link ItemBehaviors}). 바닐라가 아이템 종류의 use·useOn·interactLivingEntity·onUseTick·releaseUsing·hurtEnemy·mineBlock·inventoryTick 을 부르는 자리에서 같은 차례로 불린다.
// 모두 그 플레이어를 가진 region 스레드에서 불린다. 안 고친 메서드는 아무 일도 하지 않고 바닐라 동작이 그대로 이어진다.
package org.domi.furnace.api.item;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.world.BlockData;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.api.world.World;

public interface ItemBehavior {

    /** 허공 오른쪽 클릭(바닐라 Item.use). PASS 면 바닐라 동작(먹기·활·던지기·장착 …)이 이어지고, 그 밖이면 바닐라 동작은 건너뛴다. 재사용 대기 중이면 불리지 않는다. */
    default ItemUseResult use(ItemUseContext ctx) { return ItemUseResult.PASS; }

    /**
     * 블록 오른쪽 클릭(바닐라 Item.useOn). 블록 자신의 반응(문 열기·상자 열기)이 먼저 불리고, 블록이 넘겼을 때만 여기로 온다.
     * PASS 면 바닐라(블록 설치·부싯돌·뼛가루 …)가 이어진다.
     */
    default ItemUseResult useOn(ItemUseContext ctx) { return ItemUseResult.PASS; }

    /**
     * 엔티티(플레이어 포함) 오른쪽 클릭(바닐라 Item.interactLivingEntity). PlayerInteractEntityEvent 뒤, 이름표와 같은 자리라 엔티티 자신의 반응(거래 창·먹이 주기·
     * 타기)보다 먼저 불린다. PASS 면 그 반응이 이어진다. ctx 의 block·face 는 null. 바닐라처럼 재사용 대기는 보지 않는다.
     */
    default ItemUseResult useOnEntity(ItemUseContext ctx, Entity target) { return ItemUseResult.PASS; }

    /** {@link ItemUseContext#startUsing} 뒤 누르고 있는 동안 매 틱(바닐라 Item.onUseTick). 자주 불리니 가볍게 쓴다. */
    default void useTick(ItemUsingContext ctx) {}

    /** 다 채우기 전에 손을 뗐다(바닐라 Item.releaseUsing — 활 쏘기 자리). */
    default void releaseUsing(ItemUsingContext ctx) {}

    /** 정한 틱을 다 채웠다(바닐라 Item.finishUsingItem — 먹기가 끝나는 자리). 아이템은 저절로 줄지 않는다({@link ItemUsingContext#setStack}). */
    default void finishUsing(ItemUsingContext ctx) {}

    /** 손을 떼거나 다 채우지 못하고 끊겼다: 든 칸·아이템이 바뀜, 손 바꾸기, 죽음, 나감, 플러그인이 멈춤. 모아 둔 효과를 치우는 자리다. */
    default void cancelUsing(ItemUsingContext ctx) {}

    /** 근접 공격으로 생물을 맞힌 뒤(바닐라 Item.hurtEnemy). 무기 내구도 소모는 바닐라대로 따로 된다. */
    default void hurtEnemy(Player attacker, Entity target, ItemStack weapon) {}

    /** 이 아이템을 들고 블록을 캔 뒤(바닐라 Item.mineBlock, 크리에이티브 제외). block 은 부수기 전 상태. */
    default void mineBlock(Player player, World world, BlockPos pos, BlockData block, ItemStack tool) {}

    /**
     * 플레이어 인벤토리에 있는 동안 매 틱(바닐라 Item.inventoryTick). slot 은 Bukkit 칸 번호(0~8 단축 칸, 9~35, 36~39 방어구 발→머리, 40 왼손),
     * selected 는 그 칸을 주 손에 들고 있는가. 자주 불리니 가볍게 쓴다.
     */
    default void inventoryTick(Player player, ItemStack stack, int slot, boolean selected) {}
}

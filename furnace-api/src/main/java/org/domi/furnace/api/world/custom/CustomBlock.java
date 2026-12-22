// 월드에 놓인 사용자 블록 하나의 손잡이 — 동작 콜백이 받는다. 그 칸을 가진 region 스레드에서만 쓴다.
package org.domi.furnace.api.world.custom;

import java.util.List;
import java.util.Optional;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.inventory.Inventory;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.nbt.NbtCompound;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.api.world.World;

/** 동작 콜백 안이나 {@link CustomBlocks#atNow} 로 얻는다. 모든 메서드는 그 칸을 가진 region 스레드에서만. */
public interface CustomBlock {

    CustomBlockType type();

    World world();

    BlockPos pos();

    /** 이 칸의 데이터(사본). 처음은 빈 것. */
    NbtCompound data();

    /** 데이터를 바꾼다(사본을 저장, 청크를 저장 대상으로 표시). 블록이 이미 빠졌으면({@link CustomBlockBehavior#removed} 안 포함) 아무 일도 없다.
     * 같은 칸의 다른 손잡이에도 곧바로 보인다. */
    void setData(NbtCompound data);

    /** 아직 월드에 있는가(빠졌으면 거짓 — 이 손잡이는 그 뒤 데이터 읽기만 된다). */
    boolean isPresent();

    /**
     * 아이템 칸 slot 의 내용(빈 칸은 {@link ItemStack#EMPTY}). 명세에 {@link CustomBlockSpec#inventory} 가 없으면 IllegalStateException, 범위 밖이면 IndexOutOfBoundsException.
     * 블록이 빠진 뒤에도({@link CustomBlockBehavior#removed}) 읽을 수 있다.
     */
    ItemStack item(int slot);

    /** 아이템 칸을 바꾼다(저장 표시·비교기 갱신, 열어 둔 창에도 보인다). {@link CustomBlockBehavior#canInsert} 는 묻지 않는다. 예외는 {@link #item} 과 같다. */
    void setItem(int slot, ItemStack stack);

    /** 아이템 칸의 살아 있는 핸들({@link World#inventoryAt} 과 같은 것). 명세에 없거나 블록이 이미 빠졌으면 빈 값. */
    Optional<Inventory> inventory();

    /** player 에게 아이템 칸 창을 연다(8칸 안에 있어야 열려 있는다). 아이템 칸이 없거나 블록이 이미 빠졌으면 false, 열기를 맡겼으면 true. */
    boolean openInventory(Player player);

    /** delay 틱 뒤 {@link CustomBlockBehavior#tick} 을 예약한다(바닐라 scheduleTick — 바탕 블록 종류로 예약되고 그때도 이 블록이면 불린다). */
    void scheduleTick(int delay);

    /** 바닐라 Level#destroyBlock 처럼 부순다(효과·드롭·이웃 갱신). 드롭은 drop 이 참일 때 {@link CustomBlockBehavior#drops}. 부쉈으면 true. */
    boolean destroy(boolean drop);

    /** 명세가 정한 기본 드롭: 전리품 표가 있으면 그것, 아니면 명세 아이템 하나(폭발이면 1/반경 확률). 도구 판정은 부르는 쪽(플레이어가 캘 때는 맞는 도구일 때만 드롭을 묻는다). player 는 null 일 수 있다. */
    List<ItemStack> defaultDrops(Player player, ItemStack tool, Float explosionRadius);
}

// 사용자 블록 종류의 동작 — 종류마다 객체 하나. 모든 콜백은 그 칸을 가진 region 스레드에서 바닐라와 같은 자리·차례에 불린다.
package org.domi.furnace.api.world.custom;

import java.util.List;
import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.item.ItemUseContext;
import org.domi.furnace.api.item.ItemUseResult;
import org.domi.furnace.api.world.BlockFace;
import org.domi.furnace.api.world.BlockPos;

/**
 * 필요한 것만 재정의한다. 재정의하지 않은 걸개는 아무 일도 하지 않는다(바탕 상태의 바닐라 반응도 하지 않는다 — 음표 블록이어도 음이 바뀌지 않는다).
 * <pre>{@code
 * var ore = customBlocks().register(plugin, "ruby_ore",
 *     CustomBlockSpec.of(BlockData.parse("minecraft:note_block[instrument=banjo,note=3,powered=false]"))
 *         .breakAs(BlockData.of("minecraft:iron_ore")).item(ruby),
 *     new CustomBlockBehavior() {
 *         public ItemUseResult use(CustomBlock b, ItemUseContext ctx) { ctx.player().sendMessage(Text.of("반짝")); return ItemUseResult.SUCCESS; }
 *     });
 * }</pre>
 */
public interface CustomBlockBehavior {

    /** 놓인 뒤(아이템으로 놓았거나 {@link CustomBlocks#place}). placer 는 없을 수 있다. 바닐라 Block#setPlacedBy 자리. */
    default void placed(CustomBlock block, Player placer) {}

    /** 이 칸에 있을 수 있는가(바닐라 canSurvive). 아이템으로 놓을 때와 이웃 모양이 바뀔 때 물어, 거짓이면 놓지 않거나 부서진다(드롭 포함). */
    default boolean canSurvive(CustomBlock block) { return true; }

    /**
     * 오른쪽 클릭(바닐라 useItemOn·useWithoutItem 자리 — 손마다 한 번, 웅크리고 손에 뭔가 들었으면 불리지 않는다).
     * PASS 면 손에 든 아이템의 사용(블록 놓기 등)이 이어지고, 그 밖이면 거기서 끝난다.
     */
    default ItemUseResult use(CustomBlock block, ItemUseContext ctx) { return ItemUseResult.PASS; }

    /** 왼쪽 클릭으로 캐기 시작(바닐라 attack). */
    default void attack(CustomBlock block, Player player) {}

    /** 이웃 블록이 바뀌었다(바닐라 neighborChanged — 레드스톤 신호 변화도 여기로 온다). from 은 바뀐 칸. */
    default void neighborChanged(CustomBlock block, BlockPos from) {}

    /** {@link CustomBlock#scheduleTick} 으로 예약한 틱. */
    default void tick(CustomBlock block) {}

    /** 무작위 틱({@link CustomBlockSpec#randomlyTicking} 일 때만). */
    default void randomTick(CustomBlock block) {}

    /**
     * 매 틱({@link CustomBlockSpec#ticking} 일 때만) — 바닐라 블록 엔티티 틱(화로·깔때기)과 같은 자리·같은 조건. 놓인 다음 틱부터 불린다.
     * 칸마다 매 틱이므로 가볍게. 진행 값은 {@link CustomBlock#setData} 로 두면 저장된다.
     */
    default void blockTick(CustomBlock block) {}

    /**
     * 칸 slot 에 stack 을 넣어도 되는가({@link CustomBlockSpec#inventory} 가 있을 때). side 는 깔때기가 넣는 면(이 블록의 면 — 위에서 넣으면 UP), 플레이어가 창에서 넣으면 null.
     * 플러그인의 {@link CustomBlock#setItem} 에는 묻지 않는다. 자주 불린다 — 값만 보고 답한다.
     */
    default boolean canInsert(CustomBlock block, int slot, ItemStack stack, BlockFace side) { return true; }

    /** 칸 slot 의 stack 을 빼도 되는가. side 는 깔때기가 빼는 면(아래 깔때기면 DOWN), 플레이어가 창에서 빼면 null. {@link #canInsert} 와 같은 규칙. */
    default boolean canExtract(CustomBlock block, int slot, ItemStack stack, BlockFace side) { return true; }

    /**
     * 아이템 칸이 바뀌었다(창·깔때기·{@link CustomBlock#setItem}·명령). 한 번 옮기는 데 여러 번 불릴 수 있고, 이 걸개 안에서 바꾼 것으로는 다시 불리지 않는다.
     * 늘 도는 틱 대신 여기서 {@link CustomBlock#scheduleTick} 으로 깨우면 쉬는 기계가 틱을 쓰지 않는다.
     */
    default void inventoryChanged(CustomBlock block) {}

    /** 땅에 선 엔티티가 이 블록을 디뎠다(바닐라 stepOn, 매 틱). 가볍게. */
    default void stepOn(CustomBlock block, Entity entity) {}

    /**
     * 부서질 때 떨굴 것. 플레이어가 캘 때(크리에이티브 제외, 맞는 도구일 때만 — breakAs 기준)·폭발(explosionRadius 가 있으면 그 반경)·
     * {@link CustomBlock#destroy}·이웃 때문에 부서질 때. 기본은 {@link CustomBlock#defaultDrops}.
     */
    default List<ItemStack> drops(CustomBlock block, Player player, ItemStack tool, Float explosionRadius) {
        return block.defaultDrops(player, tool, explosionRadius);
    }

    /**
     * 이 칸이 다른 사용자 블록의 복사로 생겼다(/clone·구조물 블록·템플릿 배치). 데이터와 아이템 칸은 이미 옮겨져 있고 {@link #placed} 는 불리지 않는다.
     * 데이터에 든 유일한 값(짝 엔티티 UUID 등)을 새로 정할 자리. 배치가 모두 끝난 뒤 불린다.
     * 청크 생성 중에 템플릿이 놓은 칸은 그 청크가 월드에 붙은 뒤(종류가 그때 등록돼 있지 않으면 등록될 때) 한 번 불린다.
     */
    default void copied(CustomBlock block) {}

    /** 칸에서 빠진 뒤(부서짐·폭발·다른 블록으로 덮임 어느 길이든). 손잡이로 데이터·아이템 칸은 읽을 수 있다. 붙인 보스 바·작업 정리용.
     * 아이템 칸의 남은 내용물은 이 걸개 뒤에 쏟는다({@link CustomBlockInventory#dropOnRemove}) — 여기서 {@link CustomBlock#setItem} 으로 비운 칸은 쏟지 않는다. */
    default void removed(CustomBlock block) {}
}

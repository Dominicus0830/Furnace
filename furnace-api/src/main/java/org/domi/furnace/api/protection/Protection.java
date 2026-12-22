// "이 플레이어가 여기서 부수기·놓기·공격을 할 수 있나?"를 실제로 하지 않고 묻는다. Furnace.protection() 이 돌려준다.
//
// 서버 규칙(게임 모드, 월드 높이·보더, 스폰 보호, PvP·팀)을 먼저 보고, 통과하면 같은 동작의 이벤트(BlockBreakEvent, BlockPlaceEvent,
// EntityDamageEvent·HangingBreakEvent·VehicleDamageEvent)를 시험용으로 낸다. 그래서 보호 플러그인(Bukkit 플러그인 포함)은 고치지 않아도 답한다.
// 시험용 이벤트는 event.isSimulated() 가 true 이고 MONITOR 처리기는 불리지 않는다. 서버는 월드·엔티티·아이템을 바꾸지 않는다.
// MONITOR 가 아닌 우선순위에서 취소 말고 다른 일(보상 지급 등)을 하는 처리기는 그 일도 하게 된다 — Furnace 를 아는 플러그인은 isSimulated() 면 건너뛴다.
//
// 스레드: 그 칸(또는 대상)을 가진 region 스레드에서 부른다(같은 자리의 이벤트 처리기 안이면 맞다). 다른 스레드면 ThreadOwnershipException.
package org.domi.furnace.api.protection;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.world.BlockData;
import org.domi.furnace.api.world.BlockPos;

public interface Protection {

    /** 그 블록을 부술 수 있는가. 거리(손이 닿는가)와 캐는 시간은 보지 않는다. */
    ProtectionResult canBreak(Player player, String world, BlockPos pos);

    /** 그 칸에 그 블록을 놓을 수 있는가. against 는 눌렀다고 칠 맞닿은 블록(모험 모드 can_place_on 이 본다). 자리가 비었는지는 보지 않는다. */
    ProtectionResult canPlace(Player player, String world, BlockPos pos, BlockData block, BlockPos against);

    /** 아래 블록을 눌러 놓는다고 치고 묻는다. */
    default ProtectionResult canPlace(Player player, String world, BlockPos pos, BlockData block) {
        return canPlace(player, world, pos, block, new BlockPos(pos.x(), pos.y() - 1, pos.z()));
    }

    /** 그 개체를 근접 공격할 수 있는가. 거리와 피격 무적 시간은 보지 않는다. */
    ProtectionResult canAttack(Player player, Entity target);
}

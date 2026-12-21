// 폭발 결과(World#explodeNow).
package org.domi.furnace.api.world;

import java.util.List;
import java.util.Map;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.math.Vector3d;

/**
 * @param cancelled  플러그인이 EntityExplodeEvent·BlockExplodeEvent 를 취소했는가
 * @param blown      실제로 터진 칸(이벤트가 고친 뒤의 목록)
 * @param knockback  밀린 플레이어와 그 밀림(클라이언트로 보낸 값)
 */
public record ExplosionOutcome(boolean cancelled, List<BlockPos> blown, Map<Player, Vector3d> knockback) {}

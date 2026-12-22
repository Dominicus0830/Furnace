// region 사이를 함께 넘어가는 승객 묶음: 한 탈것 위의 승객의 승객까지(탈것 자신은 빼거나 넣거나 부르는 쪽이 정한다).
// 떠나는 region 이 자기 목록에서 뺀 뒤 만들고, 편입하는 region 이 한 번에 넣는다 — 탈것과 승객이 서로 다른 region 스레드에 놓이는 틈이 없다.
package org.domi.furnace.server.world;

import java.util.List;
import org.domi.furnace.server.entity.Entity;
import org.domi.furnace.server.entity.Player;

public record RiderGroup(List<Player> players, List<Entity> entities) {}

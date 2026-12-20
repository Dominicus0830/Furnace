// 시선 엔티티 판정의 맞은 결과: 맞은 엔티티와 맞은 지점(월드 좌표).
package org.domi.furnace.api.world;

import org.domi.furnace.api.entity.Entity;

public record EntityRayHit(Entity entity, double x, double y, double z) {}

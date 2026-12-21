// 전리품 표를 굴릴 때 넘기는 값(바닐라 LootParams). 없는 값은 null — 그 값을 묻는 조건은 바닐라처럼 거짓이 된다.
package org.domi.furnace.api.loot;

import java.util.Objects;
import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.world.Location;

/**
 * 굴리기 위치와 선택 값. {@code LootContext.at(location).killer(player).luck(1f)} 처럼 만든다(불변 — with 는 새 값을 준다).
 *
 * @param location   굴리는 곳(월드·좌표). 바이옴·날씨·위치 조건이 이 칸을 본다
 * @param tool       쓴 도구(블록 표의 행운·섬세한 손길 조건), 없으면 null
 * @param thisEntity 그 표의 주인공 엔티티(몹 드롭이면 죽은 몹, 낚시면 낚는 사람), 없으면 null
 * @param killer     죽이거나 연 엔티티. 플레이어면 "플레이어가 죽임" 조건도 참이 된다. 없으면 null
 * @param luck       운(바닐라 Player.getLuck — 행운 효과·낚시 바다의 행운)
 */
public record LootContext(Location location, ItemStack tool, Entity thisEntity, Entity killer, float luck) {

    public LootContext {
        Objects.requireNonNull(location, "location");
    }

    /** 그 위치에서, 다른 값 없이. */
    public static LootContext at(Location location) { return new LootContext(location, null, null, null, 0f); }

    public LootContext tool(ItemStack tool) { return new LootContext(location, tool, thisEntity, killer, luck); }

    public LootContext thisEntity(Entity entity) { return new LootContext(location, tool, entity, killer, luck); }

    public LootContext killer(Entity killer) { return new LootContext(location, tool, thisEntity, killer, luck); }

    public LootContext luck(float luck) { return new LootContext(location, tool, thisEntity, killer, luck); }
}

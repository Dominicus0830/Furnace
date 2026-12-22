// PlayerNaturallySpawnCreaturesEvent — 틱마다 플레이어 둘레의 자연 스폰을 하기 전에 플레이어마다 불린다. 스폰 반경을 줄이거나 취소할 수 있다.
// 취소하면 그 플레이어 둘레에서는 이번 틱에 몹이 저절로 생기지 않는다(다른 플레이어 둘레면 생긴다). 플레이어의 region 스레드에서 불린다.
package org.domi.furnace.api.event.player;

import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.Cancellable;

public final class PlayerNaturallySpawnCreaturesEvent extends PlayerEvent implements Cancellable {

    private int spawnRadius;
    private boolean cancelled;

    public PlayerNaturallySpawnCreaturesEvent(Player player, int spawnRadius) {
        super(player);
        this.spawnRadius = spawnRadius;
    }

    /** 스폰 반경(청크). 기본 8, 시야 거리가 더 짧으면 그 값. */
    public int spawnRadius() { return spawnRadius; }

    public void spawnRadius(int spawnRadius) { this.spawnRadius = spawnRadius; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}

// 플레이어가 독서대 화면의 "책 꺼내기" 버튼을 눌러 책을 가져가기 직전(건축 권한을 확인한 뒤)에 불린다(Paper PlayerTakeLecternBookEvent). 취소하면 책이 독서대에 남는다.
package org.domi.furnace.api.event.player;

import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.world.BlockPos;

public final class PlayerTakeLecternBookEvent extends PlayerEvent implements Cancellable {

    private final String world;
    private final BlockPos lectern;
    private boolean cancelled;

    public PlayerTakeLecternBookEvent(Player player, String world, BlockPos lectern) {
        super(player);
        this.world = world;
        this.lectern = lectern;
    }

    public String world() { return world; }

    /** 독서대 블록 칸. */
    public BlockPos lectern() { return lectern; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}

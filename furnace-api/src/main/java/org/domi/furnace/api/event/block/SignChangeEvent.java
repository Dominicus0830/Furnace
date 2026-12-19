// 플레이어가 표지판 글을 바꿨을 때, 새 글을 만든 뒤 적용 전에 그 칸 region 스레드에서 불린다(Paper SignChangeEvent).
// 취소하면 글이 그대로다. 줄은 4개이고 바꾼 줄만 반영된다.
package org.domi.furnace.api.event.block;

import java.util.ArrayList;
import java.util.List;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.api.world.BlockPos;

public final class SignChangeEvent extends BlockEvent implements Cancellable {

    private final Player player;
    private final boolean front;
    private final List<Text> lines;
    private boolean cancelled;

    public SignChangeEvent(String world, BlockPos pos, Player player, boolean front, List<Text> lines) {
        super(world, pos);
        this.player = player;
        this.front = front;
        this.lines = new ArrayList<>(lines);
    }

    public Player player() { return player; }

    /** 앞면인가. */
    public boolean front() { return front; }

    /** 지금 줄들(복사본). */
    public List<Text> lines() { return List.copyOf(lines); }

    public Text line(int index) { return lines.get(index); }

    public void line(int index, Text text) { lines.set(index, text == null ? Text.empty() : text); }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}

// 클라이언트에 명령 자동완성 응답을 보내기 직전에 불린다(Paper AsyncPlayerSendSuggestionsEvent). 후보가 비어 있으면 취소된 채로 불린다 — 취소를 풀면 빈 응답도 보낸다.
// 후보를 바꾸면 바꾼 목록이 나가고, 취소하면 아무것도 보내지 않는다. 처리기가 하나도 없으면 서버는 이 이벤트를 만들지 않는다.
// 불리는 스레드: AsyncTabCompleteEvent 가 후보를 채운 길이면 자동완성 전용 스레드(비동기), 서버가 명령 트리로 만든 길이면 후보를 만든 스레드(보통 전역 스레드, 동기)다.
package org.domi.furnace.api.event.player;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import org.domi.furnace.api.command.CommandBuilder;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.Cancellable;

public final class AsyncPlayerSendSuggestionsEvent extends PlayerEvent implements Cancellable {

    private final String buffer;
    private int rangeStart;
    private int rangeEnd;
    private final List<CommandBuilder.Suggestion> suggestions;
    private boolean cancelled;

    /**
     * @param buffer 클라이언트가 보낸 명령 줄(앞의 '/' 포함)
     * @param rangeStart 응답 전체 범위(Brigadier Suggestions.getRange)의 시작
     * @param rangeEnd 같은 범위의 끝
     * @param async 연결·전역 스레드가 아닌 자동완성 전용 스레드에서 불리면 true
     */
    public AsyncPlayerSendSuggestionsEvent(Player player, boolean async, String buffer, int rangeStart, int rangeEnd,
                                           List<CommandBuilder.Suggestion> suggestions) {
        super(player, async);
        this.buffer = Objects.requireNonNull(buffer, "buffer");
        this.rangeStart = rangeStart;
        this.rangeEnd = rangeEnd;
        this.suggestions = new ArrayList<>(suggestions);
        this.cancelled = suggestions.isEmpty();
    }

    public String buffer() { return buffer; }

    public int rangeStart() { return rangeStart; }

    public int rangeEnd() { return rangeEnd; }

    public void setRange(int start, int end) {
        if (start < 0 || end < start) throw new IllegalArgumentException("bad range " + start + ".." + end);
        this.rangeStart = start;
        this.rangeEnd = end;
    }

    /** 보낼 후보(바꿀 수 있는 목록, 보낼 순서). */
    public List<CommandBuilder.Suggestion> suggestions() { return suggestions; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}

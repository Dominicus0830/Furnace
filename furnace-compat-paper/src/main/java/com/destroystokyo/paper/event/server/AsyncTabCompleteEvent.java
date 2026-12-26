package com.destroystokyo.paper.event.server;

import com.google.common.base.Preconditions;
import io.papermc.paper.util.TransformingRandomAccessList;
import net.kyori.adventure.text.Component;
import net.kyori.examination.Examinable;
import net.kyori.examination.ExaminableProperty;
import net.kyori.examination.string.StringExaminer;
import org.bukkit.command.Command;
import java.util.stream.Stream;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import org.bukkit.Location;
import org.bukkit.command.CommandSender;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

/**
 * 명령 자동완성 후보를 비동기로 계산하게 하는 이벤트(Paper). 후보를 채우면(또는 handled 로 표시하면) 표준 과정 — 명령의 tabComplete 나 접속자 이름 — 은
 * 불리지 않고, 취소하면 후보도 표준 과정도 없다. 플레이어가 Tab 을 눌렀을 때와 콘솔 입력줄에서 불린다.
 * <p>
 * Paper 와 같이 후보는 설명 글(Adventure Component)을 가진 {@link Completion} 목록이고, {@link #getCompletions()} 는 그 목록을 문자열로 비춘 보기다.
 */
public class AsyncTabCompleteEvent extends Event implements Cancellable {



    private final CommandSender sender;
    private final String buffer;
    private final boolean isCommand;

    private final List<Completion> completions = new ArrayList<>();
    /** Paper TransformingRandomAccessList: 읽기는 후보 문자열, 넣기·바꾸기는 설명 없는 후보. */
    private final List<String> stringCompletions = new org.domi.furnace.compat.paper.TransformingList<>(completions, Completion::suggestion, Completion::completion);
    private boolean handled = false;
    private boolean cancelled;

    public AsyncTabCompleteEvent(@NotNull CommandSender sender, @NotNull String buffer, boolean isCommand, @Nullable Location loc) {
        super(true);
        this.sender = sender;
        this.buffer = buffer;
        this.isCommand = isCommand;
        this.loc = loc;
    }

    @Deprecated
    public AsyncTabCompleteEvent(@NotNull CommandSender sender, @NotNull List<String> completions, @NotNull String buffer, boolean isCommand, @Nullable Location loc) {
        super(true);
        this.sender = sender;
        this.completions.addAll(fromStrings(completions));
        this.buffer = buffer;
        this.isCommand = isCommand;
        this.loc = loc;
    }

    /** 자동완성을 요청한 쪽. */
    public CommandSender getSender() { return sender; }

    /** 보낼 후보 문자열(바꿀 수 있는 보기 — 넣은 문자열은 설명 없는 후보가 된다). 비어 있지 않으면 표준 과정은 불리지 않는다. */
    public List<String> getCompletions() { return stringCompletions; }

    /** 후보를 통째로 바꾼다(설명 없는 후보로). 이 이벤트의 {@link #getCompletions()} 보기 자신이면 아무 일도 없다. */
    public void setCompletions(List<String> completions) {
        if (completions == null) throw new IllegalArgumentException("Completions list cannot be null");
        if (completions == this.stringCompletions) return;
        this.completions.clear();
        this.completions.addAll(fromStrings(completions));
    }

    /** 설명 글까지 가진 후보 목록(바꿀 수 있다). */
    public List<Completion> completions() { return completions; }

    /** 후보를 통째로 바꾼다. */
    public void completions(List<Completion> newCompletions) {
        if (newCompletions == null) throw new IllegalArgumentException("new completions cannot be null");
        this.completions.clear();
        this.completions.addAll(newCompletions);
    }

    private static List<Completion> fromStrings(List<String> suggestions) {
        List<Completion> out = new ArrayList<>(suggestions.size());
        for (String s : suggestions) out.add(new CompletionImpl(s, null));
        return out;
    }

    /** 입력 칸 전체 글(플레이어는 앞의 '/' 를 포함한다). */
    public String getBuffer() { return buffer; }

    /** 명령 자동완성이면 true, 채팅 자동완성이면 false. */
    public boolean isCommand() { return isCommand; }

    /** 요청자가 보고 있는 위치(없으면 null — 서버가 보내는 요청에는 없다). */
    public Location getLocation() { return location != null ? location.clone() : null; }

    /** true 면 표준 과정(명령 tabComplete·접속자 이름)은 불리지 않는다. 후보가 하나라도 있으면 늘 true. */
    public boolean isHandled() { return !completions.isEmpty() || handled; }

    public void setHandled(boolean handled) { this.handled = handled; }

    /** 후보와 따로 정한 handled 표시 — 호환 계층이 Furnace 이벤트와 맞출 때 쓴다(플러그인용이 아니다). */
    public final boolean handledFlag() { return handled; }

    @Override
    public boolean isCancelled() { return cancelled; }

    /**
     * Will provide no completions, and will not fire the synchronous process
     * @param cancelled true if you wish to cancel this event
     */
    @Override
    public void setCancelled(boolean cancelled) {
        this.cancelled = cancelled;
    }

    @NotNull
    public HandlerList getHandlers() {
        return handlers;
    }

    @NotNull
    public static HandlerList getHandlerList() {
        return handlers;
    }

    /** 자동완성 후보 하나: 넣을 글과 마우스를 올리면 보이는 설명(없으면 null). */
    public interface Completion extends net.kyori.examination.Examinable {

        String suggestion();

        net.kyori.adventure.text.Component tooltip();

        @Override
        default java.util.stream.Stream<? extends net.kyori.examination.ExaminableProperty> examinableProperties() {
            return java.util.stream.Stream.of(net.kyori.examination.ExaminableProperty.of("suggestion", suggestion()),
                    net.kyori.examination.ExaminableProperty.of("tooltip", tooltip()));
        }

        static Completion completion(String suggestion) { return new CompletionImpl(suggestion, null); }

        static Completion completion(String suggestion, net.kyori.adventure.text.Component tooltip) { return new CompletionImpl(suggestion, tooltip); }
    }

    static final class CompletionImpl implements Completion {
        private final String suggestion;
        private final net.kyori.adventure.text.Component tooltip;

        CompletionImpl(String suggestion, net.kyori.adventure.text.Component tooltip) {
            this.suggestion = suggestion;
            this.tooltip = tooltip;
        }

        @Override public String suggestion() { return suggestion; }

        @Override public net.kyori.adventure.text.Component tooltip() { return tooltip; }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (o == null || getClass() != o.getClass()) return false;
            CompletionImpl c = (CompletionImpl) o;
            return suggestion.equals(c.suggestion) && java.util.Objects.equals(tooltip, c.tooltip);
        }

        @Override public int hashCode() { return java.util.Objects.hash(suggestion, tooltip); }

        @Override public String toString() { return net.kyori.examination.string.StringExaminer.simpleEscaping().examine(this); }
    }

    @Nullable
    private final Location loc;

    private boolean fireSyncHandler = true;

    private static final HandlerList handlers = new HandlerList();
}

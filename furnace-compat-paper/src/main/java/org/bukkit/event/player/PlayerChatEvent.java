package org.bukkit.event.player;

import java.util.HashSet;
import java.util.Set;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;

/**
 * 낡은 동기 채팅 이벤트(Bukkit, Paper 1.21.1 바이트코드 기준). Paper 처럼 처리기가 있을 때만 옛 비동기 채팅 이벤트 뒤에 주 스레드(전역)에서 내고,
 * 채팅은 그 결과를 기다린다. 서식(%1$s 표시 이름, %2$s 내용)·내용·받는 사람·취소가 이어지는 새 Paper 채팅 이벤트로 넘어간다.
 */
@Deprecated(since = "1.3.1")
@org.bukkit.Warning(reason = "Listening to this event forces chat to wait for the main thread, delaying chat messages.")
public class PlayerChatEvent extends PlayerEvent implements Cancellable {

    private static final HandlerList handlers = new HandlerList();
    private boolean cancel = false;
    private String message;
    private String format;
    private final Set<Player> recipients;

    public PlayerChatEvent(Player player, String message) {
        super(player);
        this.message = message;
        this.format = "<%1$s> %2$s";
        this.recipients = new HashSet<>(player.getServer().getOnlinePlayers());
    }

    public PlayerChatEvent(Player player, String message, String format, Set<Player> recipients) {
        super(player);
        this.message = message;
        this.format = format;
        this.recipients = recipients;
    }

    @Override
    public boolean isCancelled() { return cancel; }

    @Override
    public void setCancelled(boolean cancel) { this.cancel = cancel; }

    public String getMessage() { return message; }

    public void setMessage(String message) { this.message = message; }

    public void setPlayer(Player player) {
        com.google.common.base.Preconditions.checkArgument(player != null, "Player cannot be null");
        this.player = player;
    }

    public String getFormat() { return format; }

    public void setFormat(String format) {
        // Bukkit: 서식이 틀리면 그 예외를 그대로 던진다
        try {
            String.format(format, player, message);
        } catch (RuntimeException ex) {
            ex.fillInStackTrace();
            throw ex;
        }
        this.format = format;
    }

    public Set<Player> getRecipients() { return recipients; }

    @Override
    public HandlerList getHandlers() { return handlers; }

    public static HandlerList getHandlerList() { return handlers; }
}

package io.papermc.paper.event.player;

import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import static java.util.Objects.requireNonNull;

import io.papermc.paper.chat.ChatRenderer;
import java.util.Objects;
import java.util.Set;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.chat.SignedMessage;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.player.PlayerEvent;

/** Paper 채팅 이벤트의 공통 몸(1.21.1 과 같다): 받는 사람(viewers, 콘솔 포함·바꿀 수 있음), 렌더러, 내용, 원래 내용, 서명 메시지. */
public abstract class AbstractChatEvent extends PlayerEvent implements Cancellable {
    private final Set<Audience> viewers;
    private final Component originalMessage;
    private final SignedMessage signedMessage;
    private ChatRenderer renderer;
    private Component message;
    private boolean cancelled = false;

    AbstractChatEvent(boolean async, Player player, Set<Audience> viewers, ChatRenderer renderer, Component message, Component originalMessage,
                      SignedMessage signedMessage) {
        super(player, async);
        this.viewers = viewers;
        this.renderer = renderer;
        this.message = message;
        this.originalMessage = originalMessage;
        this.signedMessage = signedMessage;
    }

    public final Set<Audience> viewers() { return this.viewers; }

    public final void renderer(ChatRenderer renderer) { this.renderer = Objects.requireNonNull(renderer, "renderer"); }

    public final ChatRenderer renderer() { return this.renderer; }

    public final Component message() { return this.message; }

    public final void message(Component message) { this.message = Objects.requireNonNull(message, "message"); }

    public final Component originalMessage() { return this.originalMessage; }

    public final SignedMessage signedMessage() { return this.signedMessage; }

    @Override
    public final boolean isCancelled() { return this.cancelled; }

    @Override
    public final void setCancelled(final boolean cancelled) {
        this.cancelled = cancelled;
    }
}

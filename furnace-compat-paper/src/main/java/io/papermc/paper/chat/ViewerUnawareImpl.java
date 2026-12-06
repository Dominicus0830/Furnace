package io.papermc.paper.chat;

import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;

/** 받는 사람과 상관없는 렌더러: 처음 만든 줄을 기억해 다시 쓴다(Paper 1.21.1 과 같다). */
class ViewerUnawareImpl implements ChatRenderer, ChatRenderer.ViewerUnaware {
    private final ViewerUnaware unaware;
    private Component message;

    ViewerUnawareImpl(ViewerUnaware unaware) { this.unaware = unaware; }

    @Override
    public Component render(Player source, Component sourceDisplayName, Component message, Audience viewer) {
        return this.render(source, sourceDisplayName, message);
    }

    @Override
    public Component render(Player source, Component sourceDisplayName, Component message) {
        if (this.message == null) this.message = this.unaware.render(source, sourceDisplayName, message);
        return this.message;
    }

    static final class Default extends ViewerUnawareImpl implements ChatRenderer.Default {
        Default(ViewerUnaware unaware) { super(unaware); }
    }
}

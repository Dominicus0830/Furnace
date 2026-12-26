package io.papermc.paper.adventure;

import io.papermc.paper.event.player.AsyncChatCommandDecorateEvent;
import io.papermc.paper.event.player.AsyncChatDecorateEvent;
import java.util.concurrent.CompletableFuture;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.ChatDecorator;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * Paper 채팅 꾸밈: 비동기로 꾸밈 이벤트를 부르고 그 결과를 준다(취소되면 받은 그대로). 명령 메시지는 {@link AsyncChatCommandDecorateEvent}.
 * 서버가 보내는 채팅은 이 객체를 거치지 않는다 — 서버 채팅 다리({@code PaperChat})가 같은 이벤트를 부른다. 이것은 플러그인이
 * {@code MinecraftServer.getChatDecorator()} 로 직접 꾸밀 때 쓴다. Paper 의 채팅 전용 일꾼 대신 서버 비동기 실행기를 쓴다.
 */
public final class ImprovedChatDecorator implements ChatDecorator {

    private final MinecraftServer server;

    public ImprovedChatDecorator(final MinecraftServer server) { this.server = server; }

    public CompletableFuture<Component> decorate(final ServerPlayer sender, final Component message) { return decorate(sender, null, message); }

    public CompletableFuture<Component> decorate(final ServerPlayer sender, final CommandSourceStack commandSourceStack, final Component message) {
        return CompletableFuture.supplyAsync(() -> {
            final net.kyori.adventure.text.Component original = PaperAdventure.asAdventure(message);
            final org.bukkit.entity.Player player = sender == null ? null : sender.getBukkitEntity();
            final AsyncChatDecorateEvent event = commandSourceStack != null
                    ? new AsyncChatCommandDecorateEvent(true, player, original, original) : new AsyncChatDecorateEvent(true, player, original, original);
            return event.callEvent() ? PaperAdventure.asVanilla(event.result()) : message;
        }, org.domi.furnace.api.Furnace.server().asyncExecutor());
    }
}

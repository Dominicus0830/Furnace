package io.papermc.paper.brigadier;

import com.mojang.brigadier.Message;
import io.papermc.paper.command.brigadier.MessageComponentSerializer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.ComponentLike;

/** Paper 1.21.1 API(옛, 지울 예정): MessageComponentSerializer 로 넘긴다. */
@Deprecated(forRemoval = true, since = "1.20.6")
public final class PaperBrigadier {

    private PaperBrigadier() {
        throw new RuntimeException("PaperBrigadier is not to be instantiated!");
    }

    public static Message message(final ComponentLike componentLike) {
        return MessageComponentSerializer.message().serialize(componentLike.asComponent());
    }

    public static Component componentFromMessage(final Message message) {
        return MessageComponentSerializer.message().deserialize(message);
    }
}

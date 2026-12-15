package io.papermc.paper.command.brigadier;

import com.mojang.brigadier.Message;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.ComponentSerializer;

/** Paper 1.21.1 API: Adventure 글 ↔ Brigadier 메시지. */
public interface MessageComponentSerializer extends ComponentSerializer<Component, Component, Message> {

    static MessageComponentSerializer message() {
        return MessageComponentSerializerHolder.PROVIDER.orElseThrow();
    }
}

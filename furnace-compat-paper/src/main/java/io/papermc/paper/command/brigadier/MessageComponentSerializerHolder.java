package io.papermc.paper.command.brigadier;

import java.util.Optional;

/** Paper 는 ServiceLoader 로 서버 구현을 찾는다 — 구현이 늘 같은 jar 에 있으므로 바로 준다. */
final class MessageComponentSerializerHolder {
    static final Optional<MessageComponentSerializer> PROVIDER = Optional.of(new org.domi.furnace.compat.command.MessageComponentSerializerImpl());

    private MessageComponentSerializerHolder() {}
}

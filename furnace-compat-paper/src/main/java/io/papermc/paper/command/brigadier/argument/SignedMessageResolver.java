package io.papermc.paper.command.brigadier.argument;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.util.concurrent.CompletableFuture;
import net.kyori.adventure.chat.SignedMessage;

/** Paper API: 채팅 메시지 인자(ArgumentTypes.signedMessage). 서명 메시지는 명령 출처가 그 인자를 서명해 보냈을 때만 서명돼 있다. */
public interface SignedMessageResolver {

    /** 입력 그대로의 글. */
    String content();

    /** 그 이름의 인자를 서명 메시지로(출처가 서명하지 않았으면 시스템 메시지). */
    CompletableFuture<SignedMessage> resolveSignedMessage(String argumentName, CommandContext<CommandSourceStack> context) throws CommandSyntaxException;
}

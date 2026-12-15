package io.papermc.paper.command.brigadier.argument.resolvers;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.papermc.paper.command.brigadier.CommandSourceStack;

/** Paper API: 출처가 있어야 끝나는 인자 값. */
public interface ArgumentResolver<T> {

    T resolve(CommandSourceStack sourceStack) throws CommandSyntaxException;
}

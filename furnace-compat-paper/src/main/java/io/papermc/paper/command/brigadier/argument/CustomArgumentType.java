package io.papermc.paper.command.brigadier.argument;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import java.util.Collection;
import java.util.concurrent.CompletableFuture;

/**
 * Paper API: 플러그인이 읽는 인자. 클라이언트에는 getNativeType() 형으로 보이고, 읽기는 parse 가 한다.
 * listSuggestions 를 재정의하면 클라이언트는 자동완성을 서버에 묻는다.
 */
public interface CustomArgumentType<T, N> extends ArgumentType<T> {

    @Override
    T parse(final StringReader reader) throws CommandSyntaxException;

    ArgumentType<N> getNativeType();

    /** 1.21.4: 명령 출처를 함께 받는 읽기. */
    default <S> T parse(final StringReader reader, final S source) throws CommandSyntaxException {
        return this.parse(reader);
    }

    @Override
    default Collection<String> getExamples() {
        return this.getNativeType().getExamples();
    }

    @Override
    default <S> CompletableFuture<Suggestions> listSuggestions(final CommandContext<S> context, final SuggestionsBuilder builder) {
        return ArgumentType.super.listSuggestions(context, builder);
    }

    /** 원래 형으로 읽고 바꾸는 사용자 인자. */
    interface Converted<T, N> extends CustomArgumentType<T, N> {

        @Override
        default T parse(final StringReader reader) throws CommandSyntaxException {
            return this.convert(this.getNativeType().parse(reader));
        }

        T convert(N nativeType) throws CommandSyntaxException;

        default <S> T convert(final N nativeType, final S source) throws CommandSyntaxException {
            return this.convert(nativeType);
        }
    }
}

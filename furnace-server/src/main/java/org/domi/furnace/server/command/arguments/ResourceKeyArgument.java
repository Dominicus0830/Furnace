// 바닐라 ResourceKeyArgument(minecraft:resource_key) — 레지스트리 하나를 정해 두고 id 를 읽는다(존재 확인은 명령 본문에서). 속성: 레지스트리 이름.
package org.domi.furnace.server.command.arguments;

import io.netty.buffer.ByteBuf;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Supplier;
import org.domi.furnace.server.command.CommandSource;
import org.domi.furnace.server.command.SharedSuggestions;
import org.domi.furnace.server.command.brigadier.ArgumentType;
import org.domi.furnace.server.command.brigadier.CommandContext;
import org.domi.furnace.server.command.brigadier.CommandSyntaxException;
import org.domi.furnace.server.command.brigadier.StringReader;
import org.domi.furnace.server.command.brigadier.Suggestions;
import org.domi.furnace.server.command.brigadier.SuggestionsBuilder;
import org.domi.furnace.server.data.ResourceId;
import org.domi.furnace.server.net.io.Types;
import org.domi.furnace.server.VanillaPort;

@VanillaPort("net.minecraft.commands.arguments.ResourceKeyArgument")
public final class ResourceKeyArgument implements ArgumentType<ResourceId> {
    private static final List<String> EXAMPLES = List.of("foo", "foo:bar", "012");

    private final String registry;
    /** 서버 쪽 제안(바닐라 suggestRegistryElements ELEMENTS) — 이 서버가 데이터를 가진 id 들. */
    private final BiFunction<CommandSource, SuggestionsBuilder, CompletableFuture<Suggestions>> suggestions;

    private ResourceKeyArgument(String registry, BiFunction<CommandSource, SuggestionsBuilder, CompletableFuture<Suggestions>> suggestions) {
        this.registry = registry;
        this.suggestions = suggestions;
    }

    public static ResourceKeyArgument key(String registry, Supplier<Iterable<String>> elements) {
        return new ResourceKeyArgument(registry, (source, builder) -> SharedSuggestions.suggest(elements.get(), builder));
    }

    /** 제안할 id 가 서버 상태(조합법 표 등)에서 오는 것. */
    public static ResourceKeyArgument keyOf(String registry, Function<CommandSource, Iterable<ResourceId>> ids) {
        return new ResourceKeyArgument(registry, (source, builder) -> SharedSuggestions.suggestResource(ids.apply(source), builder));
    }

    public static ResourceId get(CommandContext<CommandSource> ctx, String name) { return ctx.getArgument(name, ResourceId.class); }

    @Override
    public ResourceId parse(StringReader reader) throws CommandSyntaxException { return ResourceLocationArgument.id().parse(reader); }

    @Override
    public <S> CompletableFuture<Suggestions> listSuggestions(CommandContext<S> context, SuggestionsBuilder builder) {
        if (!(context.getSource() instanceof CommandSource source)) return Suggestions.empty();
        return suggestions.apply(source, builder);
    }

    @Override
    public Collection<String> getExamples() { return EXAMPLES; }

    @Override
    public String networkId() { return "minecraft:resource_key"; }

    @Override
    public void writeProperties(ByteBuf buf) { Types.writeString(buf, registry); }
}

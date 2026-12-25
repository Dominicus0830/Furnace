// 바닐라 ResourceKeyArgument(minecraft:resource_key) — 레지스트리 하나를 정해 두고 id 를 읽는다(존재 확인은 명령 본문에서). 속성: 레지스트리 이름.
package org.domi.furnace.server.command.arguments;

import io.netty.buffer.ByteBuf;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;
import org.domi.furnace.server.command.CommandSource;
import org.domi.furnace.server.command.SharedSuggestions;
import org.domi.furnace.server.command.brigadier.ArgumentType;
import org.domi.furnace.server.command.brigadier.CommandContext;
import org.domi.furnace.server.command.brigadier.CommandSyntaxException;
import org.domi.furnace.server.command.brigadier.StringReader;
import org.domi.furnace.server.command.brigadier.SuggestionProvider;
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
    private final SuggestionProvider<CommandSource> suggester;

    private ResourceKeyArgument(String registry, SuggestionProvider<CommandSource> suggester) {
        this.registry = registry;
        this.suggester = suggester;
    }

    public static ResourceKeyArgument key(String registry, Supplier<Iterable<String>> elements) {
        return new ResourceKeyArgument(registry, (c, b) -> SharedSuggestions.suggest(elements.get(), b));
    }

    /** 제안이 명령 출처의 서버에 달린 것(바닐라 1.21.3 suggestRegistryElements 의 ADVANCEMENT·RECIPE 갈래). 명령 나무에는 제안 종류가 붙지 않는다. */
    public static ResourceKeyArgument serverKey(String registry, SuggestionProvider<CommandSource> suggester) {
        return new ResourceKeyArgument(registry, suggester);
    }

    public static ResourceId get(CommandContext<CommandSource> ctx, String name) { return ctx.getArgument(name, ResourceId.class); }

    @Override
    public ResourceId parse(StringReader reader) throws CommandSyntaxException { return ResourceLocationArgument.id().parse(reader); }

    @Override
    @SuppressWarnings("unchecked")
    public <S> CompletableFuture<Suggestions> listSuggestions(CommandContext<S> context, SuggestionsBuilder builder) {
        if (!(context.getSource() instanceof CommandSource)) return Suggestions.empty();
        try {
            return suggester.getSuggestions((CommandContext<CommandSource>) context, builder);
        } catch (CommandSyntaxException e) {
            return Suggestions.empty();
        }
    }

    @Override
    public Collection<String> getExamples() { return EXAMPLES; }

    @Override
    public String networkId() { return "minecraft:resource_key"; }

    @Override
    public void writeProperties(ByteBuf buf) { Types.writeString(buf, registry); }
}

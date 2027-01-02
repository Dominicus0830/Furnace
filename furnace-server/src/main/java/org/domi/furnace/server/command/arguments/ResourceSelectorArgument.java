// 바닐라 ResourceSelectorArgument(minecraft:resource_selector) — *·? 를 쓰는 id 패턴. 맞는 id 목록은 명령에서 고른다.
package org.domi.furnace.server.command.arguments;

import io.netty.buffer.ByteBuf;
import java.util.Collection;
import java.util.List;
import java.util.regex.Pattern;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.command.brigadier.ArgumentType;
import org.domi.furnace.server.command.brigadier.CommandSyntaxException;
import org.domi.furnace.server.command.brigadier.Dynamic2CommandExceptionType;
import org.domi.furnace.server.command.brigadier.StringReader;
import org.domi.furnace.server.net.io.Types;

@VanillaPort("net.minecraft.commands.arguments.ResourceSelectorArgument")
public final class ResourceSelectorArgument implements ArgumentType<List<String>> {
    private static final Dynamic2CommandExceptionType ERROR_NO_MATCHES =
            new Dynamic2CommandExceptionType((pattern, registry) -> Text.translatable("argument.resource_selector.not_found", pattern, registry));

    private final String registry;
    private final java.util.function.Supplier<List<String>> ids;

    public ResourceSelectorArgument(String registry, java.util.function.Supplier<List<String>> ids) {
        this.registry = registry;
        this.ids = ids;
    }

    @Override
    public List<String> parse(StringReader reader) throws CommandSyntaxException {
        int start = reader.getCursor();
        while (reader.canRead() && isPatternCharacter(reader.peek())) reader.skip();
        String pattern = reader.getString().substring(start, reader.getCursor());
        if (pattern.indexOf(':') < 0) pattern = "minecraft:" + pattern;
        StringBuilder regex = new StringBuilder();
        for (int i = 0; i < pattern.length(); i++) {
            char c = pattern.charAt(i);
            regex.append(c == '*' ? ".*" : c == '?' ? "." : Pattern.quote(String.valueOf(c)));
        }
        Pattern compiled = Pattern.compile(regex.toString(), Pattern.DOTALL);
        List<String> out = ids.get().stream().filter(id -> compiled.matcher(id).matches()).toList();
        if (out.isEmpty()) {
            String shown = pattern;
            throw ERROR_NO_MATCHES.createWithContext(reader, shown, registry);
        }
        return out;
    }

    private static boolean isPatternCharacter(char c) {
        return c >= '0' && c <= '9' || c >= 'a' && c <= 'z' || c == '_' || c == ':' || c == '/' || c == '.' || c == '-' || c == '*' || c == '?';
    }

    @Override
    public Collection<String> getExamples() { return List.of("minecraft:*", "*:asset", "*"); }

    @Override
    public String networkId() { return "minecraft:resource_selector"; }

    @Override
    public void writeProperties(ByteBuf buf) { Types.writeString(buf, registry); }
}

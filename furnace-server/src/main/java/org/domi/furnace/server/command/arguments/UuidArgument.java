// 바닐라 UuidArgument(minecraft:uuid) — 하이픈 있는 UUID 글자. 속성 없음.
package org.domi.furnace.server.command.arguments;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.command.CommandSource;
import org.domi.furnace.server.command.brigadier.ArgumentType;
import org.domi.furnace.server.command.brigadier.CommandContext;
import org.domi.furnace.server.command.brigadier.CommandSyntaxException;
import org.domi.furnace.server.command.brigadier.SimpleCommandExceptionType;
import org.domi.furnace.server.command.brigadier.StringReader;

@VanillaPort("net.minecraft.commands.arguments.UuidArgument")
public final class UuidArgument implements ArgumentType<UUID> {

    public static final SimpleCommandExceptionType ERROR_INVALID_UUID = new SimpleCommandExceptionType(Text.translatable("argument.uuid.invalid"));
    private static final Collection<String> EXAMPLES = List.of("dd12be42-52a9-4a91-a8a1-11c01849e498");
    private static final Pattern ALLOWED_CHARACTERS = Pattern.compile("^([-A-Fa-f0-9]+)");

    public static UuidArgument uuid() { return new UuidArgument(); }

    public static UUID getUuid(CommandContext<CommandSource> ctx, String name) { return ctx.getArgument(name, UUID.class); }

    @Override
    public UUID parse(StringReader reader) throws CommandSyntaxException {
        String rest = reader.getRemaining();
        Matcher m = ALLOWED_CHARACTERS.matcher(rest);
        if (m.find()) {
            String s = m.group(1);
            try {
                UUID id = UUID.fromString(s);
                reader.setCursor(reader.getCursor() + s.length());
                return id;
            } catch (IllegalArgumentException ignored) {
                // 아래 오류로
            }
        }
        throw ERROR_INVALID_UUID.createWithContext(reader);
    }

    @Override
    public Collection<String> getExamples() { return EXAMPLES; }

    @Override
    public String networkId() { return "minecraft:uuid"; }
}

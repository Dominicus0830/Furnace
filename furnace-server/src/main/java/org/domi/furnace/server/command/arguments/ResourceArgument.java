// 바닐라 ResourceArgument(minecraft:resource) — 레지스트리 하나를 정해 두고 id 를 읽는다. 속성: 레지스트리 이름.
package org.domi.furnace.server.command.arguments;

import io.netty.buffer.ByteBuf;
import java.util.Collection;
import java.util.List;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.server.command.brigadier.ArgumentType;
import org.domi.furnace.server.command.brigadier.CommandSyntaxException;
import org.domi.furnace.server.command.brigadier.Dynamic2CommandExceptionType;
import org.domi.furnace.server.command.brigadier.StringReader;
import org.domi.furnace.server.data.ResourceId;
import org.domi.furnace.server.net.io.Types;
import org.domi.furnace.server.VanillaPort;

@VanillaPort("net.minecraft.commands.arguments.ResourceArgument")
public final class ResourceArgument implements ArgumentType<ResourceId> {
    private final String registry;

    public ResourceArgument(String registry) { this.registry = registry; }

    public static ResourceArgument resource(String registry) { return new ResourceArgument(registry); }

    /** 바닐라 ERROR_UNKNOWN_RESOURCE: 문맥 없이 던진다. */
    private static final Dynamic2CommandExceptionType ERROR_UNKNOWN_RESOURCE =
            new Dynamic2CommandExceptionType((id, reg) -> Text.translatable("argument.resource.not_found", id, reg));

    /** 바닐라는 읽을 때 레지스트리에 있는지 본다. 지금은 엔티티 종류만 여기서 보고(/summon), 나머지 레지스트리는 각 명령이 실행 때 본다. */
    @Override
    public ResourceId parse(StringReader reader) throws CommandSyntaxException {
        ResourceId id = ResourceLocationArgument.id().parse(reader);
        String name = id.namespace() + ":" + id.path();
        if (registry.equals("minecraft:entity_type") && !EntityTypes.isKnown(name)) throw ERROR_UNKNOWN_RESOURCE.create(name, registry);
        return id;
    }

    @Override
    public Collection<String> getExamples() { return List.of("foo", "foo:bar", "012"); }

    @Override
    public String networkId() { return "minecraft:resource"; }

    @Override
    public void writeProperties(ByteBuf buf) { Types.writeString(buf, registry); }
}

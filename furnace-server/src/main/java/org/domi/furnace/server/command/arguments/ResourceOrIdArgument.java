// 바닐라 ResourceOrIdArgument(minecraft:loot_table · loot_predicate · loot_modifier) — 등록된 id 또는 인라인 SNBT 정의. 속성 없음.
// 1.21.8 문법: id 글자로 시작하면 id, 아니면 SNBT 정의. 뒤에 남은 글자는 명령 해석기가 공백 오류로 낸다.
// minecraft:dialog 는 파싱 때 레지스트리·정의 검사까지 한다.
// 차이: 바닐라는 파싱 때 레지스트리에서 찾고 실패하면 argument.resource_or_id.failed_to_parse 를 낸다. 여기서는 데이터 팩을 실행 때 보므로
// 같은 오류를 실행 때 낸다(메시지 문구는 바닐라 RegistryFileCodec 꼴).
package org.domi.furnace.server.command.arguments;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import java.util.Collection;
import java.util.List;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.server.command.CommandSource;
import org.domi.furnace.server.command.brigadier.ArgumentType;
import org.domi.furnace.server.command.brigadier.CommandContext;
import org.domi.furnace.server.command.brigadier.CommandSyntaxException;
import org.domi.furnace.server.command.brigadier.DynamicCommandExceptionType;
import org.domi.furnace.server.command.brigadier.StringReader;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtList;
import org.domi.furnace.server.VanillaPort;

@VanillaPort("net.minecraft.commands.arguments.ResourceOrIdArgument")
public final class ResourceOrIdArgument implements ArgumentType<ResourceOrIdArgument.Ref> {

    public static final DynamicCommandExceptionType ERROR_FAILED_TO_PARSE =
            new DynamicCommandExceptionType(m -> Text.translatable("argument.resource_or_id.failed_to_parse", m));
    private static final List<String> EXAMPLES = List.of("foo", "foo:bar", "012", "{}", "true");

    /** id 또는 인라인 정의(JSON 꼴로 바꾼 것, 대화 창은 검사한 NBT). 하나만 있다. */
    public record Ref(String id, JsonElement inline, NbtCompound dialog) {
        public Ref(String id, JsonElement inline) { this(id, inline, null); }
    }

    private final String networkId;
    private final String registry;

    private ResourceOrIdArgument(String networkId, String registry) {
        this.networkId = networkId;
        this.registry = registry;
    }

    public static ResourceOrIdArgument lootTable() { return new ResourceOrIdArgument("minecraft:loot_table", "minecraft:loot_table"); }

    public static ResourceOrIdArgument lootModifier() { return new ResourceOrIdArgument("minecraft:loot_modifier", "minecraft:item_modifier"); }

    public static ResourceOrIdArgument lootPredicate() { return new ResourceOrIdArgument("minecraft:loot_predicate", "minecraft:predicate"); }

    public static ResourceOrIdArgument dialog() { return new ResourceOrIdArgument("minecraft:dialog", "minecraft:dialog"); }

    public static Ref get(CommandContext<CommandSource> ctx, String name) { return ctx.getArgument(name, Ref.class); }

    /** 등록된 원소를 찾지 못했을 때(실행 때). */
    public static CommandSyntaxException missing(String registry, String id) {
        return ERROR_FAILED_TO_PARSE.create("Failed to get element ResourceKey[" + registry + " / " + id + "]");
    }

    public String registry() { return registry; }

    public static final org.domi.furnace.server.command.brigadier.Dynamic2CommandExceptionType ERROR_NO_SUCH_ELEMENT =
            new org.domi.furnace.server.command.brigadier.Dynamic2CommandExceptionType(
                    (id, key) -> Text.translatable("argument.resource_or_id.no_such_element", id, key));

    private static boolean idChar(char c) {
        return c >= '0' && c <= '9' || c >= 'a' && c <= 'z' || c == '_' || c == ':' || c == '/' || c == '.' || c == '-';
    }

    @Override
    public Ref parse(StringReader reader) throws CommandSyntaxException {
        boolean dialog = registry.equals("minecraft:dialog");
        if (reader.canRead() && idChar(reader.peek())) {
            String id = ResourceLocationArgument.id().parse(reader).toString();
            if (dialog && org.domi.furnace.server.net.registry.RegistrySet.current().indexOf(registry, id) < 0) {
                throw ERROR_NO_SUCH_ELEMENT.createWithContext(reader, id, registry);
            }
            return new Ref(id, null);
        }
        Object tag = TagParser.parseAsArgument(reader);
        if (dialog) {
            try {
                return new Ref(null, null, org.domi.furnace.server.dialog.DialogData.decode(tag));
            } catch (org.domi.furnace.server.dialog.DialogData.Invalid e) {
                throw ERROR_FAILED_TO_PARSE.createWithContext(reader, e.getMessage());
            }
        }
        return new Ref(null, toJson(tag));
    }

    /** NbtOps → JsonOps 변환(바닐라 Dynamic.convert 꼴). */
    static JsonElement toJson(Object tag) {
        return switch (tag) {
            case NbtCompound c -> {
                JsonObject o = new JsonObject();
                for (var e : c.tags().entrySet()) o.add(e.getKey(), toJson(e.getValue()));
                yield o;
            }
            case NbtList l -> {
                JsonArray a = new JsonArray();
                for (Object v : l.items()) a.add(toJson(v));
                yield a;
            }
            case byte[] b -> { JsonArray a = new JsonArray(); for (byte x : b) a.add(x); yield a; }
            case int[] b -> { JsonArray a = new JsonArray(); for (int x : b) a.add(x); yield a; }
            case long[] b -> { JsonArray a = new JsonArray(); for (long x : b) a.add(x); yield a; }
            case String s -> new JsonPrimitive(s);
            case Number n -> new JsonPrimitive(n);
            default -> throw new IllegalArgumentException("not an NBT value: " + tag);
        };
    }

    /** 1.21.8: 명령 트리에 ask_server 를 달지 않고 인자 타입이 레지스트리 원소를 제안한다(클라이언트에 없는 레지스트리라 서버에 묻는다). */
    @Override
    public <S> java.util.concurrent.CompletableFuture<org.domi.furnace.server.command.brigadier.Suggestions> listSuggestions(
            org.domi.furnace.server.command.brigadier.CommandContext<S> c, org.domi.furnace.server.command.brigadier.SuggestionsBuilder b) {
        if (!(c.getSource() instanceof CommandSource source)) return org.domi.furnace.server.command.brigadier.Suggestions.empty();
        if (registry.equals("minecraft:dialog")) {
            return org.domi.furnace.server.command.SharedSuggestions.suggest(org.domi.furnace.server.net.registry.RegistrySet.current().entries(registry), b);
        }
        var dp = source.getServer().dataPacks();
        var loot = dp == null ? null : dp.loot();
        Collection<String> ids = loot == null ? List.of() : switch (registry) {
            case "minecraft:loot_table" -> loot.tables().keySet();
            case "minecraft:item_modifier" -> loot.modifierIds();
            default -> loot.predicateIds();
        };
        return org.domi.furnace.server.command.SharedSuggestions.suggest(List.copyOf(ids), b);
    }

    @Override
    public Collection<String> getExamples() { return EXAMPLES; }

    @Override
    public String networkId() { return networkId; }
}

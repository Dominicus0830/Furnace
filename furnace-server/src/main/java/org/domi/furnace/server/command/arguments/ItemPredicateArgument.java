// 바닐라 1.20.1 ItemPredicateArgument(minecraft:item_predicate): ("아이템" | "#태그") + "{부분 태그}". 속성 없음.
package org.domi.furnace.server.command.arguments;

import java.util.Collection;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.Predicate;
import org.domi.furnace.server.command.CommandSource;
import org.domi.furnace.server.command.brigadier.ArgumentType;
import org.domi.furnace.server.command.brigadier.CommandContext;
import org.domi.furnace.server.command.brigadier.CommandSyntaxException;
import org.domi.furnace.server.command.brigadier.StringReader;
import org.domi.furnace.server.command.brigadier.Suggestions;
import org.domi.furnace.server.command.brigadier.SuggestionsBuilder;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.item.CustomItemLookup;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtTags;
import org.domi.furnace.server.VanillaPort;

@VanillaPort("net.minecraft.commands.arguments.item.ItemPredicateArgument")
public final class ItemPredicateArgument implements ArgumentType<ItemPredicateArgument.Result> {

    private static final List<String> EXAMPLES = List.of("stick", "minecraft:stick", "#stick", "#stick{foo=bar}");

    public interface Result extends Predicate<ItemStack> {}

    public static ItemPredicateArgument itemPredicate() { return new ItemPredicateArgument(); }

    public static Result getItemPredicate(CommandContext<CommandSource> ctx, String name) { return ctx.getArgument(name, Result.class); }

    @Override
    public Result parse(StringReader reader) throws CommandSyntaxException {
        ItemParser p = ItemParser.parse(reader, true);
        Predicate<ItemStack> type;
        if (p.tag != null) {
            String tag = p.tag;
            type = s -> ItemContext.isInTag("minecraft:item", tag, s.itemId());
        } else if (p.custom != null) {
            String key = p.item;   // 플러그인이 등록한 사용자 아이템이면 그 키를 단 것만
            type = s -> !s.isEmpty() && key.equals(CustomItemLookup.keyOf(s));
        } else {
            int item = p.itemId;
            type = s -> s.itemId() == item;
        }
        NbtCompound nbt = p.nbt;
        return nbt == null ? type::test : s -> type.test(s) && NbtTags.compareNbt(nbt, s.tag().nbt(), true);
    }

    @Override
    public <S> CompletableFuture<Suggestions> listSuggestions(CommandContext<S> context, SuggestionsBuilder builder) { return ItemParser.fillSuggestions(builder, true); }

    @Override
    public Collection<String> getExamples() { return EXAMPLES; }

    @Override
    public String networkId() { return "minecraft:item_predicate"; }
}

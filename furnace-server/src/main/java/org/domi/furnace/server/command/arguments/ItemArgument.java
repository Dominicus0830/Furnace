// 바닐라 1.20.1 ItemArgument(minecraft:item_stack)·ItemInput: "아이템{태그}" → 아이템 + NBT. 속성 없음.
package org.domi.furnace.server.command.arguments;

import java.util.Collection;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.server.command.CommandSource;
import org.domi.furnace.server.command.brigadier.ArgumentType;
import org.domi.furnace.server.command.brigadier.CommandContext;
import org.domi.furnace.server.command.brigadier.CommandSyntaxException;
import org.domi.furnace.server.command.brigadier.Dynamic2CommandExceptionType;
import org.domi.furnace.server.command.brigadier.StringReader;
import org.domi.furnace.server.command.brigadier.Suggestions;
import org.domi.furnace.server.command.brigadier.SuggestionsBuilder;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.item.CustomItemLookup;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.item.ItemStackCodecs;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtTags;
import org.domi.furnace.server.VanillaPort;

@VanillaPort({"net.minecraft.commands.arguments.item.ItemArgument", "net.minecraft.commands.arguments.item.ItemInput"})
public final class ItemArgument implements ArgumentType<ItemArgument.ItemInput> {

    private static final List<String> EXAMPLES = List.of("stick", "minecraft:stick", "stick{foo=bar}");

    public static final Dynamic2CommandExceptionType ERROR_STACK_TOO_BIG =
            new Dynamic2CommandExceptionType((item, max) -> Text.translatable("arguments.item.overstacked", item, max));

    /** 바닐라 ItemInput: 아이템(레지스트리 이름·숫자 id) + 태그(없으면 null). */
    public record ItemInput(String item, int itemId, NbtCompound tag) implements java.util.function.Predicate<ItemStack> {

        /** createItemStack(count, allowOversizedStacks=check): 태그가 있으면 setTag(내구도 아이템은 Damage 가 붙는다), check 면 최대 스택을 넘을 때 오류. */
        public ItemStack createItemStack(int count, boolean check) throws CommandSyntaxException {
            ItemStack s = new ItemStack(itemId, count);
            if (tag != null) s = s.withTag(tag.copy());
            int max = maxStackSize(s);
            if (check && count > max) throw ERROR_STACK_TOO_BIG.create(item, max);
            return s;
        }

        /** test: 같은 아이템이고 태그가 부분으로 들어 있다. */
        @Override
        public boolean test(ItemStack s) { return s.itemId() == itemId && NbtTags.compareNbt(tag, s.tag().nbt(), true); }
    }

    public static ItemArgument item() { return new ItemArgument(); }

    public static ItemInput getItem(CommandContext<CommandSource> ctx, String name) { return ctx.getArgument(name, ItemInput.class); }

    /** 최대 스택(바닐라 getMaxStackSize). */
    public static int maxStackSize(ItemStack s) { return ItemStackCodecs.maxStackSize(s); }

    @Override
    public ItemInput parse(StringReader reader) throws CommandSyntaxException {
        ItemParser p = ItemParser.parse(reader, false);
        if (p.custom == null) return new ItemInput(p.item, p.itemId, p.nbt);
        // 사용자 아이템: 적은 태그는 등록된 태그 위에 얹는다(맨 위 키마다 바꿈). 무엇을 적어도 사용자 아이템 키는 남긴다
        NbtCompound tag = p.custom.tag().copyOrNew();
        if (p.nbt != null) p.nbt.tags().forEach(tag::put);
        return new ItemInput(ItemContext.name("minecraft:item", p.itemId), p.itemId, CustomItemLookup.withKey(tag, p.item));
    }

    // 보통은 클라이언트가 스스로 제안하고, 사용자 아이템이 있을 때만 서버에 묻는다(CommandTreePacket). 콘솔 자동완성도 이 길이다.
    @Override
    public <S> CompletableFuture<Suggestions> listSuggestions(CommandContext<S> context, SuggestionsBuilder builder) { return ItemParser.fillSuggestions(builder, false); }

    @Override
    public Collection<String> getExamples() { return EXAMPLES; }

    @Override
    public String networkId() { return "minecraft:item_stack"; }
}

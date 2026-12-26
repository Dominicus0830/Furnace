// 바닐라 1.20.1 ItemParser: ("아이템" | "#태그") 뒤에 붙여 쓴 "{태그}". 오류 키·커서 위치·제안은 바닐라와 같게.
// 플러그인이 등록한 사용자 아이템 키도 아이템 자리에 받는다(바닐라에 없는 id 일 때만).
package org.domi.furnace.server.command.arguments;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.server.command.SharedSuggestions;
import org.domi.furnace.server.command.brigadier.CommandSyntaxException;
import org.domi.furnace.server.command.brigadier.DynamicCommandExceptionType;
import org.domi.furnace.server.command.brigadier.SimpleCommandExceptionType;
import org.domi.furnace.server.command.brigadier.StringReader;
import org.domi.furnace.server.command.brigadier.Suggestions;
import org.domi.furnace.server.command.brigadier.SuggestionsBuilder;
import org.domi.furnace.server.data.ResourceId;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.item.CustomItemLookup;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.VanillaPort;

@VanillaPort("net.minecraft.commands.arguments.item.ItemParser")
final class ItemParser {

    static final SimpleCommandExceptionType ERROR_NO_TAGS_ALLOWED = new SimpleCommandExceptionType(Text.translatable("argument.item.tag.disallowed"));
    static final DynamicCommandExceptionType ERROR_UNKNOWN_ITEM = new DynamicCommandExceptionType(id -> Text.translatable("argument.item.id.invalid", id));
    static final DynamicCommandExceptionType ERROR_UNKNOWN_TAG = new DynamicCommandExceptionType(id -> Text.translatable("arguments.item.tag.unknown", id));

    private final StringReader reader;
    private final boolean allowTags;
    private Consumer<SuggestionsBuilder> suggestions = b -> { };

    /** 적은 아이템 id(태그면 null)와 숫자 id. 사용자 아이템이면 id 는 그 키, 숫자는 바탕 아이템. */
    String item;
    int itemId;
    /** 사용자 아이템이면 등록된 스택. */
    ItemStack custom;
    /** "#태그" 의 태그 이름(아이템이면 null). */
    String tag;
    NbtCompound nbt;

    private ItemParser(StringReader reader, boolean allowTags) {
        this.reader = reader;
        this.allowTags = allowTags;
    }

    /** parseForItem(allowTags = false)·parseForTesting(true): 실패하면 커서를 처음으로 되돌린다. */
    static ItemParser parse(StringReader reader, boolean allowTags) throws CommandSyntaxException {
        int start = reader.getCursor();
        try {
            ItemParser p = new ItemParser(reader, allowTags);
            p.parse();
            return p;
        } catch (CommandSyntaxException e) {
            reader.setCursor(start);
            throw e;
        }
    }

    static CompletableFuture<Suggestions> fillSuggestions(SuggestionsBuilder builder, boolean allowTags) {
        if (!ItemContext.installed()) return Suggestions.empty();
        StringReader reader = new StringReader(builder.getInput());
        reader.setCursor(builder.getStart());
        ItemParser p = new ItemParser(reader, allowTags);
        try {
            p.parse();
        } catch (CommandSyntaxException e) {
            // 읽다 만 자리의 제안을 낸다
        }
        SuggestionsBuilder at = builder.createOffset(reader.getCursor());
        p.suggestions.accept(at);
        return at.buildFuture();
    }

    private void parse() throws CommandSyntaxException {
        suggestions = allowTags ? b -> {
            suggestTag(b);
            suggestItem(b);
        } : ItemParser::suggestItem;
        if (reader.canRead() && reader.peek() == '#') readTag();
        else readItem();
        suggestions = b -> { if (b.getRemaining().isEmpty()) b.suggest("{"); };
        if (reader.canRead() && reader.peek() == '{') {
            suggestions = b -> { };
            nbt = new TagParser(reader).readStruct();
        }
    }

    private void readItem() throws CommandSyntaxException {
        int start = reader.getCursor();
        item = ResourceLocationArgument.id().parse(reader).toString();
        Integer num = ItemContext.id("minecraft:item", item);
        if (num == null && (custom = CustomItemLookup.find(item)) != null) num = custom.itemId();
        if (num == null) {
            reader.setCursor(start);
            throw ERROR_UNKNOWN_ITEM.createWithContext(reader, item);
        }
        itemId = num;
    }

    private void readTag() throws CommandSyntaxException {
        if (!allowTags) throw ERROR_NO_TAGS_ALLOWED.createWithContext(reader);
        int start = reader.getCursor();
        reader.expect('#');
        suggestions = ItemParser::suggestTag;
        tag = ResourceLocationArgument.id().parse(reader).toString();
        if (!ItemContext.hasTag("minecraft:item", tag)) {
            reader.setCursor(start);
            throw ERROR_UNKNOWN_TAG.createWithContext(reader, tag);
        }
    }

    private static void suggestTag(SuggestionsBuilder b) { SharedSuggestions.suggestResource(ItemContext.tagNames("minecraft:item"), b, "#"); }

    private static void suggestItem(SuggestionsBuilder b) {
        List<ResourceId> ids = new ArrayList<>(ItemContext.regs().names("minecraft:item"));
        var h = CustomItemLookup.get();
        if (h != null) ids.addAll(h.keys());
        SharedSuggestions.suggestResource(ids, b);
    }
}

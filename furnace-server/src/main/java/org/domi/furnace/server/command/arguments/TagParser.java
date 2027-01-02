// 바닐라 TagParser(1.21.8) — SNBT 읽기의 문. 문법은 snbt.SnbtGrammar. 오류는 바닐라 키(snbt.parser.*·argument.nbt.*)로 던진다.
// 차이(의도): 바닐라는 깊이 제한이 없어 명령 최대 길이 안의 '[' 중첩으로도 StackOverflowError 가 난다. NBT 최대 깊이 512 를 넘으면
// arguments.nbtpath.too_deep 으로 실패시킨다 — 512 넘는 태그는 어차피 저장·전송 불가.
package org.domi.furnace.server.command.arguments;

import org.domi.furnace.api.text.Text;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.command.arguments.snbt.SnbtGrammar;
import org.domi.furnace.server.command.brigadier.CommandSyntaxException;
import org.domi.furnace.server.command.brigadier.SimpleCommandExceptionType;
import org.domi.furnace.server.command.brigadier.StringReader;
import org.domi.furnace.server.net.io.nbt.NbtCompound;

@VanillaPort("net.minecraft.nbt.TagParser")
public final class TagParser {

    public static final SimpleCommandExceptionType ERROR_TRAILING_DATA = new SimpleCommandExceptionType(Text.translatable("argument.nbt.trailing"));
    public static final SimpleCommandExceptionType ERROR_EXPECTED_COMPOUND =
            new SimpleCommandExceptionType(Text.translatable("argument.nbt.expected.compound"));

    private TagParser() {}

    /** 바닐라 parseCompoundFully: compound 하나, 뒤에 남는 글자가 있으면 오류. */
    public static NbtCompound parseTag(String s) throws CommandSyntaxException {
        StringReader reader = new StringReader(s);
        return compound(reader, parseFully(reader));
    }

    /** 태그 하나, 뒤에 남는 글자(공백 제외)가 있으면 오류. */
    public static Object parseFully(StringReader reader) throws CommandSyntaxException {
        Object tag = SnbtGrammar.parse(reader);
        reader.skipWhitespace();
        if (reader.canRead()) throw ERROR_TRAILING_DATA.createWithContext(reader);
        return tag;
    }

    /** 명령 인자: 태그 하나를 읽고 커서를 그 끝에 둔다. */
    public static Object parseAsArgument(StringReader reader) throws CommandSyntaxException {
        return SnbtGrammar.parse(reader);
    }

    public static NbtCompound parseCompoundAsArgument(StringReader reader) throws CommandSyntaxException {
        return compound(reader, SnbtGrammar.parse(reader));
    }

    private static NbtCompound compound(StringReader reader, Object tag) throws CommandSyntaxException {
        if (tag instanceof NbtCompound c) return c;
        throw ERROR_EXPECTED_COMPOUND.createWithContext(reader);
    }
}

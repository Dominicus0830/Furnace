package net.minecraft.nbt;

/**
 * SNBT 읽기(Mojang 이름 shim, H7b). 모양은 1.21.8(연산을 받는 {@link #create}), 문법은 Furnace {@link org.domi.furnace.api.nbt.Snbt} 다.
 * 틀린 글에는 바닐라처럼 brigadier {@code CommandSyntaxException}(검사 예외)을 던진다. Brigadier 를 쓰는 플러그인이 없어 그 클래스가 없는 서버에서만
 * {@link org.domi.furnace.compat.nms.UnsupportedNmsCall} 에 읽기 오류를 담아 던진다.
 */
public class TagParser<T> {

    public static final char ELEMENT_SEPARATOR = ',';
    public static final char NAME_VALUE_SEPARATOR = ':';

    private final com.mojang.serialization.DynamicOps<T> ops;

    private TagParser(com.mojang.serialization.DynamicOps<T> ops) { this.ops = ops; }

    public static <T> TagParser<T> create(com.mojang.serialization.DynamicOps<T> ops) { return new TagParser<>(ops); }

    public com.mojang.serialization.DynamicOps<T> getOps() { return ops; }

    /** 바닐라 parseCompoundFully: 묶음 하나, 뒤에는 공백만. 틀리면 Brigadier 명령 오류(문구는 바닐라 en_us 와 같다). */
    public static CompoundTag parseCompoundFully(String snbt) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        try {
            return CompoundTag.fromFurnace(org.domi.furnace.api.nbt.NbtCompound.parse(snbt));
        } catch (org.domi.furnace.api.nbt.SnbtParseException e) {
            try {
                Lib.fail(snbt, e);   // Brigadier 예외를 여기서 던지면 검증 때 그 클래스를 읽어, 던지는 코드는 Lib 에 둔다
            } catch (NoClassDefFoundError noBrigadier) {
                // Brigadier 를 쓰는 플러그인이 하나도 없는 서버
            }
            throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("CommandSyntaxException of TagParser#parseCompoundFully",
                    "Invalid SNBT (" + e.getMessage() + ") - vanilla throws a brigadier CommandSyntaxException, but this server has no brigadier");
        }
    }

    /** 글 전체를 값 하나로 읽는다(뒤에는 공백만). */
    public T parseFully(String snbt) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        return parseFully(new com.mojang.brigadier.StringReader(snbt));
    }

    public T parseFully(com.mojang.brigadier.StringReader reader) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        T value = parseAsArgument(reader);
        reader.skipWhitespace();
        if (reader.canRead()) Lib.trailing(reader);
        return value;
    }

    /** 지금 자리부터 공백을 건너 태그 하나를 읽고 그 뒤로 커서를 옮긴다. */
    @SuppressWarnings("unchecked")
    public T parseAsArgument(com.mojang.brigadier.StringReader reader) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        Tag tag = Lib.readValue(reader);
        return ops == NbtOps.INSTANCE ? (T) tag : NbtOps.INSTANCE.convertTo(ops, tag);
    }

    public static CompoundTag parseCompoundAsArgument(com.mojang.brigadier.StringReader reader) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        return Lib.readStruct(reader);
    }

    /** 읽기의 몸 — Brigadier 예외를 던지는 코드를 떼어 둔다(이름 {@code $Lib} — CompatLinkTest 규칙). Brigadier 없는 서버에서도 {@link #parseCompoundFully} 가 검증·로드된다. */
    private static final class Lib {

        /** 바닐라 오류 문구(en_us)를 그대로 싣는다 — Furnace SNBT 읽기의 문구가 바닐라 TagParser·Brigadier 글 읽기 문구와 같다. */
        private static final com.mojang.brigadier.exceptions.DynamicCommandExceptionType ERROR =
                new com.mojang.brigadier.exceptions.DynamicCommandExceptionType(m -> new com.mojang.brigadier.LiteralMessage(String.valueOf(m)));

        private Lib() {}

        static void fail(String snbt, org.domi.furnace.api.nbt.SnbtParseException e) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
            var reader = new com.mojang.brigadier.StringReader(snbt);
            reader.setCursor(Math.min(e.position(), reader.getTotalLength()));
            throw ERROR.createWithContext(reader, e.reason());
        }

        static void trailing(com.mojang.brigadier.StringReader reader) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
            throw ERROR.createWithContext(reader, "Unexpected trailing data");
        }

        static CompoundTag readStruct(com.mojang.brigadier.StringReader reader) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
            try {
                var p = org.domi.furnace.api.nbt.Snbt.readCompound(reader.getString(), reader.getCursor());
                reader.setCursor(p.end());
                return CompoundTag.fromFurnace(p.value());
            } catch (org.domi.furnace.api.nbt.SnbtParseException e) {
                reader.setCursor(Math.min(e.position(), reader.getTotalLength()));
                throw ERROR.createWithContext(reader, e.reason());
            }
        }

        static Tag readValue(com.mojang.brigadier.StringReader reader) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
            try {
                var p = org.domi.furnace.api.nbt.Snbt.readValue(reader.getString(), reader.getCursor());
                reader.setCursor(p.end());
                return NbtBridge.fromFurnace(p.value());
            } catch (org.domi.furnace.api.nbt.SnbtParseException e) {
                reader.setCursor(Math.min(e.position(), reader.getTotalLength()));
                throw ERROR.createWithContext(reader, e.reason());
            }
        }
    }
}

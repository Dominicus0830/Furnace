package net.minecraft.nbt;

/**
 * SNBT 읽기(Mojang 이름 shim, H7b). 문법은 바닐라 TagParser 1.21.1 과 같다(Furnace {@link org.domi.furnace.api.nbt.Snbt}).
 * 틀린 글에는 바닐라처럼 brigadier {@code CommandSyntaxException}(검사 예외)을 던진다. Brigadier 를 쓰는 플러그인이 없어 그 클래스가 없는 서버에서만
 * {@link org.domi.furnace.compat.nms.UnsupportedNmsCall} 에 읽기 오류를 담아 던진다.
 */
public final class TagParser {

    int depth;   // 바닐라 필드(중첩 깊이, 기본 0 — 몸통 복사가 읽고 쓴다)
    private final com.mojang.brigadier.StringReader reader;

    private TagParser() { this.reader = null; }

    /** 바닐라 {@code new TagParser(StringReader)}(NMS shim 5e-3c — 블록 상태 글의 {…} 부분). Brigadier 가 붙은 서버에서만 부를 수 있다. */
    public TagParser(com.mojang.brigadier.StringReader reader) { this.reader = reader; }

    /**
     * 바닐라 readStruct: 지금 자리부터 공백을 건너 묶음 하나를 읽고 그 뒤로 커서를 옮긴다. 틀리면 Brigadier 명령 오류 — 문구는 바닐라 en_us 와 같고(예
     * "Expected key at position 7: …<--[HERE]") 위치는 Furnace SNBT 읽기가 멈춘 글자다.
     */
    public CompoundTag readStruct() throws com.mojang.brigadier.exceptions.CommandSyntaxException { return Lib.readStruct(reader); }

    /** 바닐라 readValue: 지금 자리부터 공백을 건너 태그 하나(묶음·목록·배열·값)를 읽고 그 뒤로 커서를 옮긴다. 오류는 {@link #readStruct} 와 같다. */
    public Tag readValue() throws com.mojang.brigadier.exceptions.CommandSyntaxException { return Lib.readValue(reader); }

    /** 바닐라 parseTag: 묶음 하나, 뒤에는 공백만. 틀리면 {@link #readStruct} 와 같은 Brigadier 명령 오류. */
    public static CompoundTag parseTag(String snbt) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        try {
            return CompoundTag.fromFurnace(org.domi.furnace.api.nbt.NbtCompound.parse(snbt));
        } catch (org.domi.furnace.api.nbt.SnbtParseException e) {
            try {
                Lib.fail(snbt, e);   // Brigadier 예외를 여기서 던지면 검증 때 그 클래스를 읽어, 던지는 코드는 Lib 에 둔다
            } catch (NoClassDefFoundError noBrigadier) {
                // Brigadier 를 쓰는 플러그인이 하나도 없는 서버
            }
            throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("CommandSyntaxException of TagParser#parseTag",
                    "Invalid SNBT (" + e.getMessage() + ") - vanilla throws a brigadier CommandSyntaxException, but this server has no brigadier");
        }
    }

    /** {@link #readStruct} 의 몸 — Brigadier 예외를 던지는 코드를 떼어 둔다(이름 {@code $Lib} — CompatLinkTest 규칙). Brigadier 없는 서버에서도 {@link #parseTag} 가 검증·로드된다. */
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

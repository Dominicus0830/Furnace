// JSON 역직렬화 테스트 — 바닐라 정답 파일의 모든 사례를 읽어 다시 쓰면 같은 JSON·같은 NBT 바이트가 나와야 한다. 옛 형식과 오류 처리도 본다.
package org.domi.furnace.api.text.serializer;

import org.domi.furnace.api.GameVersion;
import static org.junit.jupiter.api.Assertions.*;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.domi.furnace.api.text.*;
import org.junit.jupiter.api.Test;

class JsonSerializerTest {

    static final JsonTextSerializer JSON = JsonTextSerializer.json();

    @Test
    void goldenCasesRoundTripExactly() throws Exception {
        List<String> golden = new ArrayList<>();
        try (var r = new BufferedReader(new InputStreamReader(getClass().getResourceAsStream("/text/" + GameVersion.RESOURCE_TAG + "/vanilla-golden.tsv"), StandardCharsets.UTF_8))) {
            String line;
            while ((line = r.readLine()) != null) golden.add(line);
        }
        assertFalse(golden.isEmpty());
        for (int i = 0; i < golden.size(); i++) {
            Text t = JSON.deserialize(golden.get(i));
            assertEquals(golden.get(i), JSON.serialize(t), "JSON #" + (i + 1));
        }
    }

    @Test
    void stringArrayAndPrimitives() {
        assertEquals(Text.text("hi"), JSON.deserialize("\"hi\""));
        assertEquals("12", JSON.deserialize("12").plainText());
        assertEquals("true", JSON.deserialize("true").plainText());
        assertEquals(Text.empty(), JSON.deserialize("[]"));
        Text arr = JSON.deserialize("[\"a\",{\"text\":\"b\",\"color\":\"red\"},\"c\"]");
        assertEquals("abc", arr.plainText());
        assertEquals("a", arr.literal());
        assertEquals(2, arr.children().size());
        assertEquals(NamedTextColor.RED, arr.children().get(0).color());
        Text withExtra = JSON.deserialize("[{\"text\":\"a\",\"extra\":[\"x\"]},\"y\"]");
        assertEquals("axy", withExtra.plainText());
    }

    @Test
    void objectsOfEveryContentType() {
        assertEquals(Text.keybind("key.jump"), JSON.deserialize("{\"keybind\":\"key.jump\"}"));
        assertEquals(Text.score("@p", "o"), JSON.deserialize("{\"score\":{\"name\":\"@p\",\"objective\":\"o\"}}"));
        assertEquals(Text.selector("@a", Text.text(", ")), JSON.deserialize("{\"selector\":\"@a\",\"separator\":\", \"}"));
        assertEquals(Text.nbt("Pos", true, null, new Content.NbtSource.Entity("@s")), JSON.deserialize("{\"nbt\":\"Pos\",\"interpret\":true,\"entity\":\"@s\"}"));
        assertEquals(Text.nbt("p", false, null, new Content.NbtSource.Block("1 2 3")), JSON.deserialize("{\"nbt\":\"p\",\"block\":\"1 2 3\"}"));
        assertEquals(Text.nbt("p", false, null, new Content.NbtSource.Storage("a:b")), JSON.deserialize("{\"nbt\":\"p\",\"storage\":\"a:b\"}"));
        Text tr = JSON.deserialize("{\"translate\":\"k\",\"fallback\":\"f %s\",\"with\":[1,2.5,true,\"s\",{\"text\":\"t\",\"bold\":true}]}");
        Content.Translatable c = (Content.Translatable) tr.content();
        assertEquals("f %s", c.fallback());
        assertEquals(List.of("1", "2.5", "true", "s"), c.args().subList(0, 4), "1.20.1 은 숫자·불리언 인자를 글자로 읽는다");
        assertEquals(Text.text("t").decorate(TextDecoration.BOLD), c.args().get(4));
        assertThrows(IllegalArgumentException.class, () -> JSON.deserialize("{\"nbt\":\"p\"}"));
        assertThrows(IllegalArgumentException.class, () -> JSON.deserialize("{\"foo\":1}"));
    }

    @Test
    void styleFields() {
        Text t = JSON.deserialize("{\"text\":\"x\",\"color\":\"#ff00ff\",\"bold\":true,\"italic\":false,\"underlined\":true,\"strikethrough\":false,\"obfuscated\":true,"
                + "\"insertion\":\"ins\",\"font\":\"minecraft:uniform\",\"clickEvent\":{\"action\":\"open_url\",\"value\":\"https://a.b\"}}");
        assertEquals(TextColor.color(0xFF00FF), t.color());
        assertEquals(TriState.TRUE, t.decoration(TextDecoration.BOLD));
        assertEquals(TriState.FALSE, t.decoration(TextDecoration.ITALIC));
        assertEquals(TriState.TRUE, t.decoration(TextDecoration.UNDERLINED));
        assertEquals(TriState.FALSE, t.decoration(TextDecoration.STRIKETHROUGH));
        assertEquals(TriState.TRUE, t.decoration(TextDecoration.OBFUSCATED));
        assertEquals("ins", t.insertion());
        assertEquals("minecraft:uniform", t.font());
        assertEquals(ClickEvent.openUrl("https://a.b"), t.clickEvent());
        assertNull(JSON.deserialize("{\"text\":\"x\",\"color\":\"nonsense\"}").color(), "알 수 없는 색은 무시");
        assertEquals(TriState.TRUE, JSON.deserialize("{\"text\":\"x\",\"bold\":\"true\"}").decoration(TextDecoration.BOLD), "문자열 불리언도 받는다");
    }

    @Test
    void hoverNewAndLegacyForms() {
        UUID id = UUID.fromString("01234567-89ab-cdef-fedc-ba9876543210");
        assertEquals(HoverEvent.showText(Text.text("tip")), JSON.deserialize("{\"text\":\"x\",\"hoverEvent\":{\"action\":\"show_text\",\"contents\":\"tip\"}}").hoverEvent());
        assertEquals(HoverEvent.showText(Text.text("tip")), JSON.deserialize("{\"text\":\"x\",\"hoverEvent\":{\"action\":\"show_text\",\"value\":\"tip\"}}").hoverEvent(), "옛 value");
        assertEquals("{\"text\":\"tip\"}", ((HoverEvent.ShowText) JSON.deserialize("{\"text\":\"x\",\"hoverEvent\":{\"action\":\"show_text\",\"value\":\"{\\\"text\\\":\\\"tip\\\"}\"}}").hoverEvent()).text().plainText(), "글자 value 는 JSON 처럼 보여도 글자다");
        assertEquals(new HoverEvent.ShowItem("minecraft:stone", 2, null),
                JSON.deserialize("{\"text\":\"x\",\"hoverEvent\":{\"action\":\"show_item\",\"contents\":{\"id\":\"minecraft:stone\",\"count\":2}}}").hoverEvent());
        assertEquals(new HoverEvent.ShowItem("minecraft:stone", 1, null),
                JSON.deserialize("{\"text\":\"x\",\"hoverEvent\":{\"action\":\"show_item\",\"contents\":\"minecraft:stone\"}}").hoverEvent());
        assertEquals(new HoverEvent.ShowItem("minecraft:stone", 3, null),
                JSON.deserialize("{\"text\":\"x\",\"hoverEvent\":{\"action\":\"show_item\",\"value\":\"{id:\\\"minecraft:stone\\\",Count:3b}\"}}").hoverEvent(), "옛 SNBT value");
        assertEquals(new HoverEvent.ShowItem("minecraft:bow", 1, "{Enchantments:[{id:\"power\",lvl:5s}],display:{Name:'{\"text\":\"a,b\"}'}}"),
                JSON.deserialize("{\"text\":\"x\",\"hoverEvent\":{\"action\":\"show_item\",\"value\":\"{tag:{display:{Name:'{\\\"text\\\":\\\"a,b\\\"}'},Enchantments:[{id:\\\"power\\\",lvl:5s}]},id:'minecraft:bow',Count:1b}\"}}").hoverEvent(), "옛 형식의 아이템 데이터도 넘어간다");
        assertEquals(new HoverEvent.ShowItem("a:b", 1, "{Damage:5}"),
                JSON.deserialize("{\"text\":\"x\",\"hoverEvent\":{\"action\":\"show_item\",\"contents\":{\"id\":\"a:b\",\"tag\":\"{Damage:5}\"}}}").hoverEvent());
        assertEquals(new HoverEvent.ShowEntity("minecraft:pig", id, Text.text("Pig")),
                JSON.deserialize("{\"text\":\"x\",\"hoverEvent\":{\"action\":\"show_entity\",\"contents\":{\"type\":\"minecraft:pig\",\"id\":\"" + id + "\",\"name\":\"Pig\"}}}").hoverEvent());
        assertThrows(IllegalArgumentException.class, () -> JSON.deserialize("{\"text\":\"x\",\"hoverEvent\":{\"action\":\"show_entity\",\"contents\":{\"type\":\"pig\",\"id\":[1,2,3,4]}}}"), "1.20.1 은 글자 UUID 만 받는다");
        HoverEvent legacy = JSON.deserialize("{\"text\":\"x\",\"hoverEvent\":{\"action\":\"show_entity\",\"value\":\"{id:\\\"" + id + "\\\",type:\\\"minecraft:pig\\\",name:'{\\\"text\\\":\\\"Oink\\\"}'}\"}}").hoverEvent();
        assertEquals(new HoverEvent.ShowEntity("minecraft:pig", id, Text.text("Oink")), legacy);
        assertNull(JSON.deserialize("{\"text\":\"x\",\"hoverEvent\":{\"action\":\"unknown\",\"contents\":\"a\"}}").hoverEvent());
    }

    /** 정답은 바닐라 1.20.1 Component.Serializer 로 읽고 다시 쓴 글자. */
    @Test
    void readsLikeVanilla1201() {
        String[][] same = {
                {"{\"text\":1.50}", "{\"text\":\"1.50\"}"},
                {"{\"text\":\"a\",\"bold\":1}", "{\"bold\":false,\"text\":\"a\"}"},
                {"{\"text\":\"a\",\"color\":\"#ff5555\"}", "{\"color\":\"#FF5555\",\"text\":\"a\"}"},
                {"{\"text\":\"a\",\"color\":\"RED\"}", "{\"text\":\"a\"}"},
                {"{\"text\":\"a\",\"font\":\"x\"}", "{\"font\":\"minecraft:x\",\"text\":\"a\"}"},
                {"{\"text\":\"a\",\"clickEvent\":{\"action\":\"open_file\",\"value\":\"x\"}}", "{\"text\":\"a\"}"},
                {"{\"text\":\"a\",\"click_event\":{\"action\":\"run_command\",\"value\":\"x\"}}", "{\"text\":\"a\"}"},
                {"{\"text\":\"a\",\"hoverEvent\":{\"action\":\"show_item\",\"contents\":\"stone\"}}", "{\"hoverEvent\":{\"action\":\"show_item\",\"contents\":{\"id\":\"minecraft:stone\"}},\"text\":\"a\"}"},
                {"{\"text\":\"a\",\"hoverEvent\":{\"action\":\"show_item\",\"value\":\"{id:stone}\"}}", "{\"hoverEvent\":{\"action\":\"show_item\",\"contents\":{\"id\":\"minecraft:air\",\"count\":0}},\"text\":\"a\"}"},
                {"{\"translate\":\"a\",\"with\":[{\"text\":\"p\"},\"\",[\"z\"],7]}", "{\"translate\":\"a\",\"with\":[{\"text\":\"p\"},\"\",\"z\",\"7\"]}"},
                {"{\"keybind\":\"a\",\"score\":{\"name\":1,\"objective\":true}}", "{\"score\":{\"name\":\"1\",\"objective\":\"true\"}}"},
        };
        for (String[] c : same) assertEquals(c[1], JSON.deserialize(c[0]).toJson(), c[0]);
        for (String bad : new String[]{"{\"text\":null}", "{\"text\":[1]}", "{\"text\":\"a\",\"extra\":{}}", "{\"text\":\"a\",\"color\":null}", "{\"text\":\"a\",\"font\":\"UP\"}",
                "{\"text\":\"a\",\"insertion\":null}", "{\"text\":\"a\",\"clickEvent\":\"x\"}", "{\"translate\":\"a\",\"with\":{}}", "{\"score\":{\"name\":\"a\"}}", "[\"a\",null]",
                "{\"text\":\"a\",\"hoverEvent\":{\"action\":\"show_item\",\"contents\":{\"id\":\"stone\",\"count\":\"2\"}}}"}) {
            assertThrows(IllegalArgumentException.class, () -> JSON.deserialize(bad), bad);
        }
    }

    @Test
    void stringEscapesAndUnicode() {
        assertEquals("a\"b\\c/d\n\té😀", JSON.deserialize("\"a\\\"b\\\\c\\/d\\n\\t\\u00e9\\ud83d\\ude00\"").plainText());
        assertEquals("한글", JSON.deserialize("\"한글\"").plainText());
        Text t = Text.text("esc \" \\ \n \t \u0001 <>&='  한글  ");
        assertEquals(t.toJson(), JSON.deserialize(t.toJson()).toJson());
    }

    @Test
    void syntaxErrors() {
        for (String bad : new String[]{"", "{", "[1,", "{\"text\":}", "{\"text\" 1}", "\"abc", "nul", "{\"a\":1} x", "{text:1}", "[1 2]"}) {
            assertThrows(IllegalArgumentException.class, () -> JSON.deserialize(bad), bad);
        }
        assertThrows(IllegalArgumentException.class, () -> JSON.deserialize("null"));
    }

    @Test
    void deepNestingIsRejectedNotOverflowed() {
        String deep = "[".repeat(5000) + "]".repeat(5000);
        assertThrows(IllegalArgumentException.class, () -> JSON.deserialize(deep));
    }

    @Test
    void markupToJsonToTextKeepsLook() {
        Text t = org.domi.furnace.api.text.markup.TextMarkup.markup().deserialize("<red>hi <bold>there</bold> <click:run_command:/x>go</click>");
        assertEquals(Visual.of(t), Visual.of(JSON.deserialize(t.toJson())));
    }
}

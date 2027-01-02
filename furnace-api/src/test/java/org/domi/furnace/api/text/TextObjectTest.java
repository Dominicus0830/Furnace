// 글 속 그림(바닐라 ObjectContents, 1.21.9)의 JSON 꼴·평문 표시·되읽기.
package org.domi.furnace.api.text;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.UUID;
import org.domi.furnace.api.entity.ProfileProperty;
import org.domi.furnace.api.text.serializer.JsonTextSerializer;
import org.junit.jupiter.api.Test;

class TextObjectTest {

    private static Text read(String json) { return JsonTextSerializer.json().deserialize(json); }

    @Test
    void sprite() {
        Text plain = Text.sprite(null, "item/stick");
        assertEquals("{\"sprite\":\"minecraft:item/stick\"}", plain.toJson());
        assertEquals("[item/stick]", plain.plainText());
        Text other = Text.sprite("minecraft:items", "a:b");
        assertEquals("{\"atlas\":\"minecraft:items\",\"sprite\":\"a:b\"}", other.toJson());
        assertEquals("[a:b@items]", other.plainText());
        for (Text t : List.of(plain, other)) assertEquals(t, read(t.toJson()));
        assertEquals(plain, read("{\"type\":\"object\",\"object\":\"atlas\",\"sprite\":\"item/stick\"}"));
    }

    @Test
    void playerHead() {
        Text named = Text.playerHead(Content.Profile.named("Steve"), true);
        assertEquals("{\"player\":{\"name\":\"Steve\"}}", named.toJson());
        assertEquals("[Steve head]", named.plainText());
        assertEquals(named, read("{\"player\":\"Steve\"}"));
        Text full = Text.playerHead(new Content.Profile("Alex", new UUID(1L << 32 | 2, 3L << 32 | 4),
                List.of(new ProfileProperty("textures", "v", "s")), null, null, null, "slim"), false);
        assertEquals("{\"player\":{\"id\":[1,2,3,4],\"name\":\"Alex\",\"properties\":[{\"name\":\"textures\",\"value\":\"v\",\"signature\":\"s\"}],"
                + "\"model\":\"slim\"},\"hat\":false}", full.toJson());
        assertEquals(full, read(full.toJson()));
        assertEquals("[unknown player head]", Text.playerHead(Content.Profile.of(new UUID(1, 2)), true).plainText());
        assertThrows(IllegalArgumentException.class, () -> read("{\"player\":\"bad name\"}"));
    }
}

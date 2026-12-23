package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.destroystokyo.paper.profile.CraftPlayerProfile;
import com.destroystokyo.paper.profile.ProfileProperty;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Paper {@code CraftPlayerProfile.asBukkitMirror}: 속성은 그 authlib 프로필을 비추고, 이름·UUID 를 바꾸면 떨어진다. */
class CraftProfileMirrorTest {

    private static List<String> names(GameProfile p) { return p.getProperties().values().stream().map(Property::name).toList(); }

    @Test
    void propertiesWriteThrough() {
        var id = UUID.randomUUID();
        var nms = new GameProfile(id, "Alice");
        nms.getProperties().put("textures", new Property("textures", "a", "b"));
        var mirror = CraftPlayerProfile.asBukkitMirror(nms);
        assertEquals(id, mirror.getId());
        assertEquals("Alice", mirror.getName());
        assertEquals(new ProfileProperty("textures", "a", "b"), mirror.getProperties().iterator().next());

        mirror.setProperty(new ProfileProperty("textures", "c"));
        assertEquals("c", nms.getProperties().get("textures").iterator().next().value(), "프로필이 바뀐다");
        assertEquals(1, nms.getProperties().values().size());
        nms.getProperties().put("other", new Property("other", "x"));
        assertTrue(mirror.hasProperty("other"), "프로필을 바꾸면 보인다");
        assertTrue(mirror.removeProperty("textures"));
        assertEquals(List.of("other"), names(nms));

        mirror.setName("Bob");
        mirror.clearProperties();
        assertEquals("Alice", nms.getName());
        assertEquals(List.of("other"), names(nms), "이름을 바꾼 뒤로는 따로 논다");
        assertFalse(mirror.hasProperty("other"));
    }

    @Test
    void clearingEmptiesTheMirroredProfile() {
        var nms = new GameProfile(UUID.randomUUID(), "Alice");
        nms.getProperties().put("a", new Property("a", "1"));
        nms.getProperties().put("b", new Property("b", "2"));
        CraftPlayerProfile.asBukkitMirror(nms).clearProperties();
        assertEquals(List.of(), names(nms));
    }
}

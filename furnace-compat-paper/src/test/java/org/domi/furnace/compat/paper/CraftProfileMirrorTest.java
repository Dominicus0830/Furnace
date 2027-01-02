package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import com.destroystokyo.paper.profile.CraftPlayerProfile;
import com.destroystokyo.paper.profile.ProfileProperty;
import com.google.common.collect.ImmutableMultimap;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import com.mojang.authlib.properties.PropertyMap;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Paper 1.21.9 부터 {@code CraftPlayerProfile.asBukkitMirror} 는 이름과 달리 비추지 않는다: authlib 프로필이 바꿀 수 없는 값이라 베껴 온다. */
class CraftProfileMirrorTest {

    @Test
    void changesStayInTheBukkitProfile() {
        var id = UUID.randomUUID();
        var nms = new GameProfile(id, "Alice", new PropertyMap(ImmutableMultimap.of("textures", new Property("textures", "a", "b"))));
        var profile = CraftPlayerProfile.asBukkitMirror(nms);
        assertEquals(id, profile.getId());
        assertEquals("Alice", profile.getName());
        assertEquals(new ProfileProperty("textures", "a", "b"), profile.getProperties().iterator().next());

        profile.setProperty(new ProfileProperty("textures", "c"));
        profile.setName("Bob");
        assertEquals("a", nms.properties().get("textures").iterator().next().value(), "넘긴 프로필은 그대로");
        assertEquals("Alice", nms.name());

        var built = CraftPlayerProfile.asAuthlib(profile);
        assertEquals("Bob", built.name());
        assertEquals("c", built.properties().get("textures").iterator().next().value(), "꺼낼 때마다 지금 값으로 새로 만든다");
        profile.clearProperties();
        assertFalse(built.properties().isEmpty());
        assertEquals(0, CraftPlayerProfile.asAuthlib(profile).properties().size());
    }
}

// 프로필·접속 전·서버 조회 이벤트 짝이 처리기가 바꾼 값을 Furnace 이벤트로 돌려놓는가.
package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import com.destroystokyo.paper.profile.CraftPlayerProfile;
import com.destroystokyo.paper.profile.ProfileProperty;
import java.util.List;
import java.util.UUID;
import org.domi.furnace.api.entity.ProfileData;
import org.junit.jupiter.api.Test;

class ProfileMappingsTest {

    @Test
    void profilesKeepEveryValueAndEmptyPartsAreNullForPlugins() {
        var full = new ProfileData(UUID.randomUUID(), "Alex", List.of(new org.domi.furnace.api.entity.ProfileProperty("textures", "v", null),
                new org.domi.furnace.api.entity.ProfileProperty("other", "w", "s")));
        assertEquals(full, ProfileMappings.data(ProfileMappings.bukkit(full)));
        var nameless = new ProfileData(UUID.randomUUID(), "");
        assertNull(ProfileMappings.bukkit(nameless).getName());
        assertEquals(nameless, ProfileMappings.data(ProfileMappings.bukkit(nameless)));
        var byName = new CraftPlayerProfile(null, "Alex");
        assertEquals(new ProfileData(new UUID(0, 0), "Alex"), ProfileMappings.data(byName));
        byName.setProperty(new ProfileProperty("textures", "x"));
        assertEquals(1, ProfileMappings.data(byName).properties().size());
    }
}

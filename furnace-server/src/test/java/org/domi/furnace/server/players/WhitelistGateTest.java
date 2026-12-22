package org.domi.furnace.server.players;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** 화이트리스트 변경을 막는 문과 판정을 바꾸는 확인기. */
class WhitelistGateTest {

    @TempDir
    Path tmp;

    @Test
    void cancelledUpdateKeepsTheListAndVerifierDecidesLogin() {
        var list = new UserWhiteList(tmp.resolve("whitelist.json"));
        var profile = new GameProfile(UUID.randomUUID(), "Dana");
        list.gate((p, added) -> false);
        list.add(new UserWhiteListEntry(profile));
        assertFalse(list.isListed(profile), "취소하면 안 들어간다");
        list.gate(null);
        list.add(new UserWhiteListEntry(profile));
        list.gate((p, added) -> added);
        list.remove(profile);
        assertTrue(list.isListed(profile), "취소하면 안 빠진다");
        list.gate((p, added) -> true);
        list.remove(profile);
        assertEquals(false, list.isListed(profile));
    }
}

package org.domi.furnace.test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.domi.furnace.api.entity.GameMode;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.junit.jupiter.api.Test;

/** Paper: 권한 플러그인이 minecraft.command.&lt;이름&gt; 을 주면 op 가 아니어도 그 바닐라 명령을 쓴다(별칭·minecraft: 이름 포함). */
class GrantedVanillaCommandTest {

    public static final class Perms extends FurnacePlugin {}

    @Test
    void grantedNodeOpensVanillaCommandAndItsAliases() {
        try (var server = FurnaceTestServer.builder().plugin(Perms.class).start()) {
            TestPlayer dana = server.join("Dana");
            dana.command("gamemode creative");
            dana.sync();
            assertEquals(GameMode.SURVIVAL, dana.player().gameMode());

            var attachment = dana.player().addAttachment(server.plugin(Perms.class));
            attachment.setPermission("minecraft.command.gamemode", true);
            attachment.setPermission("minecraft.command.teleport", true);
            dana.command("gamemode creative");
            dana.sync();
            assertEquals(GameMode.CREATIVE, dana.player().gameMode());
            dana.command("minecraft:gamemode adventure");
            dana.sync();
            assertEquals(GameMode.ADVENTURE, dana.player().gameMode());

            var tree = server.internals().commands().getDispatcher().getRoot();
            var source = org.domi.furnace.server.command.CommandSource.player(server.internals(), server.internals().playerByName("Dana"));
            assertTrue(tree.getChild("gamemode").canUse(source));
            assertTrue(tree.getChild("tp").canUse(source), "별칭은 가리키는 명령의 권한을 본다");
            assertTrue(!tree.getChild("difficulty").canUse(source));
        }
    }
}

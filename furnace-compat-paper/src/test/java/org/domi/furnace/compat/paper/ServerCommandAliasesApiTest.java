package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.NamespacedKey;
import org.bukkit.command.FormattedCommandAlias;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.Test;

/** Paper Server#getCommandAliases·reloadCommandAliases(commands.yml), getLootTable, UnsafeValues 의 직렬기·평탄기 묶음. */
class ServerCommandAliasesApiTest {

    @Test
    void commandAliasesFollowCommandsYmlAndReload() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).start()) {
            var s = org.bukkit.craftbukkit.CraftServer.INSTANCE;
            // Paper 기본 commands.yml: icanhasbukkit → version $1-
            assertArrayEquals(new String[] {"version $1-"}, s.getCommandAliases().get("icanhasbukkit"));
            assertSame(s.getCommandAliases().get("none"), null);

            java.io.File file = s.getCommandsConfigFile();
            Files.writeString(file.toPath(), "aliases:\n  hello:\n  - help\n  bad:\n  - nosuchcommandxyz\n  one: help 1\n  \"with space\":\n  - help\n");
            assertTrue(s.reloadCommandAliases());
            assertEquals(java.util.Set.of("hello", "bad", "one", "with space"), s.getCommandAliases().keySet());
            assertArrayEquals(new String[] {"help 1"}, s.getCommandAliases().get("one"));
            s.getCommandMap().registerServerAliases();
            assertTrue(s.getCommandMap().getKnownCommands().get("hello") instanceof FormattedCommandAlias);
            assertTrue(s.getCommandMap().getKnownCommands().get("one") instanceof FormattedCommandAlias);
            assertNull(s.getCommandMap().getKnownCommands().get("bad"), "없는 명령을 가리키는 별칭은 올리지 않는다");
            assertNull(s.getCommandMap().getKnownCommands().get("with space"));

            // 다시 읽기 전에 예전 별칭 이름은 지워진다
            Files.writeString(file.toPath(), "aliases: {}\n");
            assertTrue(s.reloadCommandAliases());
            assertNull(s.getCommandMap().getKnownCommands().get("hello"));
            assertTrue(s.getCommandAliases().isEmpty());
        }
    }

    @Test
    void lootTableLookupRequiresKeyAndKnownTable() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).start()) {
            var s = org.bukkit.craftbukkit.CraftServer.INSTANCE;
            assertThrows(IllegalArgumentException.class, () -> s.getLootTable(null));
            assertNull(s.getLootTable(new NamespacedKey("furnacetest", "no_such_table")));
        }
    }

    @Test
    @SuppressWarnings("deprecation")
    void unsafeValuesSerializersAndSmallMembers() {
        var u = org.bukkit.craftbukkit.util.CraftMagicNumbers.INSTANCE;
        assertEquals("Unknown Server", u.getTimingsServerName());
        u.reportTimings();
        assertEquals("minecraft:sharpness", u.get(org.bukkit.enchantments.Enchantment.class, "minecraft:sharpness"));
        assertEquals("x", u.get(String.class, "x"));
        byte[] bytes = {1, 2, 3};
        assertSame(bytes, u.processClass(null, "a/B.class", bytes));
        Component c = Component.text("a").append(Component.text("b", NamedTextColor.RED));
        assertEquals("ab", u.plainComponentSerializer().serialize(c));
        StringBuilder sb = new StringBuilder();
        u.componentFlattener().flatten(Component.translatable("unknown.key.furnace"), sb::append);
        assertEquals("unknown.key.furnace", sb.toString());
        sb.setLength(0);
        u.componentFlattener().flatten(Component.translatable("unknown.key.furnace").fallback("f %s %2$s").arguments(Component.text("A"), Component.text("B")), sb::append);
        assertEquals("f A B", sb.toString());
    }
}

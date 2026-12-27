package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.destroystokyo.paper.ParticleBuilder;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import org.bukkit.Bukkit;
import org.bukkit.Particle;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.permissions.PermissionAttachment;
import org.bukkit.plugin.Plugin;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.Test;

/** 2026-12-21 표본 플러그인 기동 실측에서 나온 Paper 모양: 콘솔 권한 첨부, 칠 수 없는 명령 이름, ParticleBuilder 기본값, PaperComponents. */
class PluginBootShapeTest {

    private static Plugin fakePlugin() {
        return (Plugin) Proxy.newProxyInstance(PluginBootShapeTest.class.getClassLoader(), new Class<?>[] {Plugin.class}, (p, m, a) -> switch (m.getName()) {
            case "isEnabled" -> true;
            case "getName" -> "Fake";
            case "hashCode" -> System.identityHashCode(p);
            case "equals" -> p == a[0];
            case "toString" -> "Fake";
            default -> null;
        });
    }

    @Test
    void consoleTakesPermissionAttachments() {
        try (FurnaceTestServer server = FurnaceTestServer.builder().start()) {
            Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
            ConsoleCommandSender console = Bukkit.getConsoleSender();
            assertTrue(console.hasPermission("boot.shape.node"), "콘솔은 기본으로 모든 권한");
            PermissionAttachment a = console.addAttachment(fakePlugin(), "boot.shape.node", false);
            assertTrue(console.isPermissionSet("boot.shape.node"));
            assertFalse(console.hasPermission("boot.shape.node"), "첨부로 정한 값이 이긴다(Paper PermissibleBase)");
            assertTrue(console.getEffectivePermissions().stream().anyMatch(i -> i.getPermission().equals("boot.shape.node")));
            console.removeAttachment(a);
            assertTrue(console.hasPermission("boot.shape.node"));
        }
    }

    @Test
    void untypableCommandNameIsSkipped() {
        try (FurnaceTestServer server = FurnaceTestServer.builder().start()) {
            Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
            Command c = new Command("ob j") {
                @Override
                public boolean execute(CommandSender sender, String label, String[] args) { return true; }
            };
            assertFalse(Bukkit.getCommandMap().register("ob j", "fake", c), "공백 든 이름은 실패 없이 건너뛴다");
            assertNull(Bukkit.getCommandMap().getCommand("ob j"));
        }
    }

    @Test
    void particleBuilderDefaultsMatchPaper() {
        ParticleBuilder b = Particle.FLAME.builder();
        assertEquals(Particle.FLAME, b.particle());
        assertEquals(1, b.count());
        assertEquals(1.0, b.extra());
        assertTrue(b.force());
        assertNull(b.location());
    }

    @Test
    void paperComponentsCannotBeInstantiated() throws Exception {
        var ctor = io.papermc.paper.text.PaperComponents.class.getDeclaredConstructor();
        ctor.setAccessible(true);
        var e = assertThrows(InvocationTargetException.class, ctor::newInstance);
        assertEquals("PaperComponents is not to be instantiated!", e.getCause().getMessage());
    }
    @Test
    void minecraftServerExposesPaperTickTimesAndServerField() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().start()) {
            var mc = net.minecraft.server.MinecraftServer.getServer();
            var f = net.minecraft.server.MinecraftServer.class.getDeclaredField("SERVER");
            f.setAccessible(true);
            assertTrue(f.get(null) == mc, "packetevents 식 리플렉션: SERVER 필드가 서버 인스턴스");
            assertEquals(100, mc.tickTimes5s.getTimes().length);
            assertEquals(200, mc.tickTimes10s.getTimes().length);
            assertEquals(1200, mc.tickTimes60s.getTimes().length);
            assertTrue(mc.tickTimes5s.getAverage() >= 0);
        }
    }
}

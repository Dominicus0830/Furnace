package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.domi.furnace.compat.paper.fixtures.Jars;
import org.domi.furnace.compat.paper.fixtures.StartupProbe;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * plugin.yml {@code load: STARTUP} — Paper(DedicatedServer.initServer → MinecraftServer.loadWorld0)처럼 STARTUP 플러그인을 월드보다 먼저 켜고,
 * 월드를 하나씩 목록에 넣으며 WorldInitEvent, 모두 넣은 뒤 WorldLoadEvent 를 보내고, 그다음 POSTWORLD 플러그인을 켠다. 모든 플러그인의
 * onLoad 도 월드 전이다.
 * FAWE 의 "Server reload detected" 오탐(켤 때 Bukkit.getWorlds() 가 비어 있지 않음)이 이것 때문이었다.
 */
class StartupLoadOrderTest {

    @TempDir
    Path tmp;

    @BeforeEach
    void reset() {
        StartupProbe.LOG.clear();
        StartupProbe.CREATE_ON_ENABLE = null;
        StartupProbe.DISABLE_SELF = false;
        StartupProbe.NMS_ON_LOAD = null;
    }

    /** Paper 는 월드를 만들기 전에 레벨 데이터를 읽어 두므로 onLoad 의 MinecraftServer.getWorldData·getWorldPath 가 된다(CommandAPI 가 onLoad 에서 읽는다). */
    @Test
    void levelDataIsReadableInOnLoad() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(true).pluginJar(jar("Early", null)).start()) {
            String later = server.onGlobal(() -> {
                var nms = net.minecraft.server.MinecraftServer.getServer();
                return nms.getWorldData().getLevelName() + " " + nms.getWorldData().worldGenOptions().seed() + " "
                        + nms.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).toAbsolutePath().normalize();
            });
            assertEquals(later, StartupProbe.NMS_ON_LOAD);
        }
    }

    /** Paper 는 STARTUP 플러그인을 월드 뒤 차례에 다시 켜지 않는다 — 켜다 스스로 꺼진 것도 한 번만 켠다. */
    @Test
    void startupPluginThatDisablesItselfIsNotEnabledAgainAfterWorlds() throws Exception {
        StartupProbe.DISABLE_SELF = true;
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).pluginJar(jar("Early", "STARTUP")).start()) {
            assertEquals(1, StartupProbe.LOG.stream().filter(l -> l.startsWith("Early:enable")).count(), StartupProbe.LOG.toString());
            assertEquals(false, server.onGlobal(() -> org.bukkit.Bukkit.getPluginManager().getPlugin("Early").isEnabled()));
        }
    }

    private Path jar(String name, String load) throws Exception {
        return Jars.bukkit(tmp.resolve(name + ".jar"), "plugin.yml", "name: " + name + "\nversion: 1\nmain: " + StartupProbe.class.getName()
                + "\napi-version: '1.21'\n" + (load == null ? "" : "load: " + load + "\n"), StartupProbe.class);
    }

    @Test
    void startupPluginsEnableBeforeWorldsAndSeeDefaultWorldEvents() throws Exception {
        // 의존 순서상 Late 가 먼저 와도(이름순) STARTUP 인 Early 가 먼저 켜진다
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(true)
                .pluginJar(jar("ALate", null)).pluginJar(jar("BEarly", "STARTUP")).start()) {
            List<String> names = new ArrayList<>();
            for (var w : server.api().worlds()) names.add(w.name());
            List<String> expected = new ArrayList<>();
            expected.add("ALate:onload worlds=0 byName=false");   // onLoad 는 둘 다 월드 전(검토 R1)
            expected.add("BEarly:onload worlds=0 byName=false");
            expected.add("BEarly:enable worlds=0 byName=false");
            for (int i = 0; i < names.size(); i++) expected.add("BEarly:init " + names.get(i) + " visible=" + (i + 1));
            for (String n : names) expected.add("BEarly:load " + n + " visible=" + names.size());
            expected.add("ALate:enable worlds=" + names.size() + " byName=" + names.contains("world"));
            assertEquals(expected, StartupProbe.LOG);
            assertEquals(names.size(), (int) server.onGlobal(() -> org.bukkit.Bukkit.getWorlds().size()));
        }
    }

    /** Paper 는 모든 플러그인을 만든 다음 차례로 onLoad 를 부른다 — 딸린 플러그인의 생성자가 앞 플러그인의 onLoad 보다 먼저다. */
    @Test
    void allPluginsAreConstructedBeforeTheFirstOnLoad() throws Exception {
        System.clearProperty("furnace.test.order");
        String body = "package %1$s; public final class P extends org.bukkit.plugin.java.JavaPlugin { static void log(String s) { System.setProperty(\"furnace.test.order\","
                + " System.getProperty(\"furnace.test.order\", \"\") + s + ' '); } public P() { log(\"%1$s:new\"); } @Override public void onLoad() { log(\"%1$s:load\"); } }";
        List<Path> jars = new ArrayList<>();
        for (String n : List.of("pa", "pb")) {
            jars.add(org.domi.furnace.compat.paper.fixtures.JarCompiler.jar(tmp.resolve(n + ".jar"), "name: " + n + "\nversion: '1'\nmain: " + n + ".P\napi-version: '1.21'\n"
                    + (n.equals("pb") ? "depend: [pa]\n" : ""), java.util.Map.of(n + ".P", body.formatted(n)), java.util.Set.of()));
        }
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(true).pluginJar(jars.get(0)).pluginJar(jars.get(1)).start()) {
            assertEquals("pa:new pb:new pa:load pb:load ", System.getProperty("furnace.test.order"));
        } finally {
            System.clearProperty("furnace.test.order");
        }
    }

    @Test
    void withoutStartupPluginsOnlyOnLoadSeesNoWorlds() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(true).pluginJar(jar("Only", null)).start()) {
            int n = server.api().worlds().size();
            assertEquals(List.of("Only:onload worlds=0 byName=false",
                    "Only:enable worlds=" + n + " byName=" + (server.api().worldNamed("world") != null)), StartupProbe.LOG);
        }
    }

    /** worlds.autoload 추가 월드도 감춘 단계 뒤 드러낼 때 기본 차원 다음에 Init → Load, 각 한 번(검토 S1 — 드러내기 Init 빠짐·감춘 동안 다리 걸러내기 삭제를 잡는다). */
    @Test
    void autoloadWorldIsRevealedWithInitThenLoad() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(true)
                .autoloadWorld(org.domi.furnace.api.world.WorldCreator.named("auto").generator(org.domi.furnace.api.world.WorldGenerator.VOID).build())
                .pluginJar(jar("BEarly", "STARTUP")).start()) {
            List<String> names = new ArrayList<>();
            for (var w : server.api().worlds()) names.add(w.name());
            assertEquals(true, names.contains("auto"), names.toString());
            List<String> expected = new ArrayList<>();
            expected.add("BEarly:onload worlds=0 byName=false");
            expected.add("BEarly:enable worlds=0 byName=false");
            List<String> base = names.subList(0, names.indexOf("auto"));
            for (int i = 0; i < base.size(); i++) expected.add("BEarly:init " + base.get(i) + " visible=" + (i + 1));
            // 기본 차원을 다 드러낸 뒤에는 모두 보인다. 추가 월드는 그다음 Init → Load(Multiverse 가 켤 때 createWorld 하는 Paper 순서와 같은 꼴)
            for (String n : base) expected.add("BEarly:load " + n + " visible=" + names.size());
            expected.add("BEarly:init auto visible=" + names.size());
            expected.add("BEarly:load auto visible=" + names.size());
            assertEquals(expected, StartupProbe.LOG);
        }
    }

    /** Paper: load: STARTUP 플러그인이 onEnable 에서 createWorld 를 부르면 IllegalStateException("Cannot create additional worlds on STARTUP"). */
    @Test
    void startupPluginCannotCreateWorld() throws Exception {
        StartupProbe.CREATE_ON_ENABLE = "early";
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(true).multiWorld(true)
                .pluginJar(jar("BEarly", "STARTUP")).start()) {
            assertEquals("BEarly:create IllegalStateException Cannot create additional worlds on STARTUP", StartupProbe.LOG.get(2));
            assertEquals(null, server.api().worldNamed("early"));
        }
    }
}

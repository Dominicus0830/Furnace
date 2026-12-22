package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import org.domi.furnace.compat.paper.fixtures.CommandProbe;
import org.domi.furnace.compat.paper.fixtures.JarCompiler;
import org.domi.furnace.server.command.CommandSource;
import org.domi.furnace.server.command.brigadier.ParseResults;
import org.domi.furnace.server.command.brigadier.Suggestion;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * NMS 명령 디스패처({@code MinecraftServer.getServer().getCommands().getDispatcher()}): 플러그인이 바닐라 디스패처에 직접 붙인 명령이
 * 서버 트리에 올라가 실행·자동완성되고(Paper 와 같다), 서버의 다른 명령은 루트마다 그림자 노드로 보이며, 그림자·루트로의 리다이렉트,
 * 디스패처 execute·parse·자동완성, Commands#performPrefixedCommand 가 서버 트리로 간다.
 */
class NmsCommandDispatcherTest {

    private static final String YML = """
            name: Nc
            version: '1'
            main: nc.NcPlugin
            api-version: '1.21'
            """;

    private static final String PLUGIN = """
            package nc;
            import com.mojang.brigadier.CommandDispatcher;
            import com.mojang.brigadier.arguments.IntegerArgumentType;
            import com.mojang.brigadier.builder.LiteralArgumentBuilder;
            import com.mojang.brigadier.builder.RequiredArgumentBuilder;
            import com.mojang.brigadier.tree.CommandNode;
            import java.util.*;
            import net.minecraft.commands.CommandSourceStack;
            import net.minecraft.server.MinecraftServer;
            import org.bukkit.Bukkit;
            import org.bukkit.plugin.java.JavaPlugin;
            import org.domi.furnace.compat.paper.fixtures.CommandProbe;
            public final class NcPlugin extends JavaPlugin {
                static LiteralArgumentBuilder<CommandSourceStack> lit(String n) { return LiteralArgumentBuilder.literal(n); }
                /** 바닐라 EntityArgument(single, playersOnly) — 정적 만들기(entity()·players())는 Paper 몸통이라 축소 빌드에는 없어 생성자로. */
                static net.minecraft.commands.arguments.EntityArgument entityArg(boolean single, boolean playersOnly) {
                    try {
                        var c = net.minecraft.commands.arguments.EntityArgument.class.getDeclaredConstructor(boolean.class, boolean.class);
                        c.setAccessible(true);
                        return c.newInstance(single, playersOnly);
                    } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
                }
                @Override public void onEnable() {
                    CommandDispatcher<CommandSourceStack> d = MinecraftServer.getServer().getCommands().getDispatcher();
                    CommandProbe.handle = d;
                    d.register(lit("nmsping")
                        .executes(ctx -> { CommandProbe.LOG.add("ping:none"); return 1; })
                        .then(RequiredArgumentBuilder.<CommandSourceStack, Integer>argument("n", IntegerArgumentType.integer(0, 100))
                            .suggests((c, b) -> { b.suggest("42"); b.suggest("7"); return b.buildFuture(); })
                            .executes(ctx -> {
                                int n = IntegerArgumentType.getInteger(ctx, "n");
                                CommandProbe.LOG.add("ping:" + n + ":" + ctx.getSource().getBukkitSender().getName());
                                ctx.getSource().getBukkitSender().sendMessage("pong " + n);
                                return 7;
                            })));
                    // 서버 명령(그림자)과 루트로의 리다이렉트
                    d.register(lit("nmssay").redirect(d.getRoot().getChild("say")));
                    d.register(lit("nmsrun").redirect(d.getRoot()));
                    // 그림자 노드 모습
                    CommandNode<CommandSourceStack> say = d.getRoot().getChild("say");
                    CommandProbe.LOG.add("shadow:" + (say == null ? "none" : say.getName() + ":" + say.getChildren().size()
                        + ":" + say.canUse(CommandSourceStack.furnaceOf(Bukkit.getConsoleSender())))
                        + ":" + (d.getRoot().getChild("no-such-cmd") == null)
                        + ":" + d.getRoot().getChildren().stream().anyMatch(n -> n.getName().equals("nmsping")));
                    // NMS 엔티티 인자: 값은 NMS 선택자(Paper 처럼 EntityArgument.getPlayers 가 받는 것)
                    d.register(lit("nmssel").then(RequiredArgumentBuilder.<CommandSourceStack, net.minecraft.commands.arguments.selector.EntitySelector>argument("t", entityArg(false, true))
                        .executes(ctx -> {
                            var sel = ctx.getArgument("t", net.minecraft.commands.arguments.selector.EntitySelector.class);
                            List<String> names = new ArrayList<>();
                            for (var p : sel.findPlayers(ctx.getSource())) names.add(p.getBukkitEntity().getName() + ":" + (p == ((org.bukkit.craftbukkit.entity.CraftPlayer) p.getBukkitEntity()).getHandle()));
                            CommandProbe.LOG.add("sel:" + names);
                            return names.size();
                        })));
                    // 서버가 준 출처의 위치를 바꾸면 선택자도 바뀐 위치에서 고른다
                    d.register(lit("nmsmoved").then(RequiredArgumentBuilder.<CommandSourceStack, net.minecraft.commands.arguments.selector.EntitySelector>argument("t", entityArg(false, true))
                        .executes(ctx -> {
                            var sel = ctx.getArgument("t", net.minecraft.commands.arguments.selector.EntitySelector.class);
                            var far = ctx.getSource().withPosition(new net.minecraft.world.phys.Vec3(1.0e6, 0.0, 1.0e6));
                            CommandProbe.LOG.add("moved:" + sel.findPlayers(ctx.getSource()).size() + ":" + sel.findPlayers(far).size() + ":" + sel.findPlayers(ctx.getSource().withPermission(4)).size());
                            return 1;
                        })));
                    d.register(lit("nmsone").then(RequiredArgumentBuilder.<CommandSourceStack, net.minecraft.commands.arguments.selector.EntitySelector>argument("t", entityArg(true, false))
                        .executes(ctx -> {
                            var e = ctx.getArgument("t", net.minecraft.commands.arguments.selector.EntitySelector.class).findSingleEntity(ctx.getSource());
                            CommandProbe.LOG.add("one:" + e.getBukkitEntity().getName());
                            return 1;
                        })));
                    // 손 조각이 읽는 바닐라 인자 값(2편): 차원은 자원 이름, 시간은 틱 수(바닐라 단위 표·최솟값 오류)
                    d.register(lit("nmsdim").then(RequiredArgumentBuilder.<CommandSourceStack, net.minecraft.resources.ResourceLocation>argument("d", net.minecraft.commands.arguments.DimensionArgument.dimension())
                        .then(RequiredArgumentBuilder.<CommandSourceStack, Integer>argument("t", net.minecraft.commands.arguments.TimeArgument.time(20))
                        .executes(ctx -> {
                            CommandProbe.LOG.add("dim:" + ctx.getArgument("d", net.minecraft.resources.ResourceLocation.class) + ":" + ctx.getArgument("t", Integer.class));
                            return 1;
                        }))));
                    // 서버 명령 노드에 자식 붙이기(바닐라 addChild 합치기)
                    d.getRoot().getChild("say").addChild(lit("nmschild").executes(ctx -> { CommandProbe.LOG.add("child"); return 1; }).build());
                }
            }
            """;

    @TempDir
    Path tmp;

    @BeforeEach
    void reset() { CommandProbe.reset(); }

    private FurnaceTestServer start() throws Exception {
        Path jar = JarCompiler.jar(tmp.resolve("nc.jar"), YML, Map.of("nc.NcPlugin", PLUGIN));
        return FurnaceTestServer.builder().failFast(false).pluginJar(jar).start();
    }

    private static List<String> lines(FurnaceTestServer server, String command) { return server.execute(command).lines(); }

    private static List<String> complete(FurnaceTestServer server, String input) {
        var core = server.internals();
        ParseResults<CommandSource> parse = core.commands().getDispatcher().parse(input, CommandSource.console(core));
        List<String> out = new ArrayList<>();
        for (Suggestion s : core.commands().getDispatcher().getCompletionSuggestions(parse).orTimeout(10, TimeUnit.SECONDS).join().getList()) out.add(s.getText());
        return out;
    }

    @SuppressWarnings("unchecked")
    private static com.mojang.brigadier.CommandDispatcher<net.minecraft.commands.CommandSourceStack> nms() {
        return (com.mojang.brigadier.CommandDispatcher<net.minecraft.commands.CommandSourceStack>) CommandProbe.handle;
    }

    private static net.minecraft.commands.CommandSourceStack console() {
        return net.minecraft.commands.CommandSourceStack.furnaceOf(org.bukkit.Bukkit.getConsoleSender());
    }

    @Test
    void registeredNmsCommandRunsAndCompletesThroughTheServerTree() throws Exception {
        try (FurnaceTestServer server = start()) {
            assertNotNull(server.internals().commands().getDispatcher().getRoot().getChild("nmsping"), "서버 트리에 올라가 클라이언트에도 보내진다");
            assertEquals(List.of("pong 5"), lines(server, "nmsping 5"));
            assertTrue(CommandProbe.LOG.contains("ping:5:CONSOLE"), CommandProbe.LOG.toString());
            lines(server, "nmsping");
            assertTrue(CommandProbe.LOG.contains("ping:none"), CommandProbe.LOG.toString());
            assertTrue(lines(server, "nmsping 500").get(0).startsWith("Integer must not be more than 100, found 500"), "인자 범위 오류는 바닐라 문구");
            assertEquals(List.of("42", "7"), complete(server, "nmsping "), "노드의 자동완성");
        }
    }

    @Test
    void serverCommandsAppearAsShadowNodesAndCanBeRedirectedTo() throws Exception {
        try (FurnaceTestServer server = start()) {
            assertTrue(CommandProbe.LOG.contains("shadow:say:0:true:true:true"), CommandProbe.LOG.toString());
            // 그림자로의 리다이렉트 = 서버 say 노드 그대로
            List<String> said = lines(server, "nmssay hello there");
            assertEquals(1, said.size(), said.toString());
            assertTrue(said.get(0).contains("hello there"), said.toString());
            // 루트로의 리다이렉트 = /execute … run 꼴
            assertEquals(List.of("pong 3"), lines(server, "nmsrun nmsping 3"));
            assertEquals(List.of("pong 4"), lines(server, "nmsrun nmsrun nmsping 4"));
            // 서버 명령에 붙인 자식(실행기는 그대로)
            lines(server, "say nmschild");
            assertTrue(CommandProbe.LOG.contains("child"), CommandProbe.LOG.toString());
            assertTrue(lines(server, "say plain words").get(0).contains("plain words"), "say 실행기는 그대로");
        }
    }

    @Test
    void dispatcherParseExecuteAndSuggestGoThroughTheServer() throws Exception {
        try (FurnaceTestServer server = start()) {
            var d = nms();
            // 시험 스레드(서버 밖)에서 부르면 전역으로 넘겨 끝날 때까지 기다린다
            assertEquals(7, d.execute("nmsping 9", console()));
            assertTrue(CommandProbe.LOG.contains("ping:9:CONSOLE"), CommandProbe.LOG.toString());
            assertEquals(7, d.execute("nmsrun nmsping 8", console()));

            var ok = d.parse("nmsping 12", console());
            assertFalse(ok.getReader().canRead());
            assertTrue(ok.getExceptions().isEmpty());
            assertEquals("nmsping", ok.getContext().getNodes().get(0).getNode().getName());

            var bad = d.parse("nmsping 500", console());
            assertTrue(bad.getReader().canRead());
            assertEquals(1, bad.getExceptions().size());
            assertEquals(8, bad.getReader().getCursor(), "오류 커서는 서버가 멈춘 자리");
            var thrown = org.junit.jupiter.api.Assertions.assertThrows(com.mojang.brigadier.exceptions.CommandSyntaxException.class, () -> d.execute(bad));
            assertTrue(thrown.getRawMessage().getString().startsWith("Integer must not be more than 100"), thrown.getRawMessage().getString());

            var unknown = d.parse("no-such-cmd x", console());
            assertEquals(1, unknown.getExceptions().size());

            List<String> texts = new ArrayList<>();
            d.getCompletionSuggestions(d.parse("nmsp", console())).orTimeout(10, TimeUnit.SECONDS).join().getList().forEach(s -> texts.add(s.getText()));
            assertEquals(List.of("nmsping"), texts);
            texts.clear();
            var sugg = d.getCompletionSuggestions(d.parse("nmsping ", console())).orTimeout(10, TimeUnit.SECONDS).join();
            sugg.getList().forEach(s -> texts.add(s.getText()));
            assertEquals(List.of("42", "7"), texts);
            assertEquals(8, sugg.getRange().getStart(), "후보 범위는 줄 기준");
        }
    }

    @Test
    void commandsPerformPrefixedCommandQueuesTheLineOnTheServer() throws Exception {
        try (FurnaceTestServer server = start()) {
            var commands = net.minecraft.server.MinecraftServer.getServer().getCommands();
            assertTrue(commands == net.minecraft.server.MinecraftServer.getServer().getCommands(), "같은 서버면 같은 관리자");
            commands.performPrefixedCommand(console(), "/nmsping 11");
            server.onGlobal(() -> null);   // 전역 큐를 한 번 비운다
            for (int i = 0; i < 50 && !CommandProbe.LOG.contains("ping:11:CONSOLE"); i++) Thread.sleep(20);
            assertTrue(CommandProbe.LOG.contains("ping:11:CONSOLE"), CommandProbe.LOG.toString());
        }
    }

    @Test
    void disablingThePluginRemovesItsNmsCommands() throws Exception {
        try (FurnaceTestServer server = start()) {
            var root = server.internals().commands().getDispatcher().getRoot();
            assertNotNull(root.getChild("nmsping"));
            server.onGlobal(() -> { server.api().plugins().disable(server.plugin("Nc")); return null; });
            assertNull(root.getChild("nmsping"), "Furnace 는 부른 플러그인에 묶어 꺼질 때 내린다");
            assertNotNull(root.getChild("say"), "서버 명령은 그대로");
        }
    }

    @Test
    void nmsEntityArgumentsCarryNmsSelectorsResolvedByTheServer() throws Exception {
        try (FurnaceTestServer server = start()) {
            server.join("Ana");
            server.join("Bo");
            server.tick(2);
            CommandProbe.reset();
            lines(server, "nmssel @a");
            assertTrue(CommandProbe.LOG.contains("sel:[Ana:true, Bo:true]"), "고른 플레이어는 그 Bukkit 플레이어의 NMS 손잡이: " + CommandProbe.LOG);
            lines(server, "nmssel Bo");
            assertTrue(CommandProbe.LOG.contains("sel:[Bo:true]"), CommandProbe.LOG.toString());
            lines(server, "nmsmoved @a[distance=..10000]");
            assertTrue(CommandProbe.LOG.contains("moved:2:0:2"), CommandProbe.LOG.toString());
            lines(server, "nmsone Ana");
            assertTrue(CommandProbe.LOG.contains("one:Ana"), CommandProbe.LOG.toString());
            // 하나만 받는 인자에 여럿 고르는 선택자는 읽기 오류(바닐라 문구), 없는 이름은 실행 때 오류
            assertTrue(lines(server, "nmsone @e").get(0).startsWith("Only one entity is allowed"), lines(server, "nmsone @e").toString());
            assertTrue(lines(server, "nmsone Nobody").get(0).startsWith("No entity was found"), lines(server, "nmsone Nobody").toString());
            // 자동완성은 서버의 바닐라 엔티티 인자 그대로(같은 형의 /kill 과 같다)
            assertEquals(complete(server, "kill "), complete(server, "nmssel "));
            assertEquals(complete(server, "kill A"), complete(server, "nmssel A"));
        }
    }

    @Test
    void nmsDimensionAndTimeArgumentsCarryVanillaValues() throws Exception {
        try (FurnaceTestServer server = start()) {
            CommandProbe.reset();
            lines(server, "nmsdim the_nether 2s");
            assertTrue(CommandProbe.LOG.contains("dim:minecraft:the_nether:40"), CommandProbe.LOG.toString());
            lines(server, "nmsdim minecraft:overworld 0.5d");
            assertTrue(CommandProbe.LOG.contains("dim:minecraft:overworld:12000"), CommandProbe.LOG.toString());
            // 최솟값(20틱)보다 작으면 바닐라 읽기 오류
            assertTrue(lines(server, "nmsdim the_end 5t").get(0).startsWith("The tick count must not be less than 20, found 5"), lines(server, "nmsdim the_end 5t").toString());
            assertTrue(lines(server, "nmsdim the_end 5q").get(0).startsWith("Invalid unit"), lines(server, "nmsdim the_end 5q").toString());
            // 자동완성은 서버의 바닐라 시간 인자(단위)
            assertEquals(complete(server, "time add 5"), complete(server, "nmsdim the_end 5"));
        }
    }
}

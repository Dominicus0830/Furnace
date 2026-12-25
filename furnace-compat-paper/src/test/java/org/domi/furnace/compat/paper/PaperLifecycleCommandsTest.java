package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import org.domi.furnace.compat.lifecycle.LifecycleRunner;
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
 * Paper 수명주기 + Brigadier 명령 API(docs/roadmap/paper-lifecycle-bridge-2026-12-06.md 1단계): COMMANDS 처리기 차례·예외·잠금,
 * Commands 등록기(네임스페이스 루트·별칭 리다이렉트·BasicCommand·날 dispatcher), 기본 인자·사용자 인자·오류, 포크, /execute 의 실행 자리.
 */
class PaperLifecycleCommandsTest {

    private static final String YML = """
            name: Lc
            version: '1'
            main: lc.LcPlugin
            api-version: '1.21'
            """;

    private static final String PLUGIN = """
            package lc;
            import com.mojang.brigadier.Command;
            import com.mojang.brigadier.LiteralMessage;
            import com.mojang.brigadier.arguments.IntegerArgumentType;
            import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
            import com.mojang.brigadier.tree.LiteralCommandNode;
            import io.papermc.paper.command.brigadier.BasicCommand;
            import io.papermc.paper.command.brigadier.CommandSourceStack;
            import io.papermc.paper.command.brigadier.Commands;
            import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
            import java.util.*;
            import org.bukkit.plugin.java.JavaPlugin;
            import org.domi.furnace.compat.paper.fixtures.CommandProbe;
            public final class LcPlugin extends JavaPlugin {
                @Override public void onEnable() {
                    var m = getLifecycleManager();
                    m.registerEventHandler(LifecycleEvents.COMMANDS.newHandler(e -> CommandProbe.LOG.add("h:monitor")).monitor());
                    m.registerEventHandler(LifecycleEvents.COMMANDS.newHandler(e -> CommandProbe.LOG.add("h:late")).priority(5));
                    m.registerEventHandler(LifecycleEvents.COMMANDS, e -> { throw new IllegalStateException("handler boom"); });
                    m.registerEventHandler(LifecycleEvents.COMMANDS, e -> {
                        CommandProbe.LOG.add("h:main:" + e.cause());
                        Commands c = e.registrar();
                        CommandProbe.handle = c;
                        var tp = c.getDispatcher().getRoot().getChild("tp");
                        String kids;
                        try { tp.getChildren(); kids = "readable"; } catch (UnsupportedOperationException ex) { kids = "hidden"; }
                        CommandProbe.LOG.add("shadow:" + (tp == null ? "none" : tp.getName() + ":" + kids)
                            + ":" + (c.getDispatcher().getRoot().getChild("nope-cmd") == null)
                            + ":" + c.getDispatcher().getRoot().getChildren().stream().anyMatch(n -> n.getName().equals("say")));
                        LiteralCommandNode<CommandSourceStack> root = Commands.literal("calc")
                            .then(Commands.literal("add").then(Commands.argument("a", IntegerArgumentType.integer(0, 10))
                                .then(Commands.argument("b", IntegerArgumentType.integer()).executes(ctx -> {
                                    int r = IntegerArgumentType.getInteger(ctx, "a") + IntegerArgumentType.getInteger(ctx, "b");
                                    ctx.getSource().getSender().sendMessage("sum=" + r);
                                    CommandProbe.LOG.add("nodes=" + ctx.getNodes().size() + " range=" + ctx.getRange().getStart() + "-" + ctx.getRange().getEnd());
                                    return r;
                                }))))
                            .then(Commands.literal("color").then(Commands.argument("c", new ColorArg()).executes(ctx -> {
                                ctx.getSource().getSender().sendMessage("color=" + ctx.getArgument("c", Color.class));
                                return Command.SINGLE_SUCCESS;
                            })))
                            .then(Commands.literal("fail").executes(ctx -> { throw new SimpleCommandExceptionType(new LiteralMessage("nope")).create(); }))
                            .then(Commands.literal("where").executes(ctx -> {
                                var l = ctx.getSource().getLocation();
                                ctx.getSource().getSender().sendMessage("where=" + l.getX() + "," + l.getY() + "," + l.getZ() + " " + l.getWorld().getName());
                                return Command.SINGLE_SUCCESS;
                            }))
                            .build();
                        root.addChild(Commands.literal("twice").fork(root, ctx -> List.of(ctx.getSource(), ctx.getSource())).build());
                        CommandProbe.LOG.add("labels=" + new TreeSet<>(c.register(root, "calc command", List.of("cl"))));
                        c.register("hello", new BasicCommand() {
                            @Override public void execute(CommandSourceStack s, String[] args) {
                                s.getSender().sendMessage("hello " + String.join(",", args) + " n=" + args.length);
                            }
                            @Override public Collection<String> suggest(CommandSourceStack s, String[] args) {
                                CommandProbe.LOG.add("suggest:" + args.length + ":" + String.join(",", args));
                                return List.of("alpha", "beta");
                            }
                        });
                        var kept = c.getDispatcher();   // 처리기가 끝난 뒤에 붙인다(Typewriter)
                        getServer().getScheduler().runTask(this, () -> kept.getRoot().addChild(Commands.literal("latecmd").executes(ctx -> {
                            ctx.getSource().getSender().sendMessage("late");
                            return Command.SINGLE_SUCCESS;
                        }).build()));
                        c.getDispatcher().register(Commands.literal("rawcmd").executes(ctx -> {
                            ctx.getSource().getSender().sendMessage("raw");
                            return Command.SINGLE_SUCCESS;
                        }));
                    });
                    m.registerEventHandler(LifecycleEvents.COMMANDS.newHandler(e -> CommandProbe.LOG.add("h:first")).priority(-1));
                }
            }
            """;

    private static final String COLOR = """
            package lc;
            public enum Color { RED, BLUE }
            """;

    private static final String COLOR_ARG = """
            package lc;
            import com.mojang.brigadier.LiteralMessage;
            import com.mojang.brigadier.arguments.ArgumentType;
            import com.mojang.brigadier.arguments.StringArgumentType;
            import com.mojang.brigadier.context.CommandContext;
            import com.mojang.brigadier.exceptions.CommandSyntaxException;
            import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
            import com.mojang.brigadier.suggestion.Suggestions;
            import com.mojang.brigadier.suggestion.SuggestionsBuilder;
            import io.papermc.paper.command.brigadier.argument.CustomArgumentType;
            import java.util.Locale;
            import java.util.concurrent.CompletableFuture;
            public final class ColorArg implements CustomArgumentType.Converted<Color, String> {
                @Override public Color convert(String s) throws CommandSyntaxException {
                    try {
                        return Color.valueOf(s.toUpperCase(Locale.ROOT));
                    } catch (IllegalArgumentException e) {
                        throw new SimpleCommandExceptionType(new LiteralMessage("bad color " + s)).create();
                    }
                }
                @Override public ArgumentType<String> getNativeType() { return StringArgumentType.word(); }
                @Override public <S> CompletableFuture<Suggestions> listSuggestions(CommandContext<S> ctx, SuggestionsBuilder b) {
                    for (Color c : Color.values()) {
                        String n = c.name().toLowerCase(Locale.ROOT);
                        if (n.startsWith(b.getRemainingLowerCase())) b.suggest(n);
                    }
                    return b.buildFuture();
                }
            }
            """;

    @TempDir
    Path tmp;

    @BeforeEach
    void reset() { CommandProbe.reset(); }

    private FurnaceTestServer start() throws Exception {
        Path jar = JarCompiler.jar(tmp.resolve("lc.jar"), YML, Map.of("lc.LcPlugin", PLUGIN, "lc.Color", COLOR, "lc.ColorArg", COLOR_ARG));
        return FurnaceTestServer.builder().failFast(false).pluginJar(jar).start();
    }

    private static List<String> lines(FurnaceTestServer server, String command) {
        return server.execute(command).lines();
    }

    private static List<String> complete(FurnaceTestServer server, String input) {
        var core = server.internals();
        ParseResults<CommandSource> parse = core.commands().getDispatcher().parse(input, CommandSource.console(core));
        List<String> out = new ArrayList<>();
        for (Suggestion s : core.commands().getDispatcher().getCompletionSuggestions(parse).orTimeout(10, TimeUnit.SECONDS).join().getList()) out.add(s.getText());
        return out;
    }

    /** Paper: 데이터 팩 /reload 뒤 COMMANDS 를 RELOAD 원인으로 다시 부른다. 플러그인 명령은 그대로 쓸 수 있다. */
    @Test
    void dataPackReloadFiresCommandsAgainWithReloadCause() throws Exception {
        try (FurnaceTestServer server = start()) {
            assertTrue(CommandProbe.LOG.contains("h:main:INITIAL"), CommandProbe.LOG.toString());
            CommandProbe.LOG.clear();
            server.onGlobal(() -> { ((org.domi.furnace.server.plugin.PluginHost) server.api()).pluginsImpl().dataPacksReloaded(); return null; });
            assertTrue(CommandProbe.LOG.contains("h:main:RELOAD"), CommandProbe.LOG.toString());
            assertFalse(CommandProbe.LOG.contains("h:main:INITIAL"));
            assertTrue(lines(server, "calc add 2 3").toString().contains("sum=5"), lines(server, "calc add 2 3").toString());
        }
    }

    @Test
    void commandsEventRunsHandlersInPaperOrderAndSurvivesAThrowingHandler() throws Exception {
        try (FurnaceTestServer server = start()) {
            List<String> handlers = CommandProbe.LOG.stream().filter(s -> s.startsWith("h:")).toList();
            // 우선순위 작은 것 먼저(같으면 등록 순서), 감시는 맨 뒤. 던진 처리기 다음 처리기도 돈다(Furnace: 서버를 멈추지 않는다)
            assertEquals(List.of("h:first", "h:main:INITIAL", "h:late", "h:monitor"), handlers);
            assertTrue(CommandProbe.LOG.contains("labels=[calc, cl, lc:calc, lc:cl]"), CommandProbe.LOG.toString());
            // 바닐라 루트는 이름뿐인 그림자 노드로 보인다(Paper ShadowBrigNode: 자식을 못 본다)
            assertTrue(CommandProbe.LOG.contains("shadow:tp:hidden:true:true"), CommandProbe.LOG.toString());

            // 사건이 끝나면 등록기는 무효
            var commands = (io.papermc.paper.command.brigadier.Commands) CommandProbe.handle;
            var ex = assertThrows(IllegalStateException.class, commands::getDispatcher);
            assertEquals("cannot access the dispatcher in this context", ex.getMessage());

            // onEnable 뒤에는 처리기를 걸 수 없다
            var plugin = ((BukkitPluginAdapter) server.plugin("Lc")).javaPlugin();
            var late = assertThrows(IllegalStateException.class,
                    () -> plugin.getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, e -> {}));
            assertEquals("Cannot register lifecycle event handlers", late.getMessage());
        }
        assertFalse(LifecycleRunner.hasHandlers(LifecycleEvents.COMMANDS), "플러그인을 끄면 처리기가 빠진다");
    }

    @Test
    void registeredTreeRunsThroughEveryLabelWithVanillaArgumentRules() throws Exception {
        try (FurnaceTestServer server = start()) {
            assertEquals(List.of("sum=7"), lines(server, "calc add 3 4"));
            assertTrue(CommandProbe.LOG.contains("nodes=3 range=5-12"), "별칭 리다이렉트 뒤 문맥: " + CommandProbe.LOG);
            assertEquals(List.of("sum=3"), lines(server, "cl add 1 2"));
            assertEquals(List.of("sum=2"), lines(server, "lc:calc add 1 1"));
            assertEquals(List.of("sum=5"), lines(server, "lc:cl add 2 3"));

            List<String> err = lines(server, "calc add 11 1");
            assertEquals("Integer must not be more than 10, found 11\ncalc add 11 1<--[HERE]", err.get(0), "Paper 처럼 한 문구(바닐라 번역 오류 + 문맥 줄): " + err);

            assertEquals(List.of("color=RED"), lines(server, "calc color red"));
            assertEquals("bad color green", lines(server, "calc color green").get(0));
            assertEquals(List.of("nope"), lines(server, "calc fail"));
            assertEquals(List.of("sum=2", "sum=2"), lines(server, "calc twice add 1 1"), "포크는 출처마다 한 번씩");
            assertEquals(List.of("raw"), lines(server, "rawcmd"));
        }
    }

    /** Paper: 처리기에서 얻은 디스패처를 들고 있다가 나중에 노드를 붙일 수 있다. */
    @Test
    void aKeptDispatcherTakesCommandsAfterTheHandler() throws Exception {
        try (FurnaceTestServer server = start()) {
            server.tick(2);
            assertEquals(List.of("late"), server.execute("latecmd").lines());
        }
    }

    @Test
    void basicCommandSplitsLikePaperAndSuggestsUnfiltered() throws Exception {
        try (FurnaceTestServer server = start()) {
            assertEquals(List.of("hello a,b n=2"), lines(server, "hello a  b "));
            assertEquals(List.of("hello  n=0"), lines(server, "hello"));
            assertEquals(List.of("alpha", "beta"), complete(server, "hello x "));
            assertTrue(CommandProbe.LOG.contains("suggest:2:x,"), "끝 빈 칸이면 빈 인자 하나 더: " + CommandProbe.LOG);
        }
    }

    @Test
    void customArgumentSuggestsThroughItsOwnListSuggestions() throws Exception {
        try (FurnaceTestServer server = start()) {
            assertEquals(List.of("blue", "red"), complete(server, "calc color "));
            assertEquals(List.of("red"), complete(server, "calc color r"));
        }
    }

    @Test
    void executeRunCarriesThePositionIntoTheSource() throws Exception {
        try (FurnaceTestServer server = start()) {
            List<String> out = lines(server, "execute positioned 1 2 3 run calc where");
            assertEquals(1, out.size(), out.toString());
            assertTrue(out.get(0).startsWith("where=1.5,2.0,3.5 "), "정수 x·z 는 블록 가운데(바닐라 좌표 인자): " + out);
        }
    }
}
